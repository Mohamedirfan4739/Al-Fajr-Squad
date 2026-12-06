// Supabase Edge Function: reset-password
// Generates a secure random temporary password and updates the student's existing Supabase Auth user.
// ONLY an active Mosque Owner may call this function.
// SUPABASE_SERVICE_ROLE_KEY stays strictly on the server.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.47.10";

interface ResetPasswordPayload {
  studentId: string;
}

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-region",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(payload: unknown, status: number): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      ...corsHeaders,
      "Content-Type": "application/json",
    },
  });
}

function generateSecureTempPassword(): string {
  const upper = "ABCDEFGHJKLMNPQRSTUVWXYZ";
  const lower = "abcdefghijkmnpqrstuvwxyz";
  const digits = "23456789";
  const symbols = "!@#$*-_";
  const all = upper + lower + digits + symbols;

  const array = new Uint8Array(12);
  crypto.getRandomValues(array);

  let password = [
    upper[array[0] % upper.length],
    lower[array[1] % lower.length],
    digits[array[2] % digits.length],
    symbols[array[3] % symbols.length],
  ];

  for (let i = 4; i < 12; i++) {
    password.push(all[array[i] % all.length]);
  }

  // Shuffle
  for (let i = password.length - 1; i > 0; i--) {
    const j = Math.floor(crypto.getRandomValues(new Uint32Array(1))[0] / (0xffffffff + 1) * (i + 1));
    [password[i], password[j]] = [password[j], password[i]];
  }

  return password.join("");
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");

    if (!supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ error: "Server configuration missing" }, 500);
    }

    const authHeader = req.headers.get("Authorization") ?? req.headers.get("authorization");
    if (!authHeader || !authHeader.toLowerCase().startsWith("bearer ")) {
      return jsonResponse({ error: "Missing or invalid authorization header" }, 401);
    }

    const jwt = authHeader.slice(7).trim();
    if (!jwt) {
      return jsonResponse({ error: "Missing access token" }, 401);
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: {
        autoRefreshToken: false,
        persistSession: false,
      },
    });

    // Verify caller JWT against Supabase Auth
    const { data: userData, error: userErr } = await adminClient.auth.getUser(jwt);
    if (userErr || !userData.user) {
      return jsonResponse({ error: "Unauthorized: invalid or expired session" }, 401);
    }

    // Strictly verify caller has active OWNER role
    const { data: callerProfile, error: profileErr } = await adminClient
      .from("profiles")
      .select("id, role, is_active")
      .eq("id", userData.user.id)
      .single();

    if (profileErr || !callerProfile || callerProfile.role !== "OWNER" || !callerProfile.is_active) {
      return jsonResponse({ error: "Only an active Mosque Owner can generate temporary passwords" }, 403);
    }

    const body: ResetPasswordPayload = await req.json();
    const studentId = (body.studentId ?? "").trim();

    if (!studentId) {
      return jsonResponse({ error: "Student ID is required" }, 400);
    }

    // Fetch student record strictly by id (students.id) without fallbacks
    const { data: student, error: studentErr } = await adminClient
      .from("students")
      .select("id, profile_id, student_code, full_name")
      .eq("id", studentId)
      .single();

    if (studentErr || !student) {
      return jsonResponse({ error: "Student not found" }, 404);
    }

    const temporaryPassword = generateSecureTempPassword();

    // Update existing Auth user's password
    const { error: updateAuthErr } = await adminClient.auth.admin.updateUserById(
      student.profile_id,
      { password: temporaryPassword }
    );

    if (updateAuthErr) {
      return jsonResponse({ error: `Failed to update student password: ${updateAuthErr.message}` }, 500);
    }

    // Record admin audit log (never recording password or tokens)
    await adminClient.from("admin_audit_logs").insert({
      actor_user_id: callerProfile.id,
      action_type: "STUDENT_TEMP_PASSWORD_GENERATED",
      target_id: student.id,
      summary: `Generated temporary password for student ${student.full_name} (${student.student_code})`,
      details: { student_code: student.student_code },
    });

    return jsonResponse({
      success: true,
      temporaryPassword,
      studentCode: student.student_code,
      fullName: student.full_name,
    }, 200);

  } catch (err) {
    return jsonResponse({ error: err instanceof Error ? err.message : String(err) }, 500);
  }
});
