"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
const importMigration = fs.readFileSync(path.join(root, "supabase/migrations/20261115120000_assurance_import_membership_pos_negotiation.sql"), "utf8");
const verificationMigration = fs.readFileSync(path.join(root, "supabase/migrations/20261115121500_assurance_multipharmacy_coverage_verification.sql"), "utf8");
const quoteCorrelationMigration = fs.readFileSync(path.join(root, "supabase/migrations/20261115123000_fix_assurance_quote_roster_verification_correlation.sql"), "utf8");
const importContract = fs.readFileSync(path.join(root, "supabase/tests/20261115121500_assurance_import_membership_pos_negotiation.sql"), "utf8");
const runtimeImportTest = fs.readFileSync(path.join(root, "supabase/tests/20261115123000_assurance_import_runtime_multipharmacy.sql"), "utf8");
const declarationStampMigration = fs.readFileSync(path.join(root, "supabase/migrations/20261115124000_assurance_declaration_version_uses_clock_timestamp.sql"), "utf8");
const pharmacyPage = fs.readFileSync(path.join(root, "src/app/pharmacie/assurance/page.tsx"), "utf8");
const rosterParser = fs.readFileSync(path.join(root, "src/lib/assurance/roster-import.ts"), "utf8");
const nativeRoute = fs.readFileSync(path.join(root, "src/app/api/v1/pharmacie/assurance/imports/route.ts"), "utf8");
const nativeScreen = fs.readFileSync(path.join(root, "android/app/src/main/java/cm/naxa/app/NativeInsuranceManagement.kt"), "utf8");
const clientPage = fs.readFileSync(path.join(root, "src/components/assurance/AssuranceReceiptDetails.tsx"), "utf8");
const csvTemplate = fs.readFileSync(path.join(root, "public/modeles/assureur-liste-assures-exemple.csv"), "utf8");
const importGuide = fs.readFileSync(path.join(root, "docs/architecture/ASSURANCE_IMPORT_FORMAT_NAXA.md"), "utf8");

test("l'import accepte CSV/XLS/XLSX, plafonne les fichiers et calcule une empreinte SHA-256", () => {
  assert.match(rosterParser, /\["csv","xls","xlsx"\]/);
  assert.match(rosterParser, /10 \* 1024 \* 1024/);
  assert.match(rosterParser, /rawRows\.length>5000/);
  assert.match(pharmacyPage, /crypto\.subtle\.digest\("SHA-256"/);
  assert.match(rosterParser, /XLSX\.read\(buffer/);
});

test("les colonnes sont normalisées et les champs requis sont contrôlés avant l'envoi", () => {
  assert.match(rosterParser, /normalizeImportHeader/);
  assert.match(rosterParser, /numero_adherent/);
  assert.match(rosterParser, /beneficiairenom/);
  assert.match(rosterParser, /date_debut/);
  assert.ok(pharmacyPage.includes("assureur-liste-assures-exemple.csv"));
  assert.match(pharmacyPage, /statut/);
  assert.match(rosterParser, /Colonne obligatoire absente/);
  assert.match(rosterParser, /importDateToIso/);
});

test("l'import est simulé avant application et expose les anomalies sans les valider", () => {
  assert.match(pharmacyPage, /assurance_import_simuler_mode/);
  assert.match(pharmacyPage, /assurance_import_appliquer/);
  assert.match(pharmacyPage, /correspondances<1/);
  assert.match(pharmacyPage, /ambiguite/);
  assert.match(pharmacyPage, /invalides/);
  assert.match(pharmacyPage, /doublons/);
  assert.match(pharmacyPage, /Aucun profil client n’est créé/);
});

test("la base impose le scope pharmacie, le hash unique et les rapprochements non ambigus", () => {
  assert.match(importMigration, /unique \(pharmacie_id,assureur_id,sha256\)/);
  assert.match(importMigration, /private\.naxa_scope_allows/);
  assert.match(importMigration, /v_match_count>1/);
  assert.match(importMigration, /doublon_fichier/);
  assert.match(importMigration, /security definer/i);
  assert.match(importMigration, /revoke all on function public\.assurance_import_simuler/);
});

test("les statuts de lignes invalides ne peuvent pas casser toute la simulation", () => {
  assert.match(importMigration, /case when v_status in \('actif','suspendu','expire'\) then v_status else null end/);
});

test("les vérifications sont multi-pharmacies, versionnées et annulées par une correction de la déclaration", () => {
  assert.match(verificationMigration, /create table if not exists public\.assurance_couverture_verifications/);
  assert.match(verificationMigration, /unique\(couverture_id,pharmacie_id,import_id\)/);
  assert.match(verificationMigration, /mode_import in \('complet','delta'\)/);
  assert.match(verificationMigration, /statut='remplacee'/);
  assert.match(verificationMigration, /declaration_maj_at=c\.declaration_maj_at/);
  assert.match(verificationMigration, /v\.couverture_id=c\.id/);
  assert.match(verificationMigration, /v2\.couverture_id=c\.id/);
  assert.doesNotMatch(verificationMigration, /v\.couverture_id=v_c\.id/);
  assert.match(verificationMigration, /assurance_stamp_couverture_declaration/);
});

test("une correction de couverture invalide l’ancienne vérification avec un horodatage distinct", () => {
  assert.match(declarationStampMigration, /new\.declaration_maj_at:=clock_timestamp\(\)/);
  assert.doesNotMatch(declarationStampMigration, /new\.declaration_maj_at:=now\(\)/);
});

test("le Client ne peut calculer un devis qu'après vérification de sa couverture dans la pharmacie réservée", () => {
  assert.match(verificationMigration, /v\.pharmacie_id=v_r\.pharmacie_id/);
  assert.match(verificationMigration, /v\.statut='verifiee'/);
  assert.match(clientPage, /assurance_couverture_verifications/);
  assert.match(clientPage, /eligibleCoverages/);
  assert.match(clientPage, /n’a pas encore été rapprochée avec une liste de cet assureur/);
});

test("le test runtime utilise un Responsable réellement affecté et bloque les devis hors pharmacie", () => {
  assert.ok(runtimeImportTest.includes("private.naxa_business_function(p.id)='responsable'"));
  assert.ok(runtimeImportTest.includes("private.naxa_scope_allows(v_responsable,v_pharmacy,'PHARMACIE')"));
  assert.ok(runtimeImportTest.includes("assurance_import_simuler_mode"));
  assert.ok(runtimeImportTest.includes("'complet'"));
  assert.ok(runtimeImportTest.includes("'delta'"));
  assert.ok(runtimeImportTest.includes("'suspendu'"));
  assert.ok(runtimeImportTest.includes("assurance_calculer_devis(v_other_reservation,v_coverage)"));
  assert.ok(runtimeImportTest.includes("reservation_suspended"));
  assert.ok(runtimeImportTest.includes("other_pharmacy_blocked"));
  assert.ok(runtimeImportTest.includes("first_full_list_verification_preserved"));
  assert.ok(runtimeImportTest.includes("other_membership_verifications_preserved"));
  assert.ok(runtimeImportTest.includes("latest_status_after_suspension"));
  assert.ok(runtimeImportTest.includes("Delta actif"));
  assert.ok(runtimeImportTest.includes("timestamp_advanced"));
  assert.match(runtimeImportTest, /rollback/i);
  assert.ok(verificationMigration.includes("verification_le timestamptz not null default clock_timestamp()"));
  assert.ok(quoteCorrelationMigration.includes("v.couverture_id=c.id"));
  assert.ok(quoteCorrelationMigration.includes("v2.couverture_id=c.id"));
});

test("le modèle CSV utilise les colonnes canoniques, dont le bénéficiaire, et n'embarque que des données fictives", () => {
  const headers = csvTemplate.trim().split(String.fromCharCode(10))[0];
  for (const header of ["numero_adherent","numero_police","beneficiaire_nom","date_debut","date_fin","statut"]) {
    assert.ok(headers.split(",").includes(header), `colonne absente du modèle: ${header}`);
  }
  assert.match(csvTemplate, /EXEMPLE-/);
  assert.match(rosterParser, /beneficiairenom/);
  assert.ok(pharmacyPage.includes("assureur-liste-assures-exemple.csv"));
  assert.match(importGuide, /SHA-256/);
  assert.match(importGuide, /ne prouvent pas cryptographiquement/);
});

test("les fichiers et les tests de contrat couvrent le contrôle des imports et du POS négocié", () => {
  assert.match(importContract, /RLS import Assurance absente/);
  assert.match(importContract, /correspondance_unique/);
  assert.match(importContract, /latest.*proposal|proposition/i);
  assert.match(importContract, /POS\/trigger/);
  assert.match(pharmacyPage, /Liste complète des assurés à jour/);
  assert.match(pharmacyPage, /Mise à jour partielle/);
});


test("les deux clients utilisent le même parseur ; natif autorisé avant lecture et applique seulement une simulation approuvée", () => {
  assert.match(pharmacyPage,/parseAssuranceImport\(buffer,importFile\.name\)/);
  assert.match(nativeRoute,/await authenticateSupabaseBearer\(request\)/);
  assert.match(nativeRoute,/naxa_business_function/);
  assert.match(nativeRoute,/naxa_active_role_pharmacy/);
  assert.match(nativeRoute,/promoteur_id", auth\.user\.id/);
  assert.match(nativeRoute,/\.eq\("actif",true\)/);
  assert.ok(nativeRoute.indexOf("const active =")<nativeRoute.indexOf("request.body.getReader()"));
  assert.match(nativeRoute,/crypto\.subtle\.digest\("SHA-256"/);
  assert.match(nativeRoute,/parseAssuranceImport\(bytes\.buffer,name\)/);
  assert.match(nativeRoute,/assurance_import_simuler_mode/);
  assert.doesNotMatch(nativeRoute,/assurance_import_appliquer|supabaseAdmin/);
  assert.match(nativeScreen,/result\.optInt\("correspondances"\)>0/);
  assert.match(nativeScreen,/if\(confirm\)AlertDialog/);
  assert.match(nativeScreen,/assurance_import_appliquer/);
});

test("parseur partagé : mêmes lignes fictives CSV, XLS et XLSX ; colonnes incomplètes refusées", () => {
  const ts=require("typescript");
  const XLSX=require("xlsx");
  const impl={exports:{}};
  new Function("require","module","exports",ts.transpileModule(rosterParser,{
    compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}
  }).outputText)(require,impl,impl.exports);
  const parse=impl.exports.parseAssuranceImport;
  const buffer=value=>value.buffer.slice(value.byteOffset,value.byteOffset+value.byteLength);
  const rows=[["Numéro adhérent","Date début","Statut","Bénéficiaire"],["FICTIF-001","2026-01-01","Actif","Donnée synthétique"]];
  const expected={numero_adherent:"FICTIF-001",numero_police:"",beneficiaire_nom:"Donnée synthétique",date_debut:"2026-01-01",date_fin:"",statut:"actif"};
  assert.deepEqual(parse(buffer(Buffer.from(rows.map(r=>r.join(",")).join("\n"))),"fictif.csv"),[expected]);
  assert.equal(parse(buffer(Buffer.from("numero_adherent,date_debut,statut\n000042,2026-01-01,actif")),"fictif.csv")[0].numero_adherent,"000042");
  for(const bookType of ["biff8","xlsx"]){
    const book=XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(book,XLSX.utils.aoa_to_sheet(rows),"Adhérents");
    const bytes=XLSX.write(book,{type:"buffer",bookType});
    assert.deepEqual(parse(buffer(bytes),"fictif."+(bookType==="biff8"?"xls":"xlsx")),[expected]);
  }
  assert.throws(()=>parse(buffer(Buffer.from("numero_adherent,statut\nFICTIF-001,actif")),"fictif.csv"),/Colonne obligatoire/);
  assert.throws(()=>parse(new ArrayBuffer(impl.exports.assuranceImportMaxBytes+1),"fictif.csv"),/limite/);
});
