"use server";
import { revalidatePath } from "next/cache";
import { supabaseAdmin } from "@/lib/supabase/server";
import { requireAdminActive } from "@/lib/admin/require-admin-active";
import { PROMOTEUR_VALIDATION, normalizePromoteurPhone, validatePromoteurPhone, type PromoteurPhoneCountry } from "@/lib/promoteur-validation";
import { estCoordonneeCamerounaise } from "@/lib/server/delivery-routing";

const value = (fd: FormData, key: string) => String(fd.get(key) ?? "").trim();
const ARCHITECTURES = ["ORPHELIN", "PARENTS_ENFANTS", "PARENTS_AINES_CADETS", "HYBRIDE"];

export async function creerPharmacie(formData: FormData) {
  const { sb } = await requireAdminActive("/admin");
  const f = (key: string) => value(formData, key);
  const montant = Number(f("montant_mensuel"));
  const architecture = f("architecture_code");
  const username = f("username").trim().toLowerCase();
  const email = f("email").toLowerCase();
  const password = f("motdepasse");
  const phoneCountry = f("phone_country").toUpperCase() as PromoteurPhoneCountry;
  const phone = phoneCountry in PROMOTEUR_VALIDATION.phone ? normalizePromoteurPhone(f("phone_number"), phoneCountry) : "";
  const whatsapp = f("whatsapp").replace(/\D/g, "");
  const birthDate = new Date(f("date_of_birth"));
  const age = Date.now() >= birthDate.getTime()
    ? new Date().getUTCFullYear() - birthDate.getUTCFullYear() -
      (new Date().getUTCMonth() < birthDate.getUTCMonth() ||
      (new Date().getUTCMonth() === birthDate.getUTCMonth() && new Date().getUTCDate() < birthDate.getUTCDate()) ? 1 : 0)
    : -1;

  const errors: Record<string, string> = {};
  if (f("nom").length < 2 || f("nom").length > 160) errors.nom = "Le nom de la pharmacie doit contenir 2 à 160 caractères.";
  if (f("adresse").length < 2) errors.adresse = "Adresse obligatoire.";

  if (!f("ville")) errors.ville = "La ville est obligatoire.";
  if (!/^[0-9]{8,15}$/.test(whatsapp)) errors.whatsapp = "Saisissez 8 à 15 chiffres pour WhatsApp.";
  if (!PROMOTEUR_VALIDATION.personName.test(f("first_name").trim())) errors.first_name = "Le prénom doit contenir 2 à 80 caractères.";
  if (!PROMOTEUR_VALIDATION.personName.test(f("last_name").trim())) errors.last_name = "Le nom doit contenir 2 à 80 caractères.";
  if (!(phoneCountry in PROMOTEUR_VALIDATION.phone)) errors.phone_number = "Choisissez un indicatif téléphonique valide.";
  if (!f("lat") || !Number.isFinite(Number(f("lat"))) || Number(f("lat")) < -90 || Number(f("lat")) > 90) errors.lat = "Latitude obligatoire entre -90 et 90.";
  if (!f("lng") || !Number.isFinite(Number(f("lng"))) || Number(f("lng")) < -180 || Number(f("lng")) > 180) errors.lng = "Longitude obligatoire entre -180 et 180.";
  if (f("lat") && f("lng") && !estCoordonneeCamerounaise({ lat: Number(f("lat")), lng: Number(f("lng")) })) {
    errors.lat = "Les coordonnées doivent correspondre à un emplacement situé au Cameroun.";
    errors.lng = "Vérifiez le couple latitude/longitude : pharmacie hors des limites géographiques camerounaises.";
  }
  if (!PROMOTEUR_VALIDATION.username.test(username)) errors.username = "3 à 30 caractères : lettres, chiffres, point, tiret ou underscore.";
  if (!PROMOTEUR_VALIDATION.email.test(email)) errors.email = "Adresse e-mail invalide.";
  if (phoneCountry in PROMOTEUR_VALIDATION.phone && validatePromoteurPhone(f("phone_number"), phoneCountry)) errors.phone_number = validatePromoteurPhone(f("phone_number"), phoneCountry)!;
  const dob = f("date_of_birth");
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dob) || Number.isNaN(Date.parse(dob)) || (Number.isFinite(Date.parse(dob)) && new Date(dob).toISOString().slice(0, 10) !== dob) || new Date(dob).getTime() > Date.now() || age < 18) errors.date_of_birth = "Date valide requise ; âge minimum : 18 ans.";
  if (!Number.isSafeInteger(montant) || montant <= 0) errors.montant_mensuel = "Entier positif requis (FCFA).";
  if (!ARCHITECTURES.includes(architecture)) errors.architecture_code = "Architecture invalide.";
  const fail = (message: string, fields: Record<string,string> = {}, dossierId?: string) =>
    ({ ok: false as const, message, fields, dossierId });
  if (Object.keys(errors).length) return fail("Vérifiez les champs signalés.", errors);

  const db = supabaseAdmin();
  const identity = { username, email, first_name: f("first_name"), last_name: f("last_name"), phone, date_of_birth: dob };
  const { data: profile, error: lookupError } = await db.from("profiles")
    .select("id,username,role,actif,first_name,last_name,phone,date_of_birth,age_verified,consent_accepted_at,pharmacie_id")
    .eq("username", username).maybeSingle();
  if (lookupError) return fail("La vérification de l’identité est momentanément indisponible.");
  let ownerId: string;
  let newAccount = false;
  if (profile) {
    const existing = await db.auth.admin.getUserById(profile.id);
    const equal = (a: unknown,b: string) => typeof a === "string" && a.trim().toLocaleLowerCase("fr") === b.trim().toLocaleLowerCase("fr");
    if (existing.error || !existing.data.user) return fail("Le compte existant ne peut pas être vérifié.");
    if (!equal(existing.data.user.email,email) || !equal(profile.first_name,identity.first_name)
      || !equal(profile.last_name,identity.last_name) || profile.phone !== phone
      || profile.date_of_birth !== dob || !profile.age_verified || !profile.consent_accepted_at) {
      return fail("Les informations ne correspondent pas au compte existant.",{username:"Vérifiez l’identité exacte du titulaire.",email:"Vérifiez l’e-mail associé au compte."});
    }
    if (profile.role === "promoteur" && profile.pharmacie_id) {
      const {data: link,error: linkError}=await db.from("promoteur_pharmacies").select("pharmacie_id")
        .eq("promoteur_id",profile.id).eq("pharmacie_id",profile.pharmacie_id).maybeSingle();
      if (linkError) return fail("Le dossier existant ne peut pas être vérifié.");
      if (link) return fail("Ce Promoteur possède déjà un dossier. Ouvrez-le pour poursuivre sa vérification. Aucun compte ni contrat n’a été recréé.",{},link.pharmacie_id);
    }
    if (profile.role !== "client" || !profile.actif || profile.pharmacie_id) {
      return fail("Ce compte est déjà affecté ou indisponible. Aucun droit ni mot de passe n’a été modifié.",{username:"Compte non admissible à une première pharmacie."});
    }
    if (formData.get("reuse_existing_identity") !== "oui") {
      return fail("Une identité correspondante existe déjà. Confirmez sa réutilisation et laissez le mot de passe vide.",{email:"Adresse déjà enregistrée."});
    }
    if (password) return fail("Pour réutiliser un compte existant, laissez le mot de passe provisoire vide.",{motdepasse:"Le mot de passe existant reste inchangé."});
    ownerId=profile.id;
  } else {
    if (formData.get("reuse_existing_identity") === "oui") return fail("Aucun compte correspondant à cet identifiant n’a été trouvé.",{username:"Vérifiez l’identifiant exact du compte existant."});
    if (password.length < PROMOTEUR_VALIDATION.passwordMinLength) return fail("Un mot de passe provisoire est nécessaire pour une nouvelle identité.",{motdepasse:"6 caractères minimum."});
    const {data:created,error:userError}=await db.auth.admin.createUser({
      email,password,email_confirm:true,user_metadata:{
        username,first_name:identity.first_name,last_name:identity.last_name,phone,
        phone_country:phoneCountry,date_of_birth:dob,consent_accepted:true,
      },
    });
    if (userError || !created?.user) {
      if (userError?.code === "email_exists" || userError?.code === "user_already_exists")
        return fail("Cette adresse e-mail est déjà enregistrée. Saisissez l’identifiant exact du titulaire pour réutiliser son compte, ou utilisez une autre adresse.",{email:"Adresse e-mail déjà utilisée."});
      console.error("[admin.creerPharmacie] auth.createUser",{code:userError?.code??"missing_user"});
      return fail("Le compte n’a pas pu être créé. Vérifiez le nom d’utilisateur et les informations de connexion.");
    }
    ownerId=created.user.id;
    newAccount=true;
  }

  const documents=Object.fromEntries(["kyc","piece_existence_legale","registre_commerce","niu","attestation_non_redevance","plan_localisation","cni_promoteur"].map(key=>[key,formData.get(key)==="oui"]));
  const {data:pharmacyId,error:creationError}=await sb.rpc("admin_create_pharmacy_dossier_once",{
    p_owner:ownerId,p_identity:identity,p_dossier:{
      nom:f("nom"),ville:f("ville"),quartier:f("quartier"),adresse:f("adresse"),
      lat:Number(f("lat")),lng:Number(f("lng")),geo_source_type:f("geo_source_type"),
      whatsapp,montant_mensuel:montant,architecture_code:architecture,documents,
    },
  });
  if (creationError || !pharmacyId) {
    console.error("[admin.creerPharmacie] atomic dossier",{code:creationError?.code??"missing_id"});
    // An ambiguous response may have committed. Never delete or reset an identity
    // in this case; the next attempt reopens an existing dossier or resumes it.
    return fail(newAccount
      ? "Le compte a été créé mais le dossier n’est pas confirmé. Cochez la réutilisation du compte et effacez le mot de passe pour reprendre."
      : creationError?.code==="23514" ? "Ce compte possède une affectation ou une activité incompatible avec une première pharmacie. Aucun dossier n’a été créé."
      : "La création du dossier n’a pas été confirmée. Vous pouvez reprendre sans perdre votre saisie.");
  }
  revalidatePath("/admin");
  revalidatePath("/admin/promoteurs");
  return {ok:true as const,message:"Dossier pharmacie créé et placé en attente de vérification.",fields:{},dossierId:String(pharmacyId)};
}
