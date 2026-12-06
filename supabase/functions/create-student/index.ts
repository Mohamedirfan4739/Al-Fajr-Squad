// Supabase Edge Function: create-student
// Creates a Student Auth user + Profile + Student row + Initial Streak row.
// ONLY the single authorized OWNER may call this function.
// SUPABASE_SERVICE_ROLE_KEY stays strictly on the server (never inside the Android app).

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.47.10";

interface CreateStudentPayload {
  fullName: string;
  age: number;
  guardianName: string;
  guardianPhone: string;
  guardianConsent: boolean;
  preferredLanguage?: "ta" | "en";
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

function generateStudentCode(): string {
  const randomDigits = (crypto.getRandomValues(new Uint32Array(1))[0] % 90000) + 10000;
  return `FC-${randomDigits}`;
}

function generateTempPassword(): string {
  const charset = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#";
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  return Array.from(bytes, (b) => charset[b % charset.length]).join("");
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

    // Verify caller JWT explicitly against Supabase Auth (stateless Edge Function safe)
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
      return jsonResponse({ error: "Only the Mosque Owner can register students" }, 403);
    }

    const body: CreateStudentPayload = await req.json();

    const fullName = (body.fullName ?? "").trim();
    if (!fullName || fullName.toLowerCase() === "undefined" || fullName.toLowerCase() === "null" || !body.guardianName?.trim() || !body.guardianPhone?.trim()) {
      return jsonResponse({ error: "Full name, guardian name, and guardian phone are required" }, 400);
    }

    if (!Number.isInteger(body.age) || body.age < 4 || body.age > 25) {
      return jsonResponse({ error: "Student age must be between 4 and 25" }, 400);
    }

    if (body.guardianConsent !== true) {
      return jsonResponse({ error: "Guardian consent is mandatory" }, 400);
    }

    let studentCode = generateStudentCode();
    for (let attempt = 0; attempt < 5; attempt++) {
      const { data: existing } = await adminClient
        .from("students")
        .select("id")
        .eq("student_code", studentCode)
        .maybeSingle();
      if (!existing) break;
      studentCode = generateStudentCode();
    }

    const loginEmail = `${studentCode.toLowerCase()}@students.fajrsquad.local`;
    const temporaryPassword = generateTempPassword();
    const preferredLanguage = body.preferredLanguage === "en" ? "en" : "ta";

    const { data: createdAuth, error: createAuthErr } = await adminClient.auth.admin.createUser({
      email: loginEmail,
      password: temporaryPassword,
      email_confirm: true,
      user_metadata: {
        role: "STUDENT",
        full_name: fullName,
        student_code: studentCode,
      },
    });

    if (createAuthErr || !createdAuth.user) {
      return jsonResponse({ error: createAuthErr?.message ?? "Auth creation failed" }, 500);
    }

    const newUserId = createdAuth.user.id;

    const { error: insertProfileErr } = await adminClient.from("profiles").insert({
      id: newUserId,
      role: "STUDENT",
      full_name: fullName,
      preferred_language: preferredLanguage,
      is_active: true,
    });

    if (insertProfileErr) {
      await adminClient.auth.admin.deleteUser(newUserId);
      return jsonResponse({ error: insertProfileErr.message }, 500);
    }

    const { data: studentRow, error: insertStudentErr } = await adminClient
      .from("students")
      .insert({
        profile_id: newUserId,
        student_code: studentCode,
        full_name: fullName,
        age: body.age,
        guardian_name: body.guardianName.trim(),
        guardian_phone: body.guardianPhone.trim(),
        guardian_consent: true,
        created_by: callerProfile.id,
      })
      .select()
      .single();

    if (insertStudentErr || !studentRow) {
      await adminClient.auth.admin.deleteUser(newUserId);
      return jsonResponse({ error: insertStudentErr?.message ?? "Student creation failed" }, 500);
    }

    const { error: insertStreakErr } = await adminClient.from("streaks").insert({
      student_id: studentRow.id,
      current_streak: 0,
      best_streak: 0,
      completed_30_day_cycles: 0,
    });

    if (insertStreakErr) {
      await adminClient.auth.admin.deleteUser(newUserId);
      return jsonResponse({ error: insertStreakErr.message }, 500);
    }

    await adminClient.from("admin_audit_logs").insert({
      actor_user_id: callerProfile.id,
      action_type: "STUDENT_CREATED",
      target_id: studentRow.id,
      summary: `Registered student ${fullName} (${studentCode})`,
      details: { student_code: studentCode, login_email: loginEmail },
    });

    return jsonResponse(
      {
        student: studentRow,
        credentials: {
          studentCode,
          loginEmail,
          temporaryPassword,
        },
      },
      201,
    );
  } catch (err) {
    return jsonResponse({ error: err instanceof Error ? err.message : String(err) }, 500);
  }
});
