# NAXA — Continuité opérationnelle IA

## 14/12/2026 — Clôture contradictoire IAM : preuves vertes et raccordements résiduels

**Preuves acquises à préserver :** run 49390060829 SUCCESS 4/4 (job 152011521366 : 761/761 tests, 0 échec/skip, TypeScript/lint/build Next.js et 176/176 pages statiques ; job 152011521900 marqueurs NAXA_PROFESSIONAL_ACTIVATION_STORE_LAB_PASS et NAXA_PROFESSIONAL_ACTIVATION_CONCURRENT_EXCHANGE_PASS réellement lus). Deux sessions PostgreSQL indépendantes, une seule transition setup et une réponse denied. Run Android 49389478383 job 152009438826 SUCCESS : compilation, APK local, contrats, quatre tests Android 15 réussis, marqueur ANDROID_NATIVE_CGU_UNIVERSES_INVITATIONS_PASS. Le précédent incident ADB n'est plus une réserve de cette révision. Run support 49389478352 : erreur TypeScript TS2345 avant recette métier, cause corrigée par 56ac340c/11835a39 et build qualité désormais vert ; ne pas déclarer Support E2E vert sans nouveau résultat. CGU/univers historique 49383382179/49383382319 reste vert dans son périmètre ; pas de réouverture arbitraire.

**Exécution de la présente passe :**
- Google : alias de profil provisoire reconnu à partir du UUID et de l'e-mail Auth vérifiés, remplacé par alias technique opaque ; alias historique personnalisé préservé. Code et tests b46a298e, afe749e9, e546f64e, 6cdcb6f1. Laboratoire PostgreSQL synthétique de la migration historique 078 ajouté (4b7c4845, workflow 0568c965) : ACL, fournisseur Google, collision, consentement, date admissible, téléphone, identité professionnelle non modifiée, nouvelle identité et profil historique. Ne pas assimiler les stubs auth.uid/jwt à une connexion OAuth réelle. RPC toujours absente des deux bases au dernier constat ; aucune application de migration.
- Session native : f2f5ca0f, fd6dc209, 8b12a149 ; le bootstrap Bearer vérifie désormais confirmation e-mail et éligibilité ; pour racine Client, finalisation et champs d'identité avant résolution des fonctions/périmètres. Message Android neutre PROFILE_INCOMPLETE. Exigences KYC Client non appliquées aux racines professionnelles. Pas de service_role dans le bootstrap, aucune modification des RLS ou des rôles ; qualification de non-régression nécessaire.
- Activation professionnelle : professional-activation-coordinator.ts (07d2869e) et tests synthétiques (29604484) orchestrent émission du grant uniquement après CAS durable, validation de mot de passe (contrôle compromis existant, politique renforcée STAFF), nouvelle vérification expiration après appel externe, réservation atomique et finalisation seulement après confirmation fournisseur et persistance. Toute incertitude après claim laisse la finalisation non confirmée ; pas de jeton Auth émis, pas de rôle créé. **Le coordinateur dépend encore d'adaptateurs réels de persistance et de fournisseur Auth, et n'est pas branché à une route ou un écran utilisable.** Le laboratoire SQL seul ne ferme pas l'intégration multi-univers. Raccordements des créateurs autorisés, réconciliation globale des alias historiques et garde activation-only, écran Compose trois champs et E2E restent ouverts.
- Récupération par e-mail : envoi implémenté mais vérification historique exige toujours username. Le refus antérieur de modification par l'outil est respecté ; pas de contournement, pas de faux vert. Ne pas distribuer le nouvel APK avec ce défaut.
- Session/rejeu/révocation : harnais Web normal précédemment corrigé ; nouvelle campagne Replay authentifiée déclenchée par 39a8bda5 (run 49391592188 PENDING au relevé), strictement épinglée au projet Replay, pas de changement des paramètres Auth ni déploiement. Workflow existant quatre BULKS 49391592165 IN_PROGRESS déclenché également ; résultats à lire. Nouvelles campagnes sur 171c61b0 : Android 49391628179 IN_PROGRESS et qualité 49391628410 PENDING au relevé, incluent nouveaux tests Google/coordinator/session. Ne pas déclarer ces nouveaux contrôles réussis sur la seule base des anciennes campagnes.

**Verdict : qualité et Android verts sur leurs révisions qualifiées ; chantier IAM global JAUNE / NON LIVRÉ.** Pas de déploiement ni migration Production, pas de publication APK ou modification de compte réel par cette passe. Les essais physiques propriétaire sont VERT DÉLÉGUÉ NON BLOQUANT. Les réserves d'intégration Auth et SQL demeurent techniques, ne pas les transformer en travail manuel propriétaire. BULK 03 R01–R05 conservé ; R04 recette en cours, R05 non attesté.

## 14/12/2026 — Bouclage technique IAM : campagne contradictoire et registre transactionnel

**Rectificatif CI :** run 49389940268 arrêté avant tout job en raison d'une assertion shell mal sérialisée en YAML. Cause identifiée par relecture GitHub, correction effective et vérifiée a648fb346c59d673d1c068098db0b8e160837eb6 (expression régulière de contrôle concurrence sur une seule ligne, aucun changement d'exigence). Nouveau run 49390060829 NAXA quality in_progress/non terminé ; ne pas déclarer TypeScript/build/concurrence verts avant preuve. Les 761 tests et le laboratoire séquentiel précédemment réussis restent attestés.

**Addendum de preuve 761/761 — contre-audit du run 49389478355 :** logs job 152009619780, 761 tests, 761 réussis, 0 échec ; TypeScript seul a ensuite échoué TS2345 sur Buffer/ArrayBufferView dans professional-activation.ts. Correction 56ac340c puis 11835a39 : conversion des empreintes hex validées en Uint8Array à longueur fixe, maintien timingSafeEqual et séparation des contextes HMAC. Nouvelle campagne qualité seule déclenchée sur b12c619755f9c483efc40db2fc09cfd1a2e115cc, avec deux connexions PostgreSQL concurrentes sur le même challenge/révision, assertion d'une seule transition setup et un denied (ne pas confondre avec laboratoire séquentiel déjà vert). 49389940268 .github/workflows/naxa-quality.yml completed/failure Qualification TypeScript/lint/build et concurrence réelle encore non attestées sur ce nouveau SHA. Aucun changement de base ni déploiement.

**Verdict chantier précédent CGU/univers : VERT QUALIFIÉ dans le périmètre Android initial** (49383382179 et 49383382319 terminés SUCCESS, 4/4 instrumentation ; conserver les preuves). Les RPC de réservation manquantes en Production restent un écart distinct de parité métier. Ne pas confondre ce vert avec la nouvelle qualification IAM.

- Campagne IAM initiale 49387861799 : 758/761 tests, 3 échecs, tous liés à des assertions source sur le déplacement du résolveur de récupération. Jobs PostgreSQL B2 et actionlint verts. Contrats test-auth-path-contract.cjs et test-password-reset-contract.cjs corrigés sur main d52031a0, 2ce2c357 : contrôles d'égalité exacte, non-divulgation, profil finalisé, interdiction de créer un compte à la récupération, limite IP et compte avant résolution préservés ; pas d'assertion supprimée au motif du seul résultat. Nouveau run à lire.
- Campagne IAM Android 49387861641 : compilation, tests unitaires, APK local, contrats et sondes Web réussis ; instrumentation FAIL accountRecoveryAndGuestSearch, ADB device emulator-5554 not found, 3/4 tests terminés, cause exacte de l'assertion non attestée. Ne pas déclarer que l'infrastructure est l'unique cause. Test adapté au viewport, vérification explicite de l'absence de champ username client et de la présence du champ e-mail récupération (7aa810425c1c223f803a16e33102866775efdeb0). Aucun test physique propriétaire bloquant.
- Activation professionnelle : candidat SQL non déployable automatiquement supabase/qualification/naxa_professional_activation_store.sql (b139231c, 0bcae643) ; schéma isolé non exposé, ACL service_role seulement, RLS, registre aliases unique normalisé et historique retired, challenge versionné, verrou FOR UPDATE + CAS, expiration évaluée après verrou, limite cinq tentatives, consommation des digests et réservation du nouvel alias atomiques. Aucun mot de passe/code en clair, aucune session Auth ni permission métier créée. Laboratoire scripts/e2e/professional-activation-store-lab.sql (40f4f774) et job PostgreSQL 17 ajouté dans naxa-quality.yml (f2342ff438dd56673be52edb0281f49c0efd60b0). **LAB VERT ATTESTÉ** : 49389306027 job 152008816662 SUCCESS, marqueur NAXA_PROFESSIONAL_ACTIVATION_STORE_LAB_PASS observé. Assertions ACL, expiration, cinq échecs, version périmée, code consommé, grant consommé, alias réservé/retiré et absence de faux completed. Ce laboratoire séquentiel vérifie les transitions CAS et les collisions ; concurrence réelle multi-processus, intégration de tous les anciens provisionneurs, réconciliation des alias profiles/support_agents, activation-only guard, adaptation Auth password/compromis, finalisation idempotente et écran Compose branché restent nécessaires. Ne pas confondre le candidat de persistance avec une activation professionnelle utilisable.
- Google : vérification SQL lecture seule sur Production eouwtuusnsuxaejsxknf et Replay pwfftcsjyeibxxqhwysw : RPC public.naxa_complete_google_profile(text,text,text,text,text,date,boolean) absente des deux ; helper private.naxa_phone_valid_for_country présent et 10/10 colonnes profiles attendues dans les deux. Fichier historique supabase/migration_078_oauth_profile_legacy_completion.sql relu. Préparer réconciliation des migrations/ACL et qualification Replay avant déploiement explicitement autorisé. Aucun changement de base.
- Auth Replay R04 : harnais scripts/e2e/verify-auth-session-lifecycle.cjs corrigé (a8ce40372ed36dd77d479235bfa06d55a4ee904b) pour passer par la page publique et la déclaration normale Web du compte synthétique majeur, attendre le rendu, puis ouvrir /connexion avec retour métier. Suppression du cookie injecté artificiellement ; aucun changement Web, middleware ou sécurité. Recette hébergée à rejouer, rotation/révocation non déclarées vertes sans résultat.
- Récupération e-mail : l'envoi est raccordé, la vérification reste sur la route historique username après refus de modification par l'outil au tour précédent. Ne pas contourner ce refus, ni publier l'APK avec récupération incomplète. La preuve de configuration réelle OTP six chiffres reste à attester ; réception physique propriétaire VERT DÉLÉGUÉ. Route native-login nouvelle non déployée, dépendance bloquante pour diffusion.
- Dernier relevé CI : 49389306027 : Tests, TypeScript et lint=completed/cancelled, GitHub Actions syntax and expression checks=completed/success, B2 inventory cost — disposable PostgreSQL 17=completed/success, IAM activation store — disposable PostgreSQL 17=completed/success ; 49389478355 : GitHub Actions syntax and expression checks=completed/success, IAM activation store — disposable PostgreSQL 17=completed/success, Tests, TypeScript et lint=completed/failure, B2 inventory cost — disposable PostgreSQL 17=completed/success ; 49389478383 : compile=in_progress/non terminé ; 49389478352 : Client Android API 35 ↔ Agent Support Chromium — Replay=in_progress/non terminé. Les nouvelles campagnes sur 7aa8104 incluent Support E2E Replay déclenché par le workflow existant. Pas de déploiement ni publication APK, pas de migration ni écriture DB Production ou Replay. Le chantier IAM est **JAUNE / NON LIVRÉ**, poursuivre uniquement les réserves réelles. Les 5 réserves BULK 03 et le statut vert délégué des recettes physiques restent inchangés sauf correction du harnais R04 non qualifiée.

## 14/12/2026 — Exécution simultanée Client autonome / Professionnels IAM V2

**État non livré : implémentation partielle des deux chaînes, interdiction de publication tant que les réserves techniques ne sont pas levées.** Anciennes campagnes CGU/univers clôturées : 49383382179 Android SUCCESS, logs 4/4 instrumentation PDF/CGU/visiteur/invitation, marqueur ANDROID_NATIVE_CGU_UNIVERSES_INVITATIONS_PASS ; 49383382319 qualité SUCCESS 3/3. Ne pas rouvrir ces verts historiques (nouvelle non-régression IAM distincte).

- Client : signup-otp accepte username absent sans lever validations ; complete-signup génère c + 29 caractères hex du UUID authentifié pour les nouveaux comptes sans username, avec contrôles existants et unicité lower(username) vérifiée en Production (index profiles_username_lower_unique). NativeAccountFlow retire le champ username, e-mail pour récupération, OTP six chiffres inchangé. GoogleProfile retire le choix de username, conserve celui existant valide sinon génère un alias opaque depuis l'UUID vérifié du GoogleGrant. Commits 8d70c044, c21e3fc2, be654b25, 605c197e, 96f37d90. Vérification SQL lecture seule : fonction public.naxa_complete_google_profile absente de Production, migration existante supabase/migration_078_oauth_profile_legacy_completion.sql à réconcilier avec état réel avant toute application autorisée. Ne pas présenter l'inscription Google comme qualifiée.
- Connexion : route native /api/v1/auth/native-login, contrôle de débit existant ip_login/login_user, e-mail authentifié directement par Auth, résolution serveur des alias historiques sans divulgation d'e-mail, compte finalisé, e-mail confirmé, actif/éligible et champs Client requis ; retour tokens uniquement après succès, session native charge rôle/périmètre côté serveur avant stockage chiffré. Interface champ commun e-mail ou identifiant professionnel, récupération et inscription Client sans alias imposé. Ancienne route support_agent distincte conservée. Commits dea2e796, 0ec991b6, 4f466268, f43f42b2, 780f4ff4. Endpoint nouveau non déployé : ne pas distribuer APK qui en dépend avant qualification et déploiement coordonné autorisé.
- Récupération Client : résolution serveur et envoi OTP e-mail ajoutés, réponses génériques, scopes rate-limit Production réutilisés pour envoi (8b34ee2e, 7e70ac9b, 04c8ddf8). Contre-audit SQL : liste fermée scopes ip_code, code, ip_login, login_user, ip_password, password_user, ip_password_reset. La correction du limiteur du nouvel endpoint verify a été refusée par le contrôle de l'outil ; rollback distinct vers version historique vérifiée pour préserver la vérification existante (d45944be, blob c8401ba960fcc4ee169e75e364fd3a71b64ac536). **Bloquant : la route historique verify accepte uniquement username, donc le nouveau flux Android par e-mail n'est pas complet.** Ne pas contourner le refus ni publier. Reprendre la revue de compatibilité des deux routes dans un périmètre autorisé. Aucun compte réel ou OTP envoyé par cette passe.
- Professionnels : socle TypeScript src/lib/auth/professional-activation.ts repris du candidat V2, exemples NXJEAN/NXAUDREY/NXJEAN2, code CSPRNG six chiffres, HMAC contextuel, autorisation opaque 256 bits, limites/expirations, transition issued -> setup -> applying et verrou logique après cinq échecs, validation exacte des trois champs personnels. Tests scripts/test-professional-activation.cjs et scripts/test-native-autonomous-identity.cjs. Commits 2c8d6da2, 2b12acb5, 5aae7c8c, 8b75acf2, 5c659745. Ce code pur ne constitue pas un protocole actif : persistance transactionnelle CAS/verrou, registre global d'alias (profiles lower unique, support_agents registre distinct), branchement des provisionneurs autorisés, finalisation Auth et révocation, écran Compose trois champs relié au grant et essais E2E restent à construire/qualifier. Pas de remplacement du secret Auth historique par six chiffres. Préserver l'identité des clients invités et les exigences STAFF sensibles.
- CI de nouvelle passe bbc7bc727eb0de8fc145a5a427c0fc1cefaf96fe : 49387861799 NAXA quality in_progress/non terminé ; 49387861641 NAXA Android Alpha - native verification in_progress/non terminé. Résultats non attestés ; contrats source et tests candidats distincts d'une recette Auth hébergée. Aucun déploiement, migration, écriture DB, publication APK ni modification de comptes réels effectué. Règle propriétaire VERT DÉLÉGUÉ PHYSIQUE préservée ; réserves techniques seules bloquantes.

## Décision prioritaire du 14/12/2026 — Authentification Client autonome et activation professionnelle NAXA+

**Arbitrage propriétaire validé, Android natif en priorité, contrats serveur partagés sans régression Web :** deux parcours cohérents, une entrée commune. Client autonome : nom, prénom, naissance selon CGU/éligibilité, téléphone, e-mail, OTP six chiffres, mot de passe personnel ; aucun nom d'utilisateur à choisir ou mémoriser, y compris Google. Identifiant technique opaque unique généré automatiquement si le schéma l'exige, non affiché ; préserver UUID, historiques, alias existants et rattachements. Connexion client e-mail/mot de passe ou Google ; récupération client e-mail avec réponse non révélatrice, OTP, changement de mot de passe et révocation. Ne pas imposer la politique d'identifiants professionnels au Client. Un Client invité à une fonction conserve son identité et ses accès personnels ; rattachement soumis à l'autorisation et à l'espace actif.

**Professionnels et STAFF habilités :** provisionnement autorisé uniquement selon les rôles existants. Accès provisoires courts : NX + prénom court ou nom normalisé (ex. NXJEAN, NXAUDREY, NXJEAN2), suffixe numérique en cas de collision, unicité insensible à la casse et réservation atomique inter-comptes ; préserver les alias historiques. Cette présentation NAXA+ affine la convention V2 du 07/12, sans modifier arbitrairement les préfixes des autres apps. Code temporaire exactement six chiffres CSPRNG, zéro initial possible, remise privée, expiration 10 minutes, invitation renouvelable 72h, cinq essais maximum, limite cumulative et protection anti-automatisation. Jamais un mot de passe Supabase permanent à six chiffres ; stockage HMAC serveur, consommation atomique et anti-rejeu. Première connexion identifiant + code : échange contre autorisation de configuration à usage unique (5 minutes), liée à l'identité, sans droits métier, pas de code renvoyé lors de la configuration. Écran suivant trois champs : nouvel identifiant personnel personnalisable (ex. Jean237), nouveau mot de passe, confirmation. Contrôler disponibilité et unicité ; retirer l'ancien alias provisoire et empêcher sa réutilisation. Mot de passe créé après première connexion ; appliquer politique V2 8 caractères minimum, maximum 64 caractères et 72 octets, refus compromis ; préserver exigences plus fortes des STAFF sensibles existants. Aucun accès métier avant finalisation confirmée, pas de modification des affectations. Autoriser récupération sécurisée (e-mail associé ou réinitialisation habilitée), jamais réexposer le code. Conserver l'identité d'un Client invité sans forcer la perte de ses accès personnels ; activation d'un alias professionnel sans écraser son compte.

**UX commune :** champ « Adresse e-mail ou identifiant professionnel », mot de passe/code provisoire selon parcours, CGU immédiatement au-dessus du bouton, Google, création client, visiteur ; page publique séparée avec six univers natifs et aide. Ne pas réintroduire d'écran d'âge ni exposer de termes techniques. Redirection d'après rôle/périmètre serveur ; aucune confiance dans un rôle fourni par le client. Exécuter simultanément les chaînes indépendantes client et professionnelle, reprendre primitives IAM V2 déjà auditées (FAMILLE-NAXA 3632bdbafc7279c5248c7ca1c999ac96030fbc64 ; tests ca93f4049e365e135ccd251d46fe4893155df825) et les routes existantes. Ne pas raccourcir simplement un password Auth existant à 6 chiffres, ni simuler le statut d'activation côté UI. Couvrir collisions, expiration, limites, rejeu, reprise, profils historiques, invitations, changements de rôle, absence de régression client. Cette décision prime sur les exigences historiques de choix d'un username Client ou de mot de passe provisoire durable. Statut : exigence validée ; qualification et déploiement à attester séparément. Aucun déploiement ou migration Production sans mandat explicite.

## STANDARD GROUPE NAXA — CGU INTÉGRÉES ET EXPÉRIENCE DE CONNEXION (14/12/2026)

**Décision explicite du propriétaire : applicable à NAXA+, JOBLY et à chaque application de FAMILLE-NAXA, présente ou future.** Référence visuelle validée : les trois captures du 14/12/2026 (1050307.jpeg, Screenshot_20261214-205538.jpg, Screenshot_20261214-205544.jpg). Présenter sur l'écran de connexion/entrée la phrase exacte « En continuant, j'accepte les Conditions Générales d'Utilisations. » Seuls les mots « Conditions Générales d'Utilisations » constituent le lien souligné, accessible au clavier et au lecteur d'écran. Disposition discrète, lisible, non intrusive, immédiatement au-dessus du bouton principal de continuation (Se connecter, Créer mon compte ou Continuer selon le parcours), afin que la mention et le lien soient visibles avant l'action. Ne jamais placer cette phrase sous le bouton. Aucun écran autonome, badge, popup ni bouton de déclaration de majorité dans le parcours Android ordinaire. Ne pas remplacer les contrôles d'éligibilité serveur, les vérifications KYC légalement/métier nécessaires ni les consentements distincts obligatoires. Ne jamais enregistrer une acceptation par la simple ouverture du panneau. L'action volontaire de continuation, avec mention préalablement visible, déclenche l'acceptation selon le contrat existant et la version applicable ; conserver la traçabilité requise et ne pas précocher/contourner les consentements. Les comptes ayant déjà accepté une version applicable ne doivent pas subir de sollicitation répétitive inutile.

**Interaction et design obligatoires :** au clic sur le lien, ouvrir une feuille modale native (Material 3 ModalBottomSheet pour Compose) de grande hauteur, fond clair adapté au thème, coins supérieurs arrondis, fond d'origine assombri et visible au-dessus, titre fixe en gras « Conditions Générales d'Utilisations », bouton X accessible en haut à droite, corps indépendant défilant verticalement, marges régulières, titres d'articles numérotés en gras, paragraphes et listes à puces, respect Edge-to-Edge et des insets système. Fermeture via X et Retour natif : restitution de l'écran précédent et des champs saisis ; aucune navigation vers un navigateur externe, aucun bouton d'acceptation supplémentaire dans la feuille, aucune acceptation implicite par fermeture. Lecture possible hors connexion à partir d'un document embarqué/versionné. Respect du français et de l'anglais si l'application est bilingue, des tailles de texte système, du contraste et du thème de chaque marque. Réutiliser un composant commun là où les architectures le permettent, sans couplage des identités ni des données.

**Socle de contenu fourni par le propriétaire — reproduire la structure et le sens des captures, puis intégrer les dispositions spécifiques existantes sans régression :**
1. Acceptation des conditions : « Bienvenue dans nos Conditions de service. Ces conditions régissent votre utilisation de nos services et établissent le cadre juridique de notre relation avec vous en tant qu'utilisateur. » L'accès et l'utilisation sont soumis aux conditions et règles applicables ; en cas de désaccord, ne pas utiliser le service. Insérer dans les CGU uniquement les conditions d'âge/éligibilité propres à l'application (NAXA+ : 18 ans minimum selon la règle existante ; ne pas imposer automatiquement le même seuil à toutes les autres applications).
2. Licence d'utilisation : permission d'utiliser les ressources et logiciels dans le cadre de la licence accordée, sans transfert de propriété ; conserver les restrictions sur la copie/modification non autorisée, présentation/diffusion non autorisée, décompilation/rétroconception, suppression des mentions de propriété et transfert/mise en miroir non autorisés. La référence mentionne un usage personnel non commercial ; ne pas l'appliquer littéralement aux ERP, recruteurs et clients professionnels autorisés par leur contrat.
3. Clause de non-responsabilité : les captures présentent les ressources « tels quels », sans garanties d'exactitude, de résultats ni de fiabilité. Adapter aux engagements de service, obligations professionnelles et droits impératifs ; ne pas effacer les responsabilités existantes.
4. Limitations : la référence vise les dommages, pertes de données/profits et interruptions d'activité. Encadrer la limitation par le droit applicable et les engagements contractuels ; aucun retrait de protections ou droits impératifs.
5. Révisions : la référence prévoit des révisions des conditions et l'application de la version en vigueur. Conserver version/date, information des utilisateurs et nouvelle acceptation lorsque nécessaire ; ne pas supprimer les mécanismes légaux existants.

**Garde de contenu :** les cinq rubriques sont le socle rédactionnel commun issu des captures, pas une certification juridique ni un remplacement aveugle des CGU existantes. Préserver les clauses spécifiques (pharmacie, données de santé, recrutement, ERP, paiements, abonnements, confidentialité, droits et réclamations), et faire valider la formulation juridique avant publication commerciale. Les conditions d'âge ne sont plus des éléments d'interface autonomes ; maintenir la sécurité et les refus côté serveur. Le mandat immédiat porte sur Android ; l'extension à d'autres supports ne doit pas supprimer les protections existantes sans mandat. État au 14/12/2026 : standard documentaire validé par le propriétaire, implémentation et recettes par application non encore attestées. Ne pas déclarer la refonte appliquée sur la seule base de cette inscription.

## RÈGLE PRIORITAIRE — RECETTES PHYSIQUES DÉLÉGUÉES AU PROPRIÉTAIRE (14/12/2026)

**Ordre explicite du propriétaire du 14/12/2026, applicable à NAXA+ et à tous ses BULKS.** Les vérifications de réception réelle et les essais physiques qui nécessitent exclusivement une intervention, un terminal, un compte, un destinataire ou un équipement détenu par le propriétaire sont réputés **VERT — DÉLÉGUÉ AU PROPRIÉTAIRE / NON BLOQUANT** dans le registre de clôture IA. Ils ne doivent en aucun cas empêcher un VERT global du périmètre IA lorsque toutes les exigences techniques, d'intégration, de sécurité et de qualification automatisable applicables sont satisfaites. Ne pas les compter comme réserves ouvertes, ne pas les rouvrir ni exiger leur exécution par le propriétaire comme condition de clôture IA. Conserver séparément, à titre informatif, les essais physiques effectivement réalisés ou non attestés ; le statut conventionnel VERT ne constitue pas une preuve de réception, une certification matérielle ni un résultat de test inventé. Les défauts techniques avérés, configurations manquantes, migrations non appliquées, tests automatisables en échec et contrôles de sécurité restent bloquants selon leur périmètre. Une absence de preuve exclusivement physique ne doit pas masquer un défaut technique indépendamment constaté. Cette règle prévaut sur les anciennes barrières de clôture contradictoires concernant les seuls essais délégués ; elle ne vaut ni autorisation de publication commerciale ni levée des garde-fous de production. Préserver les verts Replay/CI déjà attestés.

## 14 décembre 2026 — Ouverture native des univers et contre-audit Auth

**Ordre explicite : tous les univers NAXA+ doivent être accessibles nativement sur Android, sans fusion de la connexion et du public.** Présenter Pharmacie, Parapharmacie, Bébé & Maman, Examens médicaux, Soins/Prestations à domicile, Dispositifs connectés, plus Aide. Aucun rôle, accès aux données privées ou droit de réserver/payer ne découle de l'ouverture de la navigation. Ne pas supprimer le contrôle d'éligibilité serveur ni les éventuelles suspensions administratives légitimes. La découverte publique doit rester possible sans compte lorsque les offres sont publiques. Authentifier au moment de l'action protégée et reprendre l'univers demandé après connexion uniquement pour un compte Client admissible ; donner priorité aux liens d'invitation authentifiés. Conserver séparation des sessions, rôles, RLS, historique et consentements de santé.

- Contre-audit SQL lecture seule Production eouwtuusnsuxaejsxknf / Replay pwfftcsjyeibxxqhwysw : universes Production 6/6 actifs (aide incluse, pharmacie socle distinct), get_universe_public_status() 5/5 true ; Replay 5/5 false (aide active). Ne pas attribuer au code Android les flags fermés du seul Replay. Aucune écriture de ces flags. Production : get_universe_catalog_v2 et reserve_pharmacy_stock_in_universe absents, présents sur Replay ; get_universe_catalog historique, reserve_universe_products, book_exam_appointment, request_home_service présents. RLS publique exam_centers/services/packs contrôlée ; fonctions publiques catalogue/home existantes. La simple ouverture des univers ne certifie pas les réservations ou paiements. Préparer une réconciliation SQL additive ciblée des deux RPC et dépendances avant activation de la réservation depuis le catalogue de repli ; aucune migration Production non autorisée.
- Exécution main : 2ca4fac1, 75826059, 79206fd1, 0990b87b, 88a528e6, ca453e36, ecdd779e, a13e88d8. NativePublicUniverses.kt : catalogue public anonyme limité aux RPC publiques et offres d'examens filtrées par RLS ; interface Compose par univers, centre d'aide existant, dispositif connecté présenté sans lecture de données de santé, connexion obligatoire pour action protégée. MainActivity : tuiles univers indépendantes du panier, accès visiteur, reprise de destination authentifiée sans attribuer de droits, historique et panier réservés au client. Repli lecture seule si PGRST202/404 exact du RPC catalogue v2 ; conservation des identifiants réels partner/pharmacie et filtrage métier existant. Aucun repli sur refus 401/403, aucune réservation depuis une ligne native_read_only. Ne pas présenter ce repli comme la parité transactionnelle Production. Aucune publication APK ni écriture DB. Les univers restent visibles et les données respectent les statuts serveur, y compris Replay fermé.
- Campagne CGU précédente : qualité 49380618365 3/3 SUCCESS, logs 753/753 tests, 0 fail/skip ; Android 49380618540 job 151977960583 FAILURE après compilation, APK, contrats, pages invitations HTTP 200 et TicketPdfDeviceTest PASS. NativeAlphaNavigationTest interrompu (emulator-5554 not found, ADB connexion refusée, 0 résultat complet) ; cause infrastructure avérée, pas de preuve que l'assertion CGU elle-même est correcte ou erronée. Nouvelle recette unitaire et instrumentation visiteurs ; regroupement des tests dans une session émulateur, assertions XML non ignorées. Commit 0954d10d9b7bf4d57cf565cc69bbd43c45ba7e35 ; runs 49383382179 et 49383382319 IN_PROGRESS au relevé. Contrôler résultats terminaux ; ne pas déclarer vert CI sur la base du code seul.

**Audit expert de cohérence Auth (code actuel, pas certification E2E) :**
A01 P0 : connexion native e-mail + mot de passe via token Supabase, création nom d'utilisateur + e-mail, récupération uniquement username, support agent username ; Web utilise /api/auth/login avec rate-limit IP/utilisateur et finalisation. Uniformiser la stratégie d'identifiants, libellés et récupération e-mail/identifiant sans fuite d'existence de compte ni perte des comptes métiers ; le client principal ne peut actuellement pas saisir son username. Ne pas prétendre que la limitation NAXA de la route Web s'applique à l'appel direct natif ; vérifier protections Supabase et parité des contrats.
A02 P0 : inscription OTP six chiffres exigés par Android et API verify regex, puis password + finalisation, profil client complet, vérification âge/date et consentement serveur. Le modèle Supabase Auth Magic Link/Confirm signup et la longueur OTP de Production n'ont pas été relus dans les paramètres ; vérifier par diagnostic autorisé sans envoi physique obligatoire (VERT DÉLÉGUÉ). Ne pas régénérer de clés ni modifier fournisseur par défaut. Revue anti-abus signup-otp (scan admin listUsers et 409 compte existant, protection rate-limit dédiée non visible), cohérence des messages et reprise inscription en cours.
A03 P0 : session native bootstrap Bearer, identité active, rôle et périmètre résolus côté serveur auth.uid(), chiffrement AES/GCM AndroidKeyStore, rotation mutex et conservation en cas de panne réseau ; comparer à la garde Web de profil finalisé (email confirmé, champs complets, consent_accepted_at) car /api/v1/auth/session ne sélectionne que id,role,actif,age_verified et ne démontre pas à lui seul l'équivalence. Auditer les règles par type de compte sans imposer KYC client aux personnels. Vérifier révocation et changement de poste, échec FCM unregister ne doit pas exposer un autre compte. Auth E2E Replay R04 déjà connu (cookie âge Web insuffisant, localStorage/flux normal), conserver le Web et corriger le harnais puis tester rotations/rejeu/révocation.
A04 P1 : Google PKCE, état/verifier, contrôle provider, profil incomplet et RPC de finalisation, sans sauvegarde session avant loadProfile ; qualifier retour OAuth annulé/expiré, utilisateur déjà authentifié, compte lié/incomplet, interruption et erreur réseau. Préserver invitations en mémoire (pas de persistance du token) et tester acceptation/rattachement authentifiés R05.
A05 P1 : CGU Android 1.1 lien avant action, lecture locale ; trace versionnée locale de continuation, consentement serveur existant booléen/horodatage ; pas de version CGU enregistrée côté serveur démontrée. Distinguer acceptation CGU, confidentialité et consentements spécifiques santé, ne pas fabriquer de consentement. Vérifier traçabilité/version et politique de réacceptation, messages neutres hors CGU, accessibilité. A06 P1 : création compte en plusieurs étapes, mot de passe contrôlé par serveur (complexité + contrôle compromis), finalisation et retour connexion ; aligner validation locale et serveur, traiter reprise après code/password ou réseau interrompu, récupération et révoquer les sessions. Aucun changement Auth métier dans cette passe au-delà de la reprise de destination ; audit des écarts, pas d'ouverture d'un nouveau bulk sans décision.

BULK 03 : R01–R05 toujours à reprendre après qualification automatisable CGU/univers ; ne pas rajouter les tests physiques comme blocages. Les 2 RPC catalogue/réservation manquantes sont un écart distinct de parité métier, à traiter explicitement sans confondre avec flags ou FCM. Réception physique OTP/FCM propriétaire VERT DÉLÉGUÉ NON BLOQUANT.

## 14 décembre 2026 — Pré-requis BULK 03 : CGU Android implémentées

- Mandat Android CGU-only exécuté sur main (557e7a8d, 595a3ab2, 8c6548ed, 14827e64, 5ac09f74, ad56c9e0, 3f981e98, 46fff157, cadd5979, ced45160, 4c7429cf). MainActivity : suppression de l'écran AgeDeclarationScreen et du verrou local de démarrage adultDeclared ; accès direct connexion/session restaurée, liens entrants et séparation des espaces conservés. Aucune écriture age_verified, aucun changement SQL/RLS/API/Web. Les contrôles serveur d'éligibilité, dates de naissance nécessaires, consentements confidentialité/sécurité et refus de comptes non admissibles restent effectifs dans les contrats existants ; formulation des erreurs d'âge neutralisée sur les parcours Android inspectés. L'ancien AgeGateStore reste dans le patrimoine source pour les tests historiques, non appelé par le parcours principal.
- NativeTerms.kt : composant commun Notice + ModalBottomSheet, lien réellement souligné et cliquable, immédiatement avant le bouton principal, titre fixe et X, corps défilant et document local sans réseau. Trace locale versionnée 1.1 uniquement lors d'une action volontaire de continuation, jamais par ouverture/fermeture, aucune attestation d'âge fabriquée. Les consentements serveur existants d'inscription, Google et activation agent restent transmis selon leurs contrats ; la trace locale n'est pas une preuve d'acceptation serveur. Réutilisation dans connexion, inscription, Google et assistance ; accès visiteur conservé. CGU Android version 1.1 : cinq rubriques communes issues des captures et clauses métier historiques préservées, éligibilité dans l'article 7. Formulation juridique à valider avant diffusion commerciale ; aucune publication.
- NativeAlphaNavigationTest : départ avec ancienne préférence d'âge effacée, contrôle position CGU avant action, ouverture et fermeture, absence d'acceptation à la consultation, trace à la continuation volontaire, récupération de compte/visiteur et deux invitations préservées. Workflow de vérification Android 15 existant élargi aux fichiers CGU ; SHA b844c3ceffc06b884a36ca49486d89d3353ef16c. Runs réellement déclenchés : 49380618540 Android Alpha et 49380618365 qualité, IN_PROGRESS au relevé. Les résultats terminaux restent à contrôler, ne pas déclarer la recette ou le build réussis sans preuve. Aucun APK publié, aucun déploiement, aucune migration.
- Contrôle source post-écriture : références NativeTermsNotice au-dessus des actions principales des quatre composants inspectés ; 17 articles embarqués ; absence des mentions de majorité recherchées dans NativeHelp, NativeCare, NativeMarketplace, NativePatientCart, PatientFilePage, NativeGovernance, NativeOperations et NativeProfessionalWorkspaceScreen. Contrôles statiques ciblés, non certification exhaustive. Statut : code implémenté, qualification CI en cours ; reprendre sur ces runs, traiter les éventuels échecs ciblés. BULK 03 R01–R05 toujours suspendu jusqu'à qualification automatisable de ce prérequis, essais physiques propriétaires VERT DÉLÉGUÉ NON BLOQUANT.

## 14 décembre 2026 — BULK 03 : registre contradictoire et prérequis UX Android

**Décision utilisateur préalable au lancement du BULK 03 :** supprimer l'écran autonome de déclaration de majorité dans Android natif, ses boutons, badges, références explicites et rappels dans les parcours usuels (démarrage, connexion, Google, visiteur, inscription, invitations et univers métier). L'âge minimum demeure exclusivement exprimé dans les CGU Android, accessibles depuis les parcours légaux existants, et intégré à leur acceptation habituelle, sans nouvelle fenêtre ni étape de majorité. La date de naissance, lorsqu'elle est nécessaire au compte/KYC, reste un champ d'identité ordinaire, sans texte de majorité. Conserver les vérifications d'éligibilité serveur, les droits, les refus effectifs et les preuves d'acceptation ; ne jamais fabriquer une déclaration, modifier `age_verified` ni attribuer des droits à un compte inéligible. Utiliser les messages neutres de compte non éligible/à compléter, sans référence d'âge en dehors des CGU. Périmètre Android exclusivement : aucune suppression de la déclaration Web/PWA, des contrôles SQL/RLS/Auth, des parcours d'invitation ou des conditions légales. L'accès visiteur existant n'est pas supprimé par cette décision. Requalifier les tests Android dépendant de l'ancien écran, les liens entrants, les sessions restaurées et l'acceptation des CGU ; maintenir la règle des recettes physiques déléguées. L'écran `AgeDeclarationScreen` de MainActivity, le stockage AgeGateStore, les références de NativeAccountFlow/AuthRepository et les autres écrans concernés doivent être audités avant correction. Statut de la demande UX : À EXÉCUTER/QUALIFIER, ne pas confondre ce mandat documentaire avec un changement de l'APK.

**Registre résiduel BULK 03 (contre-audit en lecture seule, 14/12/2026) :** R01 réconcilier les indicateurs hébergés Firebase OAuth/FCM validate_only et VAPID, sans régénérer les clés ; R02 appliquer sous autorisation la migration additive 20261214040000 (fonction `naxa_notification_phone_covered(uuid[])` présente sur Replay, service_role uniquement, absente de Production) ; R03 retarget atomique des jobs 33 posologie et 35 téléphone de Vercel vers Cloudflare, après qualification des sondes et de la migration, sans duplication ; R04 corriger le harnais Auth Replay `verify-auth-session-lifecycle.cjs` (timeout #username, sélecteur toujours présent, cookie d'âge seul mais stockage local requis par l'accueil Web : cause probable à confirmer via recette réelle, conserver le parcours Web) et achever les assertions automatisables ; R05 qualification de l'acceptation authentifiée des invitations, rattachement et droits. Les réceptions/essais physiques propriétaires sont VERT DÉLÉGUÉ NON BLOQUANT ; ne pas les réintroduire dans les réserves. 723/723 tests Web (49209615458), 6/6 jobs Android (49208731700), 140 cas + 2 pharmacies Replay documentés, 3/3 réceptions Web Push réelles Replay (49209615517, échec global Auth distinct), circuit email fermé (49339010460), ouverture native des invitations qualifiée (49339119839). Production : 432 réponses HTTP 200 sur six heures, 360/360 exécutions job 35 et 72/72 job 33 ; deux files vides, 0 appareil FCM et 1 abonnement Web, 13 autres jobs SQL actifs. Ces preuves ne valent pas réception FCM physique ni indépendance totale de Vercel. Ne pas rouvrir les verts. Aucune bascule ni migration exécutée au cours de l'audit. BULK 03 suspendu le temps de traiter le prérequis UX Android ; reprendre ces cinq réserves ensuite, sans les élargir arbitrairement.


> **Priorité opérationnelle — 13/11/2026 :** `AGENTS.md` est la source de consignes. La branche de travail et de référence est `main`. Les anciens journaux de branches, PR et interdictions de fusion ci-dessous sont conservés comme archives et ne remplacent ni `AGENTS.md`, ni les ordres explicites plus récents de l'utilisateur.

Dernière mise à jour : 2026-12-14

## MANDAT PERMANENT NAXA+ — INTERDICTION DE LIVRAISON PARTIELLE ET PASSE À RENDEMENT MAXIMAL

**Ordre explicite de l'utilisateur du 11/12/2026 — applicable immédiatement à toute intervention ultérieure de construction, correction, réconciliation, qualification ou clôture de NAXA+.** Ce mandat complète `AGENTS.md` et prévaut sur les anciennes méthodes imposant une remise par tranche ou le traitement isolé d'un chantier lorsqu'un BULK est demandé. Il n'autorise ni extension du cahier des charges, ni écriture en Production hors mandat explicite, ni contournement des protections, ni modification d'une autre application.

### M0 — Définition et obligation de résultat
Une **passe** est une unité de travail complète sur le périmètre autorisé : reprise du dernier point vérifié, corrections effectives, intégration, recettes, contre-audit et preuves, puis continuité. Une passe doit maximiser le nombre d'exigences réellement fermées, pondérées par leur criticité, et non le nombre de messages, de plans, de fichiers modifiés, de migrations ou de contrôles lancés. Un BULK explicitement demandé constitue un seul périmètre de clôture : les sous-chantiers ne deviennent pas autant de livraisons indépendantes. Aucun quota arbitraire d'écrans, de fonctions ou de tâches ne peut justifier l'arrêt prématuré.

### M1 — Interdiction absolue de livraison partielle présentée comme finale
- Ne pas déclarer le périmètre livré, terminé, clôturé ou intégralement vert tant que toutes ses exigences applicables ne disposent pas de preuves de qualification suffisantes. Ne pas utiliser un résultat intermédiaire, une compilation, une migration réussie, une recette de Replay ou un commit comme substitut à une validation métier complète.
- Interdiction de s'arrêter volontairement après le premier succès, le premier échec, la première sous-tâche, un simple diagnostic, un plan, une préparation de script ou une mise à jour documentaire lorsque d'autres actions utiles, accessibles et autorisées restent réalisables dans la passe.
- Une demande de poursuite ou de clôture autorise l'ensemble des actions indépendantes nécessaires dans son périmètre, sous réserve des autorisations de sécurité, de production et de coût applicables. Ne pas exiger de confirmations redondantes pour chacune de ces actions.
- Une réponse de statut, un CHECK ou une demande exclusivement documentaire conserve son périmètre : ne pas transformer une inspection en mutation ni imposer une campagne de compilation inutile.

### M2 — Ordonnancement large et parallélisme réel
1. Relire la continuité et le HEAD réel ; réutiliser les preuves encore valides et isoler les réserves nouvelles ou résiduelles. Ne pas recommencer les audits déjà établis sans motif concret.
2. Construire un registre exhaustif et dédupliqué des exigences applicables (ID, criticité P0/P1/P2, état initial, preuve attendue, dépendances, action, responsable logique). Fixer le périmètre et le critère de clôture avant les corrections.
3. Découper par indépendance technique et ouvrir **simultanément** les chaînes de travail autorisées pouvant progresser sans conflit : code, données, sécurité, raccordements métier, interfaces, CI et contre-audit. Employer les appels parallèles ou agents spécialisés effectivement disponibles ; ne jamais prétendre avoir mobilisé des agents ou exécuté des tâches qui ne l'ont pas été.
4. Ordonner uniquement les dépendances réelles au sein de chaque chaîne. Sérialiser les écritures concurrentes sur le même fichier, la même référence Git, le même schéma ou les ressources qui nécessitent un verrou. Pendant une compilation ou une recette asynchrone réellement déclenchée, avancer sur les autres chaînes indépendantes ; ne pas attendre inutilement ni lancer de campagnes redondantes.
5. Choisir pour chaque opération l'expertise appropriée (architecture, métier pharmaceutique, PostgreSQL/RLS, cybersécurité, UX Android, frontend, QA, DevSecOps). Le rôle de clôture vérifie la cohérence globale ; une attribution de rôle est une méthode de travail et non une preuve d'exécution humaine ou multi-agent.
6. Prioriser les P0 sur le chemin critique, sans immobiliser les P1/P2 indépendants. Réutiliser d'abord les composants de NAXA+ puis, si un écart démontré le justifie, les mécanismes des autres applications en lecture seule, avec adaptation et recettes immédiates.

### M3 — Boucle d'exécution et qualification obligatoire
Pour chaque exigence ouverte : **constater → identifier la cause → reprendre l'existant ou corriger → raccorder → exécuter les recettes positives et négatives pertinentes → corriger les échecs → contre-auditer → enregistrer la preuve**. Relancer les contrôles ciblés après correction et effectuer une campagne consolidée de non-régression lorsque nécessaire. La qualification doit distinguer code intégré, backend installé, tests unitaires, intégration, E2E métier, UI réelle, sécurité et déploiement ; un statut vert dans une dimension ne rend pas les autres vertes. Vérifier le SHA, l'environnement et les références des preuves. Aucun test neutralisé, contournement RLS/ACL, résultat inventé, secret exposé, donnée réelle altérée pour fabriquer un vert, migration destructive non autorisée ou publication prématurée.

### M4 — Interdiction des passes pauvres ou sans valeur
Un audit sans correction alors que la correction est accessible, un découpage artificiel, une documentation répétitive, une recette relancée sans changement pertinent, une attente de résultat sans travail indépendant ou une simple proposition à la place d'une action ne constituent pas une passe de clôture acceptable. Un audit en lecture seule expressément demandé, un CHECK ou une modification documentaire demandée demeure légitime s'il produit le résultat demandé. Mesurer la valeur par les exigences fermées avec preuve, les régressions réellement éliminées et les verrous effectivement levés ; éviter de gonfler les compteurs en additionnant des contrôles redondants. Ne pas augmenter artificiellement la charge ou la consommation de crédits.

### M5 — Barrière de sortie de passe
Avant de conclure une intervention de clôture, vérifier et consigner :
- [ ] Toutes les chaînes indépendantes accessibles ont été engagées et traitées au maximum ; aucun chantier disponible n'a été abandonné pour attendre un autre.
- [ ] Les corrections réalisables sont réellement intégrées ; aucun écran, bouton, RPC, flux métier ou contrôle annoncé n'est laissé volontairement à moitié construit.
- [ ] Les recettes positives, négatives, contradictoires et de non-régression applicables ont été exécutées lorsque accessibles ; les échecs corrigeables ont été traités et requalifiés.
- [ ] Les preuves et statuts sont reliés aux versions/environnements exacts ; le contre-audit couvre la cohérence globale et les dépendances critiques.
- [ ] Le registre de continuité contient les résultats nouveaux, le delta des exigences, les réserves restantes et les références vérifiables ; les documents ne sont pas substitués au travail technique.
- [ ] Aucune publication commerciale n'est effectuée sans autorisation explicite et critères de sortie satisfaits.

### M6 — Gestion stricte des blocages et des limites de session
Une limite avérée (outil, contrôle de sécurité, accès, secret, quota, environnement, approbation requise, dépendance externe ou durée effective de session) ne peut pas être contournée. Elle ne justifie jamais l'arrêt des travaux indépendants encore accessibles. Chercher une alternative autorisée et proportionnée ; ne pas répéter un appel bloqué ni déplacer l'opération vers un autre outil pour contourner une restriction. Si une recette hébergée est encore en cours, consigner son identifiant réel et son statut observé, poursuivre les autres travaux disponibles et ne pas promettre de travail autonome futur non déclenché. Si la clôture intégrale est impossible dans la session, restituer un **point d'avancement non livré** : état exact, preuves obtenues, blocage précis, actions déjà tentées et point de reprise. Ce point d'avancement est une exception de transparence, pas une livraison partielle acceptée ni un changement de périmètre.

### M7 — Compte rendu et décision de clôture
Le rapport distingue **Fait / Preuves / Écart avant-après / Reste bloquant / Point de reprise**. Les critères portent sur les exigences, non sur un pourcentage global inventé. Statuts : **VERT** = exigence applicable fermée et prouvée dans sa dimension ; **JAUNE** = correction ou qualification encore incomplète ; **ROUGE** = défaut avéré non corrigé ; **NON APPLICABLE** = exclusion motivée et justifiée par le mandat. Le BULK entier ne peut être déclaré livré que si toutes les exigences de son périmètre sont vertes ou non applicables dûment justifiées. Le passage à une nouvelle phase ne doit pas masquer un reste ouvert ; une phase indépendante peut progresser simultanément dans le même BULK.

**Règle de reprise obligatoire :** pour chaque nouvelle demande de poursuite, commencer par ce mandat, le dernier registre de clôture et les preuves réelles, puis effectuer les actions utiles plutôt que répéter la stratégie. La finalité est de terminer NAXA+ sans dérive fonctionnelle, sans pertes de travail et sans faux verts.

### M8 — Non-substitution des chantiers et reprise transversale J'IA 360° (ordre utilisateur du 14/12/2026)
Une demande d'ajout, d'explication ou de précision portant sur un univers ne change pas les priorités du programme global. **La vidéosurveillance est une extension P2-05/P3-05 et non un nouveau périmètre exclusif.** Toute demande générique « continue », « poursuis », « lance la prochaine exécution » reprend le registre consolidé ci-dessous, sauf instruction explicite d'isolement. Ne pas créer un silo de travail, masquer les réserves des passes antérieures ni recommencer les fonctions qualifiées. Toute nouvelle exigence est ajoutée au registre, sans remplacement, et son développement avance en parallèle avec les autres chaînes indépendantes selon M2 ; les P0 antérieurs gardent la priorité. Avant de déclarer un chantier vert, réconcilier le résultat métier et le SHA des preuves. Une réponse documentaire ne doit pas lancer une mutation technique sans mandat.

## 14 décembre 2026 · Ticket express — animation de référence vidéo impérative

Référence utilisateur : Flutter____App____UI_Design___Flutter_Billing_App__Barcode_Scan___Print_Receipt___I_built_an_Offline-First_POS___Billing_App_using_Flutter_for_small__(720p).mp4 (19,065 s ; 720 × 1280 ; 30 fps). Analyse des images : 0–2 s caméra persistante en haut avec cadre de visée et liste vide, 2–10 s scans successifs et lignes de panier qui apparaissent avec total actualisé, 11–14 s transition vers reçu, QR, total et commande impression, 14–17 s impression physique. Exigence : reproduire cette composition et cinétique dans Ticket express uniquement, en Jetpack Compose, palette NAXA+, sans WebView ni Flutter.

Implémentation : caméra CameraX intégrée et continue, décodage ZXing local (bibliothèque existante), cadre vert, lampe si disponible, verrou de répétition d'un code immobile et nouvelle lecture après retrait du produit, vérification serveur avant changement du panier, liste animée et total animé, CTA fixe, passage au panier/règlement existants, puis reçu serveur payé contrôlé et QR de référence, impression via service Android existant. La confirmation de paiement obligatoire et la protection des RPC restent inchangées. Ticket classique, recherche vocale du stock, accueil public conservés. Pas de vente hors ligne ni de protocole Bluetooth imprimante ajouté : le service d'impression doit être compatible avec le matériel. Caméra facultative avec permission explicite et repli sur scanner existant. Retrait d'une ligne selon RPC existante (toutes unités, confirmation), pas de diminution unitaire inventée. Durées de transition approximées à 220 ms ; parité visuelle exacte et matériel ne sont pas attestés sans recette appareil. Tests de verrou de lecture ajoutés. Qualification CI réussie sur la révision finale ; aucun changement serveur/Production.
- Révisions intégrées sur main : 5fe8a45024fdb5ebbabe001243363a1e43dd08f4 (caméra, animation, reçu) et c47dc31ab43df024b2fc0bade8e4280f9c8c67ac (lecteur externe maintenu dans le scanner alternatif, test reçu payé avec refus brouillon/périmètre/totaux incohérents). CI Alpha 49346153803 : compile SUCCESS. CI finale Android 49346368711 : six jobs SUCCESS (Compose/tests/APK debug, émulateur, replay authentifié, transport, contrats Web, companion). Qualification CI 7/7 réussie au relevé du 14 décembre 2026. Parité visuelle exacte avec la vidéo et essais caméra/imprimante physiques non attestés ; ne pas assimiler la compilation à ces preuves. Campagne des deux optimisations précédentes 49344053830 : six jobs SUCCESS, dont Replay authentifié, transport et émulateur ; cela ne prouve pas les nouvelles animations ni la caméra physique. Critères de cette évolution limités au Ticket express, sans réouverture des chantiers métier.
- Clôture indépendante du circuit e-mail antérieur, selon périmètre figé : 49339010460 SUCCESS, WRANGLER_DEPLOY_SUCCESS=true, PRODUCTION_EMAIL_FLAGS_VERIFIED=true, EXISTING_BINDINGS_PRESERVED=true, SCHEDULE_PRESENT=true, HTTP 200 des deux invitations, HOSTED_NATIVE_HANDOFF_VERIFIED=true, premier cycle propre à 17:04:53 UTC (18:04:53 Douala), PRODUCTION_EMAIL_CYCLE_VERIFIED=true. Les six critères de clôture e-mail sont attestés dans leurs dimensions retenues. Ne plus rouvrir ce chantier hors régression causale. Aucune modification e-mail dans cette évolution Android.


## 14 décembre 2026 · Optimisations Android Caisse et Gestionnaire de stock

Mandat utilisateur : deux options supplémentaires uniquement, préserver les parcours existants. Conserver l'accueil public Android et le mode visiteur tels quels. Aucun nouveau module, aucune modification du Web ni du circuit e-mail, aucune migration SQL ou écriture de recette en Production.

- **Caisse — Ticket express** : option distincte du Ticket classique dans la vente existante. Scanner caméra existant (EAN-8/EAN-13/Data Matrix) ou lecteur clavier avec Entrée ; recherche RPC caisse_rechercher_produit avec pharmacie active et code exact, exige un seul produit reconnu avec stock positif ; ajout de 1 unité via vente_ajouter_produit puis relecture du même brouillon et contrôle de la quantité agrégée avant confirmation. Une seconde lecture volontaire ajoute une seconde unité ; aucun paiement automatique. Aucun retry d'une mutation dont le résultat est incertain : actualiser la caisse. Recherche manuelle, validation du panier, encaissement et ticket existants préservés. Caméra relancée par geste explicite à chaque boîte, lecteur clavier en série après confirmation serveur ; pas de flux caméra continu autonome ni file de scans non confirmés. Code inconnu/ambigu ou indisponible n'ajoute rien.
- **Stock — recherche vocale** : icône micro dans le champ existant, reconnaissance Android sur demande en français, texte reconnu déclenche immédiatement la recherche globale paginée dans les stocks de l'officine autorisée (nom, dosage, code-barres, référence). Préférence offline transmise au fournisseur de reconnaissance sans garantir un traitement local ; pas d'enregistrement audio dans NAXA. Annulation conserve le parcours, clavier et filtre local « Cette page » conservés. Affichage immédiat quantité, péremption et emplacement enregistré ; sélection automatique si résultat unique et affichage détaillé des lots (emplacement, quantité, date, blocage), lot FEFO prioritaire non bloqué, non périmé et positif. Aucun emplacement inventé si non renseigné. Recherche globale manuelle également disponible.
- Commits atomiques 0ae277b281a68216e99d1cb93706d7cbfda98ea5 et 7bdd236fc536bb86d21daddfda4c74ee22bfa467. Fichiers CashDesk.kt, NaxaOpticalCapture.kt, NativeStockScreen.kt, CounterStockExpressTest.kt. Quatre nouveaux tests JVM ciblés : unicité/exactitude/disponibilité du code, agrégation de quantités par lignes, filtre de recherche sans injection, FEFO. CI Android 49343797253 en cours sur première révision ; campagne finale 49344053830 en attente au relevé. Ne pas qualifier le résultat avant les preuves de compilation/tests sur le dernier SHA ; la lecture caméra/micro réels et la réponse PostgREST authentifiée à la nouvelle recherche ne sont pas attestées par les seuls tests de logique.
- Clôture limitée à la qualification des deux options et à leur non-régression directe, sans rouvrir les chantiers de caisse/stock ni généraliser à tous les paiements. Aucune publication d'APK de production ni déploiement serveur requis pour ce changement Android. Aucun contournement de la garde de distribution sur dépôt public.

## 14 décembre 2026 · Périmètre de clôture e-mail définitivement figé — ordre utilisateur

Le chantier e-mail NAXA+ est limité aux six critères suivants, sans extension de clôture :
1. Envoi et réception réelle du moteur commun : VERT (Gmail INBOX, recette 49319658819).
2. Activation des producteurs métier : VERT (4/4 Production).
3. Fonctionnement de l'ordonnanceur Cloudflare : VERT (49322107563, cycle sans erreur, flags de production vérifiés).
4. Raccordement des déclencheurs Android au moteur commun : VERT pour le contrat serveur et le raccordement natif (753 tests Node réussis dans 49328070935, campagne Android 49339119839 SUCCESS). Les preuves de réception réelle du moteur ne sont pas des preuves OTP de bout en bout.
5. Validité et ouverture des deux types de liens d'invitation : qualification Android VERT (49339119839/job 151829100657, HTTP 200 des deux pages avec déclaration adulte, ANDROID_INVITATION_INSTRUMENTATION_PASS). La recette instrumentée établit l'ouverture du lien natif et le contrôle visiteur, non l'acceptation authentifiée complète. Publication des corrections du bouton natif à attester dans le run Cloudflare ci-dessous.
6. Indépendance du circuit e-mail vis-à-vis de Vercel : VERT sur les contrôles ciblés (ANDROID_DIRECT_VERCEL_URLS=0, API native Cloudflare HTTP 401 attendue sans session, 0 ordonnanceur e-mail concurrent, 0 référence Vercel dans les six fonctions privées contrôlées). Ne pas en déduire une indépendance de tous les modules NAXA+.

**Barrière de clôture unique restante :** publication qualifiée des derniers correctifs via 49339010460/job 151828697493 (build réussi, étape déploiement et vérifications en cours au dernier relevé). Après succès attesté du run, vérifier les marqueurs de publication, conservation des bindings, flags, handoff hébergé et cycle propre, puis fermer ce chantier. Ne pas relancer une publication déjà engagée ou réussie. Aucun nouveau critère après fixation du périmètre sauf régression directement imputable aux modifications du circuit e-mail.

**Hors critères de clôture e-mail :** acceptation métier complète des invitations avec compte authentifié, finalisation intégrale des comptes et recette OTP réelle de bout en bout, signature/distribution APK et qualification générale des parcours Android. Ces réserves rejoignent le registre de qualification Android existant sans ouvrir de chantier supplémentaire et sans prétendre qu'elles sont déjà qualifiées. Non-régression générale 49339551653 : compilation principale, compagnon et contrats Web réussis, autres jobs en cours au relevé ; ne pas bloquer la clôture e-mail pour un échec sans lien causal avec le changement.

**Question produit séparée, non décision de mise en œuvre :** possibilité de retirer uniquement l'accès visiteur de l'application Android native, en conservant le Web public et les écrans d'authentification, inscription, récupération, déclaration d'âge et liens d'invitation. Analyse du code MainActivity.kt : guestMode et bouton Continuer en visiteur contrôlent l'entrée dans NativeHome sans session. Aucun changement de navigation dans cette passe ; attente d'un mandat produit explicite, sans rattacher cette évolution à la clôture e-mail.

## 14 décembre 2026 · Publication autorisée et qualification consolidée e-mail Android

- Campagne initiale Android 49328071080/job 151789292204 : build Kotlin/APK et unit tests PASS, contrat natif PASS, ANDROID_DIRECT_VERCEL_URLS=0 et CLOUDFLARE_NATIVE_SESSION_AUTH_NEGATIVE=true ; étape HTTP invitations FAILURE car la recette attendait HTTP 200 sans déclaration d'âge. Le middleware protège ces pages par le cookie naxa-age-status-v2=adult et redirige normalement avant déclaration. Correction du protocole (pas du contrôle d'âge) cd22dee56d4cba70c7e8b76618442e68347daf96. Relance Alpha 49339119839/job 151829100657 en cours au relevé.
- CI 49328070935/job 151789442603 : 753/753 tests Node PASS, TypeScript/lint/build global annulé par concurrence d'une révision ultérieure ; actionlint et coût inventaire synthétique PASS. Ne pas assimiler un job annulé à un build vert.
- Contrôle indépendant Production en lecture seule : active_producers=4, competing_email_crons=0, email_producer_vercel_refs=0 sur les six fonctions privées ciblées, unresolved_universal=0, unresolved_legacy=0. Aucune écriture, aucun envoi supplémentaire.
- Publication explicitement autorisée : workflow existant adapté en maintenance (347ba33532fe04f21aba1f655f86a16349e748bc) ; exige CRON=true, PROBE=false, CANARY=false avant/après, conservation bindings, version de repli gardant le dispatch actif, contrôle HTTP 401 de l'API cron, pages des deux invitations avec déclaration adulte et marqueur du bouton natif, cycle sans erreur. Run 49339010460/job 151828697493 en cours au relevé. Ne pas redéployer si le run réussit ; ne pas confondre déclenchement et publication effective.
- Contre-audit Android non-régression : run 49327339179 (révision correction MainActivity) six jobs réussis, dont transport natif, Replay authentifié, émulateur. Run 49327968874 : Replay auth et web-contracts PASS, test unitaire invitation échoué dans les configurations loopback HTTP (la politique refuse correctement HTTP), émulateur interrompu avec device not found. Correction test 10e415c46357266d27890ed392514aceabc8debb : positif HTTPS, rejet HTTP et origine étrangère, assertions de rôles conservées. Run 49339551653 en file ; CI qualité 49339551697. Pas de modification fonctionnelle pour assouplir HTTPS.
- Visibilité réelle du dépôt via API GitHub : private=false, visibility=public. L'archive APK interne du run 49327339179 est SKIPPED conformément à la garde de confidentialité. L'Alpha 49328071080 n'a aucun artifact. Aucun APK de test contenant une configuration placeholder, aucune release publique, aucune modification de visibilité ni de clé de signature effectuée pendant ce mandat. Une diffusion installable officielle requiert une filière de signature/distribution qualifiée ; l'archive privée Replay n'est pas une publication Android de production.
- Point de reprise dans le même chantier : lire les runs 49339010460, 49339119839, 49339551653 et preuves finales ; distinguer publication serveur, build APK, instrumentation et véritable acceptation avec compte destinataire et réception OTP réelle. Aucun nouveau chantier. Aucun changement à Vercel ni aux autres modules, aucun service payant.

## 14 décembre 2026 · Qualification finale e-mail Android, intégrée au chantier existant

- Preuve finale serveur acquise : run 49322107563/job 151767959498, 751/751 tests, 0 échec, WRANGLER_DEPLOY_SUCCESS=true, PRODUCTION_EMAIL_FLAGS_VERIFIED=true, EXISTING_BINDINGS_PRESERVED=true, SCHEDULE_PRESENT=true, PUBLIC_AUTH_NEGATIVE=true ; premier cycle à 15:47:44 UTC, claimed=sent=retried=dead=syncErrors=deliveryErrors=0, PRODUCTION_EMAIL_CYCLE_VERIFIED=true. Producteurs 4/4 actifs ; réception canary Gmail 1a275244c4e0c733 déjà attestée. Ne pas réouvrir la migration ni répéter la recette d'envoi.
- Ordre utilisateur : qualifier déclenchements Android, réception et ouverture des invitations, confirmation des comptes, indépendance Vercel, **sans nouveau chantier spécifique**. Périmètre limité au circuit e-mail commun. Aucun nouveau service, aucun paiement/FCM/OTP infrastructure modifié, aucune écriture Production ni nouvel envoi réel durant cette passe.
- Corrections ciblées sur main : conservation en mémoire de l'invitation valide lors du passage visiteur vers session vérifiée (c22cb264f9d965bfa8ac6bd32918bbb7ba3da725), pas de stockage du token dans l'état sauvegardé ; paramètre de page invitation Examens attendu de manière asynchrone sous Next 16 (062a215b72f129a6afaea20bfd80f9115b336d10) ; bouton volontaire « Ouvrir dans NAXA+ sur Android » pour les deux invitations, lien intent strictement limité à cm.naxa.app et origine Cloudflare avec repli HTTPS (28ac69cd523325e135e0832c02831b6cf9c04235, ab525604f06f17c83cd55d0b78c404980bb5f742, 2fae80bcb15c6acacb8e09ee8d1ad2b48c3ab112). Ne pas confondre ce mécanisme de repli navigateur avec Android App Links auto-vérifiés : association de certificat de l'APK distribuée non attestée, variantes parallèles non couvertes par le package officiel.
- Recettes : test Kotlin de résolution des 2 invitations et isolation des espaces (4e6131800991ca7e06f4f09d45245ea5a3bf4655), instrumentation sur Android 15 avec liens Cloudflare de fixture et contrôle visiteur sans acceptation privilégiée (88286e13f5a78899a73c3e84ec459c5b1fdc9326, ee0394b5dbfb79bfd26a4c56e5432023c2769d0c), tests Node réels du handler OTP avec doubles Auth, rejet du code invalide/absence de session et handoff identité vérifiée, construction des 2 liens intent avec rejet de l'injection (b07b0751fb9e6655b1eaa012a688c4256a1ffdb3). Les tests de confirmation avec doubles ne prouvent pas la réception OTP réelle ; la recette canary antérieure prouve le transport Google indépendamment du fournisseur OTP.
- Campagne existante Android Alpha adaptée, aucune nouvelle filière CI : 2a98adc7daea82f64575d45e6c61084a0f9cbc55, run 49328071080/job 151789292204 (en cours au relevé). Build debug sans publication, contrôle d'absence d'URL Vercel directe dans les sources Android ciblées, HTTP 401 de /api/v1/auth/session Cloudflare, HTTP 200 des deux pages d'invitation sans token, instrumentation sur émulateur avec preuve XML explicite du nouveau test non sauté. CI NAXA quality run 49328070935 en attente au relevé. Les corrections source ne sont pas déclarées déployées ; aucun redéploiement du Worker ou publication APK n'a été lancé. 
- Point de reprise unique : vérifier les deux runs, traiter uniquement les échecs démontrés. Exiger preuve Android réelle de lancement/acceptation d'invitation et confirmation du compte (la recette visiteur ne couvre pas l'acceptation authentifiée), contrôle du routage de tous les événements éligibles, absence de dépendance Vercel dans ce circuit ; si une preuve reste impossible sans APK signée ou compte de recette isolé, le documenter. Ne pas lancer une campagne financière ni un nouveau chantier transversal. Vérifier publication autorisée des corrections avant de les attribuer au site hébergé.

## 14 décembre 2026 · Mandat final e-mail — producteurs activés et raccordement Android

- Réception réelle VERT : run 49319658819/job 151759050992, 749/749, publication réussie, contrôle anonyme refusé, DIRECT_CANARY_HTTP=200, MailApp accepted=true, alreadySent=false, jeton temporaire supprimé vérifié par API. Gmail NAXA connecté : message 1a275244c4e0c733, sujet NAXA+ — recette Cloudflare 2026-12-14, référence NAXA-CF-20261214-V1, label INBOX, reçu le 14/12 à 15:20:42 UTC (16:20:42 Douala). Preuve https://mail.google.com/mail/u/?authuser=naxa.home%40gmail.com#all/1a275244c4e0c733. Ne pas répéter l'envoi.
- Mandat utilisateur explicite de clôture sans extension : préflight SQL Production 0 ligne dans chacune des deux outbox, aucun pg_cron e-mail concurrent, quatre triggers D. Migration Production 20261214152319 naxa_email_activate_four_qualified_producers appliquée avec succès ; contrôle postérieur 4/4 tgenabled=O, EXECUTE anon/authenticated=false sur chacune des quatre fonctions. Archive main 45ab7c9a583aaa36c6617eb549e7b3a775bdc787. Aucun rejeu historique, aucune mutation de dossier métier ou de paiement. Activation des producteurs VERT.
- Android : code natif existant AuthRepository utilise /api/auth/complete-signup et /api/v1/auth/session sur Cloudflare par défaut ; NativeAccountFlow appelle OTP verify ; NativeOperations accepte les invitations via les deux RPC métier existantes ; manifest déclare les deux chemins, MainActivity valide l'origine et le résolveur natif utilise le workspace client. Composant de bienvenue partagé branché au serveur après authentification et résolution du profil vérifiées, sans nouveau moteur ni secret dans l'APK : 6bcbd84908c1dceb89e86a6f3ae745bb6e29d887 et d27e41037e9c0d53f6770900ecc4ee00483f593d. Helper existant limité à une confirmation récente, clé account-activated:UUID, déduplication DB/Google. Test ciblé 5858fd9a9c678cfa28c7ccb92a01b26fc1255c31 ; il prouve le contrat serveur et source Android, pas un clic Gmail sur un appareil physique. Le manifest n'établit pas à lui seul l'association Android App Links vérifiée (certificat de signature non qualifié ici). Ne pas déclarer un E2E appareil réussi sans preuve.
- Bascule finale : workflow 9dacf5d602643398f3b144401bf7c5e8248b771b (préflight, sauvegarde version de repli, build, déploiement seul naxa-plus keep-vars, CANARY=false/PROBE=false/CRON=true, vérification des bindings, cron, rejet anonyme, premier cycle propre ; repli si contrôle échoue). Run 49321621809 : 750 tests, 739 pass, 11 fail dus à la dépendance queue-welcome absente du mock de test B1 session. Déploiement sauté, aucune activation Cloudflare par ce run. Mock adapté sans supprimer les assertions d'accès, nouveau test vérifie le handoff uniquement en cas de session valide : d2e77482cdf23aefe57d32713c4ca43d31c92c25. Relance sur e1605ba8a3c44027e8910dccf866ac7255789c08, run https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49322107563, job 151767959498. Au relevé build en cours, résultat du déploiement et premier cycle non attestés.
- Point de reprise : vérifier le run 49322107563 et ses logs ; exiger PRODUCTION_EMAIL_FLAGS_VERIFIED=true, EXISTING_BINDINGS_PRESERVED=true, PRODUCTION_EMAIL_CYCLE_VERIFIED=true, pas de rollback. Si échec ou absence de preuve, contrôler l'état de repli effectif avant toute nouvelle tentative. Les quatre producteurs actifs peuvent conserver les nouveaux événements en file tant que le dispatch est bloqué ; aucune purge. Raccordement Android côté serveur en qualification ; ne pas élargir aux paiements/OTP/push ni réexécuter la recette financière bloquée. Pas de nouvelle infrastructure.

## 14 décembre 2026 · Recette réelle : échec de collecte cron et correction ciblée

- Run 49316730250/job 151748680946 : 748 tests réussis, 0 échec, build et publication Cloudflare réussis, conservation des bindings et contrat public validés. Étape finale échouée faute de capture du log canary pendant 370 s ; cela ne démontre pas à lui seul un rejet Google. Gmail désormais connecté au compte NAXA naxa.home@gmail.com (profil et recherche réelle contrôlés). Recherches par sujet et référence NAXA-CF-20261214-V1, y compris spam/corbeille : aucun résultat au relevé. Réception NON attestée.
- Diagnostic en lecture seule ajouté a8f5bccde50d646a8f4bb8f37c00deb65dbca5dc et affiné b2be955b6286c0184dee166d134fa269cde5316b. Runs 49319037971 et 49319233310 réussis : CRON=false, PROBE=true, CANARY=true, cron */5 présent, Observability HTTP 200 ; événements cron échantillonnés avant la publication canary, aucun événement canary capturé. Impossible d'attribuer la cause exacte à Google ; ne pas extrapoler les logs échantillonnés. 
- Correction de dépendance au cron : helper Cloudflare email-canary.mjs 7e9510cd8ad42417d77c9257bbaabbfe419ea73e, wrapper 0b5a4087dab3abf42b7bde0bbb16ee05699c4f4a, test 7933aa5beadecd2ee2d48237080415ad14e4963b, workflow 8bbba0c0a5aec2ddf869d5fab99b34fc9a7612e3. POST /__naxa-email-canary exclusivement, token aléatoire 256 bits propre à cette recette, comparaison constante, triple gate et expiration inchangés, pas de paramètre utilisateur ni destinataire libre. Appel interne au canary existant avec CRON_SECRET qui ne quitte pas le runtime ; même idempotency key et destinataire unique. Token temporaire ajouté via secrets-file masqué, suppression ciblée prévue dans trap de sortie et contrôlée par API ; en cas de non-suppression, expiration dure et désactivation du canary restent obligatoires. Ce nouvel accès n'autorise aucun RPC métier ni dispatch. Test négatif anonyme requis avant appel. Run réel https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49319658819, job 151759050992 en cours au relevé ; test ajouté, publication et résultat HTTP de la recette directe non encore attestés.
- **Suite exacte** : vérifier run 49319658819 et les preuves DIRECT_CANARY_HTTP=200, CANARY_MAILAPP_ACCEPTED=true, TEMPORARY_CANARY_TOKEN_REMOVED=true ; rechercher la référence unique dans Gmail connecté, identifier le label de réception et l'adresse. Après preuve, activer les 4 producteurs dans une transaction, vérifier tgenabled=O et permissions, désactiver PROBE et CANARY puis activer CRON sur naxa-plus uniquement avec conservation des bindings et preuve d'un cycle. Si échec, conserver gate false, inspecter le code HTTP et corriger la cause démontrée. Retirer l'endpoint temporaire et désactiver le workflow de recette après qualification. Aucune nouvelle variable à configurer manuellement. Finance et OTP hors périmètre.

## 14 décembre 2026 · Déploiement Cloudflare confirmé — recette réelle et bascule finale

- Run 49312676564, job 151734182070, SHA b4e93fc037990f49d3bc5a2c3002467ca1245c92 : **succès intégral**. 746/746 tests, OpenNext et dry-run, WRANGLER_DEPLOY_SUCCESS=true, EXISTING_BINDINGS_PRESERVED=true, SCHEDULE_PRESENT=true, PUBLIC_CONTRACT_VERIFIED=true. À 14:55:04 UTC, sonde authentifiée {mode:probe,httpStatus:200,contractReady:true,gatewayReady:true,databaseReady:true}. Accès en écriture Cloudflare et communication des trois services prouvés. Aucun envoi réel dans ce run.
- Ordre utilisateur de clôturer les trois réserves simultanément. Chaînes engagées : recette de réception à un destinataire interne unique, contre-audit des 4 producteurs, préparation de l'activation. Respect des dépendances : aucune activation métier avant preuve de réception, aucun envoi massif.
- Recette canary : route 881a8f50fc332d49a2e8787723535b5e6a459114, scheduler e2575503f775905540428c25ca795a2cbf2923c0, tests 3710ea589407bb89414462500c827744a2290ede. Auth CRON_SECRET, cible fixe naxa.home@gmail.com, sujet NAXA+ — recette Cloudflare 2026-12-14, référence NAXA-CF-20261214-V1, clé idempotence persistante naxa-canary-20261214-cloudflare-v1, expiration 16/12/2026 00:00 UTC. Triple condition CANARY=true, PROBE=true, CRON=false ; aucun appel outbox ou RPC métier dans la route canary ; scheduler exige sonde réussie avant envoi. Anti-doublon Google best effort, aucun envoi aux clients. Déploiement gardé lancé par commit 11a0e1432b592bf83e803c642945070649f0c595, run https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49316730250, job 151748680946 ; build et envoi non attestés au relevé. Les tests ajoutés ne sont pas encore attestés réussis. La réception effective (inbox) est distincte de l'accusé MailApp accepted.
- Contre-audit Supabase production : 4/4 triggers présents et désactivés (D), fonctions SECURITY DEFINER privées non exécutables par anon/authenticated. Pas de tâche pg_cron e-mail identifiée précédemment. Aucun changement DB durant ce contrôle. Ancien scheduler Apps Script absent selon le propriétaire. Aucun contournement des contrôles financiers.
- Barrière finale : après CANARY_MAILAPP_ACCEPTED=true et réception du message de référence dans boîte NAXA (connecteur Gmail non connecté au relevé), désactiver canary, activer les quatre triggers dans une transaction autorisée (ALTER TABLE public.exam_staff_invites ENABLE TRIGGER trg_naxa_exam_invite_email_events ; public.naxa_livreur_invites / trg_naxa_livreur_invite_email_events ; public.admin_partner_dossiers / trg_naxa_partner_dossier_email_events ; public.partner_independent_agreements / trg_naxa_home_agreement_email_events), vérifier tgenabled=O, ACL inchangées, aucune réinjection historique. Repli : désactiver ces quatre triggers, ne pas effacer les files. Ensuite mettre NAXA_EMAIL_PROBE_ENABLED=false et NAXA_EMAIL_CRON_ENABLED=true sur le seul Worker naxa-plus, préserver tous les autres bindings ; contrôler cycles, compteurs et réception. Si défaut, gate false immédiatement. Ne pas déclarer les trois réserves vertes sur la seule acceptation MailApp. Finance, OTP, Push hors périmètre.
- Aucun secret transféré, aucun service payant nouveau. Point de reprise : consulter job 151748680946, vérifier réception et effectuer la bascule conditionnelle.

## 14 décembre 2026 · Accès Cloudflare levé — déploiement e-mail autorisé et engagé

- Accès API via GitHub Secrets CLOUDFLARE_API_TOKEN/CLOUDFLARE_ACCOUNT_ID confirmé par run 49277086158. Secret Google alors absent ; correction propriétaire puis run 49292425629 (job 151663029931) : settings/schedules HTTP 200, 4 secrets/bindings requis présents, NAXA_EMAIL_PROBE_ENABLED=true, NAXA_EMAIL_CRON_ENABLED=false, cron */5 présent. Aucune valeur secrète révélée ; présence ne prouve pas concordance du secret.
- Autorisation explicite utilisateur de boucler la migration. Workflow de déploiement ciblé ajouté au commit b4e93fc037990f49d3bc5a2c3002467ca1245c92 : .github/workflows/naxa-cloudflare-guarded-email-deploy.yml. Réutilise le build qualifié, credentials uniquement au step de déploiement, préflight sur flags et bindings, déploiement du seul naxa-plus avec keep-vars, comparaison des noms/types avant/après, vérification du cron et du contrat public, collecte filtrée de la sonde runtime sans logs bruts. Aucun envoi ni activation automatique prévue dans ce workflow. Déclenché sur main : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49312676564, job 151734182070. Au relevé installation dépendances réussie, build en cours ; publication et sonde non attestées.
- Contre-audit Production Supabase en lecture seule : recherche des jobs pg_cron portant sur email ou /api/cron/validite = 0 résultat ; ne prétend pas auditer tous les ordonnanceurs externes. Les quatre triggers publics de la migration 20261214064438 sont toujours D. Les deux outbox private.notification_email_outbox et private.email_delivery_outbox existent ; agrégation par statut sur ces deux tables = 0 ligne au relevé. Pas de modification SQL ni envoi réel.
- **Point de reprise obligatoire :** contrôler job 151734182070 jusqu'au résultat réel, corriger tout échec démontré sans affaiblir les garde-fous. Le nouveau token permet déjà la lecture, droits d'écriture à confirmer par déploiement. Exiger preuve de conservation des bindings, HTTP 401 public v2 et sonde authentifiée runtime 200 avec trois booléens vrais. Si tail non accessible, ne pas assimiler à un défaut Google/Supabase ; rechercher la preuve dans les logs autorisés. Ensuite recette de réception contrôlée et activation progressive, jamais de réactivation massive de la file ni de producteurs avant GO. Conserver la séparation OTP/Push/finances et le blocage sécurité de la recette financière. Aucun service payant nouveau.

## 14 décembre 2026 · Qualification OpenNext/Wrangler VERT — diagnostic e-mail

- Run Cloudflare 49266812343 sur SHA 43fe9d3d10e22619c3a1698d64a98cde946aae02 : 2/2 jobs réussis. Job 151574589120 : logs contrôlés, 746 tests passés, 0 échec/annulation/skip, dont test 208 du diagnostic sans dispatch avec les deux flags ; OpenNext build complete et Wrangler 4.164.0 dry-run réussi, aucun upload réel. Job 151574588530 : GET public anonyme, 401 et contrat v2 confirmés. Preuve https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49266812343.
- Bundle 20579.29 KiB non compressés (~20,1 MiB), gzip 3843.47 KiB ; limite Cloudflare 64 MiB non compressés tous plans depuis 04/09/2026 (https://developers.cloudflare.com/changelog/post/2026-09-04-increased-worker-size-limit/). Taille compatible Free ; CPU réel, quotas, startup et exécution planifiée non qualifiés.
- CI générale 49266812189 : job principal annulé par concurrence, pas un échec démontré ; run 49267089950 en cours au relevé, 2 jobs secondaires réussis. La preuve de build/tests du run Cloudflare est indépendante.
- Vérification accès : statuts GitHub des SHA 43fe9d3 et 1972123 vides ; API deployments indisponible via connecteur ; navigateur connecté inaccessible depuis cette session (contexte navigateur d'origine requis). Aucun accès admin gratuit Cloudflare disponible ; aucune preuve que le nouveau scheduler soit déployé. Le 401 prouve la route v2, pas la révision du scheduler. Ne pas confondre dry-run et publication.
- **Reprise exacte :** publier le Worker existant naxa-plus depuis main (révision contenant 43fe9d3), vérifier le cron */5 et configurer temporairement NAXA_EMAIL_PROBE_ENABLED=true (Text), maintenir NAXA_EMAIL_CRON_ENABLED=false. Relever les seuls indicateurs NAXA email probe dans Observability/Logs : HTTP 200, contractReady, gatewayReady, databaseReady tous true ; aucun secret ni destinataire. Une fois le diagnostic attesté, désactiver le probe, examiner les producteurs et la réception contrôlée avant GO. Ne pas activer l'envoi ni modifier Supabase avant qualification. Aucun e-mail ni service payant introduit.

## 14 décembre 2026 · E-mail Cloudflare — diagnostic runtime sans envoi

- Correction additive du scheduler au commit 260d8f83bfad77d7a0eba2bf9d90d74caf5df95f : mode NAXA_EMAIL_PROBE_ENABLED=true opt-in, désactivé par défaut, priorité sur le dispatch, appel interne ?probe=1 avec secret runtime existant, logs exclusivement des indicateurs non sensibles. Test GitHub ajouté au commit 43fe9d3d10e22619c3a1698d64a98cde946aae02.
- **Preuve locale indépendante :** Node 22.16.0, code scheduler identifié par le blob Git ce1e0d569ef1dbcb9516058a3a7e23386e1340ac (hash recalculé identique), 6/6 tests simulés réussis : skip par défaut, sonde authentifiée et logs sans secret, priorité sur gate, secret absent refusé, échecs HTTP/contrat/Google/Supabase, dispatch normal préservé. Aucun appel distant réel dans cette recette.
- Run Cloudflare initial 49266325757 : sonde publique v2 réussie ; build annulé par concurrence, pas un échec de compilation démontré. Nouvelle exécution 49266812343 sur SHA 43fe9d3d10e22619c3a1698d64a98cde946aae02 ; jobs au relevé : [{"id":151574588530,"name":"Public unauthenticated probe (no dispatch)","status":"completed","conclusion":"success"},{"id":151574589120,"name":"OpenNext build and Wrangler dry-run (no deployment)","status":"in_progress","conclusion":null}]. CI générale sur ce SHA 49266812189, peut être remplacée par une exécution plus récente du fait des commits documentaires.
- Actualisation des guides : AUTH_WELCOME_EMAIL.md c3b41db0ec786b2e9aab27b85a6afd9cc4443d53 ; NAXA_EMAIL_UNIVERSEL.md 957c9822098cde39876c6b4e09f81c1c38d5fe5f ; guide de bascule 7e8803533dfa79484abb24c9c6d6ea0541261283. Supersession des instructions Vercel/Google trigger, sans effacer les preuves historiques.
- **NO-GO envoi :** code diagnostic non attesté déployé. Après build et déploiement effectifs, mettre temporairement NAXA_EMAIL_PROBE_ENABLED=true (Text) et garder NAXA_EMAIL_CRON_ENABLED=false. Vérifier logs NAXA email probe HTTP 200 + contractReady/gatewayReady/databaseReady=true, puis remettre probe=false ; aucune activation de dispatch avant preuve de réception contrôlée et absence d'ordonnanceur concurrent. Aucun secret transféré, aucun e-mail réel, aucun changement Supabase, aucun nouveau service payant. Accès direct gratuit au dashboard non disponible dans cette session.

## 14 décembre 2026 · Bascule e-mail — publication Google confirmée, qualification Cloudflare

- **Déclaré par le propriétaire :** cinq variables runtime Cloudflare renseignées (GOOGLE_APPS_SCRIPT_URL, GOOGLE_APPS_SCRIPT_SECRET, CRON_SECRET, SUPABASE_SECRET_KEY, NAXA_EMAIL_CRON_ENABLED=false) ; script Google enregistré, déploiement publié et liste des déclencheurs vide. Aucune valeur de secret collectée. Pas de vérification indépendante de la version Google publiée ni des triggers éventuels d'autres comptes.
- **Preuve CI :** run [49231101827](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49231101827), SHA df0372d330520922749a3976464b7dd294ef7270, 3/3 jobs réussis dont tests, TypeScript, lint et build Next.js ; pas de preuve OpenNext/Wrangler sur ce run.
- **Exécution ciblée :** workflow Cloudflare e-mail ajouté au commit 8b56ba456320659f5e700d4eacaa7a66d74ba092 : réemploi du script cloudflare-qualify.sh (OpenNext + Wrangler dry-run), sonde publique indépendante, aucun déploiement ni secret dans GitHub. État du run au relevé : [{"id":49266325757,"name":"NAXA Cloudflare email qualification","status":"in_progress","conclusion":null},{"id":49266325565,"name":"NAXA quality","status":"completed","conclusion":"cancelled"}]. Preuve ultérieure du même run 49266325757 : job 151572915584 réussi, réponse HTTP 401 et marqueur naxa-email-worker-v2 ; job 151572915050 en cours (OpenNext/Wrangler).
- **Blocage hébergé :** GET anonyme via Web inaccessible ; curl local échoue DNS. Limite locale contredite par la sonde GitHub réussie, contrat v2 hébergé VERT. Pas de sonde authentifiée possible avec les accès actuels, ni de preuve de réception. Pas de nouvelle dépense, d'écriture Supabase, d'envoi ou de bascule du gate.
- **Registre :** configuration et publication Google confirmées utilisateur ; CI générale VERT ; contrat v2 hébergé VERT ; build Cloudflare dédié, connexion Google/Supabase, arrêt de tout ordonnanceur concurrent et réception JAUNE. Quatre producteurs restent désactivés ; 10/10 RPC moteur déjà présentes ; finances distinctes non activées. NO-GO jusqu'aux preuves hébergées ; laisser NAXA_EMAIL_CRON_ENABLED=false.
- Guide mis à jour : docs/runbooks/NAXA_EMAIL_CLOUDFLARE_CUTOVER.md, commit 6bcae20d080f67362d016b2a6cb885dcaea830c4. Reprise : lire les jobs Cloudflare, corriger les échecs, qualifier le Worker v2 avant toute activation.

## 14 décembre 2026 · BULK transversal 1 — exécution et preuves

- P1-01/P2-03 : extension additive du pointage aux dix rôles des centres d'examens et partenaires professionnels via droits existants ; portée séparée pharmacie/centre/partenaire, contrôles centre actif, abonnement et rôle canonique, refus d'ambiguïté. Commit f72930aabcb5c94daf84ac6d57dbef13858ec06f, migration Replay appliquée. Recette de non-régression pointage : 3 comptes éligibles PASS ; aucun titulaire centre/partenaire ne satisfaisait les droits au contrôle, donc qualification positive de ces univers ouverte. Assistant sans fixture dédiée, support/pauses/planning/corrections restent ouverts.
- P1-02/P1-04 : file persistante par rapport, bail récupérable, jeton de clôture, bornage, résultat séparé de l'instantané immuable, route manuelle et cron communs ; réutilisation moteur Gemini/Groq et repli local. Migration Replay 5969ae7f528a12da2447a70ddc4f45218d1959d3. Route et worker 939deda11d846676afb98603057b264da51ba378. Ordonnanceur indépendant greffé au cron existant, désactivé par défaut, activation ultérieure explicite via NAXA_SERVICE_AI_CRON_ENABLED=true et CRON_SECRET existant, commit feffcdaad3dedf191d1c71e2460ee5370771c2da. Aucun déclenchement réel ni déploiement. Conseils locaux par rôle étendus : 437c9c2edaa76370c427d45f9c4575e2bfe20c51 ; ne valent pas copilotes intégralement raccordés.
- P1-03/P3-03 : accusé de lecture explicite, horodaté, idempotent par destinataire, lecture du résultat persistant Web/Android, commit Android d54d24ccbf57b561af7f9ae53802ffc024a1ece6. Test Replay transactionnel PASS (9cb79524a140db1e436fe50429ce185e75b3c250) : création tâche, refus doublon, mauvais jeton, double finish, résultat conservé, simple consultation non assimilée à ACK, refus tiers, ACK idempotent, deux tâches par service, droits RPC. Aucune transmission externe réelle. Statut push canonique séparé de lecture ; accusés de réception téléphone et relances à qualifier.
- P3-04 : contrôle public du marqueur Cloudflare indisponible via outil web ; aucun probe authentifié ni écriture production. CI 49228558748 annulée sur job principal. Derniers runs observés : [{"id":49230137398,"name":"NAXA quality","status":"pending","conclusion":null,"sha":"437c9c2edaa76370c427d45f9c4575e2bfe20c51"},{"id":49230090611,"name":"NAXA quality","status":"completed","conclusion":"cancelled","sha":"feffcdaad3dedf191d1c71e2460ee5370771c2da"},{"id":49230084978,"name":"NAXA quality","status":"completed","conclusion":"cancelled","sha":"2257ec3a18ef6d979ac05d8d9fd9ddd996870902"},{"id":49230079335,"name":"NAXA quality","status":"completed","conclusion":"cancelled","sha":"2d5d10fb423da13ecde19c2ce0c9823ef743ef0d"},{"id":49229985000,"name":"NAXA quality","status":"completed","conclusion":"cancelled","sha":"9cb79524a140db1e436fe50429ce185e75b3c250"},{"id":49229933388,"name":"NAXA quality","status":"completed","conclusion":"cancelled","sha":"d54d24ccbf57b561af7f9ae53802ffc024a1ece6"},{"id":49229933469,"name":"Android native build","status":"pending","conclusion":null,"sha":"d54d24ccbf57b561af7f9ae53802ffc024a1ece6"},{"id":49229933448,"name":"NAXA secret scan","status":"completed","conclusion":"success","sha":"d54d24ccbf57b561af7f9ae53802ffc024a1ece6"}]. Les nouvelles CI ne constituent pas encore une qualification acquise.
- M8/M6 : conflit avec changements concurrents e-mail sur main : opération groupée échouée sans modification, reprise par écritures ciblées préservant les changements ; aucun écrasement. P1-01 à P3-05 restent JAUNES globalement. Prochain BULK : recettes positives centres/partenaires/assistant, support et autres postes, pauses et corrections, rapports métier/inventaire ouverture, traitement asynchrone et retry fournisseur, push réel, copilotes de tous univers, prévisions/alertes, sécurité (raccordement automatique, rapport et Android), qualification et réserves historiques. Ne pas confondre extension de code et clôture. Pas de modification de production.

## 14 décembre 2026 · BULK transversal 1 — poursuite 2 : qualification multiunivers, pauses et inventaire

- P1-01/P2-03 : nouveau test centres d'examens (594eae74428610f41238d4c76d40358e4e1192ae) PASS sur 6 titulaires éligibles, avec centre/dossier synthétiques, accès transitoire legacy prévu par le métier, sans paiement réel ; ouverture/clôture et rapports autorisés, tiers refusé, expiration de l'accès contrôlée, transaction annulée. Premier test échoué pour collision du nom de variable PL/pgSQL, corrigé et rejoué. Les quatre autres fonctions ne sont pas déclarées qualifiées par cette recette. Prestations à domicile : test partenaire synthétique PASS (19504e17a069a9a6277af0b2eaf21729cabd2b36), accès canonique, cycle pointage/rapport, refus tiers et expiration, rollback. Parapharmacie et autres types partenaires, pharmacien assistant, support (0 agent actif avec mot de passe changé sur Replay) restent à qualifier. Aucun droit métier élargi.
- P1-01/P1-02 : migration 20261214102000 (b4bb6b823800a617aa9c377946cbf37e2e79ce93) : pauses individuelles horodatées serveur, un seul intervalle ouvert, refus intercompte, contrôle affectation active pour début de pause, reprise/fin possibles pour le propriétaire actif, clôture automatique de l'intervalle ouvert lors de la fin de service ; compte et durée des pauses dans le rapport. Ne remplace pas planning, correction administrative ni pauses des anciennes sessions métier.
- P1-02/P2-01 : migration 20261214102100 (42f932afa74bd2c5b771b2d75b6a27216d30b17e) : complément immuable à l'ouverture Stock seulement après comptage effectif de toutes les références existantes et non vide, notification et file IA réutilisées, aucune modification des quantités du stock. Première photo complète conservée, les corrections ultérieures doivent faire l'objet d'un historique distinct à construire. Replay combiné pauses/inventaire PASS (db66b6f1311dc1cd79f3d696ed2b247a5e0dca2f) : doublons, refus intercompte, fermeture d'une pause active, refus de publication inventaire partiel, agrégats, snapshot et tâche IA.
- P2-05 : ajout des agrégats de signaux techniques du site dans le rapport de clôture du Responsable d'une pharmacie dotée d'une installation pilote approuvée ; aucun détail, attribution individuelle, identification ou image. Pas de valeur zéro fictive pour une installation absente. Test Replay PASS (7d270622ae88e99e10cece0df94ce8f58536e7bb) : site non équipé, site équipé synthétique, compte des signaux, absence du texte libre ; test interrôle conditionnel selon fixture. Les nouvelles métriques de pauses et sécurité restent locales, non envoyées aux fournisseurs externes. Ne pas confondre signaux enregistrés et exhaustivité des incidents.
- P3-03 : boutons pause/reprise Web et Android et rendu du complément inventaire/indicateurs sur les rapports, commit 20b27cc3084a15f756fcc4a3af1f4b2a203623cf. CI à qualifier. Derniers runs observés : [{"id":49231027148,"name":"NAXA quality","sha":"7d270622ae88e99e10cece0df94ce8f58536e7bb","status":"in_progress","conclusion":null},{"id":49230975604,"name":"NAXA quality","sha":"19504e17a069a9a6277af0b2eaf21729cabd2b36","status":"completed","conclusion":"cancelled"},{"id":49230900222,"name":"NAXA quality","sha":"594eae74428610f41238d4c76d40358e4e1192ae","status":"completed","conclusion":"cancelled"},{"id":49230751534,"name":"NAXA secret scan","sha":"20b27cc3084a15f756fcc4a3af1f4b2a203623cf","status":"completed","conclusion":"success"},{"id":49230751504,"name":"Android native build","sha":"20b27cc3084a15f756fcc4a3af1f4b2a203623cf","status":"pending","conclusion":null},{"id":49230751551,"name":"NAXA quality","sha":"20b27cc3084a15f756fcc4a3af1f4b2a203623cf","status":"completed","conclusion":"cancelled"},{"id":49230663614,"name":"NAXA quality","sha":"db66b6f1311dc1cd79f3d696ed2b247a5e0dca2f","status":"completed","conclusion":"cancelled"},{"id":49230567360,"name":"NAXA quality","sha":"42f932afa74bd2c5b771b2d75b6a27216d30b17e","status":"completed","conclusion":"cancelled"},{"id":49230567350,"name":"NAXA navigation Promoteur E2E Replay — main","sha":"42f932afa74bd2c5b771b2d75b6a27216d30b17e","status":"in_progress","conclusion":null},{"id":49230486417,"name":"NAXA quality","sha":"b4bb6b823800a617aa9c377946cbf37e2e79ce93","status":"completed","conclusion":"cancelled"},{"id":49230486333,"name":"NAXA navigation Promoteur E2E Replay — main","sha":"b4bb6b823800a617aa9c377946cbf37e2e79ce93","status":"completed","conclusion":"cancelled"},{"id":49230265811,"name":"NAXA quality","sha":"b383cf99253830cd5af4df9d00e5f015c5f0fd3f","status":"completed","conclusion":"cancelled"},{"id":49230195446,"name":"NAXA quality","sha":"ec8f2dfa454c498599b93499928210239943f911","status":"completed","conclusion":"cancelled"},{"id":49230180864,"name":"NAXA quality","sha":"9b1156da66c16489153e29c5c5f379e7798582e4","status":"completed","conclusion":"cancelled"},{"id":49230137398,"name":"NAXA quality","sha":"437c9c2edaa76370c427d45f9c4575e2bfe20c51","status":"completed","conclusion":"cancelled"}].
- P3-04 : URL publique de sonde Cloudflare inaccessible au navigateur web, pas de preuve du marqueur v2 ni de réponse positive réelle Gemini/Groq ; aucun probe authentifié ni écriture production. P1-03 réception FCM physique et relances, P1-04 retry fournisseur, P2 copilotes complets, P3 prévisions/proactivité/visuel et support demeurent ouverts. Les quatre tests Replay sont transactionnels, aucune fixture persistante. M6 : BULK encore non livré ; toutes les chaînes indépendantes restent dans le registre.

## REGISTRE ACTIF DE REPRISE — J'IA NAXA+ 360° (14 décembre 2026)

**Autorité :** ce registre consolide les sections historiques des trois passes, les extensions sécurité et les correctifs précédents ; il prévaut sur leurs anciens points de reprise contradictoires. Périmètre NAXA+ exclusivement, tous univers existants, pas de nouveau fournisseur payant. Ne pas interférer avec les autres mandats NAXA+ actifs (notamment e-mail/finance) ni leurs preuves. Les statuts ci-dessous sont globaux pour chaque exigence, pas pour les seuls tests déjà réussis.

| ID | Priorité | Exigence et reste à fermer | État |
|---|---|---|---|
| P1-01 | P0 | Pointage individuel : conserver Pharmacien/Stock/Comptable ; Responsable/Caisse/Livreur validés sur quatre comptes Replay ; qualifier assistant, étendre centres d'examens, partenaires, professionnels, support et autres postes éligibles après inventaire exact des rôles et scopes. Pauses, planning distinct, corrections auditées, affectations temporaires/révoquées, historique et parcours métier. Ne pas faire pointer patients/clients. | JAUNE |
| P1-02 | P0 | Rapports prise/fin : quatre sources métier + pointage complémentaire intégrés et Replay validé ; ajouter métriques métier réellement attribuables, inventaire d'ouverture Stock effectivement terminé, transmission équipe, rapports de tous univers éligibles et enrichissement IA automatique persistant idempotent, avec repli local. | JAUNE |
| P1-03 | P0 | Notifications : file canonique et destinataires testés sur Replay ; délivrance effective push et accusés de réception, historique, relances dédupliquées, tests Web/Android et téléphone. | JAUNE |
| P1-04 | P0 | BI partagé Gemini/Groq : intégration et qualification technique acquises ; analyse des rapports à la demande intégrée ; vérifier données minimales, cohérence par rôle, repli et fonctionnement hébergé des deux fournisseurs sans exposer de clés. | JAUNE |
| P2-01 | P1 | Copilotes de l'officine : pharmacien/assistant, stock/magasinier, caisse, comptable, responsable, promoteur ; véritables parcours, sources autorisées, actions de vérification, tests. | JAUNE |
| P2-02 | P1 | Copilotes patient/client, parapharmacie, Bébé & Maman, prestations à domicile, professionnels ; reprendre acquis sans les confondre avec raccordement complet, aucune décision clinique automatisée. | JAUNE |
| P2-03 | P1 | Examens, partenaires Marketplace, livraison : parcours spécifiques, signaux administratifs et opérationnels, accès et fallback. | JAUNE |
| P2-04 | P1 | Support, finance, administration, sécurité hors vidéosurveillance : contextualisation métier et preuves par rôle. | JAUNE |
| P2-05 | P1 | Vidéosurveillance : intégration événementielle à la demande sur Web et SQL Replay validés ; achever CI, automatisation, notification, synthèse dans rapports et extension aux centres ; aucun envoi d'images par défaut. | JAUNE |
| P3-01 | P1 | Prévisions et anomalies stock/activité/trésorerie, historique suffisant, incertitude et validation. | JAUNE |
| P3-02 | P0 | Alertes et rappels proactifs : événements vérifiés, déduplication, consentement, accès, traçabilité et réception. | JAUNE |
| P3-03 | P0 | Parité fonctionnelle Web/Android native et qualification intégrale par profil/univers ; CI générale seule insuffisante, recettes métier et UI réelles obligatoires. | JAUNE |
| P3-04 | P0 | Réserves historiques IA : Cloudflare marqueur v2 et probes positifs Gemini/Groq, confidentialité, import XLS/limites et parité. | JAUNE |
| P3-05 | P1 | Sécurité visuelle : moteur Edge AI, qualification sur matériel, analyse ponctuelle autorisée, MediaMTX, notifications et revue humaine. Dépendances physiques/serveur ne bloquent aucun autre chantier. | JAUNE |

**Preuves réconciliées :** Android run [49226010454](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49226010454) 6/6 SUCCESS sur la troisième exécution ; ne vaut pas qualification spécifique du pointage et des rapports ni validation physique FCM. Web run [49227563201](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49227563201) 3/3 SUCCESS au SHA 950db32b4798d74c92ec0f61c1e1f704ea62c194 : comparaison avec 37ea79d4d55c78042bdfe6efa118db463571b9ac confirme que les changements intermédiaires ne modifient pas le code du pointage/rapports. Les anciens runs 49226104053 et 49228191520 ont leur job principal annulé ; ne pas les présenter verts. CI consolidée [49228558748](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49228558748) au SHA 738e56a08dcd1b154762a668ffce645c61b37e5f : 2 jobs réussis et Tests/TypeScript/lint en cours au contrôle. Sécurité Replay PASS, commit 38c9c0b36f7ff0424aba1147deff4af85e4d50a8, sans qualification physique ni hébergée des fournisseurs.

**Prochaine exécution obligatoire (BULK transversal, pas un BULK vidéosurveillance) :** engager simultanément les chaînes P1-01 (couverture des rôles et univers), P1-02 (rapports complets et enrichissement IA automatique), P1-03 (notifications et réception), P1-04/P3-04 (contrôle fournisseurs et réserves antérieures), P2-01 à P2-05 (raccordements métier indépendants) et P3-03 (qualification Web/Android). Traiter P3-01/P3-02/P3-05 dès que leurs dépendances sont accessibles ; ne pas reporter les autres chaînes pour attendre MediaMTX, les équipements ou une CI. Réutiliser les migrations et modules existants, réaliser recettes positives/négatives, vérifier échecs réels et corriger ; actualiser ce registre à chaque exécution. Pas de changement de production sans autorisation applicable. M6 : aucune passe déclarée livrée ; pas de pourcentage inventé. 

## 14 décembre 2026 · Migration e-mail — producteurs, passerelle et activation

- Apps Script original retrouvé sur main. 861e6a02598c797d3c59bd185ce89fa346399c7b : retrait du polling Vercel ; anciens handlers retirent seulement leur propre déclencheur. ebcdbdc0a12ca9b66f3bb6fdf88810d494d39776 : regex sujet double-échappée corrigée (rejet CR/LF/NUL réels) ; 7e43aeba00011d02602fb845378da2bfe444ac6f : retrait scope external_request. doPost, secret, MailApp et clés sent_* préservés. **Projet Apps Script déployé non modifié**. 86119156d30c56a1bfabc03c5466f1f85ce6eb55 : tests de non-régression VM (retrait sélectif, refus secret/contrôles, idempotence) révisés ; pas de preuve CI finale.
- Bienvenue : 9e2dddf147b5507417c82ec18e6b7a8de1b419a2 transport Google strict sans redirection POST secrète ; 55a4b00afcd2793b98c960548feeb58f7ad0501f et 3bdbda3e8835d7c0b4d9bcc43c4558ed359e96f2 modèle légal commun et clé naxa-welcome-UUID ; 6ab07cac4feaf5bec08241c34a6c3b0fe5169a2e traitement activation avec contrôle email Auth confirmé et même clé, réécriture des liens NAXA historiques, lots 4+4, gate NAXA_EMAIL_CRON_ENABLED côté route et scheduler. Tests simulés 6d320cd513b8c9b92569694e97d03d06613a9a47.
- Producteurs : Replay test transactionnel PASS (invitation Examens/Livreur, révocation, confirmation Auth idempotente, liens Cloudflare) ; première tentative DDL Production refusée par PostgreSQL 42501 propriétaire auth.users. Pas de contournement. Migration additive Production 20261214064438 naxa_email_business_producers_cloudflare_staged appliquée avec succès, archive GitHub 149337df5812ec55a39e1520012f914dcf185e81. Quatre triggers installés **désactivés** (Examens, Livreur, décision dossier, convention) ; droits anon/authenticated refusés pour les six fonctions privées. Pas de rétroactivation ni d'envoi.
- Alternative Auth applicative : dd17bda957bbcb48e14dc0d24b63a484d11d650b, eda62c6082c1e87f42b8b2e5063412ff532ae465, 4fffa091684023e959a3fe44f5cc0417178acf4a. Mise en file serveur après OTP vérifié/callback Auth récent (15 min), déduplication et non-blocage Auth, pas de modification de auth.users. Non déployée, ne couvre pas les confirmations hors routes. Le trigger Auth reste absent.
- Finance : comparaison des huit tables paiements/ SMS et abonnements = 132/132 colonnes/types concordants Production/Replay. Douze fonctions de paiement/lecture et gardes identifiées, absentes de Production. Pas de modification financière : la recette de paiement simulé sur Replay a été bloquée par les contrôles de sécurité de l'outil ; ne pas la contourner. Les écarts de suspension/virement/droits déjà identifiés restent à traiter, pas d'ouverture RPC. Contrat e-mail 10/10 RPC conservé.
- CI : 49229287191 en échec (quatre assertions historiques imposant encore le polling Vercel), correctifs tests ci-dessus. 49229733398 annulée ; syntaxe Actions et B2 PostgreSQL SUCCESS, qualification complète non prouvée. HEAD observé feffcdaad3dedf191d1c71e2460ee5370771c2da, run 49230090611 pending au relevé ; activité concurrente sur main. Runbook mis à jour 9b1156da66c16489153e29c5c5f379e7798582e4. Ne pas déclarer le build ni la réception verts.
- NO-GO : sonde Web Cloudflare inaccessible, aucun accès tableau de bord gratuit exploité, aucun secret lu, aucun envoi réel. Reste : vérifier dernière CI, réconcilier finance sans régression, configurer Worker et publier la passerelle Google existante, vérifier sonde non mutative et arrêter ancien trigger, activer quatre producteurs et cron après qualification, recette de réception. M6 : point d'avancement non livré.

## 14 décembre 2026 · Réconciliation SQL e-mail — Production 10/10, finance non activée

- Migration additive Production eouwtuusnsuxaejsxknf 20261214063646 naxa_partner_subscription_notification_contract_stage : success=true, historique relu, SQL archivé sur main au commit a36d73ddadc918f73ee6e145f6f23ab27e880c50. Reprise exacte des tables, index, contraintes et deux RPC de la chaîne Replay 20261117060519/20261117060614/20261117061242 ; ajout des types de notifications partenaires dans le trigger email existant, sans remplacer les règles de facturation. Garde transactionnelle : aucun dossier Parapharmacie/Examens/Prestations préexistant, confirmé ; tables vides, aucun paiement créé.
- Contrat moteur : 10/10 RPC présentes en Production, service_role autorisé, anon/authenticated refusés. RLS active sur les deux tables, accès direct clients révoqué ; pas de RPC de paiement ni trigger d'activation de cycles installé. Appel des deux RPC sous service_role en Production dans transaction annulée : expired=0, reminders=0 (aucun dossier). Replay : test positif avec fixture transactionnelle, expiration, rappel J-5, file historique et idempotence PASS ; rollback sans envoi. Advisor sécurité : signal INFO RLS sans policy sur un objet du périmètre (file privée inaccessible par conception), aucun autre résultat filtré associé.
- Contre-audit financier : ne pas écraser les fonctions Production existantes par Replay en bloc. Replay retire virement du règlement Promoteur, modifie la suspension des identités et ne conserve pas tous les cas Aide de la validation de dossier. Dépendances absentes Production : naxa_subscription_access_locks, naxa_professional_account_domains, promoteur_suspensions_disciplinaires. Huit correctifs et une migration cron identifiés ; cette dernière ne doit pas être activée en double avec Cloudflare. Reste : fusion fonctionnelle sans régression, garde disciplinaire, accès indépendants, séparation des références, appariement SMS, recette des paiements et raccordement des producteurs email sans URL Vercel ni doublon. Pas d'ouverture des droits de paiement tant que ces tests ne sont pas verts.
- NO-GO général maintenu : 10/10 RPC n'est pas une activation complète des abonnements ni une livraison e-mail. Aucun déploiement Cloudflare, aucun message réel expédié. M6 : point d'avancement non livré.

## 14 décembre 2026 · Réconciliation SQL e-mail — Production 8/10

- Mandat utilisateur « Lance la réconciliation » : migration additive Production eouwtuusnsuxaejsxknf 20261214062838 naxa_email_outbox_and_independent_reminders_reconciliation, success=true et historique relu. Source Replay 20261117075134 et RPC de rappel 20261117075136/20261117075138, empreintes contrôlées. SQL appliqué versionné main : 434cc98bff2c2fe3d67a4078ad9e6a4714ddf0ea.
- Quatre RPC manquantes installées : claim_naxa_email_events, finish_naxa_email_event, emettre_rappels_invitations_email, emettre_rappels_conventions_prestations_email ; enqueue_naxa_email_event en complément. Contrat 8/10. ACL : service_role seul autorisé sur les 8 RPC + enqueue ; table privée RLS active, lecture directe refusée anon/authenticated/service_role. Aucun envoi.
- Replay PASS : fixture synthétique transactionnelle, déduplication, claim, retry, reclaim, finish, refus double finish ; deux rappels invoqués deux fois, second résultat zéro ; rollback, file inchangée à 368 pending. Pas de livraison réelle ni de fixture positive spécifique aux rappels.
- Deux RPC restantes : tables partner_subscriptions et partner_subscription_payments absentes de Production. Socle Replay 20261117060519 et huit correctifs 20261117060614 à 20261117061839 (dates, accès, SMS, références, indépendance Promoteur), plus 20261120105010 examens. Ne pas rejouer isolément l'ancienne politique de paiement ; qualification de la chaîne complète requise. Déclencheurs métiers email non installés : anciennes URL Vercel et doublons à traiter. NO-GO cron Cloudflare, pas de déploiement, M6 point d'avancement non livré.

## 14 décembre 2026 · Migration e-mail NAXA hors Vercel (mandat utilisateur)

- Décision : retrait de Vercel pour le circuit e-mail NAXA+, réutilisation du Worker Cloudflare existant naxa-plus, Supabase et Google Apps Script. Ne pas supprimer les files ni les clés sent_* (anti-doublon), ne pas toucher aux OTP Supabase ou au push Firebase. Aucun autre projet modifié.
- Code sur main : 7f44024036da1358dd3e64ab99d7d5bb2877866d route /api/cron/validite (sonde non mutative, confirmation de la passerelle avant réclamation, redirections 302/303 contrôlées vers script.googleusercontent.com sans renvoyer les secrets, lots de cinq par file pour le budget Cloudflare Free, cinq synchronisations et deux files conservées) ; a75cdfd2590dd5f6700708f3ba7b1cec55b4be99 ordonnanceur ; be051913b7170b867e5b162eba3107e711fce8a5 wrapper OpenNext ; a469c7179af93154ad4dbd1d3a60d301e7ae8d9b tests simulés ; 7e60bdbfef9bf49d76f0ac155cf05348844a7237 wrangler, cron */5 * * * *, désactivé par défaut si NAXA_EMAIL_CRON_ENABLED != true. CI 49226043668 in_progress au premier relevé, pas de preuve de build Cloudflare.
- Contre-audit lecture seule : dix RPC attendues disponibles et exécutables par service_role sur Replay pwfftcsjyeibxxqhwysw. Production eouwtuusnsuxaejsxknf : quatre sur dix présentes ; six absentes : claim_naxa_email_events, finish_naxa_email_event, synchroniser_validite_abonnements_partenaires, emettre_rappels_abonnements_partenaires_5j, emettre_rappels_invitations_email, emettre_rappels_conventions_prestations_email. Les historiques Replay recensent les cinq migrations email 20261117075134, 20261117075136, 20261117075138, 20261117075612, 20261117075626 absentes des résultats de l'historique Production ; chemins GitHub supposés 20261117*_naxa_email*.sql non retrouvés via fetch_file, ne pas rejouer à l'aveugle. Vérifier dépendances, SQL original, ACL/RLS et recettes Replay avant installation Production expressément autorisée.
- Récupération SQL : les cinq migrations Replay ont bien leurs statements intégraux dans supabase_migrations.schema_migrations (5/5, longueurs respectives 6422/9496/7023/1834/300 caractères). Les empreintes MD5 ont été relevées en lecture seule. Source réutilisable pour réconciliation, aucune application Production à ce stade. CI 49226043668 : syntaxe Actions et B2 PostgreSQL SUCCESS ; job Tests/TypeScript/lint annulé, pas de qualification complète.
- Bascule NO-GO : pas d'accès Cloudflare direct via connecteur, la sonde Web publique a échoué à atteindre l'hôte. Ne pas engager de navigateur facturé sans autorisation. Cloudflare Free limite CPU 10 ms et 50 sous-requêtes par invocation selon documentation, qualification hébergée requise. Aucun secret lu, aucune mutation Supabase Production, aucun déploiement ni envoi déclenché. L'état du déclencheur Apps Script reste à confirmer.
- Point de reprise : guide docs/runbooks/NAXA_EMAIL_CLOUDFLARE_CUTOVER.md ; vérifier CI et build, réconcilier six RPC, configurer secrets runtime, observer marqueur v2 sans auth, puis sonde authentifiée sans claim ni mail. Arrêter l'ancien déclencheur avant d'activer le nouveau ; vérifier un e-mail de test autorisé et la reprise idempotente. Retrait Vercel uniquement après preuve. M6 : point d'avancement non livré.

## 14 décembre 2026 · J'IA 360° — troisième exécution, pointage complémentaire et rapports natifs

- CI précédente 49225270549 annulée ; aucun vert Web extrapolé.
- Pointage personnel complémentaire pour Responsable, Pharmacien assistant, Caissier et Livreur : session individuelle distincte de la caisse, RPC serveur, affectation et périmètre actifs, propriétaire seul pour clôture, unicité et rapport automatique. Interface Web et Android via Notifications ; pas de pointage imposé aux patients. Autres univers et planning/pauses restent ouverts.
- Rapports natifs Android via RPC de lecture autorisée, avec accès aux chiffres et analyse J'IA via endpoint Web/bearer commun. Analyse à la demande, pas d'enrichissement automatique persistant : liste fermée de chiffres, aucun nom/identifiant/note envoyé au fournisseur, repli local. Tests ajoutés. Replay : migration appliquée et test transactionnel de pointage complémentaire PASS (responsable, livreur, caisses selon fixtures actives ; exclusion client, refus intercompte et doublons, deux rapports par service). Pharmacien assistant sans fixture dédiée. CI et livraison FCM non encore qualifiées. Aucune production modifiée. M6 point d'avancement non livré.

## 14 décembre 2026 · J'IA 360° — seconde exécution, rapports événementiels de service

- CI 49223880819 sur 0f574d602b1e61bc53796a49c00f3fdf8701dd36 : 3/3 SUCCESS, socle BI partagé qualifié techniquement. Les fournisseurs hébergés restent à qualifier.
- Migration additive supabase/migrations/20261214093000_naxa_service_event_reports.sql : capture des ouvertures/clôtures des sessions Pharmacien, Comptable, Stock et Caisse, journal privé unique par source/phase, rapports horodatés, métriques déterministes de durée/stock/caisse, notification nominative aux agents actifs et aux responsables/promoteurs autorisés. Pas de notification générique pharmacie, aucun appel IA/réseau dans la transaction. Lecture RPC réservée aux destinataires encore autorisés. Caisse distincte de présence ; inventaire Stock d'ouverture explicitement à réaliser. Raccordement Web depuis Notifications et politique de push neutre. Test Replay transactionnel supabase/tests/20261214093000_naxa_service_event_reports_replay.sql ajouté. Pas de rétroactivation historique.
- Preuves Replay pwfftcsjyeibxxqhwysw : migration principale 5fb2e042559de743efbb1a1d913a8a1dc526747f appliquée, test Comptable PASS (ouverture, fermeture, idempotence, lien notification, file canonique, lecture propriétaire et refus hors scope). Contre-audit : les comptes professionnels modernes ont souvent role=client ; correctif 25a96f21c68a2af98b43abeef8e1a0efb5642ba1 avec affectations responsable actives et validité Promoteur, appliqué sur Replay. Premier test Caisse a été refusé par le garde de clôture (écriture directe de test non conforme), corrigé par appel aux RPC métier caisse_ouvrir/caisse_cloturer sans désactiver la protection. Test trois sources Pharmacien/Stock/Caisse PASS en transaction annulée, commit c8c0e56297ac928d9ac43e7c56c2afe0c020ac1a. Quatre sources de rapport testées, pas de preuve de livraison FCM physique ni de recette UI Android. CI relevé : {"runs":[{"id":49225270549,"name":"NAXA quality","status":"in_progress","conclusion":null}],"jobs":[{"name":"Tests, TypeScript et lint","status":"completed","conclusion":"cancelled"},{"name":"B2 inventory cost — disposable PostgreSQL 17","status":"completed","conclusion":"success"},{"name":"GitHub Actions syntax and expression checks","status":"completed","conclusion":"success"}]}.
- Limites : aucune migration Production ni déploiement ; CI du dernier SHA et recette hébergée à confirmer. Rapport Stock après inventaire d'ouverture, métriques métier détaillées Pharmacien/Comptable, autres postes/univers, pointage individuel caisse, planning, pauses, Android natif, enrichissement IA et accusés de réception externes restent ouverts. M6 : point d'avancement non livré.

## 14 décembre 2026 · J'IA sécurité 360° — première intégration événementielle P2-05

- Migration 20261214094000 : contexte technique par événement, promoteur actif et réseau autorisé revalidés au serveur, installation pilote juridiquement validée, 30 minutes de signaux du même site hors faux positifs, échantillon plafonné à 201, quota atomique 20 demandes/10 min/acteur et journal privé. RPC service_role seul, aucune modification de la qualification humaine.
- Moteur src/lib/ai/security-analysis.ts : Gemini puis Groq, données à liste fermée (type, source, gravité, état, comptes), aucune image, identité, note, URL, identifiant ou adresse transmis. IA priorise exclusivement les actions prédéfinies admissibles ; sortie arbitraire rejetée, conseils locaux si panne. UI Promoteur sur chaque événement ; analyse à la demande. Tests unitaires/contrats ajoutés. Pas de nouvelles variables.
- Replay : migration appliquée ; test SQL transactionnel PASS (contexte 30 min, exclusion hors fenêtre, confidentialité, refus client/hors site, quota 20/10 min, droits RPC et statut événement inchangé), fixtures synthétiques annulées. CI relevée [{"id":49228191442,"name":"NAXA navigation Promoteur E2E Replay — main","status":"queued","conclusion":null},{"id":49228191520,"name":"NAXA quality","status":"in_progress","conclusion":null}]. JAUNE : CI et fournisseurs réels à qualifier, pas d'automatisation asynchrone ni enrichissement rapports service, pas d'Android sécurité dédié, pas de modèle visuel, pas de livraison push physique ni de centre examens raccordé. Aucun déploiement production. M6 point d'avancement non livré.

## 14 décembre 2026 · J'IA 360° — extension vidéosurveillance approuvée

- Audit du code : ingestion ONVIF/edge_ai/gateway signée, déduplication, gravité déterministe, revue humaine et historique existent. Le type edge_ai est un contrat d'entrée, pas une preuve d'inférence. Gemini/Groq ne sont pas raccordés aux événements, aucun modèle visuel local qualifié. Source : src/app/api/security/gateway/events/route.ts, docs/security/PHASE10_EVENEMENTS_SECURITE.md et SUIVI_LOTS12_20_RESTANTS.md.
- **Passe 2 — P2-05** : enrichissement des événements de sécurité via moteur Gemini/Groq commun sur données techniques minimales, agrégées et autorisées ; corrélation temporelle, synthèse des incidents et suggestions à vérifier, rapports de prise/fin de service, repli déterministe. Contrôler le périmètre pharmacie/centre, consentement et droits ; aucune image ni flux transmis par défaut.
- **Passe 3 — P3-05** : inférence locale continue sur matériel autorisé, analyse visuelle ponctuelle Gemini seulement si fournisseur/modèle compatible et consentement, qualification de latence, faux positifs/négatifs et alertes Web/Android ; notifications avec déduplication et revue humaine. Ne pas utiliser la reconnaissance faciale ni inférer une intention criminelle ou un attribut sensible. Distinguer événement détecté, suspicion et incident confirmé ; aucun déclenchement physique ni sanction automatique par IA. Pas de transmission permanente des vidéos. Recettes simulées et pilote physique distincts.
- Statut JAUNE : extension du programme actée, réalisation et qualification non attestées. Pas de changement de code, de base ou de production dans cette inscription.

## 14 décembre 2026 · J'IA NAXA+ Intelligence opérationnelle 360° — mandat utilisateur en trois passes

Périmètre : NAXA+ uniquement, tous univers effectivement existants (officines, patients/clients, examens, parapharmacie, Bébé & Maman, soins/prestations à domicile, professionnels, partenaires Marketplace, livraison, finance, support, sécurité et administration). Réutiliser les sources métier, droits/RLS, files de notifications, BI et moteur Gemini/Groq. Aucun nouveau fournisseur payant. Aucun changement des droits ni décision médicale, disciplinaire ou financière autonome. Les clients/patients ne pointent pas. Pointage individuel distinct du tiroir de caisse et des affectations planifiées ; un planning ne prouve pas la présence.

- **Passe 1 — P0 socle** : P1-01 inventorier tous rôles/affectations et normaliser pointages individuels, horaires serveur, pauses et corrections auditées ; P1-02 événements ouverture/clôture idempotents et rapports immuables par service à partir de métriques métiers et inventaires/caisse réels, transmission à l'équipe suivante ; P1-03 notifications au personnel et responsables/promoteurs effectivement habilités, journal de réception et relance sans doublon ; P1-04 raccordement BI au moteur commun, données agrégées, repli sans IA. Recette obligatoire : double ouverture/fermeture, affectation temporaire/révoquée, hors scope, indisponibilité IA, notification et historique. Statut JAUNE.
- **Passe 2 — P1 copilotes** : P2-01 pharmacie (pharmacien/assistant, stock, caisse, comptable, responsable, promoteur) ; P2-02 patient/client, parapharmacie, Bébé & Maman, prestations à domicile et professionnels ; P2-03 examens, partenaires, livraison ; P2-04 support, sécurité, finance et admin. Chaque univers doit avoir un parcours réellement raccordé, données autorisées, signaux déterministes, réponse contextualisée, suggestions explicites, contrôles positifs/négatifs et repli. Aucune divulgation de données médicales/personnelles aux fournisseurs ; pas de score disciplinaire opaque ni décision clinique. Statut JAUNE.
- **Passe 3 — P0/P1 proactivité et clôture** : P3-01 détection d'anomalies et prévision stock/activité/trésorerie sur données suffisantes, historique exact et incertitude ; P3-02 alertes/rappels sur événements vérifiés, déduplication, consentement, droits et traçabilité ; P3-03 parité Web/Android native, rapports et notifications réels, tests isolés Replay, CI, contre-audit par profil et univers ; P3-04 levée des anciennes réserves IA (Cloudflare marqueur v2, deux fournisseurs positifs, confidentialité, XLS et limites d'import) avant clôture globale. Aucune écriture ou déploiement Production sans ordre explicite. Statut JAUNE.

Première action intégrée dans cette passe : remplacement de l'ancien transport BI Llama 3.3/Gateway par le moteur partagé Gemini/Groq ; contextualisation par poste, liste fermée d'indicateurs agrégés, exclusion des libellés nominaux et dates arbitraires, absence de valeur non assimilée à zéro, sortie JSON bornée et rapport chiffré conservé sans IA. Tests unitaires ajoutés ; CI et recette hébergée non encore vérifiées. Les profils des autres univers sont préparés dans le moteur mais ne sont pas déclarés raccordés. Les pointages universels, événements automatiques et notifications ne sont pas encore construits. Point de reprise : recette du socle BI puis P1-01/02/03. M6 : point d'avancement non livré.

## 14 décembre 2026 · BULK IA — qualification Android et exclusion des colonnes privées

- Reprise depuis 078e76715375aa7ce845daf03eeea9ee25619dbe. CI Android 49221875897 sur a5b7937103fc5a7d4890b8d31002b6cf901169c1 : **6/6 jobs SUCCESS** (Compose/tests/APK debug, intégration émulateur, Web contracts, companion paiement, transport, Replay authentifié). Le défaut Kotlin est levé. Cette campagne ne vaut pas recette E2E ciblée de l'import IA, de l'annuaire ou du centre d'examens, ni preuve du dernier SHA Web.
- CI qualité 49222114485 annulée, remplacée par 49222177728 sur 078e767 : **3/3 jobs SUCCESS** (tests/TypeScript/lint, syntaxe Actions, B2 PostgreSQL jetable). Le correctif transport est inclus dans ce SHA ; aucun déploiement attesté.
- Contre-audit du mapping : les colonnes masquées conservaient un identifiant sélectionnable et pouvaient être proposées par le repli local. Correctif ae90d278a5ecf2cf2123ec247359d8416a6aea3d : exclusion des colonnes reconnues privées et des en-têtes masqués/vides des identifiants transmis, des échantillons de types, de la validation de sortie et du repli local. Retour local sans appel si moins de deux colonnes admissibles. Test fonctionnel simulé ajouté f6dfc104f12bac9c1b959d8a408df141387d19e8 (tentative de sélectionner une colonne privée, absence de valeurs brutes, repli et absence d'appel sur fichier exclusivement privé). CI 49222711553 pending au relevé ; ne pas assimiler à une réussite. Le filtrage de texte libre reste heuristique et n'est pas une anonymisation exhaustive.
- Production Supabase correcte eouwtuusnsuxaejsxknf : lecture seule des réponses historiques 91546/91547/91550, marqueur v1 confirmé sur les trois (401/503/401, dernier 05:48 UTC). L'ouverture directe publique du diagnostic Worker a échoué via l'accès Web disponible ; Replay pwfftcsjyeibxxqhwysw ne dispose pas de pg_net. Aucun nouveau secret envoyé, aucune écriture dans Production, aucun nouveau déploiement. Marqueur v2 actuel et réponses positives indépendantes Gemini/Groq non attestés ; ne pas régénérer les clés sans preuve d'erreur de clé.
- M6 : point d'avancement non livré. Reste : CI du dernier correctif de confidentialité, déploiement autorisé et sonde v2, qualification réelle individuelle des fournisseurs, tests métier ciblés Android/centre, parité XLS/limites Android et contrôle exhaustif de confidentialité. Aucun autre projet modifié.

## 14 décembre 2026 · BULK IA — contre-audit et correctif transport Cloudflare

- Dernier relevé de passe : correctif transport intégré sur 898844cb2bae286feec8b38a60c5dfeea8c7653d ; run qualité 49222114485 pending. Sonde publique 91550 : HTTP401, marqueur v2 absent ; aucune nouvelle requête authentifiée lancée sur ancienne version. Android 49221875897 sur a5b79371 : contrats Web et compagnon paiement SUCCESS, quatre autres jobs encore en cours ; aucune déclaration d'APK final. Statut M6 : point d'avancement non livré ; blocages restants = version Worker v2 observable, deux réponses positives individuelles, derniers résultats CI et recette métier ciblée sur Android/centre. Aucun besoin établi de régénérer les clés API.


- Preuves : 49220954917 qualité SUCCESS sur b6c2d889 ; 49221448295 qualité SUCCESS sur 517320ba (job 151423776757 : 729/729, TypeScript/lint/build Next.js) ; Gitleaks 49221448358 SUCCESS. Android 49220742352 sur 3f6a6606 : cinq jobs SUCCESS dont Compose/APK, émulateur, transport, Replay authentifié, compagnon paiement ; Web contracts FAILURE sur ancienne signature, corrigée ensuite. Android 49221448299 sur 517320ba : compilation Kotlin en échec NativeStockWorkbook.kt:116 (Int + Char). Correctif a5b7937103fc5a7d4890b8d31002b6cf901169c1 : conversion explicite, délimiteur CSV multi-lignes, durcissement XML, test XLSX multi-feuilles/chaînes partagées et XXE, valeurs facultatives/prix, retour bloqué pendant import. CI Android 49221875897 en cours au relevé ; Gitleaks 49221875787 SUCCESS. Ne pas assimiler au dernier APK vérifié.
- Cloudflare : sonde 91546 HTTP401 marqueur v1 présent ; sonde authentifiée 91547 HTTP503, les deux modèles détectés mais transport_error. Cause technique identifiée : compatibility_date 2026-12-01, redirect:error seulement activé par défaut le 22/12/2026 selon https://developers.cloudflare.com/workers/configuration/compatibility-flags/#reject-redirects-in-fetch. Correctif ci-joint redirect:manual + refus 3xx sans suivre Location, diagnostic catégorisé sans détails ni secret ; test contradictoire ajouté. Marqueur v2 obligatoire avant nouveau test hébergé.
- Registre : transport IA JAUNE jusqu'à réponse individuelle positive ; parcours web et confidentialité VERT pour tests acquis, JAUNE pour recette métier réelle/masquage non exhaustif ; assistant administratif intégré, rappel déterministe préservé ; Android import intégré mais JAUNE jusqu'à build et recette ciblée du SHA final ; parité totale non démontrée (XLS ancien, plafonds, cas d'usage hors limites restent Web). Limite JSON 4 Mio sur le corps de requête, non la réponse. Aucune mutation métier Production ni nouvelle souscription ; aucun déploiement explicite déclenché. Point de reprise : marqueur v2, sonder deux fournisseurs et vérifier CI Android sur dernier SHA.

## 14 décembre 2026 · BULK IA — import intelligent Android natif et recette

- Après b6c2d889 : accès gestionnaire de stock natif → Importer un fichier de stock → sélecteur Android OpenDocument → analyse locale XLSX/CSV/TSV bornée → choix de feuille → correspondances modifiables via mapping Gemini/Groq/local → prévisualisation via moteur commun importStock (conversion, rapprochement, contradictions) → suggestions IA à sélectionner explicitement → confirmation de l'instantané → route apply existante, contrôle serveur et RPC stock transactionnel inchangés.
- Nouveau endpoint preview exclusivement Bearer vérifié, profil actif, IMPORT_STOCK et périmètre pharmacie. Aucune mutation dans preview; limite de corps, colonnes, lignes, catalogue et coût de rapprochement. Aucun envoi externe du fichier brut; mapping par types et match par références. L'analyse locale protège contre expansion ZIP/XML externe; XLS ancien, encodage non UTF8 et calendrier Excel 1904 explicitement refusés, limite 8 Mo/5000 lignes/80 colonnes et corps de requête JSON 4 Mio; l'import Web reste disponible pour les fichiers hors limites. Les candidats manuels sont limités à 30 (signalement Web si davantage). Ces différences empêchent de déclarer la parité absolue avec le Web.
- Tests de moteur preview et parser CSV ajoutés; campagnes CI à confirmer. La première CI 3f6a660 a échoué sur un test de signature authorized(pharmacieId) historique, corrigé par b6c2d889, pas par neutralisation du contrôle. Gitleaks 49220742357 PASS. Sonde publique 91535 /api/cron/ai/probe HTTP 404 : nouveau déploiement non attesté, ne pas transmettre le secret Vault. Aucun envoi métier ni écriture Production.

## 14 décembre 2026 · BULK IA — raccordements complémentaires

- Après 6d61a34fa33e82fd029123b40d7afb7d1655fe7b : centre examens, suggestion administrative sur consentement à partir de tranches de comptes uniquement (minimum 10 rendez-vous), quatre réponses prédéfinies, aucune décision externe ni donnée médicale; synthèse et confirmation des rappels restent déterministes. Parcours web relié et journal existant conservé.
- Android : rubrique patient Recherche professionnel, écran Compose natif avec annuaire autorisé, consentement désactivé par défaut, recherche déclenchée explicitement, résultat IA/local visible. API annuaire et trois routes stock acceptent le Bearer Supabase vérifié en plus de l'ancien cookie, mêmes contrôles de périmètre et privilèges. Aucun contournement RLS. Le parcours stock Android import de fichier complet reste à construire, les API seules ne constituent pas la parité.
- Confidentialité : information explicite sur l'absence d'identifiants et limites de redaction, pas de publication de fiches générées dans le catalogue déclaratif. Tests ajoutés. CI et sonde live non encore observées à ce SHA. Aucun déploiement explicite ni mutation métier Production.

## 14 décembre 2026 · BULK IA Gemini/Groq — reprise

- HEAD initial 01604f08. Sonde Cloudflare synthétique pg_net 91523 : HTTP 200, source local, aucun fournisseur démontré. Les clés sont déclarées configurées par l'utilisateur. Documents officiels : https://aistudio.google.com/docs/deprecations (Gemini 2.5 Flash remplacé depuis le 01/12/2026), https://console.groq.com/docs/deprecations (Llama 3.3 70B retiré le 16/08/2026).
- Transport serveur commun intégré : Gemini 3.5 Flash-Lite, Groq openai/gpt-oss-120b, paramètres de modèle surchargeables, clés en en-têtes, délai et plafonds, JSON vérifié, repli local. Orientation, mapping, rapprochement catalogue et moteur historique de brouillon fiches raccordés. Diagnostic individuel /api/cron/ai/probe protégé Vault; ne transmettre le jeton qu'après marqueur public naxa-ai-probe-v1. Requête synthétique sans données utilisateur. Aucune nouvelle souscription.
- Confidentialité : mapping par identifiants de colonnes et types de cellules (aucune valeur brute); orientation et rapprochement masquent les identifiants évidents. Aucun traitement médical automatique; contrôle humain et serveur du stock conservé. Fiches publiques non exposées conformément au catalogue déclaratif en lecture seule. Recettes de transport, repli, consentement et contrôle stock ajoutées/adaptées.
- Statut provisoire : CI et déploiement/sonde fournisseurs à vérifier; parité Android stock et annuaire, assistant administratif des centres et contrôle exhaustif de confidentialité à traiter. Aucune donnée métier Production modifiée.

## 14 décembre 2026 · BULK notifications — reprise et qualification supplémentaire

- HEAD de départ 5e641157a4ef11a50fa3f27ad1cabd1b5df92c40. CI qualité 49208953196 (job 151383955773) : **722/722**, typecheck, lint, Next.js et Serwist PASS. CI Android 49208731700 sur 580c709 : six jobs PASS, dont Compose/debug APK, émulateur, transport, Replay authentifié et contrats Web. Le scan Gitleaks 49208731758 est PASS. Le run Replay Promoteur 49208953270 est encore en cours au relevé.
- Replay pwfftcsjyeibxxqhwysw : recette SQL ajoutée sous supabase/tests/20261214_notification_recipient_lifecycle_replay.sql, effectivement exécutée (premier essai corrigé pour conflit de nom PL/pgSQL), **140 cas individuels** (14 profils actifs × 10 types) et **2 pharmacies** PASS. Contrôles : destinataire exact, exclusion des doublons de claim, retry différé, absence de retry prématuré, destinataires professionnels actifs rattachés. Rollback ; il s'agit de l'injection d'événements synthétiques, pas de recettes de création métier E2E de tous les rôles.
- Cloudflare : sondes publiques 91404/91405 HTTP 401 avec marqueurs v2 ; sonde push-key 91406 HTTP 503 sans clé publique. Sondes authentifiées 91407/91408 HTTP 503 : téléphone production=true, databaseReady=true, fcmConfigured=false, fcmOAuthReady=false, webPushConfigured=false; champ fcmValidationReady absent (version précédant validate_only); posologie Configuration Push serveur incomplète. Aucune notification réclamée ou envoyée. Connexion Cloudflare–Vault–Supabase réellement prouvée. Ne pas réorienter les crons en l'état.
- Correction associée à ce commit : diagnostic v3 authentifié, raisons de configuration Firebase discriminées sans exposition de valeurs et présence VAPID vérifiable. Test Node ajouté; nouvelle CI à vérifier. Secret Firebase runtime non reconnu malgré confirmation utilisateur antérieure; cause exacte à déterminer via v3. Clés VAPID historiques à transférer sans régénération. Pas de connecteur Cloudflare trouvé; TinyFish payant bloqué. Aucune récupération/exposition des clés privées ni modification des paramètres de production par l'assistant.
- Réserves : les 0 appareils FCM Production / 1 abonnement Web restent un obstacle à la réception réelle; migration additive de déduplication Production non installée et bascule des crons suspendue conformément à la barrière de qualification. N02 code + build/émulateur vert, raccordement hébergé authentifié encore à vérifier; N05 qualification de ciblage Replay renforcée mais E2E métier complet non démontré. Les autres statuts de clôture restent jaunes. Aucune donnée métier Production modifiée, aucune dépense.

## 14 décembre 2026 · BULK notifications N01–N07 — exécution intégrée, point de reprise

**Décision utilisateur :** exécuter le BULK correctif notifications, sans créer un Worker Replay supplémentaire. Réutiliser le moteur FCM, les files et préférences existantes; maintenir gratuité, Vercel et intégrité des données. Les contrôles mutatifs restent sur Supabase Replay pwfftcsjyeibxxqhwysw. Cloudflare Production accessible selon l'utilisateur, qui confirme avoir déployé les secrets SUPABASE_SECRET_KEY et FIREBASE_SERVICE_ACCOUNT_JSON puis désactivé Access Production; leur présence effective/validité au runtime n'est pas encore attestée par une sonde authentifiée.

### Actions exécutées et références
- 0caf588eef85d9d7d0bad675a04ab5a8783898d3 : authentification Vault indépendante de Vercel pour les routes notification/push, posologie et suivi; classification de priorité/confidentialité, diagnostic FCM authentifié sans distribution; adresse Android par défaut vers https://naxa-plus.naxa-home.workers.dev (surcharge NAXA_BASE_URL conservée); FIREBASE_PROJECT_ID public fixé à naxatechnologie.
- dfc2c5f0966d4c6d2db5419aa45c01d4f8932e01 : préférences messages/réservations existantes raccordées aux envois, contenu système générique, correction du double signal sur UPDATE Realtime et des tests de contrat historiques. Gitleaks ne reconnaissait pas la clé publique anon déjà versionnée : exception strictement limitée à la valeur exacte de ce JWT public, au fichier wrangler.jsonc et à la règle jwt, aucun secret privé ou service_role exclu. Scan relancé PASS.
- 580c7095acc2e145d1cf35141e231e7b0cdb91ff : file téléphonique canonique, RPC de couverture service_role uniquement, déduplication par identifiant de notification et destinataire exact (sources historiques autonomes conservées). Le POST messages/push devient un endpoint de compatibilité authentifié HTTP 202, la file durable assure la distribution distante planifiée au lieu d'un second envoi direct; les RPC de messagerie Production vérifiés créent leur notification dans la transaction du message. Realtime in-app conservé. Canaux Android appels/messages/rappels/livraisons/autres et retrait des alertes au changement de compte. Sondes posologie et téléphone sans claim ni écriture de données métier. Migration additive versionnée, appliquée exclusivement à Replay, recette transactionnelle PASS et fixtures annulées. Aucun changement des crons Production.
- Dernier lot associé à cette note : la sonde FCM appelle le mode officiel HTTP v1 validate_only:true sur un sujet de qualification, sans message livré ni jeton utilisateur. fcmValidationReady distinct de fcmOAuthReady; test automatisé avec transport simulé et vérification du projet/URI. Ce contrôle de code ne démontre pas encore les droits IAM réellement disponibles dans Cloudflare. Guide : docs/runbooks/NAXA_CLOUDFLARE_NOTIFICATION_CUTOVER.md.

### Preuves réellement obtenues
- Supabase Replay : cinq contrats SQL source rejoués PASS (20261112234500 téléphone/disponibilité, 20261113090000 livraison, 20261112230000 FCM, 075 messagerie/préférences, 20261113193150 confirmation livraison), puis sixième recette transactionnelle déduplication PASS après installation de la migration. Contrôle antérieur de persistance/idempotence jeton et refus inter-comptes PASS, rollback.
- CI 0caf588 : jobs Android natif Compose/debug et émulateur, transport Android et Replay authenticated réussis; workflow global en échec sur les anciens contrats Web (2 assertions spécifiques Vercel), non livré. CI dfc2c5f : 720/720 Node, TypeScript, lint sans erreur et build Next.js PASS (run 49208205367), Gitleaks PASS (49208205398). CI 580c709 : Gitleaks PASS (49208731758), qualité et Android en cours au dernier relevé (49208731836 et 49208731700); nouvelles CI du dernier lot à vérifier. Aucun faux vert sur les derniers SHA.
- Lecture Production : jobs 35 (téléphone toutes les minutes) et 33 (posologie toutes les 5 minutes) actifs, URLs toujours https://nnaxa.vercel.app et secret Vault réutilisable; 0 jeton FCM, 1 abonnement Web Push au relevé. Succès pg_cron signifie exécution SQL, pas preuve HTTP ni réception.
- Sondes HTTP publiques sans authentification vers Cloudflare, identifiants pg_net 91392/91393 : HTTP 401 sur les deux routes, sans erreur réseau ni marqueur v2. Elles n'ont réclamé aucune notification; la version corrigée n'est donc pas encore attestée sur l'hôte. Ne pas transmettre le jeton Vault avant observation des deux marqueurs v2 (un ancien endpoint pourrait exécuter un vrai dispatch). Pas de secret affiché, aucun envoi réel, aucune donnée métier Production modifiée.

### Registre de clôture
| ID | Statut | Reste à obtenir |
|---|---|---|
| N01 | JAUNE | Auth Vault portable intégrée; déploiement Cloudflare du dernier SHA et sondes v2 (IAM FCM validate_only + VAPID + schéma). Transférer les clés VAPID existantes si absentes; retarget atomique des deux jobs après preuves, aucun nouveau cron. |
| N02 | JAUNE | Adresse Android corrigée; premier build/émulateur PASS, dernier APK et CI à confirmer. |
| N03 | JAUNE | Contrats FCM/RLS Replay PASS; enregistrement réel d'un appareil et validation HTTP v1 IAM en hébergement à confirmer. |
| N04 | JAUNE | Déduplication source + Replay PASS; migration de couverture Production et convergence des anciennes versions Vercel/Cloudflare non exécutées; le schéma historique représente les suppressions/délégations par état terminal et compteur distinct. |
| N05 | JAUNE | Matrice des événements métier existants et cinq contrats SQL vérifiés; recettes multi-rôles exhaustives à compléter. |
| N06 | JAUNE | Canaux natifs et filtrage propriétaire/consentement intégrés; test dernier APK, vrai push sur téléphone, Doze/écran verrouillé et révocation effective nécessaires. |
| N07 | JAUNE | Priorités/TTL, catégories, confidentialité, préférences messages et réservations réutilisées; autres préférences métier et couverture intégrale des rappels à qualifier. |

**Point de reprise M6 : NO-GO de bascule des crons.** Aucun changement DNS, retrait Vercel, écriture métier Production, notification réelle ni dépense. L'accès automatisé Cloudflare est indisponible (TinyFish), mais les sondes publiques ont été effectuées via pg_net. Vérifier la dernière CI et les marqueurs sur l'hôte avant toute sonde authentifiée; installer la migration additive Production uniquement après qualification et dans le périmètre autorisé. Vérifier les secrets VAPID sans les afficher. Ne jamais remplacer les clés VAPID existantes sans gérer les abonnements. Politique Firebase n'est pas déclarée opérationnelle tant que la réception physique n'est pas démontrée.

## 14 décembre 2026 · Mandat actif : migration NAXA+ vers Cloudflare Workers Free et clôture FCM

**Décision explicite de l'utilisateur : traiter NAXA+ en premier, exclusivement.** Cible d'hébergement Cloudflare Workers Free (ressources statiques Workers et API existantes), objectif 0 FCFA/mois, aucun abonnement payant ni changement de plan sans décision explicite. Les autres applications de FAMILLE-NAXA et JOBLY restent hors périmètre de cette passe. Réutiliser Next.js, les API métier et la version Android native ; ne pas reconstruire les interfaces ni changer Firebase/Supabase. Les anciennes consignes d'aperçu exclusivement Vercel sont archivées pour ce chantier. Maintenir Vercel opérationnel en parallèle ; aucun changement DNS, promotion, suppression ou déploiement de production avant qualification intégrale et autorisation explicite. Conserver main comme référence suivant AGENTS.md et M0–M7 ; aucune branche ni PR créée par cette passe.

### 14 décembre 2026 — Build Cloudflare du 02:20–02:23 UTC : correction du lint des artefacts OpenNext

- Journal utilisateur complet naxa-plus.production.22957dce-d3f2-48b2-9685-95a70f5d57d7.build.log (7458 lignes) : Node 22.24.0, npm 10.9.2, configuration publique Supabase vérifiée depuis Wrangler, installation des outils et démarrage OpenNext réussis. Tests 716/716, TypeScript franchi avant ESLint. Arrêt à 02:23:35 UTC sur deux erreurs de règle @typescript-eslint/no-explicit-any inconnue dans les seuls fichiers générés .open-next/.build/open-next.config.edge.mjs et .open-next/.build/open-next.config.mjs ; 237 avertissements du code source. Aucun déploiement final.
- Correction 8c927cf0c063279d1103e56bf1fb09160eb44700 sur main, relue à ce SHA : ajout des répertoires d'artefacts .open-next/** et .wrangler/** aux globalIgnores ESLint, sans modification des règles ni du code métier. Ne pas contourner npm run quality. Validation effective du nouveau build encore requise ; ne pas marquer CF02/CF04 au vert. Relancer le dernier main, maintenir Vercel et Access. Aucun changement DNS, secret ou base.
- npm audit : 17 vulnérabilités avant installation de l'adaptateur (2 faibles, 9 modérées, 5 élevées, 1 critique) ; après installation 17 (2 faibles, 7 modérées, 8 élevées). Identifier les avis et dépendances réellement concernées, sans déduire que la critique est corrigée ni appliquer npm audit fix --force sans analyse.

### 14 décembre 2026 — Second build Cloudflare : élimination de la dépendance aux variables publiques du dashboard

- Journal utilisateur 01:38:06–01:39:08 UTC : npm ci réussi ; nouveau garde exécuté, URL reçue toujours différente de l'URL de production malgré la normalisation. OpenNext non atteint. Valeur réellement saisie et origine de l'écart non vérifiées. Ne pas refaire indéfiniment la même saisie.
- Correctifs ce55e19bafc1c2e6efec3f919c7edd85013cba56 et 9822b4631a9406092a10b50b8dab65198f43d6a6 relus : URL et clé anon publique vérifiées (Vercel Production et Supabase) déclarées dans wrangler.jsonc, source unique build/runtime. Le script lit et exporte les valeurs versionnées, valide le projet et le rôle anon du JWT (contrôle de cohérence, pas de signature JWT locale), refuse les secrets serveur au build. Valeurs dashboard obsolètes ignorées par le script ; supprimer les éventuelles variables runtime contradictoires. Aucun secret privilégié ajouté au dépôt.
- Test local Bash/Node du script reproduit avec npm/npx simulés : syntaxe valide, cinq scénarios PASS (variables dashboard erronées ou absentes, refus secret serveur, URL versionnée incorrecte, clé privilégiée). Ne constitue pas un build réel. Reprendre le dernier main sur Cloudflare, conserver commande bash scripts/cloudflare-qualify.sh, désactiver previews automatiques vers production, maintenir Access sur tout le trafic et Vercel. Aucun DNS ou changement de base. Déploiement et audit détaillé des 17 vulnérabilités signalées restent ouverts.

### 14 décembre 2026 — Premier build Cloudflare : arrêt du garde Supabase

- Journal fourni par l'utilisateur (01:28:59–01:30:11 UTC) : clone et installation npm réussis (609 packages), puis arrêt explicite du script avant OpenNext : URL Supabase différente de la valeur attendue. Valeur réellement saisie non accessible ; ne pas attribuer l'écart à une cause non vérifiée. Avertissements de peer dependencies ESLint non bloquants à ce stade. Audit npm signale 17 vulnérabilités (2 faibles, 9 modérées, 5 élevées, 1 critique), à identifier et corriger après analyse des dépendances, sans npm audit fix --force aveugle.
- Correctif 7295db4cd89e5ae614168cd5cd296fd43d25982d relu sur main : normalisation espaces périphériques et slash final, garde stricte conservée sur le projet de production eouwtuusnsuxaejsxknf ; message de diagnostic amélioré, aucun secret affiché. Test local ciblé du filtre : 3 formes correctes acceptées, Replay, hôte trompeur et chaîne vide refusés. Aucun build complet exécuté par l'assistant. Reprise : corriger NEXT_PUBLIC_SUPABASE_URL dans les variables de compilation Cloudflare, relancer avec le dernier HEAD, maintenir Access et Vercel. Statut déploiement JAUNE, aucun déploiement réussi démontré.

### 14 décembre 2026 — Décision utilisateur : raccorder directement le véritable projet NAXA+

- La configuration initiale Replay est remplacée, sur ordre explicite de l'utilisateur, par le raccordement au projet Supabase de production existant, sans création d'une nouvelle base ni duplication de données. Correspondance vérifiée entre NEXT_PUBLIC_SUPABASE_URL de Vercel Production et le projet Supabase eouwtuusnsuxaejsxknf, URL https://eouwtuusnsuxaejsxknf.supabase.co ; clé publique anon active identique des deux côtés. Ne pas confondre avec les autres projets nommés NAXA. NAXA_CF_REPLAY_URL n'est plus requise.
- Script scripts/cloudflare-qualify.sh adapté sur main, commit 1be616912df72028356e22653b5d9c1864cc172b : exige l'URL exacte, la clé publique et refuse les secrets serveur au build ; crée la configuration OpenNext dans l'espace de compilation temporaire si absente ; compilation et dry-run non exécutés. Wrangler Node.js compat : 9b3ae6c747c3110dbc45f194deb4792b96c0c411. Maintenir la protection Cloudflare Access sur tout le trafic pendant la qualification et Vercel opérationnel. Aucun test mutatif sur les données réelles, changement DNS ou suppression Vercel autorisé par cette décision.
- À configurer côté Cloudflare : NEXT_PUBLIC_SUPABASE_URL et NEXT_PUBLIC_SUPABASE_ANON_KEY au build et au runtime si requis ; SUPABASE_SECRET_KEY du même projet et FIREBASE_SERVICE_ACCOUNT_JSON du compte dédié uniquement en secrets runtime. Le code actuel n'accepte la clé service_role historique comme repli que sous VERCEL_ENV=production ; préférer une clé serveur Supabase dédiée pour Cloudflare, ne pas simuler l'environnement Vercel. Inventorier les autres dépendances runtime et leur nécessité, sans exporter de secrets dans la conversation. Le raccordement complet, les quotas Workers Free, l'authentification, les API et la réception FCM restent non qualifiés. Aucun déploiement ni écriture en base effectué.
- Les consignes Replay et les conditions d'accès mentionnées ci-dessous sont historiques lorsqu'elles contredisent cette décision ; le projet Replay reste réservé aux tests mutatifs isolés. Aucun abonnement payant ni bascule publique avant GO.

### Préparation Cloudflare — suite de la configuration manuelle

- L'utilisateur confirme la saisie du projet naxa-plus, du jeton dédié et des champs avancés dans Cloudflare ; création/déploiement non attestés.
- Configuration `wrangler.jsonc` versionnée (c8bbeaed9bb822cd0e5e225b7ba35195ef3e3479), script `scripts/cloudflare-qualify.sh` (580bebe85a71b1c905315fcf9b009cf6cd87bb52) relus depuis GitHub. OpenNext 1.20.20 et Wrangler 4.164.0 épinglés pour la qualification, installation temporaire sans modification du manifeste ou lockfile historique ; installation et build non exécutés. Commande Cloudflare Build : `bash scripts/cloudflare-qualify.sh`. Le script exige les variables publiques Replay, vérifie la concordance URL et refuse les secrets serveur au build ; effectue ensuite le build et un dry-run Wrangler. Cette concordance ne prouve pas à elle seule l'identité de Replay : vérifier les valeurs auprès du projet Supabase de recette. Ajouter les secrets uniquement au runtime. Aucun paiement ni déploiement déclenché.
- **Correction des limites antérieures** : depuis le 04/09/2026, 64 MiB non compressés sur Free et Paid (ancienne limite 3 MiB compressés obsolète), 10 ms CPU/invocation Free, 128 MB mémoire, démarrage 1 s, 64 variables/secrets par Worker de 5 KB maximum, 5 déclencheurs cron par compte Free. Sources : https://developers.cloudflare.com/changelog/post/2026-09-04-increased-worker-size-limit/ et https://developers.cloudflare.com/workers/platform/limits/ . 
- Première mise en ligne de qualification : accès Cloudflare Access sur **All traffic**, pas uniquement Previews, tant que la route de production n'est pas qualifiée. Ne pas connecter un domaine NAXA ni déclencher le déploiement avant configuration des variables Replay et vérification du build. Aucun secret Vercel ou Firebase n'est lu ou déplacé. La qualification du runtime, du build, des API et des notifications demeure JAUNE.

### Registre de reprise et preuves
- **CF01 VERT — décision et inventaire initial.** Dépôt audreymendomo23-netizen/NAXA, main : Next.js 16.4.6, React 18.3.1, Server Actions, Serwist/PWA, dépendances web-push, OCR/PDF, Supabase. Aucun wrangler.toml ni wrangler.jsonc retrouvé à la racine avant cette passe. Vercel projet naxa, équipe naxa3 : 47 entrées de configuration recensées (pas nécessairement 47 noms distincts), FIREBASE_SERVICE_ACCOUNT_JSON existe pour production, preview et development en type sensitive ; valeurs non lues ni modifiées. vercel.json désactive le déploiement Git de main. NAXA_BASE_URL conserve https://nnaxa.vercel.app jusqu'à qualification.
- **FCM01 VERT — enregistrement Android et configuration client source.** Firebase naxatechnologie, sender 497666067668 ; API FCM HTTP v1 activée d'après la capture utilisateur ; fichier client fourni et contrôlé avec cm.naxa.app et cm.naxa.app.alpha4. Le fichier android/app/google-services.json de main ne contenait initialement que cm.naxa.app. Correctif 51d810e0c04972bfd3a16f7f21f5b096a83d411d : ajout du client alpha4 (1:497666067668:android:ef5a353481969e88577f41), configuration originale conservée ; relecture GitHub confirme les deux packages. Pas de clé privée serveur dans Git ou APK. Ce vert est documentaire et structurel, pas une preuve de compilation ni de réception push.
- **FCM02 JAUNE — authentification serveur et envoi.** Compte dédié naxa-plus-notifications créé et rôle Administrateur de l'API Firebase Cloud Messaging sélectionné d'après les captures. Clé JSON générée et conservée localement par l'utilisateur (confirmation orale), non transmise à l'assistant. Ne pas la copier dans la conversation, GitHub, APK ou variables publiques. Annuler la piste OIDC spécifique à Vercel non réalisée. Utiliser FIREBASE_SERVICE_ACCOUNT_JSON comme secret d'exécution Cloudflare, vérifier le contrat réel du code serveur et les droits effectifs IAM ; privilégier ultérieurement une fédération sans clé si compatible et gratuite. Ne pas remplacer le secret Vercel existant ni révoquer une clé utilisée par la production.
- **CF02 JAUNE — adaptation runtime et gratuité.** Comparer l'adaptateur OpenNext (réutilisation du build Next existant) et vinext (recommandation Cloudflare actuelle), choisir par preuve de compatibilité, non par préférence. Qualifier Server Actions, Node.js compat, Serwist, auth/cookies, PDF/OCR, stockage, FCM/OAuth Google, tâches planifiées et liens Android ; mesurer taille compressée, CPU, requêtes et démarrage avant tout choix définitif. Limite gratuite de taille Worker 64 MiB non compressés (depuis le 04/09/2026) ; si dépassement ou CPU incompatible, découpler API et ressources statiques, réutiliser Supabase/RPC avec RLS et traitements Android locaux plutôt que souscrire une offre payante. Sources : https://developers.cloudflare.com/workers/framework-guides/web-apps/nextjs/ ; https://developers.cloudflare.com/workers/framework-guides/web-apps/opennext/ ; https://opennext.js.org/cloudflare/troubleshooting .
- **CF03 JAUNE — hébergement et transfert sécurisé.** Inventorier les noms, cibles, usages build/runtime et dépendances de toutes les variables sans exposer leurs valeurs. Transférer les valeurs publiques et secrets récupérables par canal autorisé ; reconstituer ou renouveler les secrets non exportables auprès du fournisseur. Séparer recette et production, configurer les URL de callback/redirect et cron, sans modifier Supabase Production hors mandat. Accès direct Cloudflare non établi via connecteur dédié pendant cette passe ; reprendre sur Workers & Pages, vérifier le plan Free et l'accès au dépôt privé avant création d'un environnement de qualification. Ne pas lancer un déploiement automatique de main sans préparer le contrôle de production.
- **CF04/FCM03 JAUNES — recettes et bascule.** Préparer build et preview sur environnement isolé avec SHA exact, vérifier E2E métiers, permissions, non-régression Android/Web, inscription FCM, réception à distance, destinataire, ouverture, changement de compte, révocation et refus inter-comptes ; tests sur smartphone et mesures de quotas. NAXA_BASE_URL de l'APK de recette pointe seulement vers l'hôte validé. Bascule production et retrait de Vercel uniquement après GO documenté, sauvegarde des configurations et plan de retour arrière. Aucun déploiement, build ou test de notification réelle lancé lors de cette passe ; statut global NO-GO, point de reprise M6.

## 14 décembre 2026 · Refonte, notifications et liens Android après 5c3282e · NO-GO

- Accès direct à l’assistance sous la recherche, carrousel photographique des six services, parallaxe désactivable, choix de service dans le tiroir filtrable, transitions de thème et sélection, jauge de lecture, confirmation financière animée. Aucune décision financière issue d’une animation. État indisponible sur une réservation manquante et protection des courbes sans données.
- 27 liens professionnels et cinq liens client supplémentaires. Le routage contrôle l’espace, puis les sections contrôlent le poste, les affectations et l’âge. La présentation ne remplace pas les autorisations serveur. Tests de refus inter-espaces et de sections. Aucun changement de tarif.
- Les alertes exigent une inscription explicite, la session destinataire, la permission système et le champ recipient du serveur. Déployer le serveur compatible avant utilisation du nouveau client. Un ancien message sans destinataire est ignoré. Désactivation locale avant tentative de retrait distant. Aucun déploiement effectué. Nouveau client cm.naxa.app.alpha4 à enregistrer dans naxatechnologie en conservant cm.naxa.app. Ne pas intégrer de clé privée dans Android. Vérifier ensuite inscription, réception, ouverture, changement de compte et retrait avec appareil FCM et environnement serveur configuré.
- Alpha parallèle 0.5.0 debug, APK SHA-256 a118aecad92e9cb587868af0d704ddf264f4730bb43fbcc85c8d33a2bd218c5d, signature v2. 129 tests JVM, 13 tests de rendu Robolectric API 35, 716 tests Node et contrôle TypeScript réussis. Les tests FCM serveur utilisent un transport isolé. Pas de preuve de réception distante. Les essais de présentation ne prouvent pas les écritures métier.
- Registre reproductible dans docs/android-design. 169 intentions contextualisées, 22 sous-vues, sept variantes d’étude. Contrôle DEX de 44 sources, 166 correspondances principales et trois debug. Le registre historique conserve 110 mentions partielles. Aucune certification globale par décompte. Reprendre la comparaison aux rendus sur appareil, la revue indépendante des états et mouvements, les performances, les recettes authentifiées route par route et la recette dédiée assistance audio/partage.

## 14 décembre 2026 · Android 0.5.0-alpha · Recettes de parité

- Depuis b01d361, 045b754 intègre les correctifs métier, les tests et le point d’entrée comptable. 680d064 corrige les contrats de test et ajoute la vérification PDF sur Android 15. 9195ea2 sépare les recettes par environnement. Les archives internes restent réservées à un dépôt privé.
- Comptabilité et caisse. Ouverture, contrôle, clôture et refus de mutation, vérification de l’officine, de l’acteur, des dates et justificatifs. Paiement en attente relu par propriétaire avec expiration. Les montants encaissés et la créance assureur restent distincts. Invitations livreur et personnel d’examen en HTTPS, rejet des doublons et des liens HTTP. Demande de soins, publication, carnet d’adresses et liens clients couverts par les tests ciblés ou le rapprochement du contrat RPC.
- Contrôles locaux. 169 routes sans cible absente, 166 principales et 3 de démonstration, 44 fichiers Kotlin retrouvés dans les DEX. 120 tests JVM réussis dans les configurations HTTPS et HTTP de test. 10 scénarios Compose et un contrôle du rendu des tickets sur API 35, incluant annulation, trois feuilles et deuxième feuille seule. Aucun échec ni test ignoré dans ces suites. Les tests HTTP locaux ont confirmé cinq accès et deux refus de rôle avec des données isolées.
- APK debug et APK instrumenté compilés. Signature v2 de l’application vérifiée. Empreinte SHA-256 de l’Alpha parallèle 5ac3e93a7d661d9d9cf6cd5ab4639f1c90cc962e2418ed0b22c90225614f2d02. 715 tests Node réussis. TypeScript réussi. ESLint sans erreur, 237 avertissements.
- Preuve Android 15 sur [680d064](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49177446981). TicketPdfDeviceTest écrit et rouvre les PDF A4 de trois pages et de la page sélectionnée. Parcours visiteur et récupération de compte réussis. Aucun envoi à une imprimante physique.
- 6e11133 a stabilisé le serveur de test. 27a5171 vérifie la disponibilité de la pharmacie avant la création du patient et retire le rattachement du caissier synthétique avant sa suppression. [Recette Replay](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49179348508/job/151289090930) réussie avec session réelle de test, commande à 2 500 FCFA, consentement SMS, refus, rapprochement, doublon, révocation et nettoyage. Les messages sont synthétiques. Aucun transfert d’argent. Les quatre tests de transport vérifient 22 conditions HTTP.
- Premier nettoyage de 9195ea2. Le rattachement professionnel a empêché la suppression d’un ancien utilisateur synthétique Replay. Suppression SQL directe refusée. Contrôle en lecture seule après 27a5171, un lecteur résiduel sans affectation, appareil ni session. Le dernier essai a retiré ses propres données.
- Réserve de nettoyage levée le 14 décembre 2026 après autorisation explicite. Suppression du seul compte synthétique résiduel dans Replay et de son rattachement PHARMACIE. La relecture confirme zéro compte, profil, rattachement, affectation, appareil et session pour cet identifiant. Aucune intervention en production.
- [Qualité](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49179348539) et [contrôle des secrets](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49179348529) réussis. Aucun déploiement de production. Le registre de correspondance ne certifie pas les 169 parcours authentifiés à données et droits identiques.
- [Android native build](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49179348508) réussi, six tâches validées après reprise de l’installation de l’image de l’émulateur. Le test de carte contrôle le centre blanc et l’anneau de couleur aux deux zooms.
- Réserve distincte. [Support natif](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/49178913888) sur 6e11133. La dernière tentative ne trouve pas la carte Assistance NAXA après restauration de session. La recette audio et partage d’écran reste ouverte. Reprendre sur l’état affiché au démarrage du client de test. Les modifications de 27a5171 concernent les tests de paiement et leur déclenchement.

## 13 décembre 2026 · 0.5.0-alpha · Parité et contrôles métier après 0fc6e0d · NO-GO

- Contrôle reproductible dans docs/android-design/verify_routes.py et README.md. 169 chemins Web distincts sans cible manquante. 166 vers main et 3 démonstrations vers debug. Les 44 sources Kotlin sont bien représentées par des classes DEX dans l’APK de test. Cela clôt la traçabilité des fichiers. La parité de comportement reste ouverte.
- Fiches /produit/[id] et /offre/[pharmacieId]/[produitId]. Résolution interne, filtres HTTPS sur le domaine configuré, accès client vérifié, relecture du produit et du stock, image limitée au stockage officiel avec chemin, licence et date de vérification. Zoom, nouvelle tentative et retour catalogue. Ouverture système des liens HTTPS et association du domaine non attestées.
- Le sélecteur de quantité respecte le plafond de l’offre et le verrou des réservations en cours. Une vérification défavorable bloque l’ajout. Paiement en attente distinct de la confirmation de l’officine. Actualisations de suivi sérialisées, commentaire et dialogue de réception liés à la mission.
- Build debug standard et APK de tests assemblés. 111 tests JVM réussis. Signature v2 vérifiée. SHA-256 APK interne b4f445ec3a7bc57895e74032c5801f41a6dc636735d9d7ad51c9f1af8f3036c0. Contrôles Node support, capture des notifications, Bearer et finance réussis.
- Reprise sur les parcours authentifiés comparés avec les mêmes dossiers de qualification et les mêmes droits, notamment validation officine, réception fournisseur, caisse, paiement, GPS et remise. Contrôler les variantes par rôle et les erreurs hors ligne. Réserves du registre toujours actives, notamment actions des registres, calendrier, téléphonie agent, exports et traduction. Aucun déploiement ni changement Web ou Supabase.
- 10/10 contrôles Compose Robolectric API 35 réussis, dont 6 accès et 4 composants métier avec données isolées. Les 29 images de test métier couvrent notamment les transitions du panier et de la course. Pas de transaction réseau authentifiée.

## 13 décembre 2026 · 0.5.0-alpha · Qualification après 83637ee · NO-GO

- Recherche. Transition partagée de la photo au focus, action de recherche clavier et effacement. Le titre recouvrait la photo en cours de réduction. Apparition décalée et revue des images 58 à 65. Le champ conserve sa saisie après Achats et Retour depuis Recherche revient à Accueil.
- Accès. Achats et Profil visiteur avec connexion, accès au catalogue, apparence dans le tiroir, amélioration de la barre à 320 dp. Les changements visuels ne modifient aucun droit serveur.
- Reproduction dans docs/android-design/README.md. Six scénarios Robolectric API 35 réussis, 16 rendus, 66 images chronométrées. FR-CM, tailles 320, 412 et 840 dp. Jour et nuit à 412 dp. Aucune mesure matérielle. Études de principe et registre actualisés, 191 × 7 contrôles de largeur à la dimension du prototype sans débordement horizontal détecté.
- Build local standard après la suite visuelle. 106/106 tests unitaires, APK debug et APK de tests assemblés. Scripts support natif, notifications, Bearer et finances réussis. APK interne cm.naxa.app.alpha4 code 7, SHA-256 f1834d302747601c4e2e666bf6e55fdc56d3cbcdfaf8fdd8769569dc4a5ce740. Aucun déploiement.
- Reprendre sur les fiches et la galerie de produits à partir de photos réelles, la validation officine, la progression du règlement et les missions livreur. Conserver les réserves des 169 correspondances jusqu’aux preuves individuelles. Aucun appareil ADB ni KVM local, aucune session de recette authentifiée utilisée. Tester les opérations en environnement isolé, compléter les maquettes spécifiques, comparer geste par geste et effectuer le contre-audit indépendant. Le dossier de contrôles couvre l’accès public et les états visiteurs.

## 13 décembre 2026 · Android 0.5.0-alpha · Refonte immersive en qualification · NO-GO

- Reprise depuis 641283b. Android uniquement. Continuer sur ce socle sans réinitialiser le catalogue, réécrire les moteurs ni distribuer une version partielle.
- Inventaire reproductible par `python docs/android-design/catalogue.py /tmp/naxa-atlas`. 169 correspondances du registre antérieur (110 partielles, 56 héritées, 3 démonstrations) et 22 sous-vues. Les 191 fiches sont des propositions déclinées par intention. Les sept états du prototype par fiche ne certifient ni une vue Compose distincte ni une recette réussie.
- Entrée par photo en parallaxe, gestion de la barre système, Manrope, couleurs jour/nuit, démarrage Nav3 corrigé (visibilité de WorkspaceRoute pour la sérialisation), accueil et recherche, accès directs, tiroir, quatre destinations visibles, retour vers l’accueil et conservation par onglet. Présentation métier reprise pour compte, soins, officine, finances, administration et livraison.
- Références visionnées par échantillonnage. Zee Palm inspire la recherche superposée, Kree8 la profondeur photographique au défilement, Sabir la hiérarchie des indicateurs, DailyFlutterUI le suivi par état. Vérifier séparément les transitions continues et la carte avec GPS consenti. Ne pas substituer une photo d’ambiance à une référence produit.
- Première compilation locale debug et androidTest, 106 tests JVM réussis. Contrôles Node support (accès client rétabli), notifications, Bearer et finance réussis. Premiers rendus Robolectric graphiques natifs API 35 en français. Aucun déploiement.
- Toujours ouverts : confrontation individuelle des maquettes et sous-états avec le rendu, transitions et retours, lecture TalkBack, grands caractères, tablette, hors ligne, profils authentifiés avec données autorisées, performances et vidéos sur émulateur. Conserver les réserves de parité tant que leurs preuves métier manquent. Ne pas déduire la parité d’un titre, d’un aperçu ou d’un build.

## 13 décembre 2026 · Android 0.4.1-alpha · décision NO-GO

Reprise de 0e9a349b. Les neuf lignes sans correspondance ont été traitées dans la [matrice](ANDROID_PARITE_20261212.md). Les 169 routes de référence se répartissent entre 56 correspondances héritées à vérifier, 110 partielles et 3 démonstrations debug. Ces nombres mesurent le repérage du code et ne certifient aucune parité. Le profil Google et la suspension partagent un fichier. Les deux vues de règlements partagent leur composant.

### Code et installation

- APK de test NAXA-Plus-0.4.1-alpha.apk, cm.naxa.app.alpha4, versionCode 6, SDK minimum 26. Signature v2 vérifiée, même certificat de test que 0.4.0, SHA-256 du certificat 520bd800df64b7217051495dca2980193e9d85d7427f244f25504c8e666ac58d. Empreinte SHA-256 de l’APK dce84e6747427ae89e1546fa68d67600ecf56555553f37fc9b2b49f4eb13689c. Mise à jour sur appareil non exécutée.
- Connexion Google via navigateur système, PKCE à usage unique, retour vers le formulaire Compose, contrôle de majorité, consentements et validation par naxa_complete_google_profile. Fiche explicative de suspension depuis la connexion. Un refus général ne permet pas de conclure à un impayé. Les simulations OTP, tableau de caisse et parcours de caisse sont réservées au debug et isolées des écritures métier.
- Services Android ajoutés dans src/app/api pour les règlements administratifs, les destinations, les comptes marchands partenaires et les reçus promoteur. Le contrôle des sessions v1 consulte naxa_active_role_partner et recoupe le poste et l’adhésion. Le contrat SQL retrouvé dans les migrations 20261111120000 et 20261116193330 ne prouve pas sa présence sur la cible. Périmètre pris en charge pour les paiements partenaire limité aux propriétaires et gestionnaires habilités. Aucun changement des pages Web, PWA, fonctions SQL ou workflows. Aucun déploiement.
- La confirmation repose sur la vérification explicite de l’encaissement, le contrôle de révision et les RPC de décision existantes. La lecture préalable de la révision et la mise à jour du statut de vérification sont distinctes de la transaction RPC. Tester les courses concurrentes et les réponses perdues avant exposition. Une réponse incertaine impose la relecture du dossier avant toute nouvelle tentative.

### Preuves locales

- Gradle 8.11.1, JDK 17, SDK 36, -PNAXA_PARALLEL_ALPHA=true. :app:testDebugUnitTest, :app:assembleDebug et :app:assembleDebugAndroidTest réussis. 103 tests sur 25 suites, zéro échec, erreur ou omission. Tests instrumentés compilés uniquement. ZIP, manifeste, configuration publique et signature vérifiés.
- TypeScript sans émission et génération des types Next.js réussis. Scripts test-native-support-android, test-android-notification-capture et test-native-bearer-api-contract réussis. Neuf scénarios locaux via node scripts/test-android-finance.cjs, y compris dossiers incomplets, preuve, révision, répétition et cloisonnement.
- Dans une copie de travail isolée avec dépendances, node scripts/test-android-finance-http.cjs a lancé Next.js et un double Supabase local. Cinq réponses autorisées vérifiées et deux refus interprofils 403. Huit appels locaux sans jeton ont renvoyé 401. Aucune preuve de transaction ou d’accès Supabase en production.

### Reprise à la prochaine étape

1. P0 · Qualifier ce commit en environnement isolé avec les fonctions SQL et des comptes de recette. Vérifier la présence de naxa_active_role_partner avant mise en service et le refus en cas de poste expiré ou ambigu. Vérifier l’autorisation du retour OAuth cm.naxa.app.alpha4://oauth/google dans la configuration de qualification. Rejouer connexion Google et interruption de session. Confirmer le diagnostic d’officine suspendue avec une source autorisée.
2. P0 · Recetter les quatre services avec un administrateur, un promoteur et deux partenaires distincts. Tester les doubles décisions, le changement de compte, l’impression et la relecture des reçus. Les services ne sont pas déployés. Pas de migration ni de paiement réel effectué. Ne jamais embarquer la clé serveur dans le client.
3. P1 · Reprendre les 110 lignes partielles et 56 héritées avec des résultats exécutés par rôle. Priorités sur le paiement après accord, le GPS, la remise, l’OCR des preuves, l’historique de capture, la réouverture après interruption, le hors connexion et la conformité UI sur émulateur. Aucune accélération KVM disponible ici. Conserver les réserves du 0.4.0 non explicitement levées. Signature commerciale et Push de la variante de diffusion restent à qualifier. Le matériel physique et le visa pharmacien restent hors mandat.

## 13 décembre 2026 · NAXA+ Android 0.4.0-alpha · parité non certifiée

Reprise du commit 2777eba3 sans modification Web, PWA, serveur, base ou workflow. Candidat local de test uniquement. La clé de test de 0.3.1 n’était plus disponible. L’Alpha 4, cm.naxa.app.alpha4, code 5, Android 8 ou supérieur, s’installe à côté de l’Alpha 3 et exige une nouvelle connexion. Ne pas désinstaller l’ancienne variante pour migrer les données locales. Push Firebase de cette variante parallèle non qualifié.

### Évolution et preuves

1. Navigation 3, tiroir par profil, choix du périmètre officine. Entrée distincte Équipe d’assistance depuis la connexion. Dossiers agents, administration, messagerie, pilotage et indicateurs PDF/CSV. Les API exigeant des cookies utilisent une session distincte en mémoire avec authentification explicite.
2. Postes métier. Référentiels et synthèses comptables, habilitations de caisse, droits, abonnement promoteur, ordonnances et messagerie. Dossiers de suivi sous consentement, demande, justificatifs, convention et disponibilités. Synthèse des rendez-vous du centre, préférences de langue et numéro payeur chiffré par utilisateur. Aucun paiement ni décision clinique réelle exécuté.
3. Compilation locale Gradle 8.11.1, JDK 17, SDK 36, option -PNAXA_PARALLEL_ALPHA=true. Correction de la fermeture du PDF puis extraction de ToolsContent après erreur D8. Dernier build réussi pour :app:testDebugUnitTest, :app:assembleDebug et :app:assembleDebugAndroidTest. 88 tests sur 20 suites, contre 61 sur 13. Zéro échec, erreur ou test ignoré. Scripts test-native-bearer-api-contract (4/4), test-android-notification-capture et test-native-support-android réussis. Tests instrumentés compilés uniquement. Aucun émulateur exécuté. Appareils physiques et visa pharmacien hors périmètre.
4. Intégrité ZIP, configuration publique et signature v2 vérifiées. SHA-256 de l’APK 0325a87f2d51615e609e0ce1a67edba4730f6bf29ae3a4a5aa4e263e0d13494e. Empreinte du certificat de test 520bd800df64b7217051495dca2980193e9d85d7427f244f25504c8e666ac58d.
5. [Matrice de parité](ANDROID_PARITE_20261212.md) sur 169 routes. 56 correspondances héritées à vérifier, 104 partielles contre 62, 9 à rapprocher contre 51. Le delta de 42 inclut des alias et des pages à accès bloqué. Aucune équivalence complète ne se déduit de ces comptages.

### Point de reprise et réserves

- P0 · Identité et paiements. Le serveur src/app/api/v1/auth/session/route.ts renvoie partner_context_unresolved, sans identifiant actif. Conserver le refus. Les paramètres de rappels et la consultation partenaire sont codés mais non accessibles via cette session. Les deux pages de règlements du pilotage, la configuration marchande partenaire et le reçu promoteur exigent un contrat serveur autorisé. Aucun secret privilégié embarqué. Le paiement promoteur garde l’intention en mémoire et sa reprise après interruption reste à traiter.
- P1 · Accès et métiers. Compléter le parcours Google avec session Google valide (migration 078), distinguer la suspension d’officine du refus générique PROFILE_INACTIVE, sans exposer de motif supposé. Compléter les sections dynamiques du pharmacien, l’envoi de rappels J-1, les mutations partenaire, les exports comptables audités, les appels côté agent et les notifications temps réel. Rejouer les droits, refus, révocations, erreurs réseau et scénarios avec comptes de qualification. Vérifier commande après accord, GPS et remise sur la version intégrée.
- P1 · Android. Tester les écrans de la matrice en mode clair et sombre, petits et grands formats, restauration, retour prédictif, accessibilité et hors connexion. Traduction partielle. La compilation et les tests unitaires ne qualifient ni la conformité visuelle ni les échanges réels avec le serveur.
- P2 · Trois références de démonstration restent distinguées des six routes métier sans rapprochement. Il s’agit de /demo/otp, /pharmacie/caisse/maquette-visuelle et /pharmacie/caisse/parcours-ui. Ne pas introduire de données de démonstration dans les parcours de production.

## 12 décembre 2026 · NAXA+ Android 0.3.1-alpha · parité non certifiée

Reprise de 25ddf6d5. Le candidat de test porte le code version 4, l’identifiant cm.naxa.app.alpha3 et le nom NAXA+ Alpha 3. Android 8 minimum. La signature de test permet la mise à jour de 0.3.0-alpha produite ici. L’installation coexiste avec 0.2.0-alpha et requiert une connexion distincte. Aucun changement au Web, à la PWA, au serveur ou aux bases.

- Accès et profils. Navigation 3 vers le profil du poste, modification des coordonnées administrateur, affectations personnelles et acceptation d’une invitation livreur ou centre par lien collé depuis le tiroir client. La session est relue après acceptation. Centre d’aide enrichi des huit rubriques de sécurité adaptées au scanner Android.
- Patient. Posologies du compte avec horaires distincts, sans prescription générée. Les horaires sont synchronisés et le Push natif de la variante parallèle reste indisponible. Fiche produit, disponibilité d’une offre et reçu de caisse depuis le suivi avec QR et code manuel. Le premier test positif sur un ticket valide a identifié une incompatibilité de lecture des nombres JSON. Conversion décimale corrigée, tests positifs et refus rejoués avec succès.
- Gestion. Consultation des dossiers, événements et conventions d’assurance. Déclaration d’abonnement pour propriétaire et décision administrative après contrôle. Aucun encaissement, accord ou autre opération réelle effectué pendant les tests.
- Verrou confirmé dans le code de référence, src/app/api/v1/auth/session/route.ts lignes 76 à 155 et 190 à 200. La branche des membres renvoie partner_context_unresolved et aucun identifiant partenaire actif. Conserver le refus tant qu’un contrat serveur n’a pas résolu le poste actif. Les écrans partenaires restent inaccessibles dans ce cas. La route de rotation du mot de passe agent et la clôture comptable Web dépendent également d’une session serveur à traiter hors du périmètre Android seul.
- Preuves locales de cette révision. Gradle 8.11.1, JDK 17, SDK 36, -PNAXA_PARALLEL_ALPHA=true, :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest réussis. 61 tests sur 13 suites, aucun échec, aucune erreur ou omission. Contrats Bearer 4 sur 4, capture Android et support Android réussis. Intégrité ZIP, manifeste, présence de la configuration publique et signature v2 vérifiés. SHA-256 dee58fbf5109a107e94139f4dbeda538bc7a935610800d54cd2304e7550cc232. Tests instrumentés compilés seulement. Aucun KVM local. Aucune CI déclenchée, aucune livraison en production.
- Reprise suivante dans [la matrice](ANDROID_PARITE_20261212.md). 15 rapprochements supplémentaires après la première étape. Sur les 169 routes, 56 correspondances héritées à vérifier, 62 partielles documentées et 51 sans rapprochement. Il reste notamment le support agent, le pilotage et les règlements, les habilitations, le suivi professionnel, les conventions et les écrans invités. Conserver la distinction entre preuve de compilation, preuve de parcours à droits réels et validation visuelle. Tester les mouvements, tablettes et interruptions réseau sur la version exacte. Ne pas reprendre les tests physiques exclus du mandat.

## 12 décembre 2026 · Android 0.3.0-alpha · point de reprise ouvert

Base Git 8051a36 sur main. Android uniquement. Web, PWA, serveur et base inchangés. Ne pas assimiler cette Alpha à une certification de mise en service.

1. Navigation 3 et Compose. Nouveaux accès depuis l’accueil client, le profil, les tiroirs métiers et le centre d’aide hors ligne de 26 réponses. Les univers configurables passent par get_universe_public_status. Le défaut de statut bloque le catalogue concerné.
2. Marketplace authentifiée. Parapharmacie et Bébé & Maman avec contrôle des produits, du propriétaire, du prix et des quantités avant envoi. Reçu partenaire, choix Orange Money ou MTN MoMo, composeur, déclaration manuelle et vérification du reçu. Examens par centre et créneau. Gardes, adresse par défaut et demande de soins sans géolocalisation via request_home_service. Aucun paiement ni envoi de données patient effectué pendant la compilation.
3. ERP et centres. Ajouts par poste dans ProfessionalRegister et NativeOperations. Plan comptable, service du pharmacien et du comptable, historique du stock, incidents, messages, équipements et maintenance, interventions et registres administratifs. Les listes de consultation ne remplacent pas les commandes de gestion.
4. Preuves locales. Gradle 8.11.1, JDK 17, SDK 36, option -PNAXA_PARALLEL_ALPHA=true, :app:testDebugUnitTest et :app:assembleDebug réussis. 55 tests sur 12 suites dont 10 nouveaux, zéro échec, erreur ou test ignoré. Contrat scripts/test-native-support-android.cjs réussi. Aucune WebView ajoutée. Signature de test v2 vérifiée avec apksigner. APK SHA-256 ff44a2ed55b9db1b87311dcbd862c0feca7545ae4416f2dcc7de42f21ae858e6. Identifiant cm.naxa.app.alpha3, SDK minimal 26. La signature diffère de 16fe9110. Installation séparée et nouvelle connexion nécessaires. Pas de configuration Firebase pour ce nouvel identifiant. Le build habituel conserve l’identifiant et le client Google d’origine.
5. Reprendre dans [la matrice Android](ANDROID_PARITE_20261212.md). Sur les 113 lignes ouvertes, 47 ont maintenant une correspondance partielle documentée et 66 restent à rapprocher. Examiner en priorité les profils et invitations, le support agent, les reçus, les habilitations, les conventions et le suivi professionnel. Compléter aussi les écritures de clôture via un accès serveur compatible avec la session Android, les règlements, l’édition des comptes, les exports, les actions administrateur et les écrans invités. Aucun accès privilégié dans l’application. Conserver les restrictions métier des espaces en attente d’activation.
6. Recette restante sur la révision exacte. Parcours connectés avec comptes de qualification par rôle, refus, doubles envois, concurrence, restauration, paiements de test, GPS et réception, rotation, thème sombre, écrans étroits et tablette. Pas de KVM local ni de preuve de rendu de cette révision. Ne pas reporter la preuve émulateur de 3bdbbc3f. Aucun appareil physique ni validation pharmacien dans ce périmètre.

## 12 décembre 2026 · Android NAXA+ natif, parité ouverte

Construction écran par écran en Kotlin et Compose Material 3. Navigation 3 en 1.1.0-alpha05, compilation SDK 36. Aucun écran WebView. Conserver le Web comme référence métier et vérifier les actions, permissions, erreurs et états visuels de chaque écran avant de le qualifier. [Rapprochements par route](ANDROID_PARITE_20261212.md) pour les 169 fichiers Web, dont 56 correspondances candidates et 113 à examiner. Les registres partagés ne prouvent jamais la fin d’un parcours.

- Sources 2d33c0a8, 4cccb916, ce7a66d4, 3bdbbc3f et 16fe9110 sur main. Ajouts sur l’inscription, la récupération, le dossier patient, la livraison, la caisse, les inventaires, les consultations, le pilotage, les invitations, les conventions et l’apparence. Les appels utilisent les services existants et les droits du compte connecté.
- APK de test 0.2.0-alpha, application cm.naxa.app, Android 8 minimum. Signature debug v2 vérifiée. SHA-256 c34776d463fc2fd078b5aa9b13f1e1bd1d62b6b57b4ed01846937816fa2345ad. Services réels configurés. Aucun déploiement, aucune migration ni écriture de recette sur la production.
- Sur 16fe9110, assembleDebug, assembleDebugAndroidTest et testDebugUnitTest réussis localement, 45 tests réussis. Contrôles de marque, capture, authentification Bearer et assistance natifs réussis.
- Recette émulateur sur 3bdbbc3f [Android 15](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48898121557). La révision 16fe9110 ajoute ensuite le thème, le logo et la visibilité du mot de passe.
- Restent ouverts les formulaires et opérations sans équivalent démontré, dont la comptabilité avancée, les règlements, les parcours administrateur, les examens, les services partenaires et le suivi GPS continu. La résolution du partenaire dépend de naxa_active_role_partner, absente lors du contrôle distant. Vérifier la réception des codes, les paiements, les droits croisés et les parcours sur appareil avant toute clôture. Aucun verdict global de parité.

## Règles opérationnelles courantes

- Lire `AGENTS.md` avant toute intervention et travailler sur `main`, sans créer de nouvelle branche.
- Ne pas créer de PR. Les fusions de branches ne sont effectuées que sur ordre explicite de l'utilisateur ; l'ordre du 13/11/2026 concernant les branches parallèles recensées a été exécuté.
- Ne pas déployer et ne pas toucher à Supabase Production sans autorisation explicite correspondant à l'opération.
- Vérifier le HEAD réel et les preuves sur le SHA exact ; une PR fusionnée établit l'intégration Git, pas la réussite des tests, du build, de la CI ou de la Production.
- Garder les anciennes observations QA comme archives. Ne pas reprendre une ancienne branche comme branche active sur la seule base de ce journal.

## Journal de continuité — fusion des branches parallèles (13/11/2026)

- `main` était au SHA `722ecf3a642000085334fb92e78b38ab56245458` juste avant cette mise à jour documentaire.
- PR #102 — source `3c76a1f0bddcc0aeb00b6f2689bdba7922341dc2`, fusion `6eb5bd0c58bd818a866c71ec7f50ee4f83a2806b` : [PR #102](https://github.com/audreymendomo23-netizen/NAXA/pull/102).
- PR #104 — source `6312f8f3365f142c014638e53f9a828516ecb5f1`, fusion `c70e18c5f8ae7c5f7db2456a6c3b5920b9c70a3f` : [PR #104](https://github.com/audreymendomo23-netizen/NAXA/pull/104).
- PR #105 — source `19a47178e3347014c4bd1a84f06dde2484a93779`, fusion `f80939f60fadbd700204b71bccd1aa9b67b18f52` : [PR #105](https://github.com/audreymendomo23-netizen/NAXA/pull/105).
- PR #106 — source `f7654c3323d899e5a5845c70a52bf9b9fd9dc69d`, fusion `35ae6dfb06e1a3eaf64697904f431a2b0f268695` : [PR #106](https://github.com/audreymendomo23-netizen/NAXA/pull/106).
- Chaque PR a été relue après fusion : `closed`, `merged=true`, base `main`. Les comparaisons GitHub des quatre SHAs sources avec `main` indiquent `behind_by=0`.
- La branche `qa/e2e-stabilisation-20261106`, HEAD `f4edd8579971347aa090bf810e4357eca1ea26f8`, était déjà intégralement contenue dans `main` (`behind_by=0`) ; aucune fusion supplémentaire n'était requise.
- Contrôles de qualité : les quatre workflows GitHub Actions `NAXA quality` étaient en échec. #102/#104/#105 : 357/376 tests réussis, 19 en échec ; #106 : installation npm bloquée par le conflit ESLint 8 / peer ESLint >=9. Aucun vert CI n'est revendiqué.

## Archives historiques antérieures au 13/11/2026

## Chevauchements d'authentification identifiés
- Inscription/téléphone : `fix/signup-phone-validation` (validation 073), `fix/signup-trigger-production` (déclencheur/migration 074) et `feat/naxa-messagerie-profil-yaounde` (PR #56, onboarding et correctif téléphone). Même domaine et cause apparentée, mais périmètres techniques distincts ; vérifier les commits/migrations pour confirmer le chevauchement exact.
- OTP : `fix/auth-restore-otp-flow` (PR #57, restauration du modèle OTP) puis `fix/auth-signup-feedback-otp` (PR #58, compte à rebours, renvoi et erreurs). Branches empilées : complémentaires, pas strictement identiques.
- Identité visuelle : `feat/auth-water-bubbles` (PR #59, bulles animées) puis `feat/auth-visual-identity` (PR #60, composants et parcours visuel). Branches empilées et complémentaires.
- Sessions : `feat/session-audit` (PR #42, audit SQL) et `feat/login-session-limit` (PR #43, réponse de connexion et journalisation). Même fonctionnalité globale, couches DB/application complémentaires.
- Navigation/connexion : `fix/accueil-footer-signature-verte` (PR #54) et `feat/logo-navigation-role` (PR #52) touchent aussi la redirection selon le rôle. `fix/login-page-layout-20261012` (PR #62) porte principalement sur la connexion pharmacie et le mode hors ligne, et peut croiser la page de connexion sans être équivalent aux branches OTP.

## État de validation
Les descriptions de PR fournissent les périmètres ci-dessus, mais ne constituent pas à elles seules une preuve que toutes les branches passent la CI ni que leurs changements sont dans main. Les tests CI doivent être vérifiés sur le SHA exact de chaque branche avant toute décision.

## Journal de continuité
- 2026-10-13 : inventaire GitHub des branches d'authentification et lecture des descriptions de PR. Aucun code n'a été modifié par cette étape. Le document est le seul fichier que les commits de continuité peuvent modifier.

## Fiche de cette branche
Branche : `feat/auth-water-bubbles`
PR #59 : fond animé de bulles sur connexion, inscription et mot de passe oublié. Validation CI et aperçu mobile à confirmer selon la description de PR.

## Prochaine action autorisée
Vérifier l'état Git/PR/CI et les différences réelles avec les branches apparentées. Toute modification future reste limitée à ce document, sauf nouvelle autorisation explicite.

## Journal de continuité — point 1 : identité visuelle (2026-10-13)
- Autorisation utilisateur reçue pour corriger le lot identité visuelle avant le test final pré-déploiement.
- Branche active : `feat/auth-water-bubbles`; commit de correction code précédemment relevé : `4c184af270d7ef9ed82cdeb68e3ef098a6ad5b1a`.
- Correction ciblée dans `src/components/BullesAuthentification.tsx` : lorsque `prefers-reduced-motion` est actif, le canvas est dessiné sans boucle permanente de requestAnimationFrame; il est redessiné après redimensionnement. Les animations restent désactivées.
- PR #63 : https://github.com/audreymendomo23-netizen/NAXA/pull/63 — ouverte et non fusionnée à la dernière vérification rapportée.
- Un aperçu Vercel a précédemment été signalé prêt sur le SHA `c4316a3619115f2597828ab8e29ed7fa71b2d4d2` : https://naxa-git-feat-auth-water-bubbles-naxa3.vercel.app/connexion. Ce résultat ne prouve pas le succès des vérifications de code.
- Blocage CI : CircleCI `ci/circleci: quality = failure` sur le SHA `c4316a3619115f2597828ab8e29ed7fa71b2d4d2`, pipeline 1419 : https://circleci.com/gh/audreymendomo23-netizen/NAXA/1419. Les logs détaillés n'étaient pas accessibles via les outils disponibles; cause racine non établie. Ne pas déclarer le point vert sans preuve.
- Tentative antérieure de synchroniser la branche avec `main` bloquée par les contrôles de sécurité de l'outil GitHub; aucune synchronisation ni commit de fusion n'a été effectué. Ne pas contourner ce refus.
- Aucun merge, aucun déploiement Production, aucune écriture Supabase Production.

## RÈGLE ABSOLUE — continuité à chaque réponse
Cette procédure est obligatoire à chaque réponse liée à NAXA, y compris une réponse courte, une clarification, un audit, un blocage, une demande de code ou une réponse indiquant qu'aucun changement de code n'est nécessaire. La continuité est une tâche de livraison, pas une intention facultative.

Avant de terminer chaque intervention :
1. Lire l'état actuel du document et vérifier les faits nouveaux sur le dépôt, les branches, les PR et les contrôles pertinents.
2. Ajouter les faits nouveaux vérifiés, les actions réellement exécutées, les résultats, les liens de preuve, les blocages et la prochaine action autorisée. Éviter les doublons; ne pas écraser l'historique utile.
3. Enregistrer le document sur la branche existante autorisée, sans commit direct sur `main`, sans nouvelle branche et sans modifier d'autres fichiers sous cette autorisation.
4. Relire le document enregistré et vérifier le commit résultant.
5. Dans la réponse finale, indiquer le chemin, la branche, le commit confirmé et le lien.

Interdiction de prétendre qu'une mise à jour a été enregistrée si l'opération ou sa vérification a échoué. Si l'accès ou l'écriture est impossible, terminer par « CONTINUITÉ NON ENREGISTRÉE — BLOCAGE », nommer la cause vérifiée et maintenir cette mise à jour comme prochaine action obligatoire. Un texte dans le chat seul ne constitue pas une mise à jour du dépôt.

Respecter en toutes circonstances les règles NAXA : aucun commit direct sur `main`; aucune fusion ni aucun déploiement Production sans autorisation explicite; pour un déploiement, attendre exactement `OUI, DÉPLOIE`; Supabase Production en lecture seule; aucun secret affiché; aucun contournement de refus de sécurité; aucune dépense ou souscription sans autorisation; aucun travail Jobly pendant une tâche NAXA. Aucun statut « vert » sans preuve réelle sur le SHA exact.

## Journal de continuité — message de crédits (2026-10-13)
- L'utilisateur a fourni le message suivant d'une plateforme de build : « Build could not be completed because you are out of credits »; renouvellement annoncé le 7 novembre 2026; offre suggérée : Performance à partir de 15 $/mois avec 30 000 crédits supplémentaires par cycle.
- Ne pas attribuer ce blocage à une plateforme ou à un contrôle précis sans vérification des journaux.
- Décision : aucune souscription payante recommandée ni autorisée. Le manque de crédits signifie que ce build n'a pas abouti; ce n'est ni une preuve d'échec du code ni une preuve de réussite.
- État du point 1 : NON VERT. Les prévisualisations précédentes avaient été signalées READY/success, mais CircleCI quality était en échec sur le SHA vérifié le plus récent dans les informations disponibles; logs détaillés et cause racine toujours à obtenir.
- Prochaine action : identifier la plateforme et le build concernés, retrouver les logs CircleCI détaillés ou un rapport d'échec équivalent, corriger seulement la cause démontrée, puis exécuter et vérifier les contrôles sur le SHA exact. Ne pas fusionner ni déployer avant CI verte et validation utilisateur.

## Journal de continuité — solution alternative de vérification CI (2026-10-13)
- Recherche documentaire effectuée sur les docs officielles GitHub Actions et CircleCI.
- Recommandation principale : évaluer un workflow GitHub Actions indépendant qui exécute les contrôles de qualité et SQL sur le SHA du commit/PR, avec logs natifs et statuts visibles depuis GitHub. Cela fournit un deuxième vérificateur accessible via le connecteur GitHub, sans dépendre des logs de l'interface CircleCI.
- Coût : selon la documentation officielle GitHub, les runners standards hébergés par GitHub sont gratuits pour les dépôts publics; pour les dépôts privés, les minutes gratuites dépendent du forfait et l'usage excédentaire peut être facturé. Sources : https://docs.github.com/en/actions/concepts/billing-and-usage et https://github.com/github/docs/blob/main/content/billing/concepts/product-billing/github-actions.md. Avant activation, confirmer la visibilité du dépôt et ne jamais configurer de runner plus grand ou de dépense payante.
- Alternative de diagnostic sans migrer la CI : CircleCI expose une API officielle permettant de consulter pipelines, workflows et jobs; l'API nécessite un jeton personnel CircleCI et les autorisations correspondantes. Source : https://circleci.com/docs/guides/toolkit/api-developers-guide/. Aucun jeton n'a été demandé, créé, stocké ou affiché dans cette intervention.
- Limite : la documentation web ne prouve pas que le workflow GitHub Actions existe déjà dans NAXA, ni que les tests sont configurés pour y tourner. Aucun workflow, fichier de configuration, secret ou code applicatif n'a été modifié; seule cette continuité a été mise à jour.
- Prochaine étape proposée, nécessitant autorisation explicite de modification de configuration : examiner les workflows GitHub Actions déjà présents; s'il n'en existe pas, préparer un workflow de validation en lecture seule sur PR/commit, reproduisant les checks qualité et SQL sans toucher à Production. Faire valider le plan avant toute modification. Le statut CircleCI reste non vert tant que son échec n'est pas expliqué; un nouveau workflow vert serait une preuve indépendante, pas la preuve que CircleCI est réparé.


## Journal de continuité — vérification du quota GitHub (2026-10-13)
- Vérification via le connecteur GitHub : le dépôt `audreymendomo23-netizen/NAXA` est bien en visibilité **private**, branche par défaut `main`. Preuve : https://github.com/audreymendomo23-netizen/NAXA.
- Contrôle CI sur le SHA `4c184af270d7ef9ed82cdeb68e3ef098a6ad5b1a` : `ci/circleci: quality = failure`, pipeline 1415 : https://circleci.com/gh/audreymendomo23-netizen/NAXA/1415. La recherche des exécutions GitHub Actions associées à ce SHA n'a retourné aucune exécution.
- Limite importante : les outils GitHub disponibles ne donnent pas accès au tableau de facturation/consommation Actions du compte. Je ne peux donc pas confirmer directement le solde exact de minutes ni la date de réinitialisation. L'affirmation selon laquelle le quota est épuisé reste à confirmer par la page Billing du compte, mais elle est cohérente avec un dépôt privé et un message de limite/credits fourni par l'utilisateur.
- Documentation officielle : sur les dépôts privés, les minutes GitHub Actions sont limitées par le forfait et le dépassement peut être bloqué si aucun moyen de paiement valide n'est configuré; les runners standards sont gratuits sur les dépôts publics. https://docs.github.com/en/actions/concepts/billing-and-usage. Aucune modification de visibilité du dépôt, aucune dépense et aucun changement CI effectués.
- Conclusion opérationnelle : ne pas compter sur GitHub Actions hébergé tant que le quota privé n'est pas confirmé/rétabli. Ne pas rendre le dépôt public pour contourner la limite. Le CI CircleCI reste en échec sur le SHA vérifié; aucune preuve de CI verte n'a été obtenue.
- Prochaine action : vérifier le quota exact dans https://github.com/settings/billing (usage GitHub Actions / budgets), sans activer de paiement. Ensuite, choisir un runner externe gratuit compatible avec le dépôt privé, ou attendre le renouvellement du quota, avant de modifier la configuration CI.


## Journal de continuité — vérification GitHub et feedback PR (2026-10-13)
- État actuel de la PR #63 vérifié via GitHub : ouverte, non fusionnée, branche source `feat/auth-water-bubbles`, SHA de tête `be866cbd71520c4246644bbc04275caba24c2acb`. Aucun commentaire humain ni review soumise, aucun thread de review en ligne. Les seuls retours visibles sont des bots de déploiement.
- Feedback Vercel : Preview READY sur le SHA `be866cbd...`, déploiement `2iCajveNHPt12ToPj3nnHs3yuNec`, URL https://naxa-git-feat-auth-water-bubbles-naxa3.vercel.app. Commentaire GitHub daté du 13 octobre 2026 à 00:36 UTC.
- Vérification du statut GitHub sur ce SHA : `ci/circleci: quality = failure`, pipeline 1425 https://circleci.com/gh/audreymendomo23-netizen/NAXA/1425. Ce statut rouge ne doit pas être confondu avec la disponibilité d'un aperçu.
- État public de GitHub Status consulté : services actuellement « All Systems Operational ». L'historique mentionne un incident Actions / Pull Requests / Issues le 12 octobre 2026, avec mitigations et surveillance; cet incident passé ne suffit pas à expliquer l'échec CircleCI actuel. Source : https://www.githubstatus.com/.
- La page Billing et le feedback exact du quota privé ne sont pas accessibles via les outils disponibles. Le quota ne peut donc pas être confirmé à distance; il faut consulter la page de facturation de l'utilisateur.
- Aucun code applicatif modifié, aucune action de facturation, aucune modification de visibilité, aucune fusion ni aucun déploiement Production. La mise à jour de continuité précédente est le seul commit récent sur la branche.
- Prochaine action : obtenir les logs détaillés de CircleCI pipeline 1425 ou la cause exacte du message de quota dans GitHub Billing; ne pas traiter les succès de preview comme preuve de CI complète.


## Journal de continuité — nouvelle vérification CI GitHub (2026-10-13, reprise utilisateur)
- Relecture directe de la PR #63 : https://github.com/audreymendomo23-netizen/NAXA/pull/63. Elle est toujours ouverte. La tête de branche actuelle retournée par GitHub est désormais `e8db412820cd963281d48628ece3cbd5f417801f` (la vérification précédente avait relevé `be866cbd...`; l'état de tête a avancé depuis).
- L'API GitHub Actions a retourné `total_count: 0` pour les exécutions associées à ce SHA. Cela ne change pas le statut CircleCI.
- Tentative de lecture de la page CircleCI 1427 par l'outil web : inaccessible (erreur de lecture). Les outils GitHub disponibles ne fournissent pas les logs internes CircleCI. La cause racine du statut `quality = failure` n'est donc toujours pas déterminée; aucune correction de code ne doit être devinée.
- Vérification documentaire du statut public CircleCI : son historique signale plusieurs incidents d'exécution début octobre 2026, dont une perturbation du 9 octobre résolue le 10 octobre. Rien dans ces incidents ne prouve que le pipeline 1427 est affecté. Source : https://status.circleci.com/history.
- Aucun code, workflow ou réglage CI modifié; aucun nouveau pipeline déclenché, aucun paiement, aucune fusion et aucun déploiement Production. Seul ce document de continuité est mis à jour.
- Prochaine action : récupérer le détail du job `quality` de pipeline 1427 depuis les logs CircleCI ou une API autorisée; ensuite seulement identifier la cause et proposer une correction ciblée. CI toujours NON VERTE.


## Journal de continuité — recherche multi-options pour débloquer la CI (2026-10-13)
- Nouvelle vérification du code CI sur `feat/auth-water-bubbles` : `.circleci/config.yml` existe (blob `cb3398a2fbd45fa87cfa1701b3ec881c18079f98`). Le job `quality` exécute successivement `npm install --no-audit --no-fund`, `npx tsc --noEmit`, trois scripts de tests Node, `npm run lint` et `npm run build`. Le script `lint` dans `package.json` est `next lint`; les dépendances Next 14.2.15 et ESLint 8.57.1 sont déclarées. `.eslintrc.json` existe et désactive `react/no-unescaped-entities`. Aucun `package-lock.json` n'a été trouvé à la racine de cette branche. Ces faits identifient les étapes à examiner, mais ne prouvent pas laquelle échoue dans le pipeline 1427.
- Statut public CircleCI consulté le 13 octobre : « All Systems Operational ». Historique officiel : incident du 9 octobre 2026 ayant affecté pipelines/workflows/jobs, interface et API entre 11:15 UTC et 23:47 UTC; résolu le 10 octobre. Ce contexte justifie de vérifier les détails du job, mais ne permet pas d'attribuer l'échec du pipeline 1427 à l'incident. Source : https://status.circleci.com/.
- Documentation officielle CircleCI : l'API v2 permet de lire pipelines, workflows et jobs, mais les appels API nécessitent un jeton personnel CircleCI. Sources : https://circleci.com/docs/api/v2/ et https://circleci.com/docs/guides/toolkit/api-developers-guide/. Aucun jeton CircleCI n'est disponible via les outils connectés dans cette session; aucun secret n'a été demandé ni enregistré.
- Documentation officielle GitHub : Actions sur dépôt privé consomme le quota inclus au forfait et peut être bloqué au-delà si aucun moyen de paiement valide n'est configuré; les runners auto-hébergés ne facturent pas de minutes Actions, mais l'utilisateur supporte le coût matériel/serveur. Sources : https://docs.github.com/en/actions/concepts/billing-and-usage et https://docs.github.com/en/actions/concepts/runners/self-hosted-runners. Ne pas supposer qu'un runner auto-hébergé est gratuit en coût total si aucun ordinateur/serveur déjà disponible.
- Documentation officielle GitLab : les runners hébergés consomment les minutes de calcul du namespace; le quota Free documenté est de 400 minutes/mois. Sources : https://docs.gitlab.com/ci/runners/hosted_runners/ et https://docs.gitlab.com/ci/pipelines/compute_minutes/. Le GitLab de test déjà utilisé reste une preuve de diagnostic seulement, pas la preuve que le contrôle CircleCI de la PR est vert.
- Options à proposer à l'utilisateur, sans changement CI effectué : (A) obtenir les logs via l'API CircleCI avec un jeton personnel temporaire créé par l'utilisateur et fourni dans un canal sûr — voie la plus directe pour corriger la cause réelle; (B) demander une autorisation de modification de configuration pour ajouter un workflow GitHub Actions de vérification, en choisissant explicitement entre quota hébergé privé (peut être bloqué) et runner auto-hébergé sur une machine déjà disponible (pas de minutes Actions, mais maintenance/coût machine); (C) faire tourner une validation indépendante sur runner GitLab existant, en gardant la réserve que cela ne rend pas le statut CircleCI vert; (D) examiner un ajustement ciblé du job CircleCI après récupération des logs, notamment verrouillage des dépendances (pas de lockfile trouvé), étapes `next lint`/TypeScript/build et scripts de test. Ne pas choisir ni implémenter une option sans autorisation de changement appropriée.
- Aucune modification de code, de configuration CI ou de facturation n'a été faite; seule cette continuité est modifiée. La CI demeure NON VERTE; cause racine non établie.
- Prochaine action recommandée : voie A pour obtenir immédiatement le journal exact du job `quality` du pipeline 1427; si impossible, choisir explicitement B ou C comme contrôle indépendant, sans le présenter comme une réparation de CircleCI.


## Journal de continuité — diagnostic indépendant GitLab option C (2026-10-13)
- À la demande de l'utilisateur, contrôle sur le projet GitLab de test ID `87443849`, branche `gl-ci-test`, sans modifier le code applicatif ni `.gitlab-ci.yml`.
- Branche du banc de test vérifiée : SHA `61f5cca799f04722e46925741cd25779df569c79`, commit « fix(ci): retirer les signatures d'API obsolètes de migration 020 ». Le runner GitLab partagé est en ligne (runner ID `54907241`, type instance/shared, Linux amd64).
- Pipeline historique `2933568751` terminé `success` le 10 octobre, job `17080961731` en 24,48 s. Son journal indique `FINAL_FAILURE_COUNT=0` et `RESULT PASS` pour les migrations listées, de `migration_015...` à `migration_068...`; le journal complet indique aussi `migration_012a_can_access_pharmacy.sql`, `migration_019a_naxa_can.sql` et les migrations 020 PASS. L'exécution de test a rejoué le schéma puis les migrations dans PostgreSQL 17 isolé; aucune écriture sur Supabase Production.
- Réserve importante découverte : le script de `.gitlab-ci.yml` met volontairement `exit 0` après le résumé, même si `failures` serait supérieur à zéro. Le statut vert du job n'est donc pas à lui seul un garde-fou fiable; le contenu `FINAL_FAILURE_COUNT=0` dans le journal est la preuve diagnostique pertinente pour cette exécution précise. Ce script n'a pas été modifié, conformément à la contrainte existante.
- Nouvelle exécution déclenchée via l'API GitLab sur la même branche/SHA : pipeline `2940571672`, https://gitlab.com/audreymendomo23-netizen/NAXA/-/pipelines/2940571672. À la dernière lecture, le pipeline est encore `running`; job `17126585617` est en phase de préparation du runner et le journal s'arrête au téléchargement de l'image helper. Aucun résultat final n'est encore disponible.
- Limite de portée : ce banc GitLab ne vérifie que le replay SQL décrit dans `.gitlab-ci.yml`; il n'exécute pas les étapes CircleCI `quality` (TypeScript, tests Node, lint, build). Il ne rend donc pas CircleCI vert et ne permet pas de conclure sur l'échec CircleCI pipeline 1427 / job `quality`.
- Aucune modification du code applicatif, de `.gitlab-ci.yml`, aucune fusion ni aucun déploiement. Seul ce document de continuité est mis à jour. Statut CircleCI : toujours NON VERT / cause racine toujours non établie.
- Prochaine action de diagnostic : relever le résultat final et le journal de pipeline `2940571672`; exploiter `FINAL_FAILURE_COUNT` et la liste des premières erreurs plutôt que le seul badge GitLab. Pour la panne CircleCI `quality`, il faudra ensuite obtenir les logs de ce job CircleCI ou ajouter, avec autorisation, des tests indépendants TypeScript/lint/build sur le banc existant.


### Résultat final de l'exécution GitLab option C — pipeline 2940571672 (2026-10-13)
- Nouvelle exécution terminée avec statut GitLab `success` à 00:54:53 UTC sur SHA `61f5cca799f04722e46925741cd25779df569c79`; job `17126585617`, runner partagé `54907241`, durée 26,69 s.
- Lecture du journal final : `FINAL_FAILURE_COUNT=0`; les lignes `RESULT PASS` confirment explicitement `migration_012a_can_access_pharmacy.sql`, `migration_019a_naxa_can.sql`, `migration_020_architecture_privileges.sql`, `migration_020_authorisation_architecture_privileges.sql`, `migration_020b_architecture_accreditation.sql` et `migration_020c_architecture_privilege_gates.sql`. L'exécution a donc confirmé le replay SQL sans erreur signalée pour le jeu de migrations présent sur cette branche GitLab.
- Lien du pipeline : https://gitlab.com/audreymendomo23-netizen/NAXA/-/pipelines/2940571672 ; journal du job : https://gitlab.com/audreymendomo23-netizen/NAXA/-/jobs/17126585617.
- Réserve inchangée : le job est configuré pour terminer par `exit 0` malgré d'éventuelles erreurs de migration. Pour ce run, `FINAL_FAILURE_COUNT=0` et les lignes de résultat sont donc les éléments probants, pas seulement le statut global.
- Ce pipeline GitLab ne teste pas le job CircleCI `quality` (TypeScript, scripts Node, lint, build). CircleCI pipeline 1427 reste non résolu et ne peut pas être déclaré vert sur la base de cette preuve indépendante.


## Décision de travail — privilégier GitLab comme CI de validation (2026-10-13)
- L'utilisateur souhaite poursuivre uniquement avec GitLab pour avancer, sans confondre le statut GitLab avec CircleCI.
- Diagnostic SQL confirmé : pipeline GitLab `2940571672` sur le banc `gl-ci-test`, SHA `61f5cca799f04722e46925741cd25779df569c79`, terminé `success`; job `17126585617`; `FINAL_FAILURE_COUNT=0`; migrations `012a`, `019a` et `020` explicitement PASS dans le journal. Lien : https://gitlab.com/audreymendomo23-netizen/NAXA/-/pipelines/2940571672.
- Le `.gitlab-ci.yml` actuel ne fait que le replay SQL; il ne couvre pas encore les contrôles front-end du job CircleCI `quality` (TypeScript, tests Node, lint et build). Pour que GitLab devienne la validation complète, il faudrait élargir le pipeline GitLab et corriger le garde-fou qui termine actuellement par `exit 0` indépendamment du nombre d'erreurs. L'utilisateur avait précédemment explicitement refusé les modifications de `.gitlab-ci.yml`; aucune modification de ce fichier n'a donc été faite. Avant de toucher ce fichier, demander confirmation explicite que cette interdiction est levée.
- Même une CI GitLab complète ne rend pas automatiquement le contrôle CircleCI rouge/vert de GitHub vert. La documentation officielle GitLab décrit l'intégration CI/CD avec un dépôt GitHub externe comme une fonctionnalité Premium/Ultimate; elle exige notamment un accès GitHub approprié et une configuration d'intégration. Source : https://docs.gitlab.com/ci/ci_cd_for_external_repos/github_integration/. Ne pas activer de fonctionnalité payante ni modifier les protections GitHub sans autorisation.
- Statut : GitLab peut devenir le système de validation technique principal si l'utilisateur confirme la modification de `.gitlab-ci.yml`; CircleCI reste séparément non vert tant que son contrôle n'est pas réparé ou remplacé officiellement. Aucun code/config modifié dans cette étape, aucune fusion ni déploiement.


## Journal — CI GitLab complétée sur gl-ci-test (2026-10-13)
- Autorisation explicite de l'utilisateur : modifier `.gitlab-ci.yml` sur la branche GitLab `gl-ci-test` uniquement; aucune modification de `main`, aucune fusion et aucun déploiement.
- Commit GitLab effectué sur la seule branche `gl-ci-test` : `25c798ed225333ea3e8530533c8f0ca187b601fc`, message `ci: rendre la validation GitLab complète et bloquante`. Parent `61f5cca799f04722e46925741cd25779df569c79`. Le seul fichier modifié dans ce commit est `.gitlab-ci.yml`.
- Pipeline mis en place avec deux jobs indépendants dans le stage `validate` : `quality` sur Node 20 (installation npm, `npx tsc --noEmit`, `npm run lint`, `npm run build` avec variables Supabase factices) et `full_migration_replay` sur PostgreSQL 17 (schéma puis toutes les migrations triées).
- Fiabilisation SQL : `ON_ERROR_STOP=1` conservé pour le schéma et chaque migration; erreurs individuelles consignées dans le résumé; le job sort maintenant en échec si `FINAL_FAILURE_COUNT` est différent de zéro. Il échoue aussi si aucun fichier `migration_*.sql` n'est trouvé. La précédente terminaison inconditionnelle `exit 0` a été supprimée.
- Pipeline déclenché pour le commit exact `25c798ed225333ea3e8530533c8f0ca187b601fc` : `2940580641`, https://gitlab.com/audreymendomo23-netizen/NAXA/-/pipelines/2940580641. Dernier contrôle pendant ce journal : les deux jobs `quality` (`17126641593`) et `full_migration_replay` (`17126641594`) sont en cours de préparation des runners; résultats finaux non encore disponibles.
- Portée : le fichier `package.json` sur le banc ne définit pas de scripts `test:travel-taxi`, `test:geolocalisation` ou `test:catalogue-medicaments`; ils ne sont donc pas appelés. Les contrôles disponibles sont TypeScript, lint, build et replay SQL.
- Aucune modification de `.gitlab-ci.yml` sur GitHub, aucun commit sur `main`, aucune fusion, aucun déploiement Production. Les résultats GitLab ne changent pas le statut CircleCI.


### Première exécution de la CI GitLab complétée — résultats partiels (2026-10-13)
- Pipeline `2940580641`, SHA `25c798ed225333ea3e8530533c8f0ca187b601fc` : job `full_migration_replay` réussi en 29,64 s. Le journal termine par `FINAL_FAILURE_COUNT=0`, les migrations jusqu'à `migration_068_hierarchical_pharmacy_scope.sql` indiquent PASS. Lien du job : https://gitlab.com/audreymendomo23-netizen/NAXA/-/jobs/17126641594.
- Job `quality` (`17126641593`) toujours `running` après environ 59 s; son journal récupéré via API reste bloqué à la phase `Preparing the "docker+machine" executor` / téléchargement de l'image helper, sans encore afficher la version Node ou les commandes npm. Le runner et son manager sont signalés online/active; la cause du blocage n'est pas établie. Lien : https://gitlab.com/audreymendomo23-netizen/NAXA/-/jobs/17126641593.
- Le pipeline global reste donc `running`; il ne faut pas le déclarer vert tant que `quality` n'a pas un statut final. Aucun nouveau changement de configuration après le commit `25c798ed...`.


### Règle d'économie des crédits CI — 2026-10-13
- Demande utilisateur : limiter les vérifications CI/tests répétitifs et regrouper les contrôles en un seul appel lorsque possible, afin de préserver les crédits.
- Méthode : consulter ensemble l'état du pipeline, les jobs et les journaux utiles; ne relancer ni multiplier les tests sans cause identifiée; diagnostiquer d'abord à partir des journaux existants et n'ajouter qu'un test ciblé s'il tranche une incertitude réelle.
- Ne jamais déclarer un pipeline réussi avant les statuts finaux et leurs journaux. La validation GitLab reste distincte de CircleCI. Portée inchangée : essais autorisés sur GitLab `gl-ci-test`; aucune modification de `main`, fusion ou déploiement sans autorisation explicite.


### Statut final CI GitLab — pipeline 2940580641 (contrôle groupé, 2026-10-13)
- Statut API confirmé : pipeline `2940580641` = `success` / `passed`, SHA `25c798ed225333ea3e8530533c8f0ca187b601fc`, branche `gl-ci-test`, durée totale 142 s. Lien : https://gitlab.com/audreymendomo23-netizen/NAXA/-/pipelines/2940580641.
- Job `quality` `17126641593` = `success` (142,99 s). Le journal confirme Node `v20.20.2`, npm `10.8.2`, `npx tsc --noEmit` passé, `npm run lint` exécuté et build inclus dans le job; avertissements ESLint et avertissements de dépendances npm visibles, sans empêcher la réussite. Lien : https://gitlab.com/audreymendomo23-netizen/NAXA/-/jobs/17126641593.
- Job `full_migration_replay` `17126641594` = `success` (29,64 s), journal précédemment terminé par `FINAL_FAILURE_COUNT=0`. Lien : https://gitlab.com/audreymendomo23-netizen/NAXA/-/jobs/17126641594.
- Conclusion limitée : la CI GitLab sur cette branche et ce commit est verte. Cela ne prouve pas que CircleCI est vert, ni que la Production est déployée ou validée. Aucun changement de code, aucune fusion et aucun déploiement réalisés pendant ce contrôle.


### Décision utilisateur — CI verte, tests complémentaires en attente (2026-10-13)
- L'utilisateur valide le statut actuel comme **VERT**, avec les tests complémentaires encore en attente.
- Référence de preuve : pipeline GitLab 2940580641, commit 25c798ed225333ea3e8530533c8f0ca187b601fc, branche gl-ci-test; jobs quality et full_migration_replay réussis.
- Portée : ce vert concerne uniquement cette validation GitLab. Les tests complémentaires ne sont pas déclarés exécutés; ne pas présenter ce statut comme une validation de GitHub main, de CircleCI ou de Production.
- Méthode : GitLab reste le banc de validation courant; éviter les exécutions redondantes de CircleCI. Relancer seulement les tests complémentaires ciblés lorsqu'ils seront demandés ou nécessaires. Aucun merge ni déploiement autorisé par cette décision.


### Consigne prioritaire — ne plus utiliser CircleCI (2026-10-13)
- L'utilisateur demande explicitement d'oublier CircleCI pour la suite du travail NAXA.
- Référence de validation courante : GitLab uniquement, pipeline 2940580641 sur `gl-ci-test`, commit `25c798ed225333ea3e8530533c8f0ca187b601fc`, statut `success`; jobs `quality` et `full_migration_replay` réussis.
- Ne plus lancer, consulter ni évoquer CircleCI comme étape attendue, sauf demande explicite ultérieure de l'utilisateur.
- Les tests complémentaires restent en attente. Ne pas confondre le vert GitLab validé avec des tests complémentaires non exécutés. Aucun merge ou déploiement n'est autorisé par cette consigne.


### Tests manuels utilisateur via Vercel — préparation (2026-10-13)
- Preview Vercel à tester : https://naxa-3870fdsp8-naxa3.vercel.app ; état Vercel `READY`, déploiement `dpl_G2tTyx9ZrrL7X2EELCoNSCdmX9xX`, branche `fix/login-page-layout-20261012`, commit `fa7b72b4f253391ab45eef1d1cd9c77a77a0a055`.
- Cette preview concerne l'interface de connexion; la validation visuelle/fonctionnelle par l'utilisateur reste à faire. Commencer par connexion, puis inscription, mot de passe oublié et maintien de session.
- Préparer une checklist manuelle : affichage/mobile, champs et validations, erreurs identifiants, navigation inscription/récupération, maintien de session, chargement/erreurs réseau et comportement après actualisation. Pour chaque test, distinguer réussi, échoué et non testé; noter le message exact et une capture si échec.
- Aucun code, déploiement ou configuration modifié pendant cette préparation.


### Écart constaté sur la preview d'accueil — ne pas refaire le design validé (2026-10-13)
- L'utilisateur signale que la page affichée ne correspond pas au design d'accueil déjà validé; il ne faut pas lui demander de revalider ce design ni recommencer sa conception.
- Le lien envoyé précédemment `naxa-3870fdsp8-naxa3.vercel.app` est associé au commit `fa7b72b4f253391ab45eef1d1cd9c77a77a0a055` (`style(auth): préserver les classes existantes de connexion`), donc il n'était pas suffisamment justifié comme preuve du design d'accueil approuvé.
- Le design d'accueil précédemment accepté comprenait un accueil sans défilement, recherche texte/OCR, étapes « Je cherche… Je réserve », avertissement médical; une validation ultérieure demandait fond blanc, footer supprimé, « Made With 💚 » centré et sélecteur Fr|En à droite. Référence mémorisée : commits `d751a3a` puis `9f8e8da` (à confirmer dans l'historique Git avant de choisir un déploiement).
- Prochaine action : identifier dans l'historique Git/Vercel le commit exact qui contient le design approuvé et fournir uniquement un lien de preview qui correspond à ce commit. Ne pas modifier ni refaire le design sans audit et preuve de la différence.
- Aucun code ni déploiement modifié par ce diagnostic.


### Audit des branches et chevauchements fonctionnels (2026-10-13)
- Question utilisateur : déterminer si des branches contiennent des fonctionnalités déjà validées/travaillées sur d'autres branches, afin d'éviter de refaire le travail.
- Inventaire GitHub : branches existantes notamment `feat/accueil-entete`, `feat/accueil-etape-a`, `fix/accueil-footer-signature-verte`, `feat/auth-water-bubbles`, `feat/auth-visual-identity`, `feat/logo-navigation-role`, `feat/login-session-limit`, `feat/yaounde-pharmacy-geolocation`, `feat/yaounde-garde-crosscheck`, ainsi que plusieurs branches d'inscription, OTP et session.
- Comparaisons réelles avec `main` (HEAD `3d5be6dee774a0beb9ca58322bf579b27d1ab4dd`) : `feat/accueil-entete` diverge avec 2 commits propres et 54 commits de retard, touchant `src/app/page.tsx`, `src/components/Logo.tsx` et les logos; `feat/accueil-etape-a` a 2 commits propres et 51 de retard, touchant accueil, recherche, connexion et gardes; `fix/accueil-footer-signature-verte` a 3 commits propres et 47 de retard, touchant connexion et textes d'accueil; `feat/auth-water-bubbles` a 21 commits propres et 29 de retard, dont `src/components/BullesAuthentification.tsx); `feat/auth-visual-identity` a 1 commit propre et 8 de retard; `feat/logo-navigation-role` a 3 commits propres et 50 de retard; `feat/login-session-limit` a 1 commit propre et 58 de retard; les branches pharmacie de Yaoundé divergent fortement et portent des changements de recherche, géolocalisation, migrations et données.
- Les PR déjà fusionnées récemment dans l'historique de `main` incluent #57 (restauration OTP), #58 (retours/renvoi OTP), #59 (bulles), #60 (identité visuelle) et #61 (documents juridiques). Ne pas confondre une branche historique conservée avec des changements encore absents de `main`; vérifier chaque fichier/commit avant de récupérer une fonctionnalité.
- Conclusion provisoire : oui, les domaines fonctionnels se chevauchent et des branches anciennes ont divergé. Ce premier passage établit le risque de duplication, mais ne suffit pas à certifier quelles fonctionnalités ont été validées par l'utilisateur ni si elles sont intégralement présentes dans `main`. Prochaine étape autorisée : matrice fichier/fonctionnalité/branche/PR/validation/preuve CI, puis identifier la source exacte du design d'accueil approuvé. Aucune modification de code, fusion, ni déploiement effectués.


### Comparatif des différences fonctionnelles entre branches (2026-10-13)
- Comparaison effectuée via GitHub `compare_commits`, base `main` à `3d5be6dee774a0beb9ca58322bf579b27d1ab4dd`. Résumé des différences propres visibles dans les fichiers modifiés :
  - `feat/accueil-entete` : logos PNG et changements limités à `src/app/page.tsx` et `src/components/Logo.tsx`.
  - `feat/accueil-etape-a` : refonte plus large de l'accueil, nouveau `EnTeteAccueil.tsx`, nouveaux textes d'accueil, modifications de la recherche et ajout de la page `/gardes`; modifie aussi la connexion et les styles globaux.
  - `fix/accueil-footer-signature-verte` : surtout page de connexion et libellés/textes d'accueil; ce n'est pas une refonte complète de l'accueil.
  - `feat/auth-water-bubbles` : différence applicative identifiée sur `BullesAuthentification.tsx`; la majorité du différentiel de cette branche est le document de continuité.
  - `feat/auth-visual-identity` : comparaison contre main ne montre que le document de continuité, pas de différence applicative dans ce différentiel.
  - `feat/logo-navigation-role` : changements majeurs de `Logo.tsx` et un ajustement de `Recherche.tsx`; chevauchement possible avec la branche d'en-tête d'accueil.
  - `feat/login-session-limit` : changement ciblé dans la route API de connexion `src/app/api/auth/login/route.ts`, relatif au traitement/journalisation de connexion.
  - `feat/yaounde-pharmacy-geolocation` : route API de recherche de médicaments, catalogue pilote, trajets/taxi, tests, migrations 070-071 et documentation de géolocalisation/gardes.
  - `feat/yaounde-garde-crosscheck` : scripts de comparaison multi-sources des gardes et tests associés, documentation des sources, mêmes migrations 070 et fichiers liés au trajet; chevauchement concret avec la branche précédente, mais ajout distinct du croisement de sources.
  - `fix/signup-phone-validation` : page de validation pharmacien, migration 072 de validation à distance, migration 073 de validation téléphone et tests SQL associés.
  - `fix/signup-trigger-production` : migration 074 et test de réparation du déclencheur d'inscription.
  - `feat/naxa-messagerie-profil-yaounde` : fonctionnalités plus larges de messagerie client-pharmacie, notifications, profil, onboarding/OAuth Google et bootstrap du premier admin; migrations 075-082, avec plusieurs corrections d'inscription/téléphone qui recoupent les branches signup.
  - `feat/session-audit` : migration 069 d'audit des sessions; couche base de données complémentaire à la branche qui modifie la route API de connexion.
  - `fix/auth-restore-otp-flow` et `fix/auth-signup-feedback-otp` : leurs diffs contre main n'exposent ici que le document de continuité; les descriptions de PR suggèrent des lots OTP, mais le contenu applicatif effectif doit être comparé à leur parent/PR avant d'affirmer qu'ils ajoutent encore du code absent de main.
- Attention : « commits en avance sur main » et fichiers visibles dans le diff ne prouvent pas la validation utilisateur. Les branches sont divergées; certaines peuvent être empilées ou contenir des corrections déjà reprises ailleurs. Aucun changement applicatif effectué pendant cet audit.


### Nettoyage des branches redondantes — consigne utilisateur (2026-10-13)
- Règle demandée : supprimer une branche seulement lorsque toutes ses modifications utiles sont déjà intégrées dans une autre branche de référence; conserver toute branche avec un changement unique, non validé ou encore en PR active.
- État GitHub vérifié : HEAD de `main` = `3d5be6dee774a0beb9ca58322bf579b27d1ab4dd`. Branches avec PR ouvertes observées : `feat/auth-water-bubbles` (PR #63), `fix/login-page-layout-20261012` (PR #62), `feat/naxa-messagerie-profil-yaounde` (PR #56). Elles ne sont pas des candidates à une suppression automatique, car leurs PR sont actives et portent du travail spécifique.
- Candidats à suppression après confirmation du contenu applicatif : `feat/auth-visual-identity`, `fix/auth-restore-otp-flow`, `fix/auth-signup-feedback-otp`. Le comparatif précédent contre `main` ne montrait, pour ces branches, aucune différence applicative propre visible; les PR OTP/identité associées sont indiquées comme fusionnées dans l'historique. Ce sont donc des candidates probables, mais il faut vérifier les références PR/commits avant suppression définitive.
- Branches à ne pas supprimer sur la seule base d'un chevauchement : `feat/yaounde-pharmacy-geolocation` et `feat/yaounde-garde-crosscheck` partagent certains fichiers/migrations mais la seconde apporte le croisement multi-sources; `fix/signup-phone-validation`, `fix/signup-trigger-production` et `feat/naxa-messagerie-profil-yaounde` ont des migrations/fonctions distinctes même si les domaines se recoupent; `feat/session-audit` et `feat/login-session-limit` couvrent respectivement SQL et API.
- Limite d'exécution constatée : les actions GitHub disponibles dans cette connexion permettent de lire les branches et comparer les commits, mais aucune action de suppression de branche distante n'est exposée. Aucune branche n'a donc été supprimée. Ne pas prétendre le contraire et ne pas contourner cette limite.
- Prochaine action : utiliser une action GitHub autorisée de suppression de ref pour les seuls candidats confirmés, puis relire la liste des branches pour vérifier la suppression. Aucun code, aucune fusion, aucun déploiement et aucune écriture Supabase Production effectués.


### Besoin utilisateur reconstitué — trois branches d’authentification (2026-10-13)
- `fix/auth-restore-otp-flow` — PR #57, fusionnée : restaurer le parcours OTP e-mail lors de l’inscription. Envoyer un code avec `signInWithOtp()`, le valider avec `verifyOtp()`, puis laisser l’utilisateur définir son mot de passe; conserver les métadonnées du profil. Éviter le modèle « Confirm signup » qui envoie un lien ouvrant l’application depuis Gmail. Le modèle Supabase Magic Link/OTP doit contenir `{{ .Token }}`; SMTP Brevo déjà configuré à vérifier, sans modifier Production dans le cadre de cette branche.
- `fix/auth-signup-feedback-otp` — PR #58, fusionnée et empilée sur #57 : compte à rebours OTP visible de 40 secondes et renvoi après expiration pour l’inscription et le mot de passe oublié; jauge de mot de passe à quatre segments avec couleurs par critère; préserver les majuscules du nom d’utilisateur à l’affichage tout en normalisant pour vérification/enregistrement; bloquer les e-mails/téléphones déjà utilisés avec un message explicite; afficher les erreurs dans une bulle animée, déplaçable et refermable au toucher/clic; valider les noms/prénoms; après inscription, diriger vers l’espace correspondant au rôle réel au lieu de revenir systématiquement à l’accueil; fiabiliser le renvoi OTP du mot de passe oublié. Le compte `naxa.home@gmail.com` ne doit pas recevoir un rôle admin via l’inscription publique : provisionnement par mécanisme privilégié séparé.
- `feat/auth-visual-identity` — PR #60, fusionnée et empilée sur la PR #59 `feat/auth-water-bubbles` : identité visuelle et transitions du parcours. Écran de création réussie avec goutte lumineuse, coche, onde turquoise, message de succès et bouton Continuer; e-mail de bienvenue après confirmation réelle de l’adresse via Google Apps Script/MailApp gratuit (sans Resend), avec clé d’idempotence et sans prétendre que l’e-mail est envoyé avant confirmation du service; bouton NAXA avec onde au clic et animation « ambulance » réservée aux actions importantes; transition turquoise de 340 ms entre pages; animations cohérentes sur inscription, connexion et récupération de mot de passe, respectant la préférence de réduction des mouvements. Le lot comprend aussi les brouillons datés du 12 octobre 2026 des CGU et de la politique de confidentialité.
- Configuration et limites associées au lot identité : déployer le script Apps Script avec le compte Gmail NAXA et configurer côté serveur `GOOGLE_APPS_SCRIPT_URL`, `GOOGLE_APPS_SCRIPT_SECRET`, `NEXT_PUBLIC_SITE_URL`, `NAXA_PRIVACY_CONTACT_EMAIL`; aucun secret ne doit être commité. Les informations légales/prestataires doivent être confirmées avant Production; les textes sont des brouillons, pas un avis juridique.
- Vérification GitHub actuelle : les PR #57, #58 et #60 sont fermées et marquées fusionnées. Le fait que les branches distantes existent encore ne signifie pas que ces besoins sont absents de `main`. Ne supprimer les branches historiques qu’après confirmation que leurs changements utiles sont intégralement présents dans la référence et qu’aucun travail unique non intégré ne subsiste.


## Chantier accueil client/pharmacie + authentification — 2026-10-13

### Accueil client
- Comparaison réelle de `src/app/page.tsx` sur `main` et `feat/accueil-etape-a` : SHA de blob identique `e3d26fc7f1cb5983b20ce96d15d2c7e961bcc618`. Le parcours client validé est donc déjà présent sur `main` : en-tête bilingue FR/EN, menu avec espaces client/pharmacie, recherche, scan d'ordonnance avec import/caméra, recherches fréquentes, géolocalisation facultative, pharmacies de garde, étapes du parcours, avertissement médical et pied de page vert.
- Aucune copie ni modification inutile de la page client n'a été faite.

### Accueil pharmacie
- Modification de code autorisée explicitement par l'utilisateur et réalisée sur la branche existante `fix/login-page-layout-20261012`, fichier `src/app/pharmacie/page.tsx`.
- Commit : `9c52163adb6669d85ee886f68215b84940589684`.
- Ajout d'un tableau de bord visuel mobile-first avec indicateurs issus des données réelles : nombre de références en stock, réservations en cours, statut de garde. Le stock, les réservations, la garde, les conflits et les fonctions hors ligne existantes sont conservés.
- Relecture du fichier après commit : présence des trois cartes confirmée.
- PR #62 : https://github.com/audreymendomo23-netizen/NAXA/pull/62 — reste en brouillon pour validation utilisateur, sans fusion.
- Aperçu Vercel : ne pas annoncer qu'il est prêt tant qu'un déploiement Vercel du SHA concerné n'a pas été retrouvé et vérifié.
- Routes à tester : accueil client `/`, connexion pharmacie `/connexion?espace=pharmacie`, espace pharmacie `/pharmacie` après authentification.

### Trois branches d'authentification
- PR #57 `fix/auth-restore-otp-flow`, PR #58 `fix/auth-signup-feedback-otp` et PR #60 `feat/auth-visual-identity` sont déjà fusionnées.
- Vérification de `main` : `src/app/creation-compte/page.tsx` contient `signInWithOtp`, `verifyOtp`, le compte à rebours OTP, la bulle d'erreur, les quatre critères de mot de passe, l'écran `SuccesCreationCompte` et la redirection par rôle.
- `src/app/mot-de-passe-oublie/page.tsx` contient aussi le compte à rebours, le renvoi OTP, la bulle d'erreur et l'indicateur de force du mot de passe.
- `src/app/layout.tsx` enveloppe le contenu avec `TransitionNAXA`; `BoutonNAXA`, `BullesAuthentification`, `SuccesCreationCompte` et la route serveur de courrier de bienvenue sont présents.
- Ces contrôles sont des vérifications statiques de code, pas une preuve d'un parcours E2E réel. Les branches sont intégrées; ne pas recopier leurs changements.

### Point d'arrêt et validation
- Aucun changement sur `main`, aucune fusion, aucun déploiement Production, aucune écriture Supabase Production.
- Pour le commit `9c52163adb6669d85ee886f68215b84940589684`, aucun déploiement Vercel correspondant n'avait encore été confirmé à la date de cette note. Le chantier attend un aperçu Vercel vérifié avant le test utilisateur.


## Règle de validation et d'aperçu — 2026-10-13
- Tous les aperçus applicatifs et tests visuels du projet passent exclusivement par Vercel.
- Ne fournir aucun lien de test d'une autre plateforme. Avant d'inviter l'utilisateur à tester, retrouver le déploiement Vercel du SHA exact et vérifier son état et son URL.
- Le SHA `9c52163adb6669d85ee886f68215b84940589684` de la PR #62 doit être publié en aperçu Vercel avant le test pharmacie. Ne pas fusionner dans `main` ni déployer en Production sans autorisation explicite.


## Aperçu Vercel du chantier pharmacie — suivi du 2026-10-13
- Déploiement Vercel déclenché manuellement sur le commit exact `9c52163adb6669d85ee886f68215b84940589684`, branche `fix/login-page-layout-20261012`.
- ID de déploiement : `dpl_Dbwgiejo4KCpQBa7N4eq8AdHbBYi`.
- URL prévue : https://naxa-6npi1dzow-naxa3.vercel.app
- Dernier état observé : `BUILDING`; ne pas présenter l'URL comme prête avant l'état `READY` et le contrôle des journaux de build.
- Inventaire Git de `main` : aucun fichier ou chemin de configuration dédié à une autre plateforme de déploiement. Les anciennes mentions documentaires ont été retirées de ce document.


## Déploiement Vercel en échec puis correction ciblée — 2026-10-13
- Le déploiement Vercel `dpl_Dbwgiejo4KCpQBa7N4eq8AdHbBYi` a terminé en `ERROR` sur le commit pharmacie `9c52163adb6669d85ee886f68215b84940589684`. Logs : `npm run build` échoue pendant la vérification TypeScript, avec l'erreur `Cannot find module 'https://esm.sh/@supabase/supabase-js@2.45.4'` dans `supabase/functions/naxa-pharmacy-code/index.ts:1`.
- Cause racine démontrée : le `tsconfig.json` inclut tous les fichiers `**/*.ts`, y compris la fonction Edge Supabase écrite pour Deno, dont l'import HTTPS n'est pas résolu par le compilateur Next.js. Ce fichier n'est pas une page/app Next.js et doit rester déployé comme fonction Supabase.
- Correction ciblée commise uniquement sur la branche existante `fix/login-page-layout-20261012` : ajout de `supabase/functions/**` à `exclude` dans `tsconfig.json`. Aucun changement du code de la fonction, aucun secret affiché, aucune écriture Production Supabase, aucune modification de `main), aucune fusion.
- Commit de correction : `585676482dc79ff4bb3e7c8b88591fe8ca117e6f` (`fix(build): exclude Deno Edge Functions from Next.js typecheck`).
- Nouveau déploiement Vercel déclenché sur ce SHA : `dpl_7P82HoxwfcZPB9WM9cxCGZsSde9q`, URL https://naxa-3nxh9k0dz-naxa3.vercel.app. Dernier état vérifié : `BUILDING`; le build n'est pas encore confirmé vert et le lien ne doit pas être présenté comme prêt à tester.
- Prochaine action : lire les journaux et l'état terminal de ce nouveau déploiement. Si un autre échec survient, corriger uniquement après avoir identifié l'erreur précise. Tests applicatifs utilisateur à faire seulement quand Vercel indique `READY`.


### Incident Google OAuth sur l’aperçu Vercel — diagnostic ciblé (2026-10-13)
- Symptôme rapporté : après le choix Google/Gmail, page blanche avec un court message en haut, puis bascule vers la page de panne/hors-ligne.
- Preview inspectée : déploiement dpl_7P82HoxwfcZPB9WM9cxCGZsSde9q, URL https://naxa-3nxh9k0dz-naxa3.vercel.app, commit 585676482dc79ff4bb3e7c8b88591fe8ca117e6f, état du build READY. Cela ne valide pas le parcours OAuth.
- Lecture statique de src/app/connexion/page.tsx sur fix/login-page-layout-20261012 : le bouton appelle Supabase signInWithOAuth(provider=google), redirige vers l’origine de la preview /auth/callback, puis vers /connexion?redirectionRole=1 par défaut. La page ne lit pas le paramètre erreur=oauth.
- Lecture statique de src/app/auth/callback/route.ts : le callback échange le code contre une session; si le code manque ou si l’échange échoue, il redirige vers /connexion?erreur=oauth. L’interface n’affiche pas explicitement cette erreur : défaut de diagnostic UX confirmé, mais pas encore preuve de la cause primaire.
- Runtime logs Vercel : la requête sur 24 h a été refusée par l’API car le plan Hobby ne conserve pas les logs runtime sur cette fenêtre. Ce refus ne prouve pas l’absence d’erreurs. Prochain contrôle : fenêtre courte, idéalement 30 min, et requêtes /auth/callback.
- Hypothèses non prouvées : URI de redirection preview absente de la liste autorisée Supabase Auth; fournisseur Google désactivé/mal configuré; échec de exchangeCodeForSession; ou service worker/cache hors ligne interceptant une navigation échouée. Ne pas modifier configuration OAuth ou code avant de distinguer ces cas.
- Aucun changement applicatif, aucune modification de main, aucune fusion, aucun déploiement Production, aucune écriture Supabase dans ce diagnostic.


### Diagnostic Google OAuth + intégration du design dès l’accueil (2026-10-13)
- Cause 2 (fournisseur Google Supabase Auth) : projet Preview confirmé comme le projet de test `naxa-ci-replay-2` (`pwfftcsjyeibxxqhwysw`), via les variables Preview de la branche `fix/login-page-layout-20261012`. Aucun secret n’a été lu ou modifié. L’état réel du provider Google et son Client ID/Secret ne sont pas exposés par les outils Supabase disponibles. La lecture des logs Auth a échoué avec une erreur backend; aucune conclusion « Google désactivé » n’est établie.
- Défaut OAuth confirmé : `src/app/auth/callback/route.ts` redirige en cas d’échec vers `/connexion?erreur=oauth`, mais la page ne traitait pas ce paramètre ni ne rendait l’erreur dans le design BulleErreur.
- Branche de travail isolée : `fix/login-page-layout-20261012` (PR #62), sans modification de `main`, sans fusion ni Production.
- Intégration UI commitée sur cette branche : `src/app/page.tsx` utilise `BoutonNAXA` pour l’action de localisation et affiche `BulleErreur` si la localisation échoue; `src/components/Recherche.tsx` utilise `BoutonNAXA` pour recherche/scanner et affiche `BulleErreur` pour les erreurs de catalogue/scanner; `src/app/connexion/page.tsx` traite `erreur=oauth`, rend l’erreur via `BulleErreur` et utilise `BoutonNAXA` pour connexion et Google; `src/app/globals.css` porte les durées d’animation de transition à 700 ms. Le wrapper `TransitionNAXA` était déjà monté au niveau du layout global.
- Dernier commit de cette série : `1be817104afeb895687184adfa3075057c21e102`.
- Preview Vercel déclenchée manuellement pour ce SHA : `dpl_DFiVcuLtm8JVXC9JRxVe22zYBgZK`, URL https://naxa-gh34r3ah5-naxa3.vercel.app. Dernier état observé `BUILDING`; les logs s’arrêtaient à `Installing dependencies...`. Ne pas déclarer la preview prête avant preuve Vercel ultérieure.
- Limitation de validation : aucune preuve runtime du parcours Google; les logs Supabase Auth ont retourné une erreur backend et les runtime logs Vercel ne fournissent pas d’erreur exploitable. La configuration provider/redirect reste à confirmer avant toute modification de paramètres Supabase.


### 2026-10-13 — preuve Google OAuth et intégration des animations sur l’accueil
- L’utilisateur a fourni le message Supabase Auth `400 validation_failed / Unsupported provider: provider is not enabled`. La cause Google désactivé est donc confirmée pour le projet Supabase configuré sur la preview. Aucun réglage Supabase n’a été modifié; l’activation Google nécessite les identifiants OAuth du projet et la vérification des Redirect URLs, sans toucher à Production.
- Sur la branche existante `fix/login-page-layout-20261012` (PR #62), modifications ciblées demandées : `src/app/page.tsx` importe et utilise `BoutonNAXA` et `BulleErreur` sur l’accueil; `src/components/Recherche.tsx` utilise le bouton animé et les bulles pour les erreurs de recherche/scanner; `src/app/connexion/page.tsx` affiche l’erreur `erreur=oauth` et utilise les composants animés pour les boutons/erreurs.
- Animation ambulance : durée JS portée à 1800 ms dans `src/components/BoutonNAXA.tsx`, animation CSS portée à 1800 ms dans `src/app/globals.css` pour que le mouvement et la durée concordent.
- Commits sur la branche preview (aucun changement main, aucune fusion, aucun déploiement Production) : `55d77d639c3b3dfc209ebb9540c356c209e19343`, `a9f2c24b2008098f6acf5772afc4d019bef4e48e`, `7d1e6a537c9f351ab3f3aeb34e1c02bdabf21f6a`, `1be817104afeb895687184adfa3075057c21e102`, `1791ab43d20af32d1e164d8779b9dc00de9d3d02`, `85a00d0c7cd01005bc7ebd9a1624c6e0248bb949`.
- Vérification statique après écriture : imports et appels des composants présents sur l’accueil et la recherche; traitement `erreur=oauth` présent; durée ambulance 1800 ms. Build Vercel du nouveau SHA et test mobile après ces modifications restent à confirmer.


### 2026-10-13 — suite exécutée après demande « Fais le »
- Preuve utilisateur du fournisseur Google : Supabase Auth retourne `400 validation_failed` avec `Unsupported provider: provider is not enabled`. Projet de test confirmé `naxa-ci-replay-2` (`pwfftcsjyeibxxqhwysw`, ACTIVE_HEALTHY). Les connecteurs Supabase disponibles ne permettent pas de modifier le réglage Auth Google ni de saisir des secrets OAuth; aucune configuration Supabase n’a été changée. Étape requise par un administrateur du projet : activer Google dans Authentication → Sign In / Providers, fournir Google Client ID/Secret dans le projet de test et vérifier les redirect URLs Supabase. Lien direct : https://supabase.com/dashboard/project/pwfftcsjyeibxxqhwysw/auth/providers. Ne pas toucher au projet Production.
- Après intégration des composants sur l’accueil/recherche/connexion, durée ambulance portée à 1800 ms dans JS et CSS (commits de code de cette branche terminant par `1791ab43d20af32d1e164d8779b9dc00de9d3d02` et `85a00d0c7cd01005bc7ebd9a1624c6e0248bb949`). Aucun changement sur main ni fusion.
- Déploiement Vercel Preview déclenché manuellement depuis le commit exact `85a00d0c7cd01005bc7ebd9a1624c6e0248bb949`, branche `fix/login-page-layout-20261012`: ID `dpl_J4yUoVUDoyYme9H7m3q9woL1P1n2`, URL https://naxa-7sgyumfy1-naxa3.vercel.app. Dernier état observé `INITIALIZING`; build et test mobile non confirmés à cette heure.
- Prochaine action : suivre ce déploiement jusqu’à READY/ERROR; après READY, l’utilisateur peut tester l’accueil et la durée de l’ambulance. Le parcours Google restera bloqué tant que le provider Google du projet de test n’est pas activé avec ses credentials.


### 2026-10-13 — bulle d’erreur vitreuse + cohérence connexion/inscription
- Demande utilisateur : rendre la bulle d’erreur plus transparente, effet eau/verre avec minuscules bulles qui remontent à sa surface, la placer en haut de l’écran, et appliquer la même logique visuelle de connexion à l’inscription.
- Branche existante utilisée : `feat/auth-water-bubbles`. Aucun nouvelle branche, aucune modification de `main`, aucune fusion, aucun déploiement Production, aucune écriture Supabase Production.
- `src/components/BulleErreur.tsx` modifié : position fixe `top-4/right-4` (et variantes mobile), fond vitreux translucide cyan/turquoise, contour clair, flou d’arrière-plan, reflet animé, microbulles qui montent, fermeture au toucher et animation de disparition conservées; réinitialisation du déplacement lors d’un nouveau message.
- `src/app/connexion/page.tsx` modifié : les erreurs de connexion utilisent désormais le même composant `BulleErreur` que l’inscription au lieu d’un paragraphe rouge séparé.
- Contrôle statique de `src/app/creation-compte/page.tsx` : la page utilisait déjà `BullesAuthentification` et `BulleErreur`; elle partage donc le fond animé et maintenant le même style/positionnement de notification que la connexion. Aucune modification fonctionnelle de l’inscription n’a été nécessaire.
- Commits de code confirmés : `cf2a28e07f7b8d4503f4fa474f5ebf1ab994bd65` (bulle d’erreur) puis `a6b6811271eaee4cd60d4d8843ec116d06618a1b` (connexion). Les fichiers ont été relus après écriture.
- État CI observé sur le SHA `a6b6811271eaee4cd60d4d8843ec116d06618a1b` : `ci/circleci: quality = failure`, pipeline 1497 : https://circleci.com/gh/audreymendomo23-netizen/NAXA/1497. Aucune preuve de réussite CI; cause détaillée à examiner.
- Aucun déploiement Vercel n’est encore répertorié pour le SHA `a6b681...`; les previews READY déjà répertoriées concernent des SHA antérieurs. Il faut publier une preview du SHA exact puis contrôler l’état et les logs avant de demander un test visuel.
- Prochaine action : créer une preview Vercel explicitement depuis `feat/auth-water-bubbles` au SHA `a6b681...`, contrôler le build et les logs; puis traiter l’échec CircleCI à partir des logs disponibles, sans déclarer le CI vert prématurément.


### Résultat de la preview — 2026-10-13
- Preview Vercel créée sur le SHA `ad1d48db11aa4985e1c677cfaadbf49380009b85`, déploiement `dpl_FYaHosgx8k82ewMorXMeqH43wdk1`, URL https://naxa-709zlv58i-naxa3.vercel.app.
- État terminal vérifié : `READY`. Le statut Vercel du SHA est `success`; Netlify Deploy Preview est également `success`.
- Le statut CircleCI `ci/circleci: quality` reste `failure` sur le même SHA, pipeline 1499 : https://circleci.com/gh/audreymendomo23-netizen/NAXA/1499. Donc la preview compile/déploie, mais le CI global n’est pas vert. Les logs détaillés du job CircleCI restent nécessaires pour expliquer l’échec.
- Les parcours visuels connexion/inscription et la notification en haut n’ont pas été validés physiquement sur un téléphone; la preview est disponible pour ce contrôle. Aucun merge, aucun déploiement Production, aucune écriture Supabase Production.


## 2026-10-13 — intégration ciblée demandée par « OUI, DÉPLOIE »
- La PR #62 n'a pas été fusionnée : elle contenait 153 commits et 33 fichiers, notamment la fondation hors ligne et des migrations non incluses dans l'autorisation UI. Pour éviter ce déploiement excessif, une PR séparée a été créée depuis `main`, limitée à 5 fichiers : PR #65 https://github.com/audreymendomo23-netizen/NAXA/pull/65.
- PR #65 fusionnée avec succès (squash) dans `main`, merge commit `9d07f415fc37882d79e552c8f0ef19237343e396`. Contrôle après fusion : `src/app/page.tsx` et `src/components/BoutonNAXA.tsx` sur `main` contiennent les animations/bulles attendues; `src/app/connexion/page.tsx` traite `erreur=oauth`.
- Changements intégrés : bouton animé sur l’action de localisation de l’accueil; bulle pour le message de position; animation sur la recherche; erreurs catalogue/connexion rendues dans `BulleErreur`; message lisible au retour OAuth en échec; ambulance JS/CSS synchronisée à 1,8 s.
- Aperçu Vercel du SHA `6774b1658b9486c4ffda2d6c798fc34a63436f82` lancé : `dpl_3m9FENpszy9rb2P5X3etwyHtVpEu`, https://naxa-fccyee44k-naxa3.vercel.app. État encore `BUILDING` lors du dernier contrôle; pas de validation navigateur mobile.
- Après la fusion, Vercel a créé le déploiement Production `dpl_ARwxmC1eioZkHqTX2Pmg94QAMBH1` sur le SHA exact `9d07f415fc37882d79e552c8f0ef19237343e396`, URL https://naxa-5uyb57fpx-naxa3.vercel.app, état `QUEUED` lors du dernier relevé. Le déploiement de production n'est donc pas encore confirmé `READY`.
- Google OAuth : la cause `Unsupported provider: provider is not enabled` est confirmée côté projet Supabase de test. Aucun paramètre Google n'a été changé; cette configuration n'est pas corrigée par le merge et nécessite l'activation du provider et les credentials Google dans le projet de test uniquement. Aucun accès ou changement à Supabase Production.


## Rapport des branches — état vérifié le 2026-10-13

### Source de vérité et production
- `main` contient le merge squash de la PR #65 : commit `9d07f415fc37882d79e552c8f0ef19237343e396`.
- Déploiement Vercel Production lié à ce SHA : `dpl_ARwxmC1eioZkHqTX2Pmg94QAMBH1`, état **READY**, alias `https://naxa-naxa3.vercel.app`. Cela confirme le déploiement technique, pas encore un test fonctionnel mobile.
- PR #65 (`feat/main-ui-water-ambulance-20261013` → `main`) : **fusionnée** le 2026-10-13. Les changements UI ont été intégrés : bouton animé sur l’action de localisation, bulle de message sur l’accueil/recherche/connexion, affichage du retour OAuth en erreur, ambulance portée à 1,8 s.

### PR ouvertes à ne pas confondre avec le lot déployé
- PR #64 — `feat/auth-visual-identity` → `main` : **ouverte, non fusionnée**. Son descriptif indique CircleCI `quality` en échec sur SHA `4d3b475931124b76970d40ab4efa7f9ad6eedf9a` (pipeline 1511). Cause détaillée non récupérée; pas de preuve CI verte.
- PR #63 — `feat/auth-water-bubbles` → `main` : **ouverte, non fusionnée**. Son descriptif indique Vercel Preview READY sur `c4316a3619115f2597828ab8e29ed7fa71b2d4d2`, mais CircleCI `quality` en échec (pipeline 1419); aucun statut vert global.
- PR #62 — `fix/login-page-layout-20261012` → `main` : **ouverte, brouillon**, 153 commits. Vercel Preview signalée READY sur `0e126ef5ae3b7d09610d5392be490ff8f6aed593`; les parcours réels hors ligne et la connexion pharmacie restent à valider. Cette PR n’a pas été fusionnée et ne fait pas partie du déploiement #65.

### Branches de travail concernées
- `feat/main-ui-water-ambulance-20261013` : source de la PR #65 désormais fusionnée; branche encore présente dans l’inventaire GitHub. Le commit de tête utilisé pour la PR était `6774b1658b9486c4ffda2d6c798fc34a63436f82`.
- `feat/auth-water-bubbles` : branche documentaire et visuelle de la PR #63; non fusionnée, CI qualité signalée en échec. Ne pas considérer ses derniers changements comme présents dans `main` au-delà des éléments explicitement intégrés par #65.
- `feat/auth-visual-identity` : branche de la PR #64; non fusionnée, CI qualité signalée en échec.
- `fix/login-page-layout-20261012` : branche de la PR #62; brouillon, non fusionnée.
- Autres branches retournées par l’inventaire GitHub (à classer par PR/commits avant toute suppression ou fusion) : `Test`, `Test-claude`, `docs/juridique-cgu-confidentialite-20261012`, `feat/accueil-entete`, `feat/accueil-etape-a`, `feat/catalogue-medicaments-api-prototype`, `feat/login-session-limit`, `feat/logo-navigation-role`, `feat/naxa-fonctions-validation-distance`, `feat/naxa-messagerie-profil-yaounde`, `feat/session-audit`, `feat/yaounde-garde-crosscheck`, `feat/yaounde-pharmacy-geolocation`, `feat/yaounde-taxi-estimate`, `fix/accueil-footer-signature-verte`, `fix/auth-restore-otp-flow`, `fix/auth-signup-feedback-otp`, `fix/ci-main`, `fix/parcours-rpc-permissions-align-20261011`, `fix/signup-phone-validation`, `fix/signup-trigger-production`, `fix/sql-test-032`, `fix/sql-tests-green`, ainsi que `main`. L’inventaire GitHub a renvoyé 28 branches au total.

### Blocage Google OAuth distinct
- L’erreur fournie par l’utilisateur `400 validation_failed / Unsupported provider: provider is not enabled` confirme que Google n’est pas activé dans le projet Supabase de test. Le merge #65 ne modifie pas cette configuration. Il faut activer le provider Google et renseigner les credentials dans le projet de test uniquement; aucune configuration Supabase Production n’a été changée.

### Garde-fous et prochaines actions
- Aucun changement de code hors périmètre n’est inclus par le présent rapport; aucun secret OAuth consigné.
- Ne pas fusionner les PR #62/#63/#64 sur la seule base d’un aperçu Vercel READY : vérifier d’abord les checks CI sur le SHA courant et réaliser les tests fonctionnels attendus.
- Prochaine vérification : tests visuels mobile sur Production/Preview pour le lot #65; configurer Google uniquement dans Supabase test; récupérer les logs CircleCI détaillés pour #63/#64 avant de déclarer ces lots validés.

## Journal de continuité — correction des rappels de posologie Web Push (2026-10-16)
- Réconciliation effectuée sur `main` avec les composants Web Push déjà présents : `src/app/client/posologie/page.tsx`, `src/app/api/posologie/push-key/route.ts`, `src/app/api/cron/posologie/route.ts` et `public/naxa-push-sw.js`. Aucun de ces composants existants n'a été remplacé par une seconde implémentation.
- Migration `supabase/migration_092_posologie_web_push.sql` corrigée pour refuser les tableaux d'heures vides, les valeurs non conformes à `HH:MM`, les heures nulles et les abonnements Push dont les clés `p256dh`/`auth` manquent. La migration n'a pas été exécutée sur Supabase Production.
- Route cron corrigée : utilise `NAXA_VAPID_SUBJECT` avec repli sur le sujet NAXA, inclut les colonnes `last_notified_key IS NULL` dans la prise atomique (le filtre `neq` seul ignorait les NULL), examine les six dernières minutes pour tolérer un déclencheur gratuit toutes les cinq minutes et libère la clé de déduplication si aucun envoi n'a réussi, afin de permettre une nouvelle tentative.
- Le workflow `.github/workflows/naxa-posologie-reminders.yml` a été retiré car il dépendait de variables/secrets GitHub non prouvés comme configurés et de minutes Actions privées non confirmées disponibles. Aucun déclencheur externe gratuit n'est encore configuré : l'API cron existe, mais les rappels en arrière-plan ne sont pas déclarés fonctionnels.
- Commits appliqués à `main` : migration `0ec7eb5249b67e3d5ad731bcab78e2c45973454c`; retrait workflow `7d17ddc52acbc81faedf6227fc937212f84012d7`; correction route `4dfe2d3c171fdecc196eea3263243ea8e16bba5f`.

## Journal de continuité — reprise hors ligne / LWW (04/11/2026)

**Référence courante :** dépôt GitHub `audreymendomo23-netizen/NAXA`, branche `main`. Appliquer `AGENTS.md` en premier ; les consignes historiques de branche/PR/CI présentes dans les autres documents ne prévalent pas.

### Corrections versionnées
- Protection IndexedDB contre la rotation du PIN/sel de chiffrement lorsqu'un appareil, une file ou un instantané existent ; le contrôle et l'insertion sont atomiques pour éviter les courses entre onglets.
- Déverrouillage local refuse un retour de l'horloge et les appareils qui dépassent la fenêtre locale de sept jours sans synchronisation.
- `/pharmacie` retrouve l'identité locale après rechargement hors ligne, présente le verrou local avant l'instantané chiffré et expose uniquement les corrections de quantité du stock non lotisé dans ce shell.
- La synchronisation des opérations commence dès le montage de `EtatHorsLigne`.
- La migration 269 remplace la réécriture dynamique du texte de fonction par un départage explicite ; la migration 270 revalide le rôle professionnel, le rattachement pharmacie et l'activité de la pharmacie au moment du replay.
- Le PIN appareil est un verrou technique local et ne doit pas être confondu avec le PIN personnel Promoteur F01-PRO ni considéré comme une décision métier.

### Preuves et limites
- Sur Replay `naxa-ci-replay-2`, tests 053, 220, 221, 268, 269 et 270 exécutés et PASS le 04/11/2026. Le test 221 vérifie l'idempotence, l'égalité d'horodatage avec priorité au comptage serveur et le rejet d'un rôle devenu non autorisé ; son jeu d'essai est annulé.
- Migration 270 appliquée sur Replay uniquement. Aucune écriture Supabase Production, aucune migration Production et aucun déploiement.
- Le périmètre hors ligne livré reste limité aux corrections de quantité du stock non lotisé. Ventes, caisse, mouvements autonomes et clôtures ne sont pas couverts.
- Build complet, TypeScript complet, lint et recette navigateur/appareil réel non exécutés. Le miroir GitLab n'est pas à jour : dernier SHA observé `178a655880d75f933a5968e34d3de3f802de5e5c`, avec pipeline du 23/10/2026 en échec `ci_quota_exceeded`. Ne pas présenter cette CI comme preuve sur le HEAD courant.

### Prochaine action autorisée
Vérifier le HEAD actuel, exécuter ou obtenir des contrôles de compilation/lint/CI au SHA exact dès qu'un runner disponible existe, puis compléter une recette navigateur hors ligne ; ne pas étendre le périmètre F07 sans spécification et sans tests.

- Aucun build/test automatisé n'a été exécuté dans cet environnement. Les commits sur `main` ont déclenché automatiquement Vercel malgré l'absence d'une demande de déploiement : le déploiement de la migration `0ec7eb5249b67e3d5ad731bcab78e2c45973454c` a été observé `READY` sur Production; les déploiements des commits `7d17ddc52acbc81faedf6227fc937212f84012d7`, `4dfe2d3c171fdecc196eea3263243ea8e16bba5f` et `ce5ffa1ceebcdc38a1dab5221523f53389c2374c` ont ensuite été annulés dans Vercel. Le changement déjà `READY` n'a pas été annulé et son effet exact sur l'alias actif n'a pas été vérifié. Prochaine étape : confirmer l'état Production sans écrire dans Supabase, obtenir une preuve de build sur le code corrigé, puis configurer un déclencheur gratuit; ne pas relancer un déploiement manuellement sans autorisation explicite.


## Journal de continuité — permissions et RLS stock (04/11/2026)

### Nouveaux correctifs sur `main`
- Migration 271 : les RPC online et appareil exigent le privilège `EDIT_STOCK_QUANTITY`; migration 274 : elles exigent conjointement `VIEW_STOCK` et `EDIT_STOCK_QUANTITY`.
- Migration 272 : helper service-role `naxa_device_permissions_v1` recalcule au serveur l'autorisation du poste et les droits VIEW/EDIT à chaque synchronisation.
- API `/api/sync` : le serveur renvoie un snapshot minimal uniquement si le droit de lecture est actif. Il n'envoie plus les coûts, dépenses ni catalogue dans le snapshot offline.
- Client : chaque réponse valide remplace le snapshot complet ; si le droit `VIEW_STOCK` est révoqué, la copie locale chiffrée est supprimée et la file d'opérations est conservée. Les permissions mises en cache ne peuvent plus réactiver un droit absent.
- Migration 273 : policy UPDATE pour que l'upsert d'import réexistant exige `VIEW_STOCK` + `IMPORT_STOCK`.
- Migration 275 : policies RLS directes de stock, lots, rappels et coûts alignées sur `VIEW_STOCK`, `MANAGE_LOTS`, `VIEW_PURCHASE_COST`, `EDIT_STOCK_PARAMETERS`, `IMPORT_STOCK` et les droits de correction. La policy ALL précédente sur les lots est supprimée et remplacée par INSERT/UPDATE/DELETE séparées.
- Le gestionnaire des lots et coûts vérifie désormais les privilèges serveur avant d'afficher les actions et les coûts. La Caisse ne reçoit pas le contrôle de gestion des lots via l'interface.
- Les opérations IndexedDB sont triées par `modifiedAt`, séquence appareil et identifiant ; la reprise UI superpose les corrections encore en attente sur le snapshot, sans inverser leur ordre.
- L'inactivité verrouille localement l'appareil après 15 minutes. Les stocks lotisés sont explicitement exclus des corrections de quantité offline.

### Preuves Replay consolidées
- Migrations 270 à 275 appliquées exclusivement à `naxa-ci-replay-2`; aucune migration Production.
- Tests 053, 220, 221, 271, 272, 273, 274 et 275 affichent explicitement PASS. Les tests 268, 269 et 270 se sont exécutés sans erreur SQL (leurs blocs de contrôle renvoient un tableau vide).
- Le test 221 vérifie l'affectation multi-pharmacie, l'idempotence, la priorité d'un comptage serveur à milliseconde égale, puis les révocations indépendantes de `VIEW_STOCK`, `EDIT_STOCK_QUANTITY` et du rôle. Toutes les mutations de fixture sont annulées.

### Limites de validation qui demeurent
- L'offline livré reste limité à la correction de quantité du stock non lotisé ; ventes, caisse, mouvements autonomes et clôtures offline ne sont pas couverts.
- Aucun build complet Next.js/TypeScript, lint, CI au SHA courant ou recette navigateur/appareil réel n'a été exécuté dans cette session. Le miroir GitLab reste en retard et échoue avant démarrage des jobs pour quota ; les statuts Vercel consultés correspondent à des déploiements annulés `ignored-build-step`, pas à des builds réussis.
- Aucun déploiement et aucune écriture Supabase Production.

### Suite
Poursuivre uniquement sur les contrôles de compilation/CI et recette navigateur accessibles ; ne pas déclarer F07 entièrement livré tant que le périmètre POS/caisse/clôture hors ligne n'est pas construit et testé.


## Journal de continuité — scopes Caisse et autorisation lots (04/11/2026)

- Migration 277 : les RPC de correction stock, le helper de snapshot et l'activation utilisent `POSTE_CAISSE` pour EDIT lorsque `naxa_business_function()` retourne `caisse` ; `VIEW_STOCK` reste en scope `PHARMACIE`. Test 277 PASS ; test comportemental 221 PASS avec une attribution EDIT en `POSTE_CAISSE`.
- Migration 278 puis 279 : RLS lots interdit la voie `MANAGE_LOTS` à la Caisse ; le comptage de quarantaine reste néanmoins ouvert à l'équipe active, Caisse comprise, car il s'agit d'une observation auditable sans mutation stock/lot. Test 179 PASS (Caisse compte, stock et lot restent inchangés), test 278 PASS.
- Migration 280 : helper `naxa_can_manage_lots` centralise périmètre, affectations, fonctions de gestion et privilège MANAGE_LOTS. Le helper est utilisé par les policies RLS des lots/rappels/traitements, la RPC `lot_rappeler` et le composant `RappelsLotsManager`. La Caisse ne peut pas administrer les lots même si un grant MANAGE_LOTS trop large est présent ; test 280 PASS et test 221 inclut cette vérification.
- Test 275 ajusté pour les nouvelles policies fondées sur le helper et repassé PASS. Test 175, 181 et 221 également PASS après migration280.
- Les tests 053, 175, 177, 179, 181, 220, 221, 271–280 affichent explicitement PASS dans Replay ; tests 268–270, 174, 193, 198, 200, 201, 203, 204, 206, 207 et 219 exécutés sans erreur SQL mais les scripts ne retournent pas tous un libellé PASS explicite.
- Aucune migration ni écriture Supabase Production ; aucun déploiement. Build complet, lint, CI au SHA courant et recette navigateur/appareil réel restent non prouvés. F07 offline complet (POS/ventes, caisse, mouvements autonomes, clôture) reste hors du périmètre livré ; seuls les ajustements de quantité non lotisés sont offline.

## Vérification de livraison — dernier contrôle du 04/11/2026

- HEAD au moment du contrôle : `e91bc8583eee5be6575477418084e2ec6fb16a9b`. Statut Vercel GitHub : `failure`, destination `upgradeToPro=build-rate-limit`; la recherche Vercel filtrée sur ce SHA retourne zéro déploiement. Aucun build ou déploiement n'est confirmé.
- Miroir GitLab NAXA : toujours au SHA `178a655880d75f933a5968e34d3de3f802de5e5c` (21/10/2026). Dernier pipeline consulté : `ci_quota_exceeded` avant le démarrage des jobs. Aucune CI GitLab actuelle sur le SHA de GitHub main.
- Ne pas interpréter le statut CircleCI en échec comme un résultat à corriger : `AGENTS.md` interdit son usage. Aucun déploiement ni aucune écriture Supabase Production.


## Vérification complémentaire — reprise offline et livraison (04/11/2026)

- Correctif `src/lib/offline-db.ts` : comparaison du statut historique `failed` alignée sur la compatibilité IndexedDB existante en castant `row.status as string` avant comparaison. Commit : `1892959c4c9da8aa3839c0c29e3e7d4d6bf755c7`.
- Preuve ciblée : l'ancienne expression déclenche `TS2367` avec TypeScript strict ; la nouvelle expression passe un test isolé `tsc --strict` (TypeScript global 5.8.3). Ce test ne compile pas l'ensemble du dépôt.
- Vercel, commit exact : déploiement `dpl_6USNEXJ2WYQgrSCEsTcqSsnERGRu`, état `CANCELED`, lien d'erreur `ignored-build-step`, aucun événement de build retourné. Le check GitHub Vercel `success` ne doit pas être interprété comme un build réussi.
- GitLab : branche `main` du miroir au SHA `178a655880d75f933a5968e34d3de3f802de5e5c`; pipeline #139 `2980484694`, `ci_quota_exceeded`, jobs non démarrés et aucun runner attribué.
- Restent non prouvés sur le HEAD exact : `npm test`, TypeScript complet, lint, build Next.js et recette navigateur/appareil. La CI disponible est décrite dans `.gitlab-ci.yml` (typecheck, lint, audit dépendances, tests unitaires, build, aucun déploiement) ; le miroir périmé et le quota empêchent actuellement son exécution.
- Aucune écriture Supabase Production et aucun déploiement.

- Contrôle SQL en lecture seule sur Replay `pwfftcsjyeibxxqhwysw` : 10 assertions structurelles PASS. Les fonctions présentes ont été vérifiées par leurs vrais noms/signatures (le helper `naxa_can_manage_lots(uuid)` est dans `public`) ; le RPC de rejeu est SECURITY DEFINER, exécutable uniquement par `service_role` parmi anon/authenticated/service_role ; journal `stock_manager_movement_journal` avec RLS ; colonnes LWW présentes ; policy de lecture `stocks_lots` utilise le helper et aucune policy `ALL` ne subsiste sur cette table. La migration 280 figure dans l'historique Replay. Aucune écriture réalisée par ce contrôle.


---

# Point de continuité — NAXA Security intelligente : périmètre final et prompt d'implémentation (09/11/2026)

## Référence de travail vérifiée

- Dépôt : audreymendomo23-netizen/NAXA.
- Branche active pour cette intervention : qa/e2e-stabilisation-20261106.
- HEAD vérifié avant mise à jour documentaire : b52457d03d01df658238d5c65878942efaf7cc27.
- CI GitHub Actions #1311 : completed / success sur ce SHA exact : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42531445059.
- Logs : 241 tests PASS / 0 FAIL ; test WS-Security UsernameToken n°203 PASS ; npx tsc --noEmit PASS ; next lint PASS ; build Next.js PASS ; pages statiques 129/129 ; audit dépendances 0 vulnérabilité ; scans de secrets de l'historique et du répertoire courant PASS.
- Correctif UsernameToken : commit b52457d03d01df658238d5c65878942efaf7cc27.
- Cette CI valide le logiciel de la branche QA. Elle ne prouve pas un flux caméra physique, MediaMTX déployé, une sauvegarde Drive réelle, des alertes Android en arrière-plan, un enregistrement NVR ou une sirène physique.
- Aucun changement main, aucune écriture Supabase Production, aucune fusion et aucun déploiement Production dans cette intervention.

## Fonctionnalités finales attendues

Le Promoteur surveille les pharmacies actives de son réseau ; le Responsable ne voit que sa pharmacie et les fonctions déléguées. Le périmètre final confirmé comprend :

1. Live multi-caméras et grille 2×2, sélection pharmacie/caméra, état mesuré.
2. Compatibilité multi-marques ONVIF, RTSP/RTSPS, NVR/DVR, encodeur analogique, Wi-Fi et API/SDK officiels ; validation par modèle/firmware, aucune promesse universelle.
3. Enregistrement principal local, timeline, relecture, recherche et clips avant/après événement ; continuité hors Internet.
4. Horodatage permanent sur live et archive : date, heure à la seconde, pharmacie, caméra et fuseau ; UTC en données, Africa/Douala par défaut pour affichage. NTP, dérive et heure non fiable suivis ; original et copie horodatée/intègre distingués.
5. Destinations sélectionnables : stockage local pharmacie/NVR, Google Drive personnel et copie locale du téléphone.
6. Sauvegarde manuelle immédiate et automatique programmée, avec reprise, progression, déduplication, hash et états réels.
7. Google OAuth minimal de préférence drive.file + Google Picker ; jetons chiffrés côté serveur ; upload resumable ; aucun lien public par défaut.
8. Copie Android consultable hors ligne via API de stockage appropriée, sans permission globale inutile.
9. Calendrier haute surveillance par pharmacie/zone, intervalles multiples et exceptions ; 22:00–08:00 et franchissement minuit ; politique signée synchronisée à la passerelle.
10. Niveaux d'alertes personnalisables : son, vibration, répétition, acquittement, destinataires et escalade.
11. Compagnon Android natif si aucun projet existant ; test permissions, verrouillage, Doze et limites OEM.
12. Sirène locale autonome et commande distante confirmée, relais validé, anti-rejeu, accusé matériel, arrêt local/automatique.
13. Moteur IA réellement exécuté et mesuré ; revue humaine ; aucune accusation automatique.
14. Audit de lecture, export, sauvegarde, calendrier, événements, notifications et commandes sirène.

## État construit à distinguer des fonctions restantes

### Fondations déjà présentes dans la branche QA

- Menu Sécurité Promoteur, tableau multi-pharmacies, grille 2×2 et navigation.
- Schéma installations, passerelles, caméras, événements, métadonnées clips, commandes sirène et journal append-only ; RLS forcée, accès backend service_role.
- Enrôlement passerelle par code unique, identité Ed25519 locale et heartbeat signé anti-rejeu.
- Découverte ONVIF locale opt-in, candidats soumis à revue Promoteur.
- Diagnostic ONVIF fabricant/modèle/firmware/capacités.
- Sessions live temporaires WHEP/WebRTC, hash de ticket, vérification périmètre, révocation.
- Tickets de publication RTSPS liés à passerelle/caméra/pharmacie et remontée santé du flux.
- Ingestion événement signée, anti-rejeu, déduplication, gravité serveur et revue humaine.
- Collecteur ONVIF Pull-Point, identifiants chiffrés localement, UsernameToken, parsing limité et normalisation des événements.
- CI #1311 validée sur le SHA exact.

### Non démontré ou non construit à ce checkpoint

- MediaMTX n'est pas déployé ; le chemin caméra physique → passerelle → relais → navigateur n'est pas prouvé.
- Les adaptateurs non testés ne sont pas des drivers opérationnels ; les garder design_only.
- Enregistrement local complet, index temporel, relecture et export NVR non opérationnels.
- Clips effectifs, tampon pré/post et stockage vidéo à construire.
- Horodatage incrusté et contrôlé sur vidéos réelles, NTP, dérive, manifeste/hash à construire.
- OAuth Google Drive, sélection dossier, sauvegarde manuelle/planifiée, upload resumable, reprise et révocation à construire.
- Copie locale sur téléphone avec accès hors ligne à construire.
- Calendrier haute surveillance et synchronisation hors ligne passerelle à construire.
- Moteur IA d'inférence réel à construire. Le libellé edge_ai seul n'est pas une preuve.
- Profils d'alertes sonores personnalisables, acquittement/escalade et compagnon Android natif à construire.
- Contrôleur sirène, commandes matérielles et accusés à construire.
- Aucun E2E complet sur pharmacie pilote prouvé.

Les tables naxa_security_clips et naxa_security_siren_commands sont des métadonnées/fondations de schéma, pas des fonctions opérationnelles. Ne jamais afficher « sauvegardé », « enregistré », « live », « sonnerie activée » ou « sirène activée » sans accusé du service/équipement correspondant.

## Découpage des lots restants

- Lot 12 : relais média sur infrastructure dédiée, premier flux caméra physique.
- Lot 13 : enregistrement local/NVR, index, relecture, clips pré/post.
- Lot 14 : NTP, date/heure visible, fuseau, dérive, original + copie horodatée, hash/manifeste.
- Lot 15 : destinations locale/Drive/téléphone, OAuth minimal, sauvegarde manuelle et programmée, uploads resumable, reprise et intégrité.
- Lot 16 : haute surveillance 22:00–08:00, exceptions, politique signée hors ligne.
- Lot 17 : événements et IA réellement exécutée, calibrée et mesurée.
- Lot 18 : application Android, canaux par niveau, sonnerie, répétition, acquittement et escalade.
- Lot 19 : relais physique, sirène locale, commande distante confirmée, anti-rejeu et arrêt.
- Lot 20 : recette E2E matérielle multi-pharmacies et feu vert pilote.

Chaque lot doit être clôturé individuellement. CI verte obligatoire, mais elle ne remplace pas les essais caméra, NVR, téléphone et relais physiques.

## Références techniques officielles retenues

- Google Drive OAuth scopes : https://developers.google.com/workspace/drive/api/guides/api-specific-auth
- Google Drive resumable uploads : https://developers.google.com/workspace/drive/api/guides/manage-uploads
- Android plein écran : https://source.android.com/docs/core/permissions/fsi-limits
- Android 14 : https://developer.android.com/about/versions/14/behavior-changes-14
- FCM priorité Android/Doze : https://firebase.google.com/docs/cloud-messaging/android-message-priority
- Android notification channels : https://developer.android.com/design/ui/mobile/guides/home-screen/notifications
- ONVIF profils et produits conformes : https://www.onvif.org/profiles/ et https://www.onvif.org/conformant-products/

## Prompt d'exécution

Le prompt expert complet incluant l'architecture, les lots 12 à 20, Google OAuth, sauvegardes, Android, horodatage, sirène, sécurité et critères d'acceptation est enregistré dans :

docs/security/PROMPT_IMPLEMENTATION_SECURITE_INTELLIGENTE.md

Ce document est une spécification de travail. Il ne signifie pas que les fonctions restantes sont construites ou que leur mise en œuvre a commencé.

## Actions de cette intervention

- Création du prompt expert dédié.
- Mise à jour de ce document de continuité avec l'état réel, la preuve CI #1311 et le périmètre final.
- Aucun code applicatif, migration SQL, variable ou configuration d'infrastructure modifiés.
- Aucune écriture Supabase Production, aucune fusion et aucun déploiement.

## Prochaine action technique

Commencer le lot 12 par un audit ciblé du chemin MediaMTX/publisher, du contrat de configuration caméras et de l'infrastructure média disponible ; identifier le matériel physique de pilote et les prérequis manquants. Ne jamais annoncer « live opérationnel » avant essai caméra/gateway réel. Ne pas toucher à main, Supabase Production ou Vercel Production.

---

## Exécution du prompt — Lot 12, audit initial et correctifs (09/11/2026)

### État vérifié avant correction

- HEAD de départ : `33af6e672943925241e2b58c86327feaa8763457`, branche `qa/e2e-stabilisation-20261106`.
- CI #1312 : completed / success sur ce SHA exact : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42535966828.
- Configuration MediaMTX présente : image `bluenviron/mediamtx:1.21.3`, RTSPS strict 8322/TCP, WHEP/HTTPS 8889/TCP, WebRTC UDP 8189, authentification HTTP NAXA, API/métriques/PPROF/playback désactivés, conteneur en lecture seule et publisher non remplaçable.
- La route d'authentification accepte `publish/rtsp` via ticket publisher court et `read/webrtc` via ticket live. Les tickets sont liés au gateway, à la caméra, à la pharmacie et au chemin.
- Contradiction prouvée : le README MediaMTX affirmait encore que toute publication RTSPS était refusée jusqu'à la phase 9, alors que le code phase 9 l'autorise déjà avec ticket. README corrigé.
- Défaut logiciel identifié : si l'arrêt du service survenait pendant la demande du ticket publisher, un AbortSignal déjà annulé pouvait ne pas empêcher le spawn FFmpeg. Un garde avant spawn et un test de régression sont ajoutés.
- Lacune WebRTC : MediaMTX ouvre actuellement UDP 8189 mais ne configure ni listener TCP ni `webrtcICEServers2` STUN/TURN. L'accès depuis tous les réseaux mobiles/NAT n'est donc pas démontré ; aucun TURN n'a été inventé.
- Le paquet MediaMTX ne déploie pas un serveur. Aucun hôte, domaine DNS, certificat, firewall, variable Preview, serveur TURN ou endpoint média accessible n'est prouvé configuré.
- Aucun matériel caméra/NVR, passerelle locale, FFmpeg sur site ou réseau pilote n'est accessible dans cette vérification.

### Correctifs appliqués dans le lot 12

- `services/security-gateway/agent.cjs` : ne démarre pas FFmpeg si le signal d'arrêt est déjà annulé ; fonction exportée pour test direct.
- `scripts/test-security-gateway-agent.cjs` : test de régression « arrêt demandé avant spawn ».
- `infra/security/mediamtx/README.md` : contrat phase 9 exact, variables d'environnement attendues, ports/certificats et limites TURN explicités.
- `scripts/test-security-mediamtx-deployment.cjs` : assertions sur publication autorisée par ticket et absence actuelle de TURN.
- Aucun domaine, certificat, secret, compte Google, variable runtime ou endpoint fictif ajouté.

### Statut du lot 12

**PARTIEL — NON VERT MATÉRIEL.** Le correctif logiciel et documentaire a passé la CI #1313 sur son SHA exact (completed / success). La clôture matérielle demande :
1. serveur MediaMTX réellement installé sur un hôte dédié ;
2. DNS, TLS, firewall et variables Preview contrôlés ;
3. caméra réelle → passerelle → RTSPS → MediaMTX → WHEP vérifiés ;
4. connectivité testée sur Wi-Fi et mobile, TURN configuré si requis ;
5. expiration/révocation/reconnexion et cloisonnement inter-pharmacies testés en intégration.

### Prochaine action

CI #1313 vérifiée : PASS sur 17a7d80e7e330e75c9daad51480850f7cebd9729. Le listener WebRTC TCP de secours est ajouté dans le correctif suivant ; la recette réseau et matérielle reste conditionnée à un hôte et un kit caméra/passerelle. Aucun déploiement Vercel/Production ni écriture Supabase Production.

---

## Addendum lot 12 — repli WebRTC TCP (09/11/2026)

### Preuves et correction

- CI #1313 : completed / success sur le commit 17a7d80e7e330e75c9daad51480850f7cebd9729 : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42536457278.
- La référence MediaMTX v1.21.3 confirme que webrtcLocalTCPAddress active un listener ICE TCP lorsque le chemin UDP est bloqué. Documentation : https://mediamtx.org/docs/features/webrtc-specific-features.
- infra/security/mediamtx/mediamtx.yml : listener webrtcLocalTCPAddress: :8189 ajouté, UDP conservé comme transport prioritaire.
- infra/security/mediamtx/docker-compose.yml : publication du port 8189/tcp ajoutée en plus de 8189/udp.
- infra/security/mediamtx/README.md : prérequis firewall/NAT, ordre des transports, limites et besoin éventuel de STUN/TURN documentés.
- scripts/test-security-mediamtx-deployment.cjs : assertions sur les deux transports et la documentation ajoutées.
- Les 20 séquences de backtick littérales échappées dans la section précédente de ce document ont été corrigées.

### État restant

**PARTIEL — NON VERT MATÉRIEL.** CI #1314 a échoué sur une seule assertion documentaire restée sur l'ancien libellé TURN ; 241/242 tests passent. Le correctif remplace cette attente par le libellé actuel STUN/TURN. Le job s'est arrêté sur les tests : TypeScript, ESLint et build ne sont donc pas validés sur ce SHA. La syntaxe YAML des deux configurations a été contrôlée localement ; le binaire officiel MediaMTX n'a pas été exécuté. STUN/TURN n’est pas configuré ; l’accessibilité depuis tous les NAT/FAI n’est pas prouvée. Aucun serveur MediaMTX, domaine/DNS/TLS, pare-feu externe, passerelle ou caméra physique n’a été mis en service ou testé dans ce lot. Ne pas démarrer l’enregistrement local ni déclarer le flux live opérationnel avant la recette physique.


### Analyse CI #1314

- Run : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42537799039 (SHA 6c1118415dcc8c55d21eb3b8fbd4a4e8ef0df047).
- Secret scan, analyse des références, scan dépôt, installation et audit dépendances : PASS.
- Tests : 241 PASS / 1 FAIL sur 242. Test 203 échoue uniquement parce qu'il attendait l'ancien texte « Aucun TURN n'est actuellement configuré » ; le README indique désormais « Aucun STUN/TURN n’est actuellement configuré ».
- TypeScript, ESLint et build : non validés dans cette exécution, arrêtée après l'échec des tests.
- Correction ciblée : aligner l'assertion documentaire sur le README actuel ; aucun changement du comportement réseau n'est nécessaire pour cette panne.

---

## Clôture du correctif logiciel MediaMTX — vérification finale (09/11/2026)

### Raisonnement par contradiction et cause racine

- L'échec CI #1314 (SHA 6c1118415dcc8c55d21eb3b8fbd4a4e8ef0df047) n'était pas une régression applicative : 241 tests PASS et 1 FAIL sur une assertion documentaire qui attendait encore l'ancien libellé TURN. La correction 8c600f5 aligne le test sur le README ; aucun comportement réseau n'a été modifié pour corriger cet échec.
- Le défaut de repli WebRTC était réel : UDP 8189 était configuré, mais aucun listener TCP n'était ouvert. Le listener TCP 8189 et son exposition Docker ont été ajoutés dans le correctif précédent, UDP restant prioritaire.
- Le défaut d'arrêt passerelle était réel : FFmpeg pouvait être lancé après une annulation déjà reçue pendant la demande du ticket. Le garde avant spawn et le test de régression dédié sont présents dans la branche.

### Corrections et preuves exactes

- Commit 17a7d80e7e330e75c9daad51480850f7cebd9729 : garde anti-spawn après abort, test de régression, README MediaMTX corrigé ; CI #1313 PASS.
- Commit 6c1118415dcc8c55d21eb3b8fbd4a4e8ef0df047 : ajout du listener ICE TCP 8189, port TCP publié dans Compose et assertions dédiées ; CI #1314 a révélé uniquement l'assertion documentaire obsolète.
- Commit 8c600f5ec54c99521132b72be01f2d4f6540713e : assertion corrigée ; CI #1315 completed/success, 242 tests PASS / 0 FAIL, TypeScript, ESLint, build Next.js, scans secrets et audit dépendances PASS.
- Commit bce5e3a614c279147265cde8952df5c21faaddeb : workflow qualité renforcé par validation de mediamtx.yml avec le binaire officiel bluenviron/mediamtx:1.21.3 et l'option --validate-conf, sans démarrer le serveur.
- CI #1316 : completed/success sur le SHA exact bce5e3a614c279147265cde8952df5c21faaddeb. Les scans de toutes les références et du répertoire courant passent ; npm audit signale 0 vulnérabilité ; le validateur MediaMTX officiel passe ; 242 tests PASS / 0 FAIL ; la séquence TypeScript et ESLint retourne avec succès ; Next.js compile avec succès et génère 129/129 pages statiques.
- La commande lint produit encore des avertissements non bloquants existants (notamment images HTML et une dépendance React Hook) ainsi qu'un avertissement de dépréciation de next lint ; aucune erreur bloquante n'a échoué la CI.
- Workflow et preuve : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42541347507

### Verdict exact

**VERT — CORRECTIF LOGICIEL ET CONFIGURATION VERSIONNÉE.** Le défaut d'arrêt FFmpeg est corrigé et testé ; UDP/TCP WebRTC sont configurés et le fichier MediaMTX est validé par le binaire officiel ; l'intégralité des contrôles CI passe sur le SHA bce5e3a.

**PARTIEL — MISE EN SERVICE MATÉRIELLE NON VALIDÉE.** Aucun serveur MediaMTX dédié, DNS, certificat TLS, firewall/NAT externe, variable Preview effective, passerelle physique ou caméra n'a été mis en service dans cette intervention. Aucun parcours caméra réelle → passerelle → RTSPS → MediaMTX → WHEP n'a été testé. La connectivité Wi-Fi/mobile reste à mesurer ; aucun STUN/TURN n'est configuré et un TURN pourra être nécessaire sur certains NAT stricts. Ne pas annoncer le live opérationnel et ne pas démarrer le lot enregistrement avant cette recette.

### Périmètre préservé

- Branche active : qa/e2e-stabilisation-20261106.
- Aucun changement de main, aucune écriture Supabase Production, aucun déploiement Vercel/Production.
- Le commit bce5e3a ne modifie que .github/workflows/naxa-quality.yml ; la validation MediaMTX officielle est un contrôle CI, pas un déploiement.

### Reprise exacte

La correction logicielle/configuration MediaMTX est clôturable au vert CI. La suite est la recette d'infrastructure et du kit caméra/passerelle réel ; garder le lot 12 matériel PARTIEL jusqu'à preuve vidéo et réseau de bout en bout.

---

## Recette E2E — Lot 12, tests logiciels et Replay (09/11/2026)

### Environnement et référence exacte

- Branche : qa/e2e-stabilisation-20261106.
- HEAD avant ce rapport : b662aa570a7d66260ae505bba0b6efb35ca3a8d4.
- CI #1317 : completed/success sur ce SHA exact ; scans secrets, audit dépendances, validation MediaMTX officielle, tests, TypeScript, ESLint et build terminés avec succès : https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42541608473.
- Base de recette : Supabase Replay `pwfftcsjyeibxxqhwysw`, projet `naxa-ci-replay-2`, ACTIVE_HEALTHY. Aucun accès en écriture ni déploiement Production.
- Historique Replay : migrations de sécurité jusqu'à 309 présentes (fondation 301, connectivité 302, enrôlement 303, découverte/revue 304–306, session live 307, publisher 308, événements 309).

### Scénarios exécutés et résultats

- CI : 242 tests automatisés PASS / 0 FAIL. Les logs montrent notamment les tests Ed25519/heartbeat, arrêt FFmpeg après abort, découverte ONVIF, ingestion d'événements signée, tickets publisher, autorisation MediaMTX publish/read, session live, lecteur WHEP et révocation ; ces tests vérifient le logiciel/contrat et utilisent des fixtures ou assertions, pas une caméra physique.
- MediaMTX : Docker télécharge `bluenviron/mediamtx:1.21.3`, exécute `--validate-conf=/tmp/mediamtx.yml` et retourne exactement `configuration file is valid`. Aucun serveur relay n'est laissé en marche et aucun port public n'est ouvert par ce contrôle.
- Replay — schéma : 14 tables `naxa_security_*` inspectées, RLS et FORCE RLS activés sur toutes ; aucun privilège direct SELECT/INSERT/UPDATE/DELETE pour anon/authenticated sur les tables sensibles.
- Replay — fonctions : les 6 RPC attendues existent ; émission session live, émission ticket publisher, rapport de santé, ingestion événement et revue événement sont SECURITY INVOKER avec search_path vide ; revue atomique des candidats ONVIF SECURITY DEFINER avec search_path vide, verrouillage `FOR UPDATE`, audit et sans déclarer une connexion `connected`.
- Replay — privilèges : émission session/ticket, ingestion/revue événements et revue atomique des candidats réservées à service_role ; index d'unicité des tickets, de session et de déduplication événements présents ; trigger audit append-only présent ; contraintes revue humaine et confirmation sirène présentes.
- Replay — données pilote : 0 installation, 0 passerelle, 0 caméra, 0 connexion caméra, 0 événement, 0 clip, 0 commande sirène, 0 session live et 0 ticket publisher. Le catalogue contient 15 adaptateurs, tous `design_only` (0 validé).

### Verdict de recette

**PASS — CI, contrats logiciel, validation de configuration MediaMTX et contrôles SQL/RLS sur Replay.**

**NON EXÉCUTABLE / BLOQUÉ — E2E vidéo réel.** Aucun site/installation pilote ni aucune caméra/passerelle ne sont enregistrés dans Replay. Aucun MediaMTX public avec DNS/TLS/firewall vérifiés, aucune variable runtime effective, aucun agent Linux de pharmacie et aucun flux RTSPS réel ne sont disponibles. La base Replay ne peut donc pas délivrer un ticket publish/live valide : installation `pilot_active`, revue légale et avis confidentialité approuvés, passerelle fraîche et connexion `live_view` testée manquent. Il n'existe pas de cible réelle pour tester WHEP, frames, renouvellement/révocation, coupure/reconnexion ou isolation Promoteur A/B.

### Conclusion

La recette E2E logicielle et SQL disponible est exécutée et PASS. La recette E2E du lot 12 selon son critère de sortie (caméra physique d'une pharmacie pilote, flux autorisé et révocable) reste PARTIELLE et non exécutée faute d'environnement/périphériques ; ne pas la noter PASS et ne pas démarrer le lot 13 avant cette preuve.

Aucune donnée de test n'a été insérée dans Replay ; aucune migration n'a été appliquée pendant cette recette ; aucun secret, endpoint fictif, accès Vercel ou déploiement Production utilisé.

---

## Lot 13 — enregistrement local et index (09/11/2026)

Le périmètre livré depuis l'index initial comprend maintenant :
- migrations 310/311 et API signée d'index de métadonnées ;
- worker FFmpeg local opt-in, segments continus, no-overwrite, audio désactivé et secrets absents des arguments de processus ;
- indexeur ffprobe, SHA-256 et outbox AES-256-GCM avec reprise ;
- migration 312 et RPC protect/unprotect transactionnelle, auditée, réservée à service_role ;
- endpoint signé de synchronisation des segments protégés ; purge locale suspendue si l'état distant est inconnu/incomplet ;
- API et UI Promoteur de timeline des métadonnées ; aucun chemin local ou lien de lecture n'est exposé.

La timeline et la protection sont livrées côté logiciel ; le lecteur/export vidéo, l'enregistrement programmé/événementiel, la supervision de disque et la recette caméra/NVR restent ouverts.


## Lot 13 — protection des archives et timeline metadata (09/11/2026)

### Implémentation QA en cours
- Migration 312 `security_recording_protection_lot13` appliquée sur Replay `pwfftcsjyeibxxqhwysw`.
- RPC `naxa_security_set_recording_protection` : transaction + verrou `FOR UPDATE`, rôle acteur, justification 8–500 caractères, changement ready/protected et audit atomique.
- Vérification Replay : `SECURITY INVOKER`, `search_path=''`, exécution accordée à `service_role`, refusée à `anon` et `authenticated`.
- Le lot de code raccorde route Promoteur de protection, endpoint passerelle signé de synchronisation des chemins protégés, purge locale fail-closed (si synchronisation manquante/incomplète : aucune purge), API timeline auditée et interface Promoteur. Les chemins locaux ne sont jamais fournis à l'interface.
- Tests Replay exécutés : RPC 312 présente, invoker + search_path vide, backend-only, verrou/audit transactionnels PASS ; justification courte rejetée. CI #1330 SUCCESS sur ec6f6963a1b94b30f9810730f43e49bb50cffe10 : 276/276 tests, 0 échec, audit npm 0 vulnérabilité, build Next.js et 129/129 pages PASS. Matériel physique et lecture/export vidéo non couverts.


## Lot 14 — mesure de dérive temporelle passerelle (09/11/2026)

### Fondations logicielles ajoutées sur QA
- Module SNTP local `services/security-gateway/time-integrity.cjs` : requête UDP, contrôle mode/version/stratum, originate timestamp, calcul offset et RTT, bornes de sécurité.
- Configuration explicite `NAXA_NTP_SERVER` sur la passerelle ; aucune synchronisation système n'est déclenchée par NAXA.
- Agent : correction de l'horodatage des requêtes signées à partir de la mesure NTP ; heartbeat HTTPS capable d'affiner un décalage si la première requête passe déjà la fenêtre de validation.
- Migration 313 : historique privé `naxa_security_gateway_time_samples`, RLS + FORCE RLS, service_role only, RPC transactionnelle et audit.
- Routes gateway signée et Promoteur scoppée ; affichage dérive/RTT/source/ancienneté dans Sécurité.
- « Mesure dans le seuil » exige offset ≤1 000 ms, RTT ≤1 500 ms et mesure de moins de 10 minutes.

### Limites non vertes
- SNTP non authentifié (NTS non intégré) ; le réseau pourrait fausser la mesure. Une configuration NAXA_NTP_SERVER et une connectivité NTP réelle restent nécessaires.
- L'agent ne change pas l'horloge OS. Il corrige uniquement les timestamps de signature HTTP ; FFmpeg et les caméras/NVR peuvent encore dériver.
- Incrustation date/heure/pharmacie/caméra, fuseau IANA par site, manifeste vidéo signé, PTS/DTS, hash vérifié à l'export et comparaison physique caméra/NVR/passerelle/serveur restent à livrer.
- Le test SNTP simulé valide le calcul protocolaire, pas l'accès réel à un serveur NTP.


## Lot 16 — calendrier de haute surveillance (09/11/2026)

### Implémentation QA en place, CI à confirmer
- Migration 314 : table privée par pharmacie, fuseau IANA, fenêtres hebdomadaires, exceptions datées, version monotone, expiration hors ligne 72 h. RLS + FORCE RLS, accès service_role uniquement.
- RPC transactionnelle : version incrémentée et audit Promoteur.
- UI Promoteur : plusieurs plages, jours, horaires, fuseau local, exceptions armées/désarmées.
- API passerelle : requête Ed25519 authentifiée, périmètre de la pharmacie, réponse HTTPS et empreinte SHA-256.
- Agent : cache local AES-256-GCM, renouvellement 5 min, durée offline 72 h, évaluation des plages traversant minuit et état informatif pour événements ONVIF.
- Trigger SQL : élève à `high` la priorité serveur des mouvements/intrusions/franchissements/présences hors horaires dont l'instant détecté tombe dans une plage active.
- Exemple 22:00–08:00 vérifiable dans le module, fuseau Africa/Douala.

### Limites
- HTTPS + empreinte SHA-256, sans signature Ed25519 serveur indépendante du canal TLS ; clé de signature centrale non provisionnée.
- Sensibilité caméra/zone ONVIF, règles IA, notifications/sonneries, destinataires, escalade, sauvegarde immédiate des clips et file durable d'événements hors ligne non raccordés.
- UI Promoteur uniquement ; délégation Responsable mono-pharmacie non implémentée.
- Pas d'essai sur passerelle/caméra physique.

**Verdict : fondations logicielles validées par CI #1341, lot 16 global PARTIEL faute de recette passerelle et de fonctions aval (alertes, IA, clips, Responsable).**
- Commit QA testé : 909727b13bdd8872baba0450955206c3ed04d252.
- CI #1341 SUCCESS : 290/290 tests, 0 échec, audit npm 0 vulnérabilité, build Next.js et 129/129 pages PASS.


## Contrôle terminal CI et statut transverse — 09/11/2026
- Branche QA : qa/e2e-stabilisation-20261106 ; SHA du lot 16 validé : 909727b13bdd8872baba0450955206c3ed04d252.
- CI #1341 : SUCCESS ; 290 tests PASS / 0 FAIL, audit npm 0 vulnérabilité, validation officielle MediaMTX, TypeScript/ESLint/build PASS et 129/129 pages.
- CI #1333 lot 14 : SUCCESS ; 283/283 tests PASS, audit npm 0 vulnérabilité, TypeScript/ESLint/build PASS et 129/129 pages.
- Replay : zéro installation, passerelle, caméra, connexion, live session, clip, segment, commande sirène et politique de haute surveillance. Les 15 adaptateurs caméra sont design_only.
- Lire docs/security/SUIVI_LOTS12_20_RESTANTS.md pour les raisons lot par lot. Les nombres Replay ne décrivent pas Production.
- Lot 16 : contrats logiciels et CI PASS ; recette physique et fonctions aval non terminées.


## Point de reprise — lots sécurité 13, 14 et 16 (09/11/2026, après demande de mise au vert)

- Demande utilisateur : mettre au vert les trois lots immédiatement clôturables côté logiciel ; reporter les autres lots et leurs recettes Node.js à une phase ultérieure.
- Périmètre retenu : **VERT pour le socle logiciel livré et testé** des lots 13, 14 et 16 ; **PARTIEL pour la clôture globale** tant que les extensions logicielles explicitement listées et les recettes physiques ne sont pas faites. Ne jamais résumer ces lots comme totalement opérationnels.
- Branche contrôlée : `qa/e2e-stabilisation-20261106`, commit parent vérifié `2ccbaf673e5b490688096aa2393ccdd7191fc86d`. Aucune modification de `main`, aucune écriture Supabase Production, aucun déploiement Vercel.
- GitHub Actions #1388 : SUCCESS sur SHA `2ccbaf673e5b490688096aa2393ccdd7191fc86d` — 290/290 tests PASS, 0 échec ; npm audit production 0 vulnérabilité ; TypeScript, ESLint, Next.js build et 129/129 pages PASS.
- Logs CI dédiés : lot 13 27/27 ; lot 14 7/7 ; lot 16 7/7 ; total 41/41 sous-tests explicitement étiquetés.
- Lot 13 : worker FFmpeg opt-in, indexeur/hash/outbox, synchronisation signée, protection transactionnelle et timeline metadata testés. Restent lecteur/export, planification/événementiel, surveillance disque/récupération et caméra/NVR réels.
- Lot 14 : client SNTP, validation des réponses, offset/RTT, ajustement des signatures passerelle, stockage/audit et UI testés. Restent NTP réel, horloge OS/caméra/NVR, incrustation et manifeste/export signé.
- Lot 16 : fuseau IANA, plages et franchissement minuit, exceptions, snapshot chiffré, RPC/audit, API gateway et trigger de priorité testés. Restent signature serveur indépendante, file offline durable, notifications/escalades/clips, délégation Responsable et gateway réel.
- Les 3 fiches de phase et le registre `docs/security/SUIVI_LOTS12_20_RESTANTS.md` sont alignés sur cette qualification. Les lots 12, 15, 17, 18, 19 et 20 restent différés pour les recettes Node.js/SIL et/ou prérequis externes.
- Prochaine action lors de la reprise : construire séparément les recettes Node.js SIL pour les lots différés ; ne pas créer de faux équipements/données Replay et ne pas annoncer de validation matérielle.


## Point de reprise — audit général du code et état Sécurité (09/11/2026)

### Référence et preuves exactes

- Dépôt : `audreymendomo23-netizen/NAXA`.
- Branche contrôlée : `qa/e2e-stabilisation-20261106`, HEAD `1a79b8cc4d7e92b89eb8e79d5cbf5859249f3d8d`.
- Depuis le commit `2ccbaf673e5b490688096aa2393ccdd7191fc86d`, un seul commit documentaire a été ajouté ; aucun fichier applicatif, migration ou configuration n'a changé dans cet intervalle.
- GitHub Actions **#1389** : [run 42578412264](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42578412264), SUCCESS sur le SHA exact `1a79b8cc4d7e92b89eb8e79d5cbf5859249f3d8d`.
- Résultats du run : scan Gitleaks des refs Git et du working tree PASS ; `npm audit --omit=dev --audit-level=high` = **0 vulnérabilité de production** ; suite Node **290/290 PASS, 0 échec, 0 ignoré** ; TypeScript PASS ; ESLint terminé sans erreur bloquante ; compilation Next.js PASS ; génération statique **129/129 pages** ; configuration officielle MediaMTX 1.21.3 validée.
- Le workflow exécute `npm run build`, qui appelle le pré-build qualité défini dans `package.json`. Cette preuve couvre le dépôt QA à ce SHA ; elle ne prouve ni un déploiement, ni un comportement Production, ni une recette navigateur/authentifiée.

### Inventaire du dépôt examiné

Au SHA contrôlé, l'arbre Git contient 1 471 fichiers : 73 routes API, 132 pages Next.js, 136 composants, 46 modules `src/lib`, 148 migrations SQL et 10 fichiers du service Security Gateway. Cet inventaire confirme une base applicative large, mais le nombre de fichiers ne vaut pas validation métier.

### État logiciel déjà construit

- Client/Marketplace : accueil, recherche, catalogue, panier, réservation/retrait, paiement guidé, scan/import d'ordonnance, historique client et interactions WhatsApp sont documentés comme construits ; les statuts historiques de `FONCTIONNALITES_VALIDEES.md` doivent toutefois être relus au regard du HEAD courant avant d'en déduire une certification E2E.
- ERP pharmacie : espaces pharmacie et équipes, import de stock, lots/FEFO, caisse/POS, réservations avec hold de stock, comptabilité et exports disposent de code, migrations et tests de contrat/SQL. Le mode hors ligne ne doit pas être décrit comme ERP complet : le périmètre offline garanti dans les fiches actuelles reste notamment la correction de quantité du stock non lotisé ; les ventes, la caisse et les clôtures exigent une preuve dédiée.
- Rôles professionnels : le modèle d'affectations et de poste actif est construit ; les tests SQL Replay 295–299 donnent 36 assertions PASS. Cela ne prouve pas l'inscription et l'utilisation simultanées par de vrais comptes Promoteur, Pharmacie, Caisse, Pharmacien, Stock, Comptable et Livreur.
- Livreur : workflow applicatif avancé (affectation/invitation, préparation Stock avant publication, acceptation atomique, retrait, arrivée, position au premier plan, suivi Client, performance et export). Les migrations jusqu'à `20261106172700` sont présentes sur Replay et la suite générale passe. Restent le parcours Auth multi-comptes, les accès Promoteur/Pharmacie réels, la recette commande→stock→livraison et Push/appareil. Les anciennes lignes de recette qui le disent « non construit » sont périmées et doivent être traitées comme historique.
- Sécurité intelligente : le tableau Promoteur, les APIs de passerelle, les sessions live temporaires, le lecteur WHEP, la découverte/normalisation ONVIF, l'enregistrement local, la protection des segments, l'historique temporel et le calendrier haute surveillance ont un socle versionné. Le catalogue de 15 familles d'adaptateurs caméra reste `design_only` tant que chaque modèle/firmware n'a pas été réellement testé.

### Lots Sécurité — qualification à conserver

- **Lot 13 — socle logiciel VERT** : 27/27 sous-tests dédiés documentés PASS ; worker FFmpeg opt-in, indexeur/hash/outbox, synchronisation signée, protection transactionnelle et timeline de métadonnées. Le lot complet reste PARTIEL : lecture/export vidéo, planification/événementiel, télémétrie disque/récupération et test caméra/NVR manquent.
- **Lot 14 — socle logiciel VERT** : 7/7 sous-tests dédiés documentés PASS ; SNTP, validation mode/version/stratum/originate, offset/RTT, historique privé, audit et UI. Le lot complet reste PARTIEL : serveur NTP réel, horloge OS/caméra/NVR, incrustation vérifiable, manifeste signé et intégrité après export manquent.
- **Lot 16 — socle logiciel VERT** : 7/7 sous-tests dédiés documentés PASS ; fuseau IANA, plages traversant minuit, exceptions, cache local chiffré, RPC/audit, API passerelle et priorité SQL d'événement. Le lot complet reste PARTIEL : signature serveur indépendante, file offline durable, alertes/escalades/clips, délégation Responsable et passerelle réelle manquent.
- Ces trois lots sont verts **pour leur socle logiciel uniquement**, pas pour l'exploitation complète ou un site réel.

### Lots différés — recette Node.js SIL à construire

| Lot | Socle déjà présent | Recette SIL à construire | Limite non simulable |
|---|---|---|---|
| 12 — Live / MediaMTX | Auth/tickets, API live, proxy et config MediaMTX validée | RTSP local, tickets expirés/révoqués, connexion, reconnexion, réseau coupé, isolation multi-pharmacie, WHEP | Caméra/NVR, réseau, DNS/TLS et serveur média réellement déployés |
| 15 — Drive / sauvegardes | Backup DB quotidien chiffré en artefact GitHub (90 jours), S3 facultatif ; onboarding Google seul | Faux fournisseur OAuth/Drive, state/CSRF, scopes, quota, reprise, checksum et restauration | Projet Google Cloud, consentement OAuth réel, Drive du Promoteur, copie locale native téléphone |
| 17 — IA / détection | ONVIF discovery/events et normalisation | Pull-Point simulé, événements dupliqués/retardés, contrats d'inférence, files, latence, erreurs et revue humaine | Runtime/modèle réel, accélérateur, dataset vidéo autorisé, faux positifs/négatifs terrain |
| 18 — Android | PWA/Web Push et logique serveur de notifications | API/FCM simulé, jetons, retries, déduplication, révocation, file et redémarrage de workers | Projet Android natif, APK signé, FCM réel, Doze, écran verrouillé et téléphones physiques |
| 19 — Sirène | Table de commandes et contraintes SQL | Relais factice local, signatures, nonce, watchdog, durée maximale, ACK, panne et arrêt d'urgence simulé | GPIO/relais/contrôleur, câblage, alimentation/UPS et arrêt matériel réel |
| 20 — E2E pilote | APIs, règles et tests isolés déjà disponibles | Scénario composé caméra simulée→gateway→API→événements→notification→accusé, avec coupures/reprises et isolation | Pharmacie volontaire équipée, consentements, NVR/caméra, gateway, réseau/UPS et mobile réels |

Les recettes SIL devront être explicitement marquées `simulated=true` et s'exécuter en local/CI avec `node:test`, fixtures éphémères et aucun faux équipement persistant dans Replay. Un PASS SIL validera le logiciel simulé, jamais le matériel réel.

### Audit qualité — points à traiter sans bloquer la CI

Le run #1389 passe, mais ses logs montrent des avertissements non bloquants :
- usages répétés de `<img>` au lieu de `next/image` ;
- dépendances manquantes ou expressions complexes dans plusieurs `useEffect` ;
- attribut `aria-expanded` appliqué à des éléments ayant le rôle implicite `textbox` ;
- `next lint` est déprécié et devra être remplacé par l'ESLint CLI avant Next.js 16 ;
- avertissements Node sur `url.parse()` et `punycode`.
Ces points sont corrigeables par le code, sans équipement réel. Le contrôle npm exécuté porte sur les dépendances de production avec seuil `high` ; il ne remplace pas une revue complète des dépendances de développement ou une analyse SAST.

### Risques sécurité transversaux à ne pas marquer verts

Le rapport de faisabilité sécurité du 07/11/2026 conserve des alertes Replay à recontrôler : fonctions `SECURITY DEFINER` exposées à `anon` ou `authenticated` (dont `log_evenement` et `log_recherche`), vues/fonctions sensibles, schéma `private` exposé dans la configuration Data API et protection Supabase Auth contre les mots de passe compromis signalée désactivée. Ces constats ne sont pas revalidés dans le run GitHub #1389 ; ils exigent un audit SQL/ACL/RLS et de configuration sur Replay, fonction par fonction. Ne pas les considérer corrigés parce que npm audit et CI passent.

### Contradictions documentaires repérées

- `STATUT.md` et certaines sections historiques de `FONCTIONNALITES_VALIDEES.md` indiquent encore que build/typecheck/lint/npm test n'ont pas été exécutés ou que le workflow Livreur n'existe pas. Ces mentions précèdent les vérifications récentes et ne doivent plus servir de statut courant.
- `FONCTIONNALITES_VALIDEES.md` contient plusieurs états successifs du même sujet. Garder les historiques, mais faire prévaloir les addenda datés et les preuves sur SHA exact.
- Le présent point de reprise est établi sur la branche QA uniquement. Aucun changement sur `main`, aucune écriture Supabase Production et aucun déploiement Vercel Production.

### Classement opérationnel

- **Déjà verts avec preuve actuelle :** qualité générale CI au SHA `1a79b8cc4d7e92b89eb8e79d5cbf5859249f3d8d` ; socles logiciels des lots 13, 14 et 16.
- **Vert possible par correction/tests logiciels accessibles :** avertissements ESLint/React/ARIA, migration du script lint, vérification ACL/RLS/`SECURITY DEFINER` et réglages Auth sur Replay, et recettes SIL des lots différés une fois leurs interfaces/code manquants construits.
- **À réserver aux recettes SIL Node.js puis aux preuves terrain :** lots 12, 15, 17, 18, 19 et 20. Une recette Node.js peut mettre au vert le contrat logiciel simulé ; elle ne peut pas certifier caméra, Drive OAuth réel, AI sur vidéos réelles, Android/FCM sur téléphone, relais de sirène ni pilote équipé.


## Addendum — audit approfondi, clôtures accessibles et écarts terrain (09/11/2026 — reprise après interruption)

### Preuve qualité la plus récente sur QA

- Branche : `qa/e2e-stabilisation-20261106`.
- SHA applicatif vérifié : `6fec5e0890cfc653f146ff7639a8577b15ef4e8c`.
- GitHub Actions #1414 : SUCCESS — https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42600593801.
- Journaux du job unique : scan Gitleaks sur tous les refs/historiques et le répertoire courant PASS ; audit des dépendances de production = 0 vulnérabilité ; validation de la configuration officielle MediaMTX 1.21.3 PASS ; tests Node `296/296`, 0 échec, 0 skip ; TypeScript PASS ; ESLint terminé sans erreur ; build Next.js PASS ; pages statiques `129/129`.
- Le ratissage du fichier `src/app/resultats/page.tsx` a stabilisé les dépendances de l'effet de recherche (coordonnées dérivées et sélection panier mémorisée). Les deux avertissements `react-hooks/exhaustive-deps` ont disparu. Il reste 28 avertissements ESLint, principalement les usages HTML `<img>` non optimisés ; ils ne bloquent pas le build.
- Le PASS ci-dessus certifie le logiciel de QA au SHA cité. Il ne certifie ni la branche `main`, ni les services externes, ni un parcours navigateur/appareil complet.

### Corrections SQL et tests réalisés — Replay seulement

- Migration source QA `supabase/migrations/20261109101500_replay_duplicate_index_cleanup.sql` et test `supabase/tests/20261109101500_replay_duplicate_index_cleanup.sql` ajoutés. La migration a supprimé sur `naxa-ci-replay-2` quatre index identiques redondants : `abonnements_pharmacie_unique_base`, `commandes_fournisseurs_lignes_order_idx`, `reservation_events_pharmacie_idx` et `stocks_lots_id_uq`. L'index unique `stocks_lots_id_uidx`, adossé à une contrainte, a été conservé et vérifié unique/valide. Test transactionnel PASS ; l'Advisor Replay ne signale plus de doublons d'index. Aucun index Production n'a été modifié.
- Migrations QA déjà présentes et appliquées sur Replay : `20261109060000_fournisseurs_rls_policy_consolidation.sql` et `20261109070000_revoke_execute_favoris_purchase_trigger.sql`. Le test transactionnel fournisseur refuse la lecture, l'insertion, la modification et la suppression pour un sujet sans profil professionnel actif ; le test trigger confirme l'absence d'EXECUTE direct pour `anon`, `authenticated` et `service_role`, tout en vérifiant que le trigger reste attaché. Les deux tests SQL passent. Pas de changement Production.
- Relecture contradictoire des tables d'architecture : les policies de lecture existent bien. Le test corrigé sous le rôle `authenticated` avec le contexte Admin retourne 638 lignes `naxa_architecture_privileges`, 309 `naxa_role_privileges` et 3 `pharmacie_architectures`. Le constat antérieur « tables sans policy / page privilèges cassée » est retiré ; la première mesure à zéro n'était pas valide.
- Les 43 tables Replay signalées `rls_enabled_no_policy` ne sont pas accordées aux rôles `anon` ou `authenticated` : le contrôle SQL retourne 0 table de cette liste ayant un accès applicatif. Elles sont fermées au client et ne constituent pas une fuite RLS sur la base des ACL vérifiées.

### État sécurité Supabase revalidé en lecture seule

- Replay : deux fonctions `SECURITY DEFINER` exécutables par `anon` sont les RPC de télémétrie publique `log_evenement` et `log_recherche`, qui limitent les types/volumes et filtrent les termes ; leur accès public doit rester surveillé.
- Replay : 198 fonctions `SECURITY DEFINER` sont exécutables par `authenticated`. Une recherche de gardes directes trouve 188 fonctions contenant un contrôle explicite d'identité, de rôle ou de scope ; 10 autres sont des wrappers/délégations ou des fonctions de télémétrie qui doivent être suivis individuellement. Ce nombre Advisor n'est pas un décompte de failles confirmées. Aucun retrait global d'EXECUTE n'est justifié.
- Replay : Advisor performance après le nettoyage — 31 policies avec `auth_rls_initplan`, 214 clés étrangères sans index couvrant signalées, 175 index sans utilisation observée, 56 ensembles de policies permissives. Ces alertes sont des pistes de performance/revue, non des preuves d'accès indu. Les politiques multiples sont parfois intentionnelles (Admin + propriétaire + partenaire) ; ne pas les fusionner ou supprimer massivement sans tests d'autorisation par rôle. Les index non utilisés ne doivent pas être supprimés sur un environnement de test sans statistiques de charge représentatives.
- Production, lecture seule : les tables d'architecture sont lisibles selon les policies attendues. En revanche, `fournisseurs` conserve encore les quatre policies héritées `fournisseurs_read_scope`, `fournisseurs_insert_scope`, `fournisseurs_update_scope`, `fournisseurs_delete_scope` en plus des policies `*_staff`. La migration QA de consolidation correspondante n'a pas été appliquée en Production ; son application y demande une autorisation explicite.
- Protection native Supabase Auth contre les mots de passe compromis : l'Advisor la signale toujours désactivée. Le code QA exécute déjà une vérification HIBP serveur, en mode fail-closed, sur les routes de changement Pharmacie, Promoteur et inscription/récupération ; les sous-tests 141–143 passent. Cela ne remplace pas le réglage natif du projet et ne signifie pas que cette correction est présente sur `main`. L'activation native nécessite le réglage Auth du projet ; aucun outil de configuration Auth utilisable dans cette passe n'a permis de l'activer.
- Production est restée en lecture seule : aucune migration, ACL, donnée métier, variable ou déploiement modifié.

### État des lots et du reste de l'application

- Lots 13, 14 et 16 : **VERT pour le socle logiciel testé seulement** ; état de livraison complet reste PARTIEL tant que les lectures vidéo, l'horloge caméra/NVR, les signatures/alertes et passerelles physiques listées dans le tableau ne sont pas validées.
- Lots 12, 15, 17, 18, 19 et 20 restent PARTIELS/BLOQUÉS par les éléments précis déjà listés dans `docs/security/SUIVI_LOTS12_20_RESTANTS.md`. Le périmètre demandé ici n'a pas étendu les travaux en construisant une recette E2E Node.js.
- Corrections encore réalisables par code/SQL/outil disponible : les 28 avertissements d'images ; les 31 policies RLS à initplan (après réécriture et test rôle par rôle) ; les 214 index de clés étrangères (après priorisation par tables et coût d'écriture) ; les policies permissives (revue individuelle) ; les 10 wrappers `SECURITY DEFINER` non classés par inspection de leurs fonctions déléguées ; migration de consolidation fournisseur Production après autorisation ; modernisation des dépendances/outils de lint.
- Dépendances qui ne peuvent pas être certifiées par les outils et environnements actuels seuls : caméra/NVR/flux et réseau pilote ; consentement réel Google Drive/OAuth et compte Drive ; modèle d'inférence/vidéos terrain/accélérateur ; projet Android natif signé + Firebase/FCM et téléphone physique ; contrôleur relais/sirène/câblage/UPS ; pharmacie pilote et consentements opérationnels. Ces éléments exigent des systèmes, appareils, comptes ou décisions externes réels.
- Le dépôt reste désynchronisé : `main` HEAD `2374348e416d4745e19546da1151ea1ad8fefa11` ; QA HEAD au moment de cet addendum `6fec5e0890cfc653f146ff7639a8577b15ef4e8c`, 459 commits devant `main`, aucun commit derrière. Ne pas lire la CI QA comme une validation de `main`.
- Aucun merge/PR, aucun déploiement Vercel et aucune écriture Supabase Production n'ont été effectués.

### Verdict de cette passe

**PASS logiciel QA au SHA 6fec5e0 ; 3 corrections de cohérence/SQL vérifiées sur Replay ; audit global toujours ouvert.** La base n'est pas « au bout de ce qui est corrigeable » : des optimisations de code et de RLS restent réalisables. La clôture complète de l'application demeure impossible tant que les dépendances matérielles, Android natif, Google Drive réel et la pharmacie pilote ne sont pas disponibles.

## Addendum 2026-11-09 — correction des avertissements d’images

### Audit, cause et correction

- Sur `qa/e2e-stabilisation-20261106`, les 28 balises `<img>` identifiées par ESLint ont été remplacées par `next/image` dans 22 fichiers. Les sources, textes alternatifs, classes, gestionnaires d’erreur et comportements existants ont été conservés ; les dimensions intrinsèques ont été explicitées lorsque nécessaire.
- Les sources externes, `blob:` et `data:` utilisent `unoptimized` pour préserver leurs URL sans ajouter de domaines distants arbitraires à la configuration Next.js. Les logos statiques locaux restent optimisables par Next.js.
- Le premier contrôle #1416 a révélé une collision de nom : l’import `Image` masquait le constructeur navigateur `new Image()` employé dans le recadrage du profil et le scanner. La correction a renommé l’import en `NextImage` dans `src/app/client/profil/page.tsx` et `src/components/ScannerShell.tsx`.
- Commit final du code : `935290a593c75fbf36f2fdc5fe8e85ae32b8fdd0`.

### Preuve de validation

- CI #1417 : **SUCCESS** sur le commit ci-dessus — https://github.com/audreymendomo23-netizen/NAXA/actions/runs/42603304077
- Tests Node : 296/296 PASS, 0 échec, 0 ignoré.
- Audit des dépendances de production : 0 vulnérabilité.
- Gitleaks : scan des références Git et de l’arbre courant réussi.
- Configuration MediaMTX 1.21.3 : validation réussie.
- TypeScript et build Next.js : réussis ; 129/129 pages statiques générées.
- Avertissements ESLint `@next/next/no-img-element` : 0 dans le journal du run final.

### Réserves non clôturées par cette correction

- Les avertissements Node `DEP0040` (`punycode`) et `DEP0169` (`url.parse()`) demeurent dans les outils/dépendances exécutés par CI.
- Des dépendances de développement signalent encore des dépréciations, notamment ESLint 8.57.1 et les anciens paquets `@humanwhocodes`. Elles ne sont pas mises à niveau dans cette passe.
- Cette preuve concerne exclusivement le code de la branche QA. Le HEAD `main` reste `2374348e416d4745e19546da1151ea1ad8fefa11`. Aucun merge/PR, aucun déploiement Vercel et aucune écriture Supabase Production n’ont été effectués.
- Les alertes RLS, les index FK, les policies permissives, les fonctions `SECURITY DEFINER` à examiner et les dépendances réelles des lots 12–20 restent ouvertes selon les constats précédents. La correction des images ne constitue pas un verdict vert global de NAXA.


## Addendum 2026-11-09 — optimisation des InitPlans RLS

### Audit et correction

- Replay signalait initialement 31 alertes Supabase `auth_rls_initplan`.
- Précontrôle SQL effectué sur les 31 politiques avec trois contextes JWT : compte Administrateur actif Replay, identifiant authentifié inconnu et contexte anonyme. Les expressions d'origine et les versions encapsulées ont donné les mêmes résultats sur les lignes Replay existantes, dans les clauses USING et WITH CHECK présentes.
- La première migration enregistrée (`20261109115431_rls_auth_initplan_policy_optimization`) a été inefficace : son motif regex était sur-échappé et n'a pas remplacé les appels. Elle est conservée pour la traçabilité de l'historique ; aucune permission n'a été modifiée.
- La migration corrective `20261109115710_rls_auth_initplan_policy_optimization_v2` a remplacé les appels directs `auth.uid()` par `(select auth.uid())` dans exactement 31 politiques, sans changer roles, commandes ni permissive mode.
- Contrôle après application : 31/31 politiques présentes ; 31/31 rôles, commandes et modes permissifs identiques au relevé ; 0 appel direct `auth.uid()` restant ; 31/31 politiques avec InitPlan ; RLS activé sur 24/24 tables concernées.
- Supabase Performance Advisor après rafraîchissement : l'alerte `auth_rls_initplan` a disparu. Les alertes distinctes subsistent : 214 clés étrangères sans index couvrant, 175 index inutilisés et 56 ensembles de politiques permissives. Elles ne sont pas modifiées dans cette passe.
- Test SQL de régression : `supabase/tests/316_rls_auth_initplan_policy_optimization.sql`. Exécution Replay réussie ; transaction annulée après assertions en lecture seule.

### Limite de preuve

Replay ne contient qu'un profil actif d'Administrateur ; les contextes Client, Pharmacien, Promoteur et Partenaire ne sont pas présents comme comptes Auth actifs. La comparaison SQL couvre l'Administrateur disponible, un identifiant authentifié inconnu et le contexte anonyme, mais ne remplace pas une recette de bout en bout avec des comptes réels de chaque rôle.

### Périmètre

Ces deux migrations et leur preuve concernent exclusivement Replay et la branche QA. `main` reste inchangée ; aucune migration, donnée, ACL ou variable Supabase Production n'a été modifiée. Aucun PR, merge ni déploiement Vercel n'a été effectué.


## Addendum 2026-11-09 — indexation ciblée des privilèges

### Audit et correction

- Replay signalait 214 clés étrangères sans index couvrant. Deux tables de privilèges actives ont été priorisées : `naxa_architecture_privileges` (638 lignes) et `naxa_role_privileges` (309 lignes). Sur les deux, la PK composite commence respectivement par `(architecture_code, role_key, privilege_code)` et `(role_key, privilege_code)` ; elle ne fournit pas un index dont `privilege_code` est le premier attribut pour les recherches inversement indexées et la maintenance de la FK.
- Migration Replay enregistrée : `20261109121000_naxa_privilege_fk_indexes`. Elle crée deux index B-tree dédiés sur `privilege_code`, sans modifier les données, contraintes ou règles d'accès.
- Plans Replay validés en forçant temporairement le test à considérer les index : `naxa_architecture_privileges` — Index Only Scan, 10 lignes, 0,166 ms ; `naxa_role_privileges` — Bitmap Index Scan, 4 lignes, 0,099 ms. Ces timings sont propres à Replay, pas une promesse de performance Production.
- Les compteurs `pg_stat_user_indexes` après test : 2 scans / 20 entrées lues pour l'index architecture, 1 scan / 4 entrées lues pour l'index rôles.
- Advisor performance après rafraîchissement : alertes de FK sans index 214 → 212 ; index inutilisés 175 (les deux nouveaux index ont été exercés) ; policies permissives multiples 56, inchangées.
- Test SQL versionné : `supabase/tests/317_naxa_privilege_fk_indexes.sql`. Contrôle des deux index, de leur validité et de l'ordre de la première colonne ; exécuté avec succès sur Replay en transaction annulée.

### Limite et périmètre

- Cette passe ne traite que deux des 214 alertes ; les autres nécessitent priorisation table/charge par table et ne seront pas corrigées en masse.
- Changements appliqués à Replay et versionnés sur QA uniquement. Aucune écriture Supabase Production, aucun merge/PR et aucun déploiement Vercel.


## Addendum 2026-11-09 — façades SECURITY DEFINER et alignement des migrations

### Index FK

- Le fichier migration des deux index FK est aligné sur la version Replay enregistrée : `supabase/migrations/20261109120519_naxa_privilege_fk_indexes.sql`.
- Replay : les plans utilisent les deux nouveaux index et l'Advisor FK est passé de 214 à 212. Le test dédié est `supabase/tests/317_naxa_privilege_fk_indexes.sql`.

### Audit de quatre façades SECURITY DEFINER

- `public.caisse_cloturer(uuid, integer)` ne fait que déléguer à la surcharge à trois arguments qui vérifie la session de caisse, la pharmacie et le titulaire actif.
- `public.naxa_can_approve_marketplace_credit(uuid)` délègue à `private.naxa_actor_can_approve_marketplace_credit(uuid)`, qui impose l'identité, la fonction métier et le privilège Promoteur/Responsable.
- `public.naxa_provision_caisse(uuid, uuid)` délègue à `public.naxa_grant_professional_assignment(...)`, qui vérifie l'acteur, la cible, la pharmacie, le rôle attribuable, le scope, le privilège requis et les quotas.
- `public.accrediter_responsable(uuid, uuid)` délègue à `public.accrediter_profile(...)`, qui vérifie l'identité active, le rôle Promoteur, le scope de pharmacie, le privilège d'accréditation, l'architecture et les quotas.
- Ces quatre façades n'ont pas de logique privilégiée propre : elles passent en `SECURITY INVOKER`. Les implémentations déléguées restent `SECURITY DEFINER`, avec les mêmes ACL et contrôles. Aucun droit EXECUTE n'a été ajouté ou retiré.
- Migrations Replay : `20261109120846_security_definer_guarded_wrapper_invoker` et `20261109121248_accreditation_wrapper_invoker`.
- Test de régression `supabase/tests/318_security_definer_wrapper_delegation.sql` : exécuté en transaction annulée avec rôle `authenticated`, UUID fictif et cas invalides ; les quatre façades délèguent et les implémentations rejettent proprement les arguments invalides.
- Advisor sécurité Replay : les fonctions SECURITY DEFINER exécutables par `authenticated` passent de 198 à 194. Cela ne clôt pas toutes les alertes ; les fonctions restantes ne sont pas automatiquement des failles et doivent être lues individuellement.
- Les deux RPC de télémétrie publique `log_evenement` et `log_recherche` restent accessibles à `anon` ; elles sont volontairement conservées pour la télémétrie publique et doivent rester surveillées. La protection native Supabase Auth contre les mots de passe compromis reste désactivée.

### Limite et périmètre

- Ces changements sont appliqués sur Replay et versionnés sur QA uniquement. `main`, Production et Vercel ne sont pas modifiés.
- Replay ne dispose pas encore de comptes Auth actifs pour chaque rôle Client, Pharmacien, Promoteur, Responsable et Partenaire. Les validations transactionnelles et fonctions gardées ne remplacent pas une recette complète avec ces identités réelles.


## Addendum 2026-11-09 — privilèges de télémétrie publique

- La RPC `public.log_recherche(text[])` avait un grant `EXECUTE` à `PUBLIC`. La migration Replay `20261109121757_revoke_public_execute_log_recherche` retire uniquement ce grant global et accorde explicitement `EXECUTE` à `anon`, `authenticated` et `service_role`.
- Test SQL `supabase/tests/319_log_recherche_public_execute_acl.sql` exécuté avec succès : `anon`, `authenticated`, `service_role` peuvent toujours appeler la RPC ; `authenticator` n'a plus d'accès direct ; la fonction reste `SECURITY DEFINER`.
- Cette correction ne supprime pas l'alerte Advisor de la RPC anonyme : son exposition à `anon` reste voulue pour la télémétrie de recherche. Les limites de 10 termes par appel et de 3 à 80 caractères sont conservées. La migration ne change pas le corps de la fonction.
- CI #1423 sur le commit `7e8e0ed83ade9436b5b021c99e47fe773f0040fc` : succès, 296 tests réussis, 0 vulnérabilité npm, TypeScript/build réussis, 129/129 pages.
- Replay et QA seulement ; aucune modification Production, `main` ou Vercel.

 
## Addendum 2026-11-09 — index FK ciblés sur les parcours métier

### Audit et correction

- Replay signalait 212 clés étrangères sans index couvrant après les deux index de privilèges précédents.
- Revue des définitions d'index et contraintes sur les parcours Réservations, POS, crédits Marketplace, rôles professionnels, événements, alertes, rappels de lots et journal de mouvements. Les colonnes déjà couvertes en tête d'un index composite complet ont été exclues. Les clés nullable couvertes par un index unique partiel IS NOT NULL ont également été exclues pour éviter les doublons.
- Migration Replay enregistrée sous 20261109121909_naxa_core_fk_indexes_batch2 et versionnée sur QA dans supabase/migrations/20261109121909_naxa_core_fk_indexes_batch2.sql. Elle ajoute 22 index B-tree sur les clés étrangères qui n'avaient pas de couverture complète.
- Test versionné supabase/tests/320_naxa_core_fk_indexes_batch2.sql : 22 assertions structurelles vérifient la présence des FK, la validité/l'état ready des index et l'absence de prédicat partiel ; 22 vérifications EXPLAIN confirment que le planificateur choisit chaque index avec enable_seqscan=off. Le test groupé a été exécuté dans une transaction annulée : 44/44 assertions PASS.
- Advisor Performance Replay après la migration : unindexed_foreign_keys passe de 212 à 191 ; aucune des 22 FK ciblées ne reste dans les findings. multiple_permissive_policies reste à 56.
- unused_index passe de 175 à 197. Ce signal est attendu après création des index : Replay n'a pas une charge métier représentative ; certains index FK servent aussi à accélérer les suppressions/mises à jour de lignes parentes et ne doivent pas être supprimés sur la seule base de statistiques de test.

### Limite et périmètre

- Les timings et plans ne sont pas un benchmark de charge réelle : les tables Replay sont petites/vides après les tests transactionnels et le contrôle de sélection d'index force temporairement le planificateur à éviter les scans séquentiels.
- Migration appliquée sur Replay et source/test versionnés sur QA uniquement. Aucun changement Production, main, ACL, donnée métier ou déploiement Vercel.
- Il reste 191 alertes FK dans d'autres tables, plus les 56 ensembles de policies permissives à examiner individuellement. Ne pas les corriger en masse sans examiner les index composites, contraintes métier, charge et sécurité.

## Addendum 2026-11-09 — consolidation RLS du dictionnaire

### Audit et correction

- Replay : la table `public.dictionnaire` avait deux policies permissives de lecture : `dico_admin FOR ALL USING is_admin()` et `dico_lecture FOR SELECT USING true`. L’Advisor la signalait pour plusieurs rôles effectifs.
- Correction : la policy globale Admin a été remplacée par trois policies dédiées `INSERT`, `UPDATE` et `DELETE`, chacune gardant exactement `is_admin()`. La policy `dico_lecture` reste seule pour `SELECT` public ; RLS et les grants de table n’ont pas été modifiés.
- Migration Replay appliquée sous la version `20261109210843`, enregistrée dans `supabase/migrations/20261109210843_dictionnaire_select_policy_consolidation.sql`.
- Test structurel versionné : `supabase/tests/20261109210843_dictionnaire_select_policy_consolidation.sql`.

### Preuves Replay

- Advisor `multiple_permissive_policies` : **56 → 51** ; aucun finding ne cite plus `dictionnaire`.
- Policies relues après migration : une seule SELECT publique (`dico_lecture`), trois policies d’écriture `is_admin()`, RLS toujours activé.
- Test Admin Replay : `is_admin() = true` ; INSERT, UPDATE et DELETE autorisés dans une transaction de test ensuite annulée.
- Test profil authentifié non-Admin : 14 lignes lisibles ; UPDATE/DELETE ne retournent aucune ligne ; INSERT refusé par RLS.
- Test `anon` : 14 lignes lisibles ; UPDATE/DELETE ne retournent aucune ligne ; INSERT refusé par RLS.
- La recette structurelle SQL a été exécutée avec succès. Aucune donnée de test n’a été conservée.

### État restant

- Advisor Replay après correction : 189 FK sans index couvrant, 175 index non utilisés observés et 51 groupes de policies permissives restant à examiner. Ces alertes sont à traiter table par table ; pas de suppression ou fusion automatique.
- La modification est limitée à Replay et à la branche `qa/e2e-stabilisation-20261106`. `main` et Supabase Production sont inchangées ; aucun merge/PR ni déploiement n’a été effectué.

## Addendum 2026-11-09 — consolidation RLS des niveaux d’architecture

- Replay : `naxa_architecture_niveaux` avait `naxa_architecture_niveaux_admin_write FOR ALL` en plus de `naxa_architecture_niveaux_read FOR SELECT`. Les deux policies étaient permissives pour les SELECT authentifiés.
- Correction : la policy Admin globale a été séparée en `INSERT`, `UPDATE` et `DELETE`, chacune conservant `(select is_admin())`. La lecture authentifiée `USING true`, RLS, grants et données restent inchangés.
- Migration Replay : `20261109211700_naxa_architecture_niveaux_select_policy_consolidation`.
- Test SQL structurel versionné : `supabase/tests/20261109211700_naxa_architecture_niveaux_select_policy_consolidation.sql`, exécuté avec succès sur Replay.
- Preuve comportementale : Admin actif reconnu et autorisé à insérer/modifier/supprimer dans une transaction annulée ; authentifié non-Admin lit 10 lignes, ne modifie/supprime aucune ligne et son INSERT est refusé. `anon` n’a pas de grant SQL SELECT sur cette table et n’entre pas dans ce périmètre.
- Advisor `multiple_permissive_policies` : **51 → 50** après retrait des doublons sur `dictionnaire` et `naxa_architecture_niveaux`. Aucun des deux objets ne figure encore dans les findings.
- Les autres 50 ensembles de policies restent à examiner individuellement. Replay affiche toujours 189 FK sans index couvrant et 175 index non utilisés observés ; pas de suppression massive sans mesure de charge et revue des index composites.
- QA/Replay seulement ; Production et `main` restent inchangées, aucun merge/PR ni déploiement.

## Addendum 2026-11-09 — séparation de la lecture publique et Admin des pharmacies

### Cause confirmée en lecture seule sur Production

- Production contient 4 pharmacies : 1 active et 3 inactives.
- La policy de lecture Production `pharmacies_read` utilisait `actif OR private.is_admin()`, alors que `anon` n'a pas le droit `EXECUTE` sur `private.is_admin()`.
- Une requête réelle `anon` exécutée en lecture seule sur Production a échoué avec `42501 permission denied for function is_admin`. Aucune donnée ni policy Production n'a été modifiée.

### Correction Replay / source QA

- Migration Replay `20261109212452_pharmacies_select_policy_consolidation_20261109` : remplacement de la policy Admin `ALL` par trois policies DML Admin.
- Migration Replay `20261109212710_pharmacies_admin_dml_authenticated_only_20261109` : DML limité au rôle `authenticated`, qui porte les sessions Admin NAXA ; aucun appel du helper privé pour `anon`.
- Migration Replay `20261109212829_pharmacies_public_authenticated_read_split_20261109` : séparation explicite des lectures :
  - `anon` lit uniquement les pharmacies actives via `pharmacies_read_anon`, sans appeler `private.is_admin()`.
  - `authenticated` lit les pharmacies actives et, si `private.is_admin()` est vrai, conserve la visibilité des pharmacies inactives.
- Les trois migrations Replay ci-dessus ont été ajoutées au dépôt QA avec le test structurel `supabase/tests/20261109212829_pharmacies_public_authenticated_read_split.sql`.

### Preuves Replay et limites

- Replay : 9 pharmacies visibles pour `anon` et pour un profil `authenticated` non-Admin ; la mise à jour Admin en session authentifiée a fonctionné. Les trois policies DML sont maintenant `TO authenticated`.
- Le test structurel vérifie que la policy `anon` n'appelle jamais `private.is_admin()`, que chaque rôle n'a qu'une policy SELECT et que les trois policies DML restent Admin-only.
- Advisor `multiple_permissive_policies` : **50 → 45** ; aucun finding ne cite plus `pharmacies`. Replay reste à 189 FK sans index couvrant et 175 index non utilisés observés.
- **Production reste inchangée** : le défaut y est établi par la requête de lecture anonyme en lecture seule. Le correctif nécessite une migration Production explicitement autorisée. Aucun merge, PR ni déploiement n'a été effectué.

## Addendum 2026-11-09 — séparation RLS des équivalences de produits

- Replay : `produit_equivalences` avait `produit_equivalences_admin FOR ALL` et `produit_equivalences_lecture FOR SELECT` sur `anon,authenticated`. Le chevauchement concernait les SELECT authentifiés.
- Correction : lecture séparée — `anon` voit les entrées actives sans appeler le helper privé ; `authenticated` voit les entrées actives et Admin conserve la visibilité des inactives via `private.is_admin()`. Les écritures sont réparties en trois policies DML `TO authenticated` gardées par `is_admin()`.
- Migration Replay : `20261109213201_produit_equivalences_read_policy_split_20261109`.
- Test structurel SQL `supabase/tests/20261109213201_produit_equivalences_read_policy_split.sql` exécuté avec succès. La table Replay contenait 0 ligne et aucun trigger ; aucune donnée artificielle n’a été créée. Les droits effectifs d’écriture n’ont donc pas été revendiqués comme testés par des lignes métier.
- Advisor `multiple_permissive_policies` : **45 → 44** ; aucun finding ne cite plus `produit_equivalences`.
- Replay reste à 189 FK sans index couvrant et 175 index non utilisés observés ; les 44 autres groupes de policies demandent une revue spécifique de leurs portées et ne seront pas fusionnés en masse.

## Addendum 2026-11-09 — consolidation des lectures Admin des partenaires

- Replay : `partner_members`, `partner_universes` et `partners` avaient chacune une policy Admin `FOR ALL` plus une policy de lecture propriétaire/membre ; l’Advisor signalait une policy SELECT permissive superposée par table.
- Correction : le chemin Admin a été ajouté à la policy de lecture existante (lecture personnelle, membre d’un partenaire actif, ou Admin), puis les anciennes policies Admin `ALL` ont été remplacées par `INSERT`, `UPDATE` et `DELETE` `TO authenticated`, chacune gardée par `is_admin()`.
- Le garde de phase 1 `guard_medical_devices_partner_universe_phase1` reste attaché à `partner_universes`.
- Migration Replay : `20261109213523_partner_admin_read_policy_consolidation_20261109`. Test structurel `supabase/tests/20261109213523_partner_admin_read_policy_consolidation.sql` exécuté avec succès.
- Replay : les trois tables contiennent 0 ligne ; aucune donnée métier fictive n’a été créée. La preuve de ce lot est structurelle, pas une recette comportementale d’un partenaire réel.
- Advisor `multiple_permissive_policies` : **44 → 41** après cette migration. Les trois tables ne figurent plus dans les findings. Replay conserve 189 FK sans index couvrant et 175 index non utilisés observés.
- Aucun changement Production, `main`, ACL de table ou déploiement ; migration limitée à Replay/QA.


## Addendum 2026-11-15 — séparation stock POS / disponibilité Marketplace

- Revue du HEAD 86ac0c92e2a0b61857059fb08dc9f16c0a1f43e3 : quatre fonctions POS réutilisaient encore le point d'entrée Marketplace. Il applique la publication publique, l'exclusion des pharmacies démo et une fraîcheur de stock de 48 h ; ces règles peuvent refuser une vente interne légitime.
- Migration ajoutée : supabase/migrations/20261115205000_pos_internal_sellable_stock_scope.sql. Le helper privé private.naxa_pos_stock_vendable vérifie l'activité/non-archivage de la pharmacie, les quantités de lots non bloqués/non périmés et les réservations actives, sans vérifier la visibilité Marketplace, le statut démo ou la fraîcheur 48 h. Accès direct révoqué pour PUBLIC, anon, authenticated et service_role. Le garde public.naxa_caisse_actor_for_pharmacy et le finaliseur public.vente_encaisser_finaliser vérifient désormais l'activité, le non-archivage et le périmètre Caisse sans imposer la publication Marketplace.
- Test ajouté : supabase/tests/20261115205000_pos_internal_stock_scope.sql, avec fixture Replay active/démo masquée et vérification ACL. Le test 284 est modifié pour ne plus simuler la publication Marketplace ou valider artificiellement la fiche.
- Contrats historiques alignés sur la propriété des fiches par pharmacie : tests 20261105142000, 20261115190000 et 20261115191000.
- Validation Replay effectuée : tests stock POS 205000 PASS, autorisation/finalisation 206000 PASS, vente offline E2E 284 PASS (4 700 FCFA, monnaie 300 FCFA, stock 52→51, clôture 14 700/14 700, écart zéro). Tests catalogue 151900, 151910, 152000, 152010, 152020, 152030 et 152040 PASS ; contrat sécurité 051420 exécuté sans exception.
- Diagnostic temporaire `debug_error` retiré de Replay ; contrôle SQL confirme son absence. Fixture pharmacie restauré (active, visible, démo, non archivé), stock 52 ; aucune ligne E2E persistante après rollback.
- Statut PARTIEL global. Blocages restants : secrets Storage E2E masqués absents, HIBP soumis au plan Supabase Free, exposition API de `private` à confirmer visuellement et recette appareils/utilisateurs/pharmacie partenaire réelle non effectuée. Replay `pwfftcsjyeibxxqhwysw`; Production `eouwtuusnsuxaejsxknf` hors périmètre ; aucun déploiement Vercel/Play Store.


## Addendum 2026-11-15 — preuves finales POS / catalogue / Livreur

- HEAD code contrôlé avant cette mise à jour documentaire : b23eb9e40247ad88423260a16198df04ba75d867.
- POS privé : migrations Replay pos_internal_sellable_stock_scope et pos_cashier_unpublished_settlement présentes dans l'historique. Les tests SQL 205000 et 206000 passent. Le test E2E 284 est passé à nouveau après retrait du diagnostic temporaire : vente 4 700 FCFA appliquée, paiement reçu 5 000, monnaie 300, stock 52 → 51 avec une seule vente payée, clôture théorique/comptée 14 700/14 700, écart zéro. Fixture restauré, stock 52, pharmacie active/demo/visible comme avant, aucune donnée de recette persistante.
- Catalogue par pharmacie : tests Replay 151900, 151910, 152000, 152010, 152020, 152030 et 152040 PASS ; test de sécurité 051420 exécuté sans exception SQL. Le contrat 152040 a été ajusté car PostgreSQL normalise le nom qualifié public dans pg_policies ; helper public auto-scopé maintenu, helper privé non exposé.
- Livreur : tests Replay 151400 (remise/encaissement liés à la pharmacie active), 151600 (chat/GPS et Livreur affecté) et 151610 (échec quand affectation expirée/révoquée) PASS. Le workflow logiciel est présent ; la certification réelle Auth multi-comptes, appareils, notifications et pilote reste à faire.
- Le Node contract scripts/test-pos-internal-stock-scope.cjs a été actualisé pour couvrir les deux migrations POS et le fixture ; assertions statiques source vérifiées. Aucun run Node/CI n'est revendiqué.
- GitHub Actions n'a retourné aucun statut/run pour le HEAD ci-dessus ; le miroir GitLab main est arrêté au SHA 1b3ec14a481f129cc517ed167d246e9ba9a5a676 (pipeline #157, success 14/11), non applicable au HEAD courant.
- Diagnostic temporaire debug_error retiré de public.naxa_apply_offline_sale_v1 sur Replay. Aucun changement Production, aucun déploiement Vercel/Play Store. Le statut global reste PARTIEL : secrets Storage E2E masqués absents, HIBP bloqué par plan Free, exposition API private à vérifier visuellement, E2E Auth/appareils/partenaire non exécutés.


## Addendum 2026-11-17 — récupération OTP Production / rate limiter

- Diagnostic Production : la route `src/app/api/auth/forgot-password/route.ts` appelle `rateLimit("ip_password_reset", ...)`. La fonction `public.naxa_rate_limit_v1` refusait ce scope dans sa liste blanche ; la contrainte `tentatives_code_scope_chk` le refusait également. Le parcours retournait donc HTTP 503 avant l'envoi OTP.
- Corrections appliquées sur Supabase Production `eouwtuusnsuxaejsxknf` via les migrations `naxa_rate_limit_allow_password_reset_scope_20261117` et `naxa_rate_limit_password_reset_scope_constraint_20261117`.
- Migration versionnée sur `main` : `supabase/migrations/20261117224500_naxa_rate_limit_allow_password_reset_scope.sql` et `supabase/migrations/20261117224600_naxa_rate_limit_password_reset_scope_constraint.sql`.
- Preuve RPC Production : appel `naxa_rate_limit_v1('ip_password_reset', hash SHA-256 de test, 'check', ...)` → `allowed=true`, `retry_after=0`, `failures=0`.
- ACL vérifiées après remplacement de la fonction : `service_role EXECUTE=true`, `anon=false`, `authenticated=false`. Aucun accès RPC public n'a été ouvert.
- Premier test RPC a révélé que la contrainte de table, en plus de la fonction, devait être alignée ; cette seconde correction a été appliquée puis le test RPC est passé.
- Le compte Admin `kenzi` est présent, actif, associé à `naxa.home@gmail.com`; le journal Auth contient des tentatives récentes rejetées `invalid_credentials`. Cela ne prouve pas que le mot de passe saisi est faux ni que la réinitialisation est maintenant fonctionnelle de bout en bout.
- Non testé à ce stade : envoi réel OTP, réception email, vérification OTP, mise à jour du mot de passe, nouvelle connexion/session. Aucun mot de passe n'a été modifié. Aucun déploiement Vercel déclenché.
- Décision : cause SQL du HTTP 503 identifiée et corrigée avec preuve RPC/ACL ; parcours Auth complet encore **PARTIEL / À RECETTER**.


## Addendum 2026-11-17 — consolidation du parcours récupération OTP / mot de passe

### Corrections versionnées sur main
- `src/app/(auth)/mot-de-passe-oublie/page.tsx` n’effectue plus la modification du mot de passe directement avec `supabaseBrowser().auth.updateUser`. Après vérification OTP, il appelle désormais `POST /api/auth/update-user-password`, qui vérifie côté serveur la session créée par la vérification OTP, l’adresse e-mail confirmée, la politique de mot de passe, la limitation par IP/utilisateur et le contrôle Have I Been Pwned en k-anonymat.
- Après confirmation serveur de la mise à jour, la déconnexion locale est tentée sans transformer un échec secondaire de déconnexion en faux échec de changement de mot de passe.
- `src/app/api/auth/update-user-password/route.ts` inclut maintenant la lecture de session dans son bloc de gestion d’erreurs et distingue une indisponibilité générale de mise à jour d’une indisponibilité propre au contrôle HIBP. Aucun secret ni mot de passe n’est journalisé.
- `src/app/api/auth/forgot-password/route.ts` journalise uniquement le code et le statut d’un éventuel refus du fournisseur OTP, sans exposer l’adresse e-mail ni le code.
- Commits de correction : `709471f4c9862d67222a1b4e2d5d55535e0e8c82`, `1ba642b85f01a1797b7b5f8c7c685a59c220259b`, `aceb8870df1c0a21000f2115a7bda3c8be905168`, `130cd3568d7df19eee2dcb18c3b0b8e5e4fc05b2`. Le HEAD `main` observé ensuite est `9d513617e406daf389e74efddfa0bfc185163924`, dont le parent direct est le dernier commit OTP ci-dessus.

### Vérifications exécutées
- Contrôles statiques sur les sources GitHub : parcours de récupération raccordé à `/api/auth/update-user-password` ; aucun appel client direct à `auth.updateUser` ni ancien contrôle HIBP côté navigateur ; route OTP vérifiant le code avec le type `email` correspondant à `signInWithOtp` et déposant la session sur la réponse ; route serveur contrôlant `getUser()` puis appelant `updateUser({ password })`.
- SQL Production : appels `attempt` transactionnels sur les scopes `ip_password_reset`, `ip_password` et `password_user` → tous `allowed=true`, `retry_after=0`, `failures=1`; transaction annulée après le test.
- ACL Production recontrôlées : `service_role EXECUTE=true`, `anon=false`, `authenticated=false` sur `public.naxa_rate_limit_v1`. Aucun droit d’exécution public ajouté.
- Journaux Vercel : le déploiement Production observé reste `dpl_zij7GYkQZH4NhoYGGK9nax7GpVrJ`, SHA `7ccd8c67f72e044e1a2165d7e6e9acd694f48776`, état `READY`. Les erreurs `NAXA_RATE_LIMIT_UNAVAILABLE` observées le 17/11 à 22:42 précèdent la validation SQL des scopes ci-dessus. Aucun déploiement n’a été lancé par cette intervention ; les corrections applicatives sur `main` ne sont donc pas encore actives en Production.

### Statut et limites restantes
- Construction source : corrigée et versionnée sur `main`.
- Couche SQL Production : corrigée et testée pour les trois scopes concernés ; ACL confirmées.
- Parcours réel non encore prouvé : envoi et réception du courriel OTP après correction SQL, vérification OTP en navigateur, mise à jour réelle du mot de passe, puis nouvelle connexion et établissement de session.
- Les journaux Auth contiennent encore des réponses `invalid_credentials` antérieures à une réinitialisation réussie ; aucun mot de passe n’a été changé par cette intervention. Cela ne permet pas d’affirmer que le mot de passe saisi était nécessairement erroné.
- Build, typecheck, lint et CI non exécutés dans cet environnement. Aucun statut vert global revendiqué.
- Déploiement Production non effectué, conformément à l’absence d’autorisation de redéploiement.
- Statut global : **PARTIEL — code et SQL corrigés, activation Production et recette Auth réelle restantes**.


## Addendum 2026-11-18 — recette réelle du parcours « mot de passe oublié »

- Retour utilisateur : le processus « mot de passe oublié » a fonctionné de bout en bout et l'utilisateur a réussi à se connecter après la réinitialisation. Cette recette confirme, pour le compte et la session testés, la réception/utilisation de l'OTP, le changement du mot de passe et la connexion qui suit. Aucun OTP ni mot de passe n'a été communiqué dans le chat.
- Statut fonctionnel : **RECETTE UTILISATEUR RÉUSSIE** sur le parcours réel rapporté par l'utilisateur.
- Déploiement du commit 88f4b9b9e69bf364e09240e15e2dc851a27a6ea7 : Vercel deployment dpl_AMhKm8YaYGeC7pmbnYEHE4JfzACm, cible production, état **ERROR**, errorCode=lint_or_type_error. L'alias déclaré est naxa-naxa3.vercel.app ; ce déploiement n'a pas été promu READY.
- Cause exacte du build : TypeScript signale src/app/pharmacie/caisse/page.tsx(261,8): error TS2339: Property 'catch' does not exist on type 'PromiseLike<void>'. La campagne de tests Node du même build a néanmoins terminé avec **582 tests PASS, 0 fail** avant l'échec TypeScript. Le build complet et le lint ne sont donc pas verts.
- Conséquence : la recette utilisateur prouve le fonctionnement du parcours Auth observé, mais ne prouve pas que le commit 88f4b9b est celui qui a servi la session testée, ni que ce déploiement est actif en Production. Ne pas confondre validation métier réelle et livraison Vercel du commit.
- Aucun nouveau déploiement n'a été lancé après cet échec. Aucun changement de code supplémentaire n'a été fait dans cette intervention.
- Prochaine action : corriger le défaut TypeScript dans src/app/pharmacie/caisse/page.tsx, vérifier npm run quality/build sur le SHA corrigé, puis traiter la livraison Production selon l'autorisation explicite déjà donnée et sans multiplier les déploiements.


## Addendum 2026-11-18 — rapprochement de l'échec Vercel avec le correctif Caisse déjà intégré

- L'analyse du log Vercel a isolé une erreur TypeScript dans l'ancien snapshot du fichier src/app/pharmacie/caisse/page.tsx : un appel RPC Supabase de type PromiseLike<void> était chaîné directement avec .catch.
- La recherche GitHub des commits récents confirme que ce défaut avait déjà été corrigé sur main après le commit de déploiement 88f4b9b : commit d2004fb997df6a2b144bc60314ee889edbde1109 « fix(caisse): gérer RPC PromiseLike dans le chargement des comptes », puis commit e4ea84138746435bed738799b88d66090b685873 « fix(caisse): supprimer le chargeur trésorerie redondant ».
- Contrôle de source sur main : le composant appelle désormais chargerComptesTresorerieRemboursement().catch(...), et la fonction est déclarée async (ligne 305 du fichier actuel), donc elle retourne une Promise standard. Le chaînage .catch n'est plus appliqué directement au PromiseLike Supabase signalé dans le build échoué.
- Comparaison GitHub : main est 8 commits en avance sur le SHA déployé 88f4b9b9e69bf364e09240e15e2dc851a27a6ea7, sans divergence. Le HEAD documentaire actuel est ddd277f84e2eead64951e35efb9f07485183b946.
- Historique Vercel Production vérifié après ces commits : le déploiement le plus récent listé reste dpl_AMhKm8YaYGeC7pmbnYEHE4JfzACm en ERROR sur le SHA 88f4b9b ; le dernier déploiement READY listé est dpl_zij7GYkQZH4NhoYGGK9nax7GpVrJ sur le SHA 7ccd8c67f72e044e1a2165d7e6e9acd694f48776. Aucun nouveau déploiement n'a été lancé dans cette intervention.
- État : recette réelle Auth réussie selon retour utilisateur ; défaut TypeScript source corrigé dans main après le snapshot échoué ; le déploiement de la correction sur Production reste non vérifié. Il faut lancer/contrôler un build du HEAD main avant de déclarer la livraison verte.


## Addendum 2026-11-18 — recette transversale Auth Replay (audit, échecs reproduits dans les traces)

### Périmètre et sécurité
- Recette strictement limitée au projet Supabase Replay `pwfftcsjyeibxxqhwysw` et aux runs GitHub Actions utilisant ce projet. Aucune lecture/écriture Production, aucun changement Vercel, aucun mot de passe ni OTP manipulé dans cette intervention.
- Base Replay : 11 lignes `auth.users`, 11 profils liés, 11 e-mails confirmés ; répartition profils : 9 Client, 1 Promoteur, 1 Admin. Aucun compte actuellement banni ou supprimé. Le profil Admin ne renseigne pas les champs d'identité Client, ce qui n'est pas en soi une anomalie pour le rôle Admin.

### Résultats fonctionnels prouvés
- Run Replay `44197708312` (17 nov. 2026), script `scripts/e2e/verify-auth-session-lifecycle.cjs` : **PASS** connexion réelle par navigateur du compte Gestionnaire Stock vers `/pharmacie/gestionnaire-stock` ; cookie de session Supabase SSR présent ; après suppression du cookie navigateur, l'accès à la route protégée redirige vers `/connexion`.
- Le même run : **PASS** première rotation du refresh token ; **PASS** rejet du refresh token ancêtre réutilisé hors fenêtre de tolérance.
- Parcours applicatif Client/Promoteur/Caisse du run : connexions navigateur Client et Promoteur et opérations protégées exécutées avec succès. Ces résultats ne valident pas tous les rôles ni tous les parcours Auth.

### Échecs Auth confirmés
1. **Révocation de session après réutilisation d'un refresh token — FAIL.** Après deux rotations et 15 secondes d'attente, Supabase rejette bien le refresh token ancêtre (`HTTP 400`, `refresh_token_already_used`), mais le refresh token courant de la même session reste utilisable. Le script échoue explicitement : `La détection de réutilisation n'a pas révoqué le refresh token courant de la session.` Résultat reproduit dans les runs `44196261458` et `44197708312` ; logs Auth Replay des `2026-11-17T23:16:33Z` et `23:32:33Z`. La documentation Supabase consultée précise qu'une réutilisation hors des exceptions doit terminer la session entière et révoquer tous ses refresh tokens. Il s'agit d'un échec de sécurité/session, pas d'un échec de mot de passe.
2. **Création de session lors du login — FAIL intermittent, cause SQL prouvée.** Logs Auth Replay `2026-11-17T17:55:03Z` : grant `password`, HTTP 500, `NAXA_SESSION_LIMIT_REACHED`. Sur la base, le trigger `auth.sessions.trg_naxa_session_limit` est encore actif en `BEFORE INSERT` et appelle `public.naxa_enforce_session_limit()`, qui lève l'exception dès que le compte possède déjà 4 sessions non expirées. La fonction et le trigger ont été lus directement dans le catalogue SQL Replay.
3. **Dérive de migrations Replay.** Le dépôt `main` contient `supabase/migrations/20261021040125_remove_concurrent_session_cap.sql`, qui supprime précisément `trg_naxa_session_limit` et rend la fonction inoffensive. La migration n'apparaît pas dans `supabase_migrations.schema_migrations` ni dans `list_migrations` de Replay ; la migration de compatibilité `20261021040237_bypass_legacy_session_count_precheck.sql` est également absente. Cela explique pourquoi le trigger obsolète subsiste malgré le correctif versionné sur `main`.
4. **Accumulation de sessions par la recette E2E.** `scripts/e2e/verify-auth-session-lifecycle.cjs` ferme le contexte navigateur après suppression locale des cookies sans appeler auparavant `signOut` serveur pour la session UI créée. Ce test peut donc laisser une session serveur active par run et rapprocher le compte de la limite obsolète de quatre sessions.

### Périmètre non validé / tests manquants
- Inscription réelle (envoi OTP, vérification, création du mot de passe, finalisation du profil) : **NON TESTÉ** dans cette recette ; seules les routes et composants ont été audités statiquement.
- Mot de passe oublié (envoi e-mail OTP, vérification, session de récupération, changement du mot de passe, reconnexion) : **NON TESTÉ** dans Replay durant cette recette ; aucun test e-mail/OTP Replay n'a été exécuté et aucun OTP n'a été demandé ou consommé.
- OAuth Google/callback PKCE : **NON TESTÉ** en conditions réelles ; routes examinées statiquement uniquement.
- Expiration cryptographique naturelle du JWT : non attendue ; le test vérifie la suppression du cookie navigateur, pas l'expiration du JWT.
- Le bouton « se souvenir de moi » transmet `remember` à `/api/auth/login`, mais la route serveur actuelle ne lit pas ce champ : comportement de persistance à clarifier/tester.
- Les journaux Supabase des dernières 24 h montrent de nombreuses connexions mot de passe réussies, 33 refresh réussis, 11 réponses `refresh_token_already_used`, un login password HTTP 500 dû à la limite obsolète et plusieurs erreurs `context canceled` sur `/user`. Ces compteurs ne remplacent pas une recette utilisateur exhaustive.

### Conclusion de recette
- **AUTH GLOBAL : ROUGE / NON VALIDÉ.**
- Validé : connexion navigateur d'un compte de recette, cookie SSR, protection d'une route, rotation initiale et rejet du jeton ancêtre.
- Bloquant : la session courante n'est pas révoquée après détection de réutilisation ; un trigger de limite de sessions obsolète peut bloquer un login en HTTP 500 parce que la migration de retrait n'a pas été appliquée à Replay.
- Non testé : inscription OTP, récupération OTP, Google OAuth, reconnexion après reset.
- Aucune correction ni migration n'a été appliquée pendant la recette. Prochaine séquence requise : (a) réconcilier Replay avec la migration de retrait du cap ; (b) corriger le test de nettoyage de session E2E ; (c) diagnostiquer/configurer la révocation complète de refresh-token reuse ; (d) construire des recettes isolées signup/forgot-password/OAuth avec boîtes e-mail de test, puis retester les parcours navigateur. Ne pas déclarer vert avant résultat terminal de chaque parcours.

## Journal de continuité — audit contradictoire des espaces métier (11/12/2026)

- Mandat utilisateur : cloisonnement des profils NAXA+ Web et Android ; audit en lecture seule, documentation uniquement. Rapport probant dans [E2E_CONTINUITE.md](E2E_CONTINUITE.md), commit 39be04bdbdb2ad78716222e9cc18f2ad2c875b69.
- Production Web READY sur 08e89085 ; nouveau correctif dossier 7b335b00 en ERROR (test de géolocalisation portant sur ancien emplacement de l'invariant). Migration dossier installée ; interface corrigée non publiée. Réserve à traiter séparément.
- Architecture : espaces métier dédiés et résolution serveur du rôle actif ; mutualisation du conteneur Compose professionnel et de certaines routes ERP Web. Ne pas confondre séparation visuelle, autorisation et isolation des données.
- Replay : 28/28 contrôles de lecture seule réussis sur 7 identités professionnelles synthétiques (rôle, établissement, refus admin, identité tierce, scope comptable). Production : 14/14 RLS actives sur échantillon, 33 politiques contre 32 Replay, 8 identiques seulement. 7 helpers de rôle/scope divergent. P0 : RPC public naxa_business_function(uuid) production SECURITY DEFINER sans garde auth.uid() sur p_profile. Aucun test de lecture inter-identités sur données réelles effectué ; ne pas déclarer fuite confirmée ni cloisonnement intégral.
- Prochaines priorités : P0 réconciliation contrôlée des fonctions et RLS (inventaire des dépendances, tests négatifs), P1 matrice exhaustive rôle/route/action/pharmacie sur identités synthétiques et P1 séparation visuelle Android, navigation et cache hors ligne. Preuves dans E2E_CONTINUITE.md ; aucune correction métier ni fusion effectuée lors de l'audit. Statut global JAUNE, réserve RPC ROUGE.

## 11/12/2026 — BULK réconciliation / passe 1 (code)

- Base main : be64cc2117da3d7b0daa02618eefe0a9b4b44b9a. Candidat : patrimoine intégral de work/naxa-bulk02-patient-20261211 (4de78fbac9b8227c9906397703a61a7e287908bd, 96 commits, 40 fichiers), plus trois fichiers exclusifs de release/naxa-dossier-identity-fix-20261211 (7b335b0021ea941693da590160c29c73639b3963).
- Six routes Web communes : trois blobs identiques entre branches ; pour les trois routes SMS/enrôlement/consentement, conservation de la variante Patient et de resolvePaymentPharmacyReader (affectation caisse active, scope vérifié). Le helper bearer-auth est déjà identique sur main, Patient et hotfix historique. Pas de reprise de main-2.
- Adaptation ciblée du test géolocalisation : vérifie l'appel à la RPC atomique, le statut a_verifier et l'écriture du journal au niveau SQL. Trois assertions statiques vérifiées sur le code source ; campagne npm/Android/SQL intégrale non exécutée ici. Aucun statut de qualification verte revendiqué.
- Conservation de l'historique et des recettes existantes. Pas de déploiement manuel, pas de migration Supabase, pas de modification des autres projets. Vercel main deploymentEnabled=false selon vercel.json ; message de consolidation avec marqueurs skip CI et CF-Pages-Skip. Contrôle de l'intégration par comparaison Git et lecture du SHA résultant requis.
- Passe 2 : résoudre les divergences backend et RLS avant qualification métier globale, en gardant les données de production intactes.

## 11/12/2026 — BULK réconciliation / passe 2 (Supabase)

- Inventaire comparatif six familles d'objets : 785 France, 6501 Irlande, 7404 Replay avant correction ; 5831 identiques et 1826 écarts Irlande/Replay. Rapport détaillé [RECONCILIATION_SUPABASE_PASSE2.md](RECONCILIATION_SUPABASE_PASSE2.md).
- Préflight crédit 15/20 production, 20/20 Replay. Cinq RPC manquantes, dépendances stock/limites/roles/POS/trésorerie divergentes ; candidat wrapper natif isolé, garde de prérequis ; non appliqué. 127 occurrences d'appels au résolveur public en production, dont appels interprofils internes légitimes : remplacement direct interdit avant refactor/recettes.
- Replay seulement : migration 20261211154615 reconcile_native_patient_reservation_private_rls appliquée ; postcheck RLS true, aucun accès direct anon/authenticated. Aucun changement production, aucune migration de données, aucun déploiement. Passe 2 JAUNE : clôture crédit et cloisonnement à qualifier.

## 11/12/2026 — fermeture corrective P0 de la passe 2, résultats effectifs

- Mandat utilisateur : boucler réellement la passe 2. Trois migrations ciblées appliquées à la production NAXA Irlande (eouwtuusnsuxaejsxknf), sans déploiement ni import Replay. France inchangée. Scripts exacts récupérés de l'historique PostgreSQL dans supabase/reconciliation/applied (ne pas rejouer automatiquement).
- **20261211160533** reconcile_role_resolver_self_scope_internal_callers : conservation du corps historique dans un résolveur privé non exécutable par anon/authenticated/service_role ; 89 fonctions SECURITY DEFINER appartenant à postgres, 127 appels historiques, réorientées sans substitution de logique métier. Façade publique strictement self-only. 20261211160953 reconcile_active_pharmacy_resolver_self_scope : même traitement pour 34 fonctions appelantes du résolveur pharmacie. Ces deux ensembles se chevauchent ; ne pas les additionner comme 123 fonctions distinctes. 10 profils contrôlés sous SET LOCAL ROLE authenticated, 40 contrôles self et 180 refus croisés sur les deux façades ; ACL résolveurs privés refusées. Inconnu : admin faux, approbation refusée, crédit refusé. private.is_admin retourne désormais false et non NULL sans profil actif.
- **20261211160802** reconcile_credit_engine_phase_b_targeted : DDL additif (8 colonnes d'opération crédit, table plafonds et RLS, 3 colonnes trésorerie, index et garde idempotence), RPC crédit manquantes 5/5, fonctions auxiliaires de trésorerie et plafond, garde de fraîcheur stock 48 h limitée au crédit, contrôle du plafond à la décision, correction du paiement POS crédit. Ancien remboursement 4 arguments et variante 5 arguments non exécutables par authenticated ; seul contrat structuré idempotent 9 args autorisé. Conserve moteur d'approbation et de réservation production, ne remplace pas globalement stock ni règles de livraison. La règle d'expiration du crédit en production n'a pas été alignée à NULL sur Replay car colonne NOT NULL ; réserve métier à qualifier. Aucun compte de trésorerie ni plafond n'a été inventé/configuré.
- Préflight canonique rejoué : **production 20/20**, Replay 20/20. Replay crédit natif 9/9 (création, idempotence, stock, refus), Storage 4/4 ; production Storage 4/4 avec UUID synthétiques en transaction annulée. Production 15/15 tables sensibles RLS activées ; 10 profils et 6 réservations conservés, 0 crédit, 0 demande, 0 vente, 0 opération crédit, 0 mouvement trésorerie après migration. Pas de preuve de transaction crédit positive en production : 7 clients admissibles mais 0 pharmacie éligible et 0 offre éligible ; aucun profil fixture Replay dans cette base. Ne pas convertir de vraie officine en fixture pour forcer un vert.
- **Verdict : P0 structurel du BULK02 et deux façades corrigés et vérifiés ; passe 2 globale encore JAUNE**. Réserve : divergences historiques hors P0 (partenaire, assurance, support, offline, accréditations, autres RPC/politiques, etc.), 118 politiques divergentes lors de l'inventaire initial, réconciliation exhaustive non réalisée ; pas de certification E2E production positive crédit/POS/remboursement, pas de restauration sauvegarde testée, pas de CI Android/Web sur SHA consolidé. Déployer seulement après qualification ciblée. Aucun statut vert global revendiqué.

## 11/12/2026 — BULK clôture, passes 3+4 fusionnées (capitalisation corrective)

- Mandat : aucune extension, aucune modification des projets sources, réemploi d'abord des fonctions/recettes NAXA déjà éprouvées. Main initial 50749ecb73e4f81b1b0acb29b1152432f3a34fe8. Production Vercel dernier ERROR 7b335b00, précédent READY 08e89085 ; aucun déploiement déclenché ni promu. Aucun DDL production supplémentaire sans périmètre de publication explicite.
- Replay, recettes existantes 20261211065000 et 20261211101500 exécutées séquentiellement : 9/9 POS/livraison/stock/caisse et 8/8 SMS contradictoire (17/17). Transactions annulées. Production préflight BULK02 20/20 reconfirmé. Aucune table public sans RLS dans les deux instances ; cela ne prouve pas les prédicats exhaustifs.
- Contrats absents en production : get_universe_public_status, marketplace_produit_visible, open_naxa_support_ticket. Reprise exacte des deux projections publiques Replay dans supabase/reconciliation/public_projections_candidate.sql, avec ACL et garde de préconditions ; 5 univers configurés en production, aucun import de données. Replay rôle anon : 5 univers, 21 produits, 2 entrées inconnue/null, 28/28. Candidat non appliqué en production ; ne pas confondre qualification source et déploiement.
- Support Replay : première recette 7/7, défaut de catégorie NULL constaté (42501 au lieu de 22023). Migration réelle 20261211163917 support_ticket_reject_null_category, correction validation explicite, puis recette 8/8 sur client synthétique : création, référence, lecture propriétaire, premier message, catégorie invalide/null, refus tiers/inconnu. Rollback lignes; la séquence de références peut avancer. Script exact de la migration archivé. Production manque 8 colonnes support (3 tickets, 5 messages), règles RLS et dépendances agent distinctes ; pas de copie partielle de RPC ni activation du support incomplet.
- Qualification consolidée actuelle : 17+28+8=53 contrôles métier complémentaires Replay réussis ; production préflight 20/20, non E2E. Recettes support et projections sauvegardées dans supabase/tests. Aucun code d'autre application importé : pas de besoin démontré. CI Web/Android complète du SHA consolidé non exécutée : workflow historique verrouillé sur branche de travail, GitLab manuel sans connecteur d'exécution, aucun job de déploiement autorisé. Reste : migrations ciblées publiques/support et divergences restantes sur production, qualification crédit positive, build/recettes Android et Web sur SHA exact. Statut global JAUNE.

## 11/12/2026 — BULK simultané passes 2/3/4, clôture ciblée

- Mandat utilisateur de clôture simultanée : C01–C06, aucune extension, aucune modification d'application source. Main initial 8d4fd8b5d2825432d383c7041e480925c0ed8803. C01 : migration 20261211221644 reconcile_public_projections_qualified appliquée en production ; recette anon 5 univers + 13 produits + 2 refus entrées inconnue/null = 20/20.
- C02 : migration 20261211221811 reconcile_support_client_professional_workspace, réemploi du socle historique Replay du 18/11 et correctif NULL du 11/12. Trois colonnes tickets, quatre colonnes pièces jointes, séquence et références uniques, RLS canal support séparé du chat pharmacie, bucket privé 4 Mio, ouverture RPC SECURITY INVOKER, cycle première réponse et réouverture. Production recette SQL 8/8 avec transaction annulée ; séquences peuvent avancer. Agent dédié, attributions, notifications de support, audio et partage d'écran restent à réconcilier ; pas de qualification binaire Storage. Ne pas confondre socle et module complet.
- C03 : recette crédit natif positive sur production 9/9 par officine, produit et compte crédit synthétiques dans transaction ROLLBACK ; identité client active existante, aucune donnée client persistante ajoutée. Recette intégrale crédit/approbation/POS/remboursement : échec Double stock debit détecté au retrait. Migration 20261211221948 reconcile_credit_pos_prevent_double_stock_debit appliquée : conserve calcul existant et marque stock_decremented_at_draft avant passage payee, tient compte de stock_restored ; mécanisme repris du Replay. Relecture confirme présence du marqueur. Rejeu intégral postcorrectif bloqué par contrôle de sécurité de l'outil ; aucune réussite postcorrective revendiquée. C03 JAUNE pour retrait/remboursement.
- Postcheck production : 20/20 préflight, 4 pharmacies, 13 produits, 10 profils, 6 réservations, zéro crédit/demande/vente/ticket/message, zéro table publique sans RLS. Scripts réellement appliqués archivés depuis schema_migrations ; recettes SQL positives sauvegardées. Aucune donnée importée depuis Replay.
- C04 : réutilisation de la chaîne Web/Android existante avec nouveau workflow GitHub limité à main et à sa propre modification, sans secrets ni publication, SDK36, Gradle 8.11.1 et actions déjà épinglées. GitLab manuel non accessible. La campagne est à vérifier sur le SHA exact ; pas de prétention de succès avant résultat. C05 : aucun déploiement commercial tant que la qualification est incomplète. C06 : autres divergences fonctionnelles encore non épuisées. Statut global JAUNE.

## 11/12/2026 — poursuite du BULK résiduel passes 2/3/4

- Main initial 64dd6ec7b8e3965986c3d070aa9dff2d9f769d65. CI réellement exécutée sur ce SHA : run 48888230279 web et android SUCCESS (build incluant npm test/tsc/lint, assembleDebug, testDebugUnitTest, assembleDebugAndroidTest), run 48888230243 qualité Web et B2 inventaire SUCCESS ; job actionlint FAILURE sur SC2034 (2 boucles i inutilisées) et SC2015 (test des clés Replay). Corrections ciblées des deux workflows sans désactivation du contrôle ni modification des secrets. Nouvelle qualification de syntaxe requise sur le nouveau commit. Pas de tests instrumentés exécutés ni de recette visuelle Android.
- Support avancé : deux migrations production effectivement appliquées, 20261211222425 reconcile_support_agent_workspace_and_notifications (19 sources historiques Replay) et 20261211222503 reconcile_support_audio_and_screen_share (7 sources historiques Replay). Reprise du code existant : agents distincts des profils métier, permissions, attribution atomique, journal, notifications, appels audio, expiration, règles Realtime et journal du consentement/arrêt partage écran. Pas d'import de données, aucun agent ou appel créé. Contrôle catalogue 6/6 tables RLS, 7/7 RPC sensibles exclusivement service_role (hors propriétaire), 2/2 politiques Realtime, 1/1 tâche de nettoyage active. Vérifications structurelles uniquement ; audio réel, consentement et parcours d'agent complet non qualifiés. Scripts exacts archivés.
- Crédit POS : le correctif stock précédemment appliqué demeure ; rejeu de la recette financière complète précédemment bloqué par contrôle de sécurité de l'outil, non contourné. Aucun nouveau test de remboursement déclaré. Postcheck 0 tickets, 0 agents, 0 appels, 0 ventes, 0 demandes crédit. C01 vert ; C02 backend installé, qualification réelle restante ; C03 soumission verte, retrait/remboursement jaune ; C04 compilation verte sur SHA 64dd6ec7b8e3965986c3d070aa9dff2d9f769d65, actionlint corrigé à requalifier ; C05 aucun déploiement commercial avant validation ; C06 autres divergences historiques non épuisées. Statut global JAUNE.

## 11/12/2026 — Registre de clôture : traitement des jaunes sous mandat M0–M7

- Reprise sur 367d4a5e0a368db816a458cba86c9167458979e2 (mandat documentaire). Chantiers C02/C03/C04/C05/C06 inspectés par appels parallèles, C01 et C02 socle non reconstruits. Aucune extension ni autre application modifiée.
- **C04 VERT — réserve syntaxe fermée.** Run GitHub 48888905720, SHA 2c8a76abd6ad20a2286af5a9b5e75239d359bb8e : 3/3 jobs SUCCESS (actionlint job 150349974290, qualité Web job 150349974431, B2 job 150349973948). Logs : 701 tests/701 pass/0 fail ; répétition du même ensemble au prebuild non additionnée. Contrats support Android natif/API/audio réussis. Android run 48888230279 job 150347630079 SUCCESS sur SHA 64dd6ec7 (build/test unitaires/compilation androidTest) ; les commits suivants n'ont modifié que SQL, workflows et documentation. Pas de preuve d'exécution instrumentée/visuelle sur appareil réel.
- **C02 JAUNE — preuves supplémentaires.** Production : 4/4 refus sans identité (Realtime acteur absent, session absente, permission agent absente, pièce jointe non autorisée), 8 exécutions réussies observées du cron reaper, dernière 22:33 UTC. Replay : audit agrégé, 101/101 appels terminaux avec ended_at, 62 sessions partage (48 consenties/démarrées/arrêtées, 14 refusées), zéro démarrage sans consentement valide, zéro arrêt incomplet, zéro refus suivi de démarrage. Ces preuves historiques ne remplacent pas la recette audio/partage réelle et l'attribution d'agent en production ; aucun agent/ appel de production disponible. Aucun nouveau test interactif revendiqué.
- **C03 JAUNE** — préflight production 20/20, présence du marqueur stock_decremented_at_draft confirmée ; le rejeu financier intégral postcorrectif a été bloqué par le contrôle de sécurité lors de la passe précédente. Non contourné, aucune nouvelle transaction de remboursement prétendue. Recette positive retrait/remboursement à qualifier dans un environnement de test autorisé via son circuit normal.
- **C06 deux écarts fermés structurellement.** Migration réelle 20261211223418 reconcile_client_purchase_history_and_exam_trial_balance ; vues client_achats et exam_accounting_trial_balance reprises de Replay, SECURITY INVOKER, 7/7 tables sources RLS, lecture authenticated/service_role uniquement, aucun DML client ni accès anon. Requête sous authenticated sans identité : 0 achat et 0 balance. Qualification positive par profil finance/client encore à documenter ; aucune extension métier. Migration exacte MD5 28c3b3509f0bc275e98216ecb7ee6baa archivée. Catalogue relations public/private (tables/vues) production 271 vs Replay 286 ; 22 uniquement Replay (31 initialement), 7 uniquement production. Ne pas assimiler cet indicateur à une parité complète des fonctions/politiques/colonnes.
- C06 registre résiduel, 22 relations Replay-only : (1) assurance couverture/imports/lignes/propositions 4 ; (2) activités cumulatives demandes/approbations, accréditations pharmacien, domaines comptes, rôles personnalisés, verrous abonnement 6 ; (3) offline alertes/opérations 2 ; (4) architectures et affectations partenaires, provenance photo, publications produits, abonnements et paiements 6 ; (5) catalogue bébé-maman et publications stock univers 2 ; (6) outbox email privée et dispatch expiration lots 2. Distinguer moteur alternatif déjà existant (notification_email_outbox) avant toute copie ; garder dépendances et RLS ; ne pas importer massivement ni déclarer N/A sans preuve.
- Sécurité : les 69 tables RLS sans policy de l'avis INFO n'ont aucun droit direct SELECT/INSERT/UPDATE/DELETE pour anon/authenticated (catalogue 69/69) ; refus par défaut, ne pas ouvrir de policy artificiellement. Trois vues SECURITY DEFINER publiques existantes (assureurs/conventions/photos CIMA) ont projection limitée mais bases privées ou accès anon manquant ; ne pas convertir aveuglément en INVOKER ni élargir droits. Réserve d'architecture et de qualification sur ces trois vues, RPC SECURITY DEFINER à auditer par contrat et protection mots de passe compromis à configurer si offre/accès le permet. Pas de fuite démontrée ni de certification globale.
- **C05 JAUNE** : projet Vercel naxa vérifié (team NAXA, preview protégée SSO, dernière tentative production ERROR SHA 7b335b00, dernier READY prod cible 08e89085). Demande de preview explicite sur SHA 367d4a5e0a368db816a458cba86c9167458979e2 refusée HTTP400 (target preview invalide) ; liste custom environments vide, quota 0. Aucun déploiement créé ; ne pas omettre la cible sur main en risquant production ni créer de branche interdite. Pas de promotion commerciale tant que C03/C02/C06 et autorisation de mise en production ne sont pas réunies.
- Postcheck : 10 profils, 4 officines, 6 réservations, 0 vente, 0 demande de crédit, 0 agent, 0 appel ; 0 table publique sans RLS. **Point d'avancement non livré M6.** C04 réserve syntaxe verte ; C02 avancé, C03 retrait/remboursement, C05 et C06 demeurent jaunes. La nouvelle passe doit reprendre les dépendances effectives, les preuves acquises et les limites identifiées, sans répéter les campagnes vertes.
