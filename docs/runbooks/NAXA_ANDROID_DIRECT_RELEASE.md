# NAXA+ — Distribution directe Android, procédure de qualification

Ne jamais publier une version non qualifiée ni utiliser Google Play Store. Ne pas générer une nouvelle clé de signature pour contourner une clé historique. La qualification de la version officielle n'est pas une autorisation de publication. L'APK de laboratoire et les identités de signature synthétiques restent internes au runner et sont détruits.

## Configuration réutilisée

- Origine HTTPS : https://naxa-plus.naxa-home.workers.dev
- Le workflow lit la configuration client publique de wrangler.jsonc et vérifie le package cm.naxa.app dans android/app/google-services.json. Aucune clé serveur n'est intégrée à l'APK. Le projet Firebase est naxatechnologie.
- L'annonce de version utilise le canal public naxa_android_release_v1, sans informations personnelles. Consentement de l'appareil indépendant de l'authentification, révocable; pas d'autorisation forcée. Déconnexion : notifications métier révoquées, annonces publiques conservées si consenties.

## Paramètres du workflow de signature

Secrets GitHub à renseigner uniquement dans le coffre Actions, jamais dans une conversation ni dans Git :
- NAXA_ANDROID_KEYSTORE_BASE64 : le keystore officiel existant, encodé en base64.
- NAXA_ANDROID_KEYSTORE_PASSWORD : mot de passe du keystore.
- NAXA_ANDROID_KEY_ALIAS : alias de la clé de signature.
- NAXA_ANDROID_KEY_PASSWORD : mot de passe de cette clé.
- FIREBASE_SERVICE_ACCOUNT_JSON : compte serveur Firebase existant, autorisé sur le projet naxatechnologie, pour la validation HTTP v1 sans envoi. Si déjà installé sur Cloudflare, ne pas générer de nouvelle clé sans nécessité; le runner GitHub ne bénéficie pas automatiquement des secrets Cloudflare.

Variables Actions non secrètes :
- NAXA_ANDROID_SIGNING_CERT_SHA256 : empreinte SHA-256 du certificat de l'application officielle déjà distribuée (64 caractères hexadécimaux sans séparateurs), à relever avec apksigner verify --print-certs sur l'APK officiel de référence. Ne jamais prendre une clé de test comme référence officielle.
- NAXA_ANDROID_PREVIOUS_VERSION_CODE : dernier versionCode officiel distribué, 0 uniquement s'il n'y a réellement jamais eu de version officielle.
- NAXA_ANDROID_VERSION_CODE : entier strictement supérieur au précédent.
- NAXA_ANDROID_VERSION_NAME : version commerciale correspondante.

Le pipeline .github/workflows/naxa-android-release-qualification.yml signe un candidat non débogable, contrôle l'identité du signataire épinglé, le package, la version, le SHA-256 et rejette les APK altérés ou anciens. Aucune publication ni archive publique par ce pipeline. Le dépôt NAXA est actuellement public : ne pas y charger les clés, APK de production ou rapports sensibles. Conserver l'APK officiel vérifié dans un stockage privé de livraison avant publication autorisée. La signature réussie d'un candidat n'est pas une preuve de l'installation sur un appareil ni de la disponibilité hébergée.

## Publication après GO global seulement

1. Qualifier tous les contrôles automatisables et lever IAM/Replay, puis obtenir le GO de déploiement; essais physiques propriétaire VERT DÉLÉGUÉ NON BLOQUANT.
2. Signer le candidat avec la clé officielle et vérifier l'empreinte épinglée; s'assurer de conserver l'APK exact et ses preuves. Déposer les octets exacts sur l'origine NAXA, chemin /downloads/android/naxa-<version>.apk. Pas de redirection.
3. Renseigner NAXA_ANDROID_RELEASE_JSON (packageName, versionCode, versionName, notes, sizeBytes, sha256, apkPath, publishedAt). Laisser NAXA_ANDROID_RELEASE_NOTIFY désactivé tant que la qualification hébergée n'est pas passée. Notes explicites, 1–12 éléments de 240 caractères maximum.
4. Contrôle automatisé lecture seule, Node 22 et SDK Build-Tools 35 : avec NAXA_ANDROID_SIGNING_CERT_SHA256 et NAXA_ANDROID_PREVIOUS_VERSION_CODE renseignés, exécuter node --experimental-strip-types scripts/e2e/verify-hosted-android-release.mjs. Le script exige HTTP 200, origine fixe, taille exacte, SHA-256, package, signature et version supérieure; aucune publication ni diffusion.
5. Qualifier la réception Firebase validate_only réelle et le ledger transactionnel; vérifier la migration du ledger sur la cible avant activation. Activer la notification de version uniquement après preuve de disponibilité du fichier exact et autorisation du propriétaire; jamais lors d'une simple compilation.
6. Réception et installation sur appareil physique : déléguées, avec confirmation de sécurité Android; ne pas désinstaller ni effacer les données pour contourner un certificat incompatible.

## État de la passe

Le consentement universel est construit et commité. Les jobs de qualification doivent confirmer son comportement. Les secrets officiels de signature et la configuration Firebase serveur dans GitHub ne sont pas prouvés disponibles. La configuration publique existante est réutilisée. Aucun APK officiel signé, manifeste hébergé valide, notification de masse ou déploiement n'est attesté par cette passe.
