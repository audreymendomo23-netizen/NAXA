const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const read = (relativePath) => fs.readFileSync(path.join(__dirname, "..", relativePath), "utf8");
const ui = read("src/app/pharmacie/caisse/page.tsx");
const projectionMigration = read("supabase/migrations/20261117172316_caisse_credit_refund_accounts_rpc.sql");
const migration = read("supabase/migrations/20261117173913_caisse_credit_repayment_multichannel_atomic.sql");
const accountMigration = read("supabase/migrations/20261117175003_caisse_credit_treasury_account_create_atomic.sql");
const idempotencyMigration = read("supabase/migrations/20261117181007_caisse_credit_refund_idempotency_proof_guard.sql");
const e2e = read("supabase/tests/302_caisse_credit_repayment_multichannel_e2e.sql");

for (const channel of ["especes", "orange_money", "mtn_momo"]) {
  assert.ok(ui.includes(channel), `UI must expose ${channel}`);
  assert.ok(migration.includes(channel), `SQL contract must support ${channel}`);
  assert.ok(e2e.includes(channel), `Replay E2E must cover ${channel}`);
}

assert.match(ui, /p_idempotency_key:\s*request\.idempotencyKey/);
assert.match(ui, /const idempotencyKey = pending\?\.idempotencyKey \?\? refundIdempotencyKey \?\? crypto\.randomUUID\(\)/);
assert.equal((ui.match(/setRefundIdempotencyKey\(null\);/g) || []).length, 2,
  "The idempotency key is cleared only after success or a confirmed server rejection");
assert.match(ui, /localStorage\.setItem\(refundPendingStorageKey/);
assert.match(ui, /localStorage\.removeItem\(refundPendingStorageKey/);
assert.match(ui, /setRefundRequestUncertain\(true\)/);
assert.match(ui, /disabled=\{busy \|\| refundRequestUncertain/);
assert.match(ui, /knownServerRejection/);
assert.match(ui, /Réessayer la même demande/);
assert.match(ui, /p_verification_beneficiaire:\s*request\.verifyBeneficiary/);
assert.match(ui, /p_verification_montant:\s*request\.verifyAmount/);
assert.match(ui, /p_confirmation_client_vue:\s*request\.clientConfirmed/);
assert.match(ui, /sb\.rpc\("caisse_credit_clients_lister"/);
assert.match(ui, /sb\.rpc\("caisse_credit_remboursement_comptes_lister"/);
assert.match(ui, /refundCreditAccounts\.find\(\(item\) => item\.creditId === refundCreditId\)/);
assert.match(ui, /creditAccounts\.find\(\(account\) => account\.clientId === creditClientId\)/);
assert.match(ui, /setCreditAccounts\(\(current\) => current\.map/);
assert.match(ui, /setRefundCreditAccounts\(await rechargerComptesCreditRemboursement\(\)\)/);
assert.match(ui, /Vente à crédit finalisée\. L’encours POS et la liste des remboursements sont actualisés/);
assert.match(ui, /caisse_credit_tresorerie_comptes_lister/);
assert.match(ui, /Charger les comptes de trésorerie déjà configurés/);
assert.match(ui, /Promise\.resolve\(chargerComptesTresorerieRemboursement\(\)\)\.catch/);
assert.match(ui, /\[pid, sb\]\);/);
assert.match(ui, /caisse_credit_tresorerie_compte_creer/);
assert.match(ui, /id="refund-ticket"/);
assert.match(ui, /Imprimer le reçu/);

// Sale settlement remains guarded separately; this change does not claim operator confirmation.
assert.match(ui, /Paiements électroniques indisponibles/);

assert.match(projectionMigration, /caisse_credit_remboursement_comptes_lister/);
assert.match(migration, /pg_advisory_xact_lock/);
assert.match(migration, /create unique index if not exists client_credit_operations_idempotency_uidx/);
assert.match(migration, /create unique index if not exists tresorerie_mouvements_credit_refund_source_uidx/);
assert.match(migration, /insert into public\.tresorerie_mouvements/);
assert.match(migration, /'credit_remboursement'.*'comptoir'/s);
assert.match(accountMigration, /caisse_credit_tresorerie_compte_creer/);
assert.match(accountMigration, /pg_advisory_xact_lock/);
assert.match(idempotencyMigration, /v_existing\.created_by <> auth\.uid\(\)/);
assert.match(idempotencyMigration, /verification_beneficiaire/);
assert.match(idempotencyMigration, /verification_montant/);
assert.match(idempotencyMigration, /confirmation_client_vue/);

assert.match(e2e, /ROLLBACK;/i);
assert.match(e2e, /compta_evenement/);
assert.match(e2e, /clé idempotence réutilisée avec montant différent/i);
assert.match(e2e, /preuve complète/i);
assert.match(e2e, /clé idempotence réutilisée avec preuve différente/i);
assert.match(e2e, /caisse_cloturer\(v_session,100\)/);
assert.match(e2e, /v_total_refunds <> 600 or v_cash_refunds <> 100/);

process.stdout.write("OK — contrat Caisse remboursement crédit : 3 canaux, idempotence, preuve mobile, trésorerie, reçu et recette Replay.\n");
