// Diary account recovery (docs/04-security.md §5a).
//   store   — app sends its diary key after an unlock; kept encrypted with a per-user server key.
//   status  — whether a backup exists.
//   recover — returns the diary key, only if the caller signed in with their account password
//             (or an email code) in the last 10 minutes. The app re-asks for the password first.
import { createClient } from "jsr:@supabase/supabase-js@2";

// Self-contained so it can be pasted into the Supabase dashboard editor as-is.
const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};
const FRESH_SECONDS = 600;

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
}
const b64 = (bytes: Uint8Array) => btoa(String.fromCharCode(...bytes));
const unb64 = (s: string): Uint8Array<ArrayBuffer> => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));

function claims(authHeader: string): Record<string, unknown> {
  const m = authHeader.match(/^Bearer\s+(.+)$/i);
  if (!m) return {};
  const part = m[1].split(".")[1] ?? "";
  if (!part) return {};
  const padded = part.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(part.length / 4) * 4, "=");
  try {
    const bytes = Uint8Array.from(atob(padded), (c) => c.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes));
  } catch {
    return {};
  }
}

function freshlySignedIn(c: Record<string, unknown>): boolean {
  const now = Math.floor(Date.now() / 1000);
  const amr = Array.isArray(c.amr) ? c.amr as Array<{ method?: string; timestamp?: number }> : [];
  return amr.some((a) => ["password", "otp", "magiclink"].includes(a.method ?? "") && (a.timestamp ?? 0) >= now - FRESH_SECONDS);
}

const aesKey = (raw: Uint8Array<ArrayBuffer>) => crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt", "decrypt"]);

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "method" }, 405);

  const authHeader = req.headers.get("Authorization") ?? "";
  const userClient = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: authHeader } },
  });
  const { data, error } = await userClient.auth.getUser();
  if (error || !data?.user) return json({ error: "unauthorized" }, 401);
  const userId = data.user.id;
  const aad = new TextEncoder().encode(userId);

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const body = await req.json().catch(() => ({})) as { action?: string; dek?: string };
  const { data: row, error: readError } = await admin.from("diary_escrow").select("escrow_key, wrapped_dek").eq("user_id", userId).maybeSingle();
  if (readError) return json({ error: "storage" }, 500);

  switch (body.action) {
    case "status":
      return json({ escrowed: !!row?.wrapped_dek });

    case "store": {
      let dek: Uint8Array<ArrayBuffer>;
      try { dek = unb64(body.dek ?? ""); } catch { return json({ error: "bad_key" }, 400); }
      if (dek.length !== 32) return json({ error: "bad_key" }, 400);
      const keyB64 = row?.escrow_key ?? b64(crypto.getRandomValues(new Uint8Array(32)));
      const iv = crypto.getRandomValues(new Uint8Array(12));
      const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv, additionalData: aad }, await aesKey(unb64(keyB64)), dek));
      const { error: writeError } = await admin.from("diary_escrow").upsert({
        user_id: userId, escrow_key: keyB64, wrapped_dek: `${b64(iv)}.${b64(ct)}`, updated_at: new Date().toISOString(),
      });
      if (writeError) return json({ error: "storage" }, 500);
      return json({ stored: true });
    }

    case "recover": {
      if (!freshlySignedIn(claims(authHeader))) return json({ error: "reauth_required" }, 403);
      if (!row?.wrapped_dek) return json({ error: "no_backup" }, 404);
      const [iv, ct] = row.wrapped_dek.split(".");
      try {
        const dek = new Uint8Array(await crypto.subtle.decrypt({ name: "AES-GCM", iv: unb64(iv), additionalData: aad }, await aesKey(unb64(row.escrow_key)), unb64(ct)));
        return json({ dek: b64(dek) });
      } catch {
        return json({ error: "corrupt" }, 500);
      }
    }

    default:
      return json({ error: "action" }, 400);
  }
});
