// Supabase Edge Function: send-fcm-notification
// Triggered by a Supabase Database Webhook on INSERT into `public.notifications`.
// Uses Firebase Cloud Messaging HTTP v1 API with FIREBASE_SERVICE_ACCOUNT_JSON secret.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.47.10";

interface NotificationRecord {
  id: string;
  recipient_user_id: string;
  type: string;
  title_en: string;
  title_ta: string;
  body_en: string;
  body_ta: string;
  payload: Record<string, unknown>;
}

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

function base64UrlEncode(data: Uint8Array | string): string {
  const bytes = typeof data === "string" ? new TextEncoder().encode(data) : data;
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function getGoogleAccessToken(sa: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: sa.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: "https://oauth2.googleapis.com/token",
      exp: now + 3600,
      iat: now,
    }),
  );

  const pem = sa.private_key
    .replace("-----BEGIN PRIVATE KEY-----", "")
    .replace("-----END PRIVATE KEY-----", "")
    .replace(/\s+/g, "");
  const keyBytes = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));

  const cryptoKey = await crypto.subtle.importKey(
    "pkcs8",
    keyBytes.buffer,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );

  const unsignedJwt = `${header}.${claim}`;
  const sig = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    new TextEncoder().encode(unsignedJwt),
  );
  const jwt = `${unsignedJwt}.${base64UrlEncode(new Uint8Array(sig))}`;

  const tokenResp = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });

  const tokenData = await tokenResp.json();
  return tokenData.access_token;
}

Deno.serve(async (req: Request) => {
  try {
    const webhookSecret = Deno.env.get("WEBHOOK_SECRET");
    if (webhookSecret && req.headers.get("x-webhook-secret") !== webhookSecret) {
      return new Response(JSON.stringify({ error: "Invalid webhook secret" }), { status: 401 });
    }

    const body = await req.json();
    const record: NotificationRecord | undefined = body.record ?? body;
    if (!record?.recipient_user_id) {
      return new Response(JSON.stringify({ error: "Missing notification record" }), { status: 400 });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const saJson = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");

    if (!saJson) {
      return new Response(JSON.stringify({ skipped: "FIREBASE_SERVICE_ACCOUNT_JSON not configured" }), {
        status: 200,
      });
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey);
    const { data: profile } = await adminClient
      .from("profiles")
      .select("fcm_token, preferred_language")
      .eq("id", record.recipient_user_id)
      .single();

    if (!profile?.fcm_token) {
      return new Response(JSON.stringify({ skipped: "Recipient has no FCM token" }), { status: 200 });
    }

    const isTamil = profile.preferred_language !== "en";
    const title = isTamil ? record.title_ta : record.title_en;
    const messageBody = isTamil ? record.body_ta : record.body_en;

    const serviceAccount: ServiceAccount = JSON.parse(saJson);
    const accessToken = await getGoogleAccessToken(serviceAccount);

    const fcmResp = await fetch(
      `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          message: {
            token: profile.fcm_token,
            notification: {
              title,
              body: messageBody,
            },
            data: {
              notification_id: record.id,
              type: record.type,
            },
          },
        }),
      },
    );

    const fcmResult = await fcmResp.json();
    return new Response(JSON.stringify({ sent: fcmResp.ok, fcmResult }), { status: 200 });
  } catch (err) {
    return new Response(JSON.stringify({ error: String(err) }), { status: 500 });
  }
});
