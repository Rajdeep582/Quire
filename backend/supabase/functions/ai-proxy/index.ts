// Quire AI proxy (docs/04-ai.md). The Gemini key never leaves this function.
// - Requires a valid user JWT (verify_jwt = true, plus an explicit getUser check).
// - Per-user daily quota via public.ai_quota_consume().
// - Accepts only plain text; no ids or other personal data are forwarded. Diary content is never sent by the app.
import { createClient } from "jsr:@supabase/supabase-js@2";

// Self-contained so it can be pasted into the Supabase dashboard editor as-is.
const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
}

const MODEL = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.5-flash-lite";
const MAX_INPUT = 600;

const PROMPTS: Record<string, string> = {
  brief:
    "Rewrite this daily summary for a calm productivity app in 2-3 short, warm sentences. Keep every fact (counts, times, titles) exactly. No emojis, no exclamation marks, no advice beyond the facts.",
  parse:
    "Extract a task or event from the user's text. Today is {TODAY}. Reply with JSON only: " +
    '{"kind":"task"|"event","title":string,"date":"YYYY-MM-DD"|null,"time":"HH:MM"|null,"end_time":"HH:MM"|null,' +
    '"rrule":RFC5545 RRULE without "RRULE:" prefix|null,"reminders":[minutes before as integers],"priority":1|2|3|4,"list":string|null}. ' +
    "Title must not contain the date/time words. Use null when unsure.",
};

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "method" }, 405);

  const auth = req.headers.get("Authorization") ?? "";
  const supabase = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: auth } },
  });
  const { data: user, error: userError } = await supabase.auth.getUser();
  if (userError || !user?.user) return json({ error: "unauthorized" }, 401);

  let body: { task?: string; input?: string; today?: string };
  try {
    body = await req.json();
  } catch {
    return json({ error: "bad_request" }, 400);
  }
  const task = body.task ?? "";
  const input = (body.input ?? "").toString().slice(0, MAX_INPUT);
  if (!(task in PROMPTS) || input.trim().length === 0) return json({ error: "bad_request" }, 400);
  const today = /^\d{4}-\d{2}-\d{2}$/.test(body.today ?? "") ? body.today! : new Date().toISOString().slice(0, 10);

  const { data: allowed, error: quotaError } = await supabase.rpc("ai_quota_consume", { daily_limit: 50 });
  if (quotaError) return json({ error: "quota_check_failed" }, 500);
  if (!allowed) return json({ error: "quota_exceeded" }, 429);

  const key = Deno.env.get("GEMINI_API_KEY");
  if (!key) return json({ error: "not_configured" }, 503);

  const res = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent`, {
    method: "POST",
    headers: { "Content-Type": "application/json", "x-goog-api-key": key },
    body: JSON.stringify({
      system_instruction: { parts: [{ text: PROMPTS[task].replace("{TODAY}", today) }] },
      contents: [{ role: "user", parts: [{ text: input }] }],
      generationConfig: {
        temperature: 0.2,
        maxOutputTokens: 300,
        ...(task === "parse" ? { responseMimeType: "application/json" } : {}),
      },
    }),
  });
  if (!res.ok) return json({ error: "upstream", status: res.status }, 502);
  const out = await res.json();
  const text: string = out?.candidates?.[0]?.content?.parts?.map((p: { text?: string }) => p.text ?? "").join("") ?? "";
  if (task === "parse") {
    try {
      return json({ json: JSON.parse(text) });
    } catch {
      return json({ error: "unparseable" }, 502);
    }
  }
  return json({ text: text.trim() });
});
