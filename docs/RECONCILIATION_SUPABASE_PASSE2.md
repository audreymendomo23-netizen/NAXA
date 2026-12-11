# Réconciliation Supabase NAXA+ — passe 2, 11/12/2026

## Références et résultats

Production autoritative selon E2E_CONTINUITE : NAXA Irlande ; Replay 2 laboratoire ; France homonyme non autoritatif. Ne pas remplacer la base ni transférer de fixtures. Ancien Replay inactif non inspecté.

| Objet | France | Irlande | Replay avant correction | Identiques Irlande/Replay | Divergents | Irlande seule | Replay seul |
|---|---:|---:|---:|---:|---:|---:|---:|
| Tables et vues | 37 | 262 | 286 | 254 | 1 | 7 | 31 |
| Colonnes | 355 | 2810 | 3135 | 2704 | 18 | 88 | 413 |
| Fonctions | 52 | 502 | 648 | 225 | 245 | 32 | 178 |
| Contraintes | 187 | 1760 | 1989 | 1698 | 30 | 32 | 261 |
| Index | 87 | 799 | 939 | 745 | 5 | 49 | 189 |
| Politiques | 67 | 368 | 407 | 205 | 118 | 45 | 84 |
| Total | 785 | 6501 | 7404 | 5831 | 417 | 253 | 1156 |

1826 écarts avant correction ; 1825 après correction RLS, sous réserve d'un nouvel inventaire complet. Empreintes MD5 des métadonnées/définitions/ACL, sans données personnelles. Tables/vues : relkind et indicateurs RLS ; colonnes : types et valeurs par défaut ; fonctions : définition/ACL ; contraintes/index : définition ; politiques : commande, rôles, prédicats. Les différences de nom, d'ACL, de formatting et d'ordre des colonnes ne prouvent pas une perte fonctionnelle. Edge : France 0 ; Irlande 1 import images ; Replay 2 provisioning et code pharmacie ; ne pas répliquer provisioning E2E en production.

## P0 — crédit Patient

Préflight canonique 20 contrôles rejoué : Irlande 15/20, Replay 20/20. Cinq RPC absentes en Irlande : client_credit_marketplace_soumettre, client_credit_rembourser (9 arguments), naxa_can_approve_client_credit, naxa_patient_credit_submit_once, vente_credit_finaliser. La variante remboursement 5 arguments manque également. Dépendance table naxa_responsable_credit_limits absente ; private.marketplace_offre_stock_disponible absente, public variante divergente ; private.naxa_actor_can_approve_marketplace_credit, public.naxa_caisse_actor_for_pharmacy, is_admin et résolveurs de rôle divergents. Tables opérations crédit, pharmacies, profils, trésorerie, lignes de vente et ventes : signatures de colonnes divergentes. Tables caisses, sessions, demandes crédit, crédits, paiements vente, table privée d'idempotence et storage.objects : signatures identiques sur le périmètre comparé. Moteurs client_credit_demander et client_credit_enregistrer_vente : définition identique. Ne pas rejouer la phase A ni le fichier historique global. Ordre : rapprocher stock/limites/roles et trésorerie, qualifier soumission et approbation, POS/remboursement, puis wrapper natif. Candidat wrapper isolé avec garde fail-closed dans bulk02_credit_phase_b_native_wrapper.sql ; non appliqué et non qualifié. Ne pas activer le crédit incomplet.

## P0 — rôles et RLS

Production public.naxa_business_function(uuid) SECURITY DEFINER, authenticated EXECUTE, anon refusé ; aucune égalité auth.uid() sur argument. Replay façade SECURITY INVOKER self-only. Inventaire lexical 127 occurrences d'appels dans les fonctions public/private de production (pas 127 fonctions distinctes) ; appels p_target, p_parent, target.id, p.id, new.profile_id, v_device.utilisateur_id notamment. Les opérations d'accréditation, affectation, gestion d'équipe, livraison et triggers nécessitent des consultations internes d'autres profils. Ne pas remplacer la façade avant refactor des appelants autorisés vers un résolveur privé correctement gardé et qualification négative/positive par rôles. Aucun accès à des données de tiers testé en production. Requête d'inventaire réutilisable dans role_resolver_preflight.sql. Les 118 politiques divergentes et 129 à noms exclusifs nécessitent examen des prédicats effectifs, sans fusion mécanique.

## Correction effectivement appliquée — Replay uniquement

Migration reconcile_native_patient_reservation_private_rls, version 20261211154615, succès du connecteur. Postlecture : RLS true sur private.native_patient_reservation_requests et private.native_patient_credit_requests ; anon/authenticated aucun privilège direct SELECT/INSERT/UPDATE/DELETE. Production déjà RLS true ; aucune écriture en production, aucune donnée métier transférée. Script dans replay_native_patient_reservation_rls.sql. Aucune qualification E2E supplémentaire revendiquée.

## Conditions de livraison

Geler les écritures production jusqu'à validation des migrations ciblées, inventaire des dépendances et restauration vérifiée. Conserver 7 objets relationnels spécifiques Irlande et les données ; ne supprimer aucun objet sur le seul résultat d'empreinte. Exécuter les préflights et tests SQL existants sur Replay isolé, vérifier les refus interidentités, la non-régression caisse/stock et le préflight 20/20 sur la cible avant livraison. Statut passe 2 : JAUNE, réconciliation partielle ; reste P0 crédit et fonctions/RLS.

## 11/12/2026 — fermeture corrective P0 de la passe 2, résultats effectifs

- Mandat utilisateur : boucler réellement la passe 2. Trois migrations ciblées appliquées à la production NAXA Irlande (eouwtuusnsuxaejsxknf), sans déploiement ni import Replay. France inchangée. Scripts exacts récupérés de l'historique PostgreSQL dans supabase/reconciliation/applied (ne pas rejouer automatiquement).
- **20261211160533** reconcile_role_resolver_self_scope_internal_callers : conservation du corps historique dans un résolveur privé non exécutable par anon/authenticated/service_role ; 89 fonctions SECURITY DEFINER appartenant à postgres, 127 appels historiques, réorientées sans substitution de logique métier. Façade publique strictement self-only. 20261211160953 reconcile_active_pharmacy_resolver_self_scope : même traitement pour 34 fonctions appelantes du résolveur pharmacie. Ces deux ensembles se chevauchent ; ne pas les additionner comme 123 fonctions distinctes. 10 profils contrôlés sous SET LOCAL ROLE authenticated, 40 contrôles self et 180 refus croisés sur les deux façades ; ACL résolveurs privés refusées. Inconnu : admin faux, approbation refusée, crédit refusé. private.is_admin retourne désormais false et non NULL sans profil actif.
- **20261211160802** reconcile_credit_engine_phase_b_targeted : DDL additif (8 colonnes d'opération crédit, table plafonds et RLS, 3 colonnes trésorerie, index et garde idempotence), RPC crédit manquantes 5/5, fonctions auxiliaires de trésorerie et plafond, garde de fraîcheur stock 48 h limitée au crédit, contrôle du plafond à la décision, correction du paiement POS crédit. Ancien remboursement 4 arguments et variante 5 arguments non exécutables par authenticated ; seul contrat structuré idempotent 9 args autorisé. Conserve moteur d'approbation et de réservation production, ne remplace pas globalement stock ni règles de livraison. La règle d'expiration du crédit en production n'a pas été alignée à NULL sur Replay car colonne NOT NULL ; réserve métier à qualifier. Aucun compte de trésorerie ni plafond n'a été inventé/configuré.
- Préflight canonique rejoué : **production 20/20**, Replay 20/20. Replay crédit natif 9/9 (création, idempotence, stock, refus), Storage 4/4 ; production Storage 4/4 avec UUID synthétiques en transaction annulée. Production 15/15 tables sensibles RLS activées ; 10 profils et 6 réservations conservés, 0 crédit, 0 demande, 0 vente, 0 opération crédit, 0 mouvement trésorerie après migration. Pas de preuve de transaction crédit positive en production : 7 clients admissibles mais 0 pharmacie éligible et 0 offre éligible ; aucun profil fixture Replay dans cette base. Ne pas convertir de vraie officine en fixture pour forcer un vert.
- **Verdict : P0 structurel du BULK02 et deux façades corrigés et vérifiés ; passe 2 globale encore JAUNE**. Réserve : divergences historiques hors P0 (partenaire, assurance, support, offline, accréditations, autres RPC/politiques, etc.), 118 politiques divergentes lors de l'inventaire initial, réconciliation exhaustive non réalisée ; pas de certification E2E production positive crédit/POS/remboursement, pas de restauration sauvegarde testée, pas de CI Android/Web sur SHA consolidé. Déployer seulement après qualification ciblée. Aucun statut vert global revendiqué.
