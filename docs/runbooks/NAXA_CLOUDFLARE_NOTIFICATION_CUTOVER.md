# Bascule notifications NAXA+ — Cloudflare Workers Free

Deux tâches Supabase existantes : naxa-notification-phone-push-every-minute et naxa-posology-web-push-every-five-minutes. Réutiliser les tâches, le Vault et les URL de routes, sans créer un deuxième cron.

## Conditions impératives
1. Build Cloudflare qualifié au SHA contenant le contrat v2; préserver Vercel.
2. GET sans authentification sur /api/cron/notifications/push?probe=1 et /api/cron/posologie?probe=1 retourne HTTP 401 et le marqueur contract attendu (naxa-notification-v3 / naxa-posology-v2).
3. Avec le secret existant naxa_posology_cron_secret dans Vault, appeler les deux routes en probe=1. Exiger HTTP 200, mode=probe, production=true, databaseReady=true; téléphone: fcmOAuthReady=true et fcmValidationReady=true (HTTP v1 validate_only, aucun envoi); posologie: webPushConfigured=true et dedupReady=true. Le probe ne valide pas la réception d'un push.
4. Installer la migration additive de couverture en Production après validation Replay et autorisation; configurer les clés VAPID existantes dans les secrets Cloudflare (ne pas régénérer les clés des abonnements existants).
5. Vérifier l'APK et l'enregistrement FCM d'un appareil de test. Aucun envoi de masse aux comptes réels.

## Bascule atomique, sans duplication
Après les preuves ci-dessus uniquement, dans une transaction SQL, vérifier que les deux jobs sont actifs, et que leur commande contient exactement l'ancienne URL attendue. Employer cron.alter_job en conservant jobid, schedule et le secret Vault; remplacer uniquement https://nnaxa.vercel.app par https://naxa-plus.naxa-home.workers.dev. Ne jamais afficher command ni decrypted_secret. Contrôler les deux nouvelles cibles, les prochaines réponses HTTP et les files; un statut succeeded de pg_cron ne prouve pas un HTTP 200.

## Retour arrière
Même opération atomique en sens inverse avec les URL exactes et les deux jobs existants. Conserver Vercel tant que les recettes FCM/Android et Web Push ne sont pas closes. Aucun changement DNS ou offre payante.

## Diagnostic de configuration (v3)
La sonde téléphone authentifiée retourne fcmConfigurationReason parmi missing_binding, invalid_json, missing_fields, unsupported_token_uri, project_mismatch, ready et deux indicateurs booléens de présence VAPID. Aucun secret ou contenu du JSON n'est renvoyé. Les secrets doivent être ajoutés en runtime Production et non dans Build variables. Ne jamais mettre les valeurs dans GitHub ou le journal de continuité.
