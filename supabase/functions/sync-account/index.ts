// EchoTalks Dual-Provider Account Sync Edge Function
// Deploy with: supabase functions deploy sync-account --no-verify-jwt
// Accepts { email, password }, verifies email/password and emailVerified === true
// against Firebase Auth REST API using FIREBASE_WEB_API_KEY, then creates or updates
// the corresponding Supabase Auth user with email_confirm: true via service role.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

interface SyncAccountBody {
  email?: string;
  password?: string;
}

interface FirebaseSignInResponse {
  idToken?: string;
  localId?: string;
  email?: string;
  error?: { message?: string };
}

interface FirebaseLookupResponse {
  users?: Array<{
    localId?: string;
    email?: string;
    emailVerified?: boolean;
  }>;
  error?: { message?: string };
}

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

const FIREBASE_TIMEOUT_MS = 8000;

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function isAlreadyExistsError(errMessage: string | undefined): boolean {
  const lower = (errMessage ?? "").toLowerCase();
  return (
    lower.includes("already") ||
    lower.includes("exists") ||
    lower.includes("registered") ||
    lower.includes("duplicate")
  );
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed", code: "method_not_allowed" }, 405);
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    const firebaseWebApiKey = Deno.env.get("FIREBASE_WEB_API_KEY") ?? "";

    if (!supabaseUrl || !serviceRoleKey || !firebaseWebApiKey) {
      return jsonResponse(
        { error: "Sync service not initialized", code: "server_not_configured" },
        500,
      );
    }

    const body = (await req.json().catch(() => ({}))) as SyncAccountBody;
    const normalizedEmail = (body.email ?? "").trim().toLowerCase();
    const password = typeof body.password === "string" ? body.password : "";

    if (!normalizedEmail || !normalizedEmail.includes("@") || !password) {
      return jsonResponse(
        { error: "Email and password are required", code: "invalid_request" },
        400,
      );
    }

    // 1. Verify email + password with Firebase Auth REST API
    const signInUrl = `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${encodeURIComponent(firebaseWebApiKey)}`;
    const signInResp = await fetch(signInUrl, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: normalizedEmail,
        password,
        returnSecureToken: true,
      }),
      signal: AbortSignal.timeout(FIREBASE_TIMEOUT_MS),
    });

    const signInJson = (await signInResp.json().catch(() => ({}))) as FirebaseSignInResponse;
    if (!signInResp.ok || !signInJson.idToken) {
      const fbErr = signInJson.error?.message ?? "";
      const isQuotaOrUnavailable =
        signInResp.status >= 500 ||
        fbErr.includes("TOO_MANY_ATTEMPTS") ||
        fbErr.includes("QUOTA");
      return jsonResponse(
        {
          error: isQuotaOrUnavailable
            ? "Could not verify account right now"
            : "Wrong email or password",
          code: isQuotaOrUnavailable ? "firebase_unavailable" : "firebase_invalid_credentials",
        },
        isQuotaOrUnavailable ? 503 : 401,
      );
    }

    // 2. Confirm emailVerified === true via accounts:lookup
    const lookupUrl = `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(firebaseWebApiKey)}`;
    const lookupResp = await fetch(lookupUrl, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken: signInJson.idToken }),
      signal: AbortSignal.timeout(FIREBASE_TIMEOUT_MS),
    });

    const lookupJson = (await lookupResp.json().catch(() => ({}))) as FirebaseLookupResponse;
    const fbUser = lookupJson.users?.[0];
    if (!lookupResp.ok || !fbUser) {
      return jsonResponse(
        { error: "Could not verify Firebase user state", code: "firebase_lookup_failed" },
        502,
      );
    }

    if (fbUser.emailVerified !== true) {
      return jsonResponse(
        { error: "Please verify your email address first", code: "email_not_verified" },
        403,
      );
    }

    // 3. Create or update the Supabase Auth user using Admin API (email_confirm: true)
    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const { data: createdData, error: createError } = await adminClient.auth.admin.createUser({
      email: normalizedEmail,
      password,
      email_confirm: true,
      user_metadata: {
        full_name: "EchoTalker",
        name: "EchoTalker",
      },
    });

    if (!createError && createdData?.user?.id) {
      return jsonResponse({ synced: true, action: "created" }, 200);
    }

    if (createError && !isAlreadyExistsError(createError.message)) {
      return jsonResponse(
        { error: "Could not sync account to Supabase", code: "supabase_create_failed" },
        500,
      );
    }

    // User already exists in Supabase -> locate by normalized email and update password + email_confirm
    let existingUserId: string | null = null;
    let page = 1;
    const perPage = 1000;
    while (page <= 50 && existingUserId === null) {
      const { data: pageData, error: listError } = await adminClient.auth.admin.listUsers({
        page,
        perPage,
      });
      if (listError) {
        return jsonResponse(
          { error: "Could not locate account in Supabase", code: "supabase_list_failed" },
          500,
        );
      }
      const users = pageData?.users ?? [];
      const match = users.find((u) => (u.email ?? "").trim().toLowerCase() === normalizedEmail);
      if (match?.id) {
        existingUserId = match.id;
        break;
      }
      if (users.length < perPage) {
        break;
      }
      page += 1;
    }

    if (!existingUserId) {
      return jsonResponse(
        { error: "Account could not be resolved for sync", code: "supabase_user_not_found" },
        404,
      );
    }

    const { error: updateError } = await adminClient.auth.admin.updateUserById(existingUserId, {
      password,
      email_confirm: true,
    });

    if (updateError) {
      return jsonResponse(
        { error: "Could not update Supabase account credentials", code: "supabase_update_failed" },
        500,
      );
    }

    return jsonResponse({ synced: true, action: "updated" }, 200);
  } catch (err) {
    const isTimeout =
      err instanceof Error &&
      (err.name === "TimeoutError" || err.name === "AbortError");
    return jsonResponse(
      {
        error: isTimeout ? "Firebase verification timed out" : "Sync request failed",
        code: isTimeout ? "firebase_timeout" : "sync_internal_error",
      },
      isTimeout ? 504 : 500,
    );
  }
});
