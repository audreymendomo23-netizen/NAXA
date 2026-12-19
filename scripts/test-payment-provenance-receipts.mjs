import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { stripTypeScriptTypes } from "node:module";
import test from "node:test";

const read = path => readFileSync(new URL("../" + path, import.meta.url), "utf8");
const { parsePromoteurPaymentSms, validatePromoteurPaymentSms } = await import(
  "data:text/javascript," + encodeURIComponent(stripTypeScriptTypes(read("src/lib/promoteurPaymentSms.ts")))
);
const channel = "mtn_momo", reference = "QA-DEBIT-001", merchantNumber = "237600000001";
const candidate = parsePromoteurPaymentSms(
  "Votre paiement de 2 500 FCFA à Pharmacie QA (" + merchantNumber +
  ") a été finalisé à 2026-11-13 18:20:00. Identifiant de transaction financière : " + reference,
  channel, "MobileMoney"
);
assert.equal(candidate.quality, "complete");
assert.equal(candidate.direction, "payer_debit");
const now = new Date("2026-11-13T17:22:00Z");
const expected = { channel, amount: 2500, reference, merchantReference: merchantNumber };
test("Un débit cohérent issu d’Android ne confirme pas le paiement sans preuve indépendante", () => {
  const actual = validatePromoteurPaymentSms(candidate, expected, { provenance: "authenticated_android", now });
  assert.equal(actual.status, "coherent_needs_operator_confirmation");
  assert.equal(actual.eligibleForAutomaticConfirmation, false);
});
for (const [field, value] of Object.entries({
  reference: "QA-DEBIT-002", amount: 2499, merchantNumber: "237600000002",
  occurredAt: "2026-11-14T17:20:00Z", channel: "orange_money",
})) {
  test("Contradiction de preuve Android : " + field, () => {
    const actual = validatePromoteurPaymentSms({ ...candidate, [field]: value }, expected,
      { provenance: "authenticated_android", now });
    assert.equal(actual.status, "manual_review");
    assert.equal(actual.eligibleForAutomaticConfirmation, false);
  });
}
test("Preuve Android absente : revue manuelle", () => {
  const actual = validatePromoteurPaymentSms(null, expected, { provenance: "authenticated_android", now });
  assert.equal(actual.status, "manual_review");
  assert.equal(actual.eligibleForAutomaticConfirmation, false);
});

// Runtime of the actual app route; only the authentication/data transport boundary is mocked.
// No keys, Supabase, SMS provider, or payment side effects.
const path = "src/app/api/promoteur/paiements/recus/route.ts";
const source = read(path).replace(/^import \{ finance, networks, refused, reply \} from "@\/lib\/supabase\/android-finance";\r?\n/, "");
assert.notEqual(source, read(path), "Update the test adapter if the route's gateway import changes");
const handler = new Function("finance", "networks", "refused", "reply",
  stripTypeScriptTypes(source).replace("export async function GET", "async function GET") + "\nreturn GET");
const own = { id: "known", promoteur_id: "pilot", statut: "confirme", numero_recu: "QA-RECEIPT" };
for (const [label, row, visible] of [
  ["reçu confirmé du titulaire", own, true],
  ["déclaration en attente", { ...own, statut: "en_attente" }, false],
  ["confirmation sans numéro", { ...own, numero_recu: null }, false],
  ["reçu confirmé d’un autre promoteur", { ...own, promoteur_id: "other" }, false],
]) {
  test("GET reçus : " + label, async () => {
    const finance = (_request, role, fn) => {
      assert.equal(role, "promoteur");
      let data = [row];
      const q = {
        select() { return this; },
        eq(key, value) { data = data.filter(x => x[key] === value); return this; },
        not(key, operator, value) { assert.equal(operator, "is"); data = data.filter(x => x[key] !== value); return this; },
        order() { return this; }, limit() { return { data }; },
      };
      return fn({ db: { from(table) { assert.equal(table, "abonnement_promoteur_reglements"); return q; } }, user: "pilot" });
    };
    const get = handler(finance, async () => new Map([["pilot", { promoteur_nom: "QA", pharmacies: [] }]]),
      status => ({ status }), result => result);
    const out = await get(new Request("https://example.invalid/api/promoteur/paiements/recus"));
    assert.deepEqual(out.recus.map(r => r.id), visible ? [own.id] : []);
  });
}
