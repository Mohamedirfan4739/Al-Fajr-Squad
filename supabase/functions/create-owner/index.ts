// Supabase Edge Function: create-owner
// Creates a new Mosque Owner Auth user + Profile row with role 'OWNER'.
// ONLY an existing active OWNER may call this function.
// SUPABASE_SERVICE_ROLE_KEY stays strictly on the server (never inside the Android app).

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.47.10";

interface CreateOwnerPayload {
  fullName: string;
  email: string;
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

function generateTempPassword(): string {
  const charset = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#";
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  return Array.from(bytes, (b) => charset[b % charset.length]).join("");
}

function isValidEmail(email: string): boolean {
  const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  return emailRegex.test(email) && !email.toLowerCase().endsWith(".local");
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

    // Verify caller JWT explicitly against Supabase Auth
    const { data: userData, error: userErr } = await adminClient.auth.getUser(jwt);
    if (userErr || !userData.user) {
      return jsonResponse({ error: "Unauthorized: invalid or expired session" }, 401);
    }

    // Strictly verify caller has active OWNER role
    const { data: callerProfile, error: profileErr } = await adminClient
      .from("profiles")
      .select("id, role, is_active, full_name")
      .eq("id", userData.user.id)
      .single();

    if (profileErr || !callerProfile || callerProfile.role !== "OWNER" || !callerProfile.is_active) {
      return jsonResponse({ error: "Only an active Mosque Owner can add another Owner" }, 403);
    }

    const body: CreateOwnerPayload = await req.json();
    const fullName = (body.fullName ?? "").trim();
    const email = (body.email ?? "").trim().toLowerCase();
    const preferredLanguage = body.preferredLanguage === "en" ? "en" : "ta";

    if (
      !fullName ||
      fullName.length < 2 ||
      fullName.toLowerCase() === "undefined" ||
      fullName.toLowerCase() === "null"
    ) {
      return jsonResponse({ error: "Owner full name is required" }, 400);
    }

    if (!isValidEmail(email)) {
      return jsonResponse({ error: "A valid non-.local email address is required" }, 400);
    }

    // Prevent duplicate Owner accounts
    const { data: existingProfile } = await adminClient
      .from("profiles")
      .select("id")
      .ilike("email", email)
      .maybeSingle();

    if (existingProfile) {
      return jsonResponse({ error: "An Owner account with this email already exists." }, 409);
    }

    const temporaryPassword = generateTempPassword();

    const { data: createdAuth, error: createAuthErr } = await adminClient.auth.admin.createUser({
      email,
      password: temporaryPassword,
      email_confirm: true,
      user_metadata: {
        role: "OWNER",
        full_name: fullName,
      },
    });

    if (createAuthErr || !createdAuth.user) {
      const msg = createAuthErr?.message ?? "Owner auth creation failed";
      const isDuplicate =
        msg.toLowerCase().includes("already") ||
        msg.toLowerCase().includes("registered") ||
        msg.toLowerCase().includes("exists");
      return jsonResponse(
        {
          error: isDuplicate
            ? "An account with this email already exists."
            : msg,
        },
        isDuplicate ? 409 : 500,
      );
    }

    const newUserId = createdAuth.user.id;

    const { data: ownerProfile, error: insertProfileErr } = await adminClient
      .from("profiles")
      .insert({
        id: newUserId,
        role: "OWNER",
        full_name: fullName,
        email,
        preferred_language: preferredLanguage,
        is_active: true,
        created_by: callerProfile.id,
      })
      .select()
      .single();

    if (insertProfileErr || !ownerProfile) {
      await adminClient.auth.admin.deleteUser(newUserId);
      return jsonResponse({ error: insertProfileErr?.message ?? "Failed to create Owner profile" }, 500);
    }

    await adminClient.from("admin_audit_logs").insert({
      actor_user_id: callerProfile.id,
      action_type: "OWNER_CREATED",
      target_id: newUserId,
      summary: `Added Owner ${fullName} (${email})`,
      details: {
        owner_id: newUserId,
        email,
        full_name: fullName,
        created_by: callerProfile.id,
      },
    });

    return jsonResponse(
      {
        owner: ownerProfile,
        credentials: {
          fullName,
          email,
          temporaryPassword,
        },
      },
      201,
    );
  } catch (err) {
    return jsonResponse({ error: err instanceof Error ? err.message : String(err) }, 500);
  }
});
