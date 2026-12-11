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
