// Live checks against the deployed Supabase project (auth, sync RPCs, RLS, Edge Functions).
// Creates throwaway accounts and deletes them again through the delete-account function.
//   SUPABASE_URL=https://<ref>.supabase.co SUPABASE_KEY=<publishable key> node --test backend/tests/live_api.test.mjs
import { test, after } from "node:test";
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";

const URL_ = process.env.SUPABASE_URL;
const KEY = process.env.SUPABASE_KEY;
const skip = !URL_ || !KEY ? "SUPABASE_URL / SUPABASE_KEY not set" : false;
const created = [];

async function call(path, { token, method = "POST", body } = {}) {
  const res = await fetch(`${URL_}${path}`, {
    method,
    headers: { apikey: KEY, "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { json = text; }
  return { status: res.status, json };
}

async function signUp() {
  const email = `quire.apitest.${randomUUID().slice(0, 8)}@example.com`;
  const password = `T-${randomUUID()}`;
  const r = await call("/auth/v1/signup", { body: { email, password } });
  assert.equal(r.status, 200, `signup: ${JSON.stringify(r.json)}`);
  assert.ok(r.json.access_token, "sign-up returns a session (email confirmation off)");
  const user = { email, password, token: r.json.access_token, id: r.json.user.id };
  created.push(user);
  return user;
}

const hlc = (ms, dev) => `${String(ms).padStart(16, "0")}-00000-${dev}`;
const op = (entity, id, fields, dev = "devA", ms = Date.now()) => ({
  op_id: randomUUID(), entity, id, fields, clocks: Object.fromEntries(Object.keys(fields).map((k) => [k, hlc(ms, dev)])),
});
const push = (u, ops) => call("/rest/v1/rpc/sync_push", { token: u.token, body: { ops } });
const pull = (u, since = 0) => call("/rest/v1/rpc/sync_pull", { token: u.token, body: { since, max_rows: 1000 } });

after(async () => {
  for (const u of created) {
    if (u.deleted) continue;
    await call("/functions/v1/delete-account", { token: u.token, body: {} }).catch(() => {});
  }
});

test("sign-up, push every entity, pull it back (what a reinstall restores)", { skip }, async () => {
  const a = await signUp();
  const task = randomUUID(), note = randomUUID(), event = randomUUID();
  const ops = [
    op("task", task, { title: "Pay rent", priority: 1, due_date: 20431, due_time: 1080, delivery_mode: "both", sort_order: "a", created_at: 1, updated_at: 1 }),
    op("subtask", randomUUID(), { task_id: task, title: "Transfer", done: false, sort_order: "a" }),
    op("reminder", randomUUID(), { owner_type: "task", owner_id: task, offset_min: 15 }),
    op("event", event, { title: "Team call", start_utc: 1796900000000, end_utc: 1796903600000, zone: "Asia/Kolkata", all_day: false }),
    op("alarm", randomUUID(), { time_min: 390, days_mask: 31, label: "Wake", enabled: true }),
    op("note", note, { title: "Shopping", body: "{\"blocks\":[]}", pinned: true, sort_order: "a" }),
    op("note_link", randomUUID(), { note_id: note, target_type: "event", target_id: event }),
    { ...op("diary_entry", randomUUID(), { entry_date: 20431, ciphertext: "{\"v\":1,\"body\":\"plain\"}", key_version: 0 }), clocks: {} },
  ];
  const r = await push(a, ops);
  assert.equal(r.status, 200, JSON.stringify(r.json));
  assert.deepEqual(r.json.map((x) => x.status), ops.map(() => "applied"));

  const p = await pull(a);
  assert.equal(p.status, 200);
  assert.equal(p.json.length, ops.length);
  const byEntity = Object.fromEntries(p.json.map((x) => [x.entity, x.row]));
  assert.equal(byEntity.task.delivery_mode, "both");
  assert.equal(byEntity.task.due_time, 1080);
  assert.equal(byEntity.diary_entry.key_version, 0);
  assert.ok(p.json.every((x) => !("user_id" in x.row)), "user_id never leaves the server");

  // Replaying the same ops (app retry after a lost response) changes nothing.
  const again = await push(a, ops);
  assert.deepEqual(again.json.map((x) => x.status), ops.map(() => "duplicate"));
});

test("another account can neither read nor overwrite your rows", { skip }, async () => {
  const a = await signUp(), b = await signUp();
  const id = randomUUID();
  await push(a, [op("task", id, { title: "Mine" })]);
  assert.equal((await pull(b)).json.length, 0, "B pulls nothing");
  const direct = await call(`/rest/v1/task?id=eq.${id}&select=title`, { token: b.token, method: "GET" });
  assert.deepEqual(direct.json, [], "RLS hides A's row from B");
  const hijack = await push(b, [op("task", id, { title: "Hacked" }, "devB", Date.now() + 1000)]);
  assert.notEqual(hijack.status, 200, "B cannot overwrite A's task");
  assert.equal((await pull(a)).json[0].row.title, "Mine");
});

test("tables cannot be written directly, only through sync_push", { skip }, async () => {
  const a = await signUp();
  const r = await call("/rest/v1/task", { token: a.token, body: { id: randomUUID(), title: "direct" } });
  assert.ok([401, 403].includes(r.status), `direct insert blocked (got ${r.status})`);
});

test("signed-out callers are refused", { skip }, async () => {
  assert.notEqual((await call("/rest/v1/rpc/sync_pull", { body: { since: 0 } })).status, 200);
  assert.equal((await call("/functions/v1/delete-account", { body: {} })).status, 401);
  assert.equal((await call("/functions/v1/ai-proxy", { body: { task: "brief", input: "x" } })).status, 401);
});

test("sign out + sign in on a new install gets the same data back", { skip }, async () => {
  const a = await signUp();
  await push(a, [op("task", randomUUID(), { title: "Survives reinstall" })]);
  await call("/auth/v1/logout", { token: a.token, body: {} });
  const r = await call("/auth/v1/token?grant_type=password", { body: { email: a.email, password: a.password } });
  assert.equal(r.status, 200);
  a.token = r.json.access_token;
  const p = await pull(a);
  assert.equal(p.json[0].row.title, "Survives reinstall");
});

test("delete account removes the user and every row", { skip }, async () => {
  const a = await signUp();
  await push(a, [op("task", randomUUID(), { title: "Bye" })]);
  const d = await call("/functions/v1/delete-account", { token: a.token, body: {} });
  assert.equal(d.status, 200, JSON.stringify(d.json));
  a.deleted = true;
  const login = await call("/auth/v1/token?grant_type=password", { body: { email: a.email, password: a.password } });
  assert.equal(login.status, 400, "deleted account can no longer sign in");
});
