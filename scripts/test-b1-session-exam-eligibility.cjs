"use strict";
// Exercise the actual GET handler with a caller-scoped Supabase transport.
// Replay runtime tests remain the independent integration gate.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const ts = require("typescript");
const source = fs.readFileSync(path.join(__dirname, "../src/app/api/v1/auth/session/route.ts"), "utf8");
const compiled = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText;
const partner = {};
const partnerSource = fs.readFileSync(path.join(__dirname, "../src/lib/supabase/android-partner.ts"), "utf8");
new Function("exports", ts.transpileModule(partnerSource, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText)(partner);
const finalized = {};
const finalizedSource = fs.readFileSync(path.join(__dirname, "../src/lib/auth/finalized-profile.ts"), "utf8");
new Function("exports", ts.transpileModule(finalizedSource, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText)(finalized);
const row = (role_key, center_id = "center-a", active_role = true) => ({ id: center_id + role_key, center_id, role_key, active_role });
async function invoke({ role = "client", root = "client", assignments = [], centers = [], centerError = null, pharmacy = "pharmacy-a", memberships = [], inactive = false, incomplete = false, unconfirmed = false } = {}) {
  const queries = [];
  const welcomeCalls = [];
  const sb = {
    from(table) {
      const q = {
        select() { return q; },
        eq() { return q; },
        is() { return q; },
        in(column, ids) {
          assert.equal(table, "exam_centers"); assert.equal(column, "id");
          queries.push(ids); return q;
        },
        maybeSingle() { return Promise.resolve({ data: { id: "user-a", role: root, actif: !inactive, age_verified: true, username: "fixture_client", first_name: "Test", last_name: "Client", phone: "+237600000001", date_of_birth: incomplete ? null : "1990-01-01", consent_accepted_at: "2026-01-01T00:00:00Z" }, error: null }); },
        then(resolve, reject) {
          const values = { exam_staff_assignments: assignments, partner_members: memberships, exam_centers: centers };
          return Promise.resolve({ data: values[table], error: table === "exam_centers" ? centerError : null }).then(resolve, reject);
        },
      };
      return q;
    },
    async rpc(name) {
      if (name === "naxa_active_role_partner") return { data: null, error: null };
      assert.ok(["naxa_business_function", "naxa_active_role_pharmacy"].includes(name));
      return { data: name === "naxa_business_function" ? role : pharmacy, error: null };
    },
  };
  const fakeRequire = name => {
    if (name === "@/lib/email/queue-welcome") return { queueConfirmedWelcome: async user => { assert.equal(user.id, "user-a"); welcomeCalls.push(user.id); return false; } };
    if (name === "@/lib/supabase/android-partner") return partner;
    if (name === "@/lib/auth/finalized-profile") return finalized;
    if (name === "next/server") return { NextResponse: { json: (body, init) => ({ body, status: init.status }) } };
    if (name === "@/lib/supabase/bearer-auth") return { authenticateSupabaseBearer: async () => ({ ok: true, user: { id: "user-a", email: "fixture@example.invalid", email_confirmed_at: unconfirmed ? null : "2026-01-01T00:00:00Z" }, supabase: sb }) };
    throw Error("unexpected dependency " + name);
  };
  const exports = {};
  new Function("require", "exports", compiled)(fakeRequire, exports);
  return { ...await exports.GET(new Request("http://localhost/api/v1/auth/session")), queries, welcomeCalls };
}
for (const role of ["client", "comptable", "livreur", "caisse", "gestionnaire_stock", "pharmacien"]) {
  test("B1: inaccessible pending centre cannot override " + role, async () => {
    const r = await invoke({ role, assignments: [row("accueil")], centers: [] });
    assert.equal(r.status, 200);
    assert.equal(r.body.profile.activeRole, role);
    assert.equal(r.body.profile.activeWorkspace, role === "client" ? "client" : role === "livreur" ? "livreur" : "pharmacy");
    assert.equal(r.body.profile.activeCenterId, null);
    assert.equal(r.body.profile.activePharmacyId, role === "client" ? null : "pharmacy-a");
    assert.deepEqual(r.queries, [["center-a"]]);
  });
}
test("draft centre: director setup remains available, ordinary staff not selected", async () => {
  const director = await invoke({ assignments: [row("directeur")], centers: [{ id: "center-a", status: "draft" }] });
  assert.equal(director.body.profile.activeWorkspace, "medical_exams");
  assert.equal(director.body.profile.activeRole, "directeur");
  const staff = await invoke({ assignments: [row("accueil")], centers: [{ id: "center-a", status: "draft" }] });
  assert.equal(staff.body.profile.activeWorkspace, "client");
});
test("legitimate active centre keeps its workspace; real conflicts stay denied", async () => {
  const input = { assignments: [row("accueil")], centers: [{ id: "center-a", status: "active" }] };
  const centre = await invoke(input);
  assert.equal(centre.body.profile.activeWorkspace, "medical_exams");
  assert.equal(centre.body.profile.activeCenterId, "center-a");
  const conflict = await invoke({ ...input, role: "comptable" });
  assert.equal(conflict.body.profile.activeRole, "active_role_conflict");
  assert.equal(conflict.body.profile.activeWorkspace, "unresolved");
  assert.equal(conflict.body.profile.activePharmacyId, null);
  const ambiguous = await invoke({ assignments: [row("accueil"), row("comptable", "center-b")], centers: [{ id: "center-a", status: "active" }, { id: "center-b", status: "active" }] });
  assert.equal(ambiguous.body.profile.activeRole, "exam_scope_ambiguous");
});
test("suspended centres and unselected assignments cannot route; missing pharmacy still refused", async () => {
  const suspended = await invoke({ assignments: [row("accueil"), row("directeur", "center-b", false)], centers: [{ id: "center-a", status: "suspended" }] });
  assert.equal(suspended.body.profile.activeRole, "client");
  assert.deepEqual(suspended.queries, [["center-a"]]);
  const missing = await invoke({ role: "livreur", pharmacy: null });
  assert.equal(missing.status, 403);
});
test("read failure is not treated as missing access; inactive users still refused", async () => {
  const broken = await invoke({ assignments: [row("accueil")], centerError: { code: "XX000" } });
  assert.equal(broken.status, 503);
  assert.equal(broken.body.code, "PROFILE_CONTEXT_UNAVAILABLE");
  assert.equal((await invoke({ inactive: true })).status, 403);
});
test("Admin and Promoteur bootstrap remain unchanged", async () => {
  for (const [role, root, workspace] of [["admin", "admin", "admin"], ["promoteur", "promoteur", "pharmacy"]]) {
    const r = await invoke({ role, root });
    assert.equal(r.body.profile.activeRole, role);
    assert.equal(r.body.profile.activeWorkspace, workspace);
    assert.deepEqual(r.queries, []);
  }
});

test("native welcome handoff occurs only after successful authenticated profile resolution", async () => {
  assert.deepEqual((await invoke()).welcomeCalls,["user-a"]);
  assert.deepEqual((await invoke({inactive:true})).welcomeCalls,[]);
  assert.deepEqual((await invoke({role:"livreur",pharmacy:null})).welcomeCalls,[]);
  assert.deepEqual((await invoke({assignments:[row("accueil")],centerError:{code:"XX000"}})).welcomeCalls,[]);
});

test("incomplete or unconfirmed client cannot resolve an active workspace", async () => {
  for (const options of [{incomplete:true}, {unconfirmed:true}]) {
    const r=await invoke(options);
    assert.equal(r.status,403);
    assert.equal(r.body.code,"PROFILE_INCOMPLETE");
    assert.deepEqual(r.queries,[]);
    assert.deepEqual(r.welcomeCalls,[]);
  }
});
