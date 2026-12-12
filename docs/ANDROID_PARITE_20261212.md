# NAXA+ · Correspondance Web et Android au 12 décembre 2026

Référence Web de8979d6, Android 0.3.1-alpha après 25ddf6d5. Le serveur de session de référence laisse les comptes partenaires sans espace actif, ce qui empêche leur qualification. Les lignes « Partiel » désignent des rapprochements de code, sans certification de parité ni de couverture transactionnelle. Les 169 fichiers incluent les maquettes, les routes dynamiques et les points d’entrée. Une route peut exiger plusieurs écrans et plusieurs routes peuvent partager un écran. Le tableau sert à retrouver le code. Chaque rapprochement reste à tester avec le rôle autorisé, les mêmes données, les refus et les erreurs réseau. Un tiret signifie que la correspondance reste à établir. Aucun pourcentage de parité ne se déduit de ce tableau.

| Route Web | Source Kotlin à examiner | Périmètre identifié |
| --- | --- | --- |
| [`/connexion`](../src/app/%28auth%29/connexion/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Connexion par e-mail et mot de passe |
| [`/creation-compte`](../src/app/%28auth%29/creation-compte/page.tsx) | [NativeAccountFlow](../android/app/src/main/java/cm/naxa/app/NativeAccountFlow.kt) | Inscription et code par courriel |
| [`/mot-de-passe-oublie`](../src/app/%28auth%29/mot-de-passe-oublie/page.tsx) | [NativeAccountFlow](../android/app/src/main/java/cm/naxa/app/NativeAccountFlow.kt) | Récupération et changement par code |
| [`/nouveau-mot-de-passe`](../src/app/%28auth%29/nouveau-mot-de-passe/page.tsx) | [NativeAccountFlow](../android/app/src/main/java/cm/naxa/app/NativeAccountFlow.kt) | Récupération et changement par code |
| [`/achats/credit`](../src/app/achats/credit/page.tsx) | [NativePatientCredit](../android/app/src/main/java/cm/naxa/app/NativePatientCredit.kt) | Crédit et historique |
| [`/achats/credit/suivi`](../src/app/achats/credit/suivi/page.tsx) | [NativePatientCredit](../android/app/src/main/java/cm/naxa/app/NativePatientCredit.kt) | Crédit et historique |
| [`/activation-agent`](../src/app/activation-agent/page.tsx) | — | À rapprocher |
| [`/admin/abonnements-partenaires`](../src/app/admin/abonnements-partenaires/page.tsx) | [NativeAccess](../android/app/src/main/java/cm/naxa/app/NativeAccess.kt) | Partiel · Liste et décision après vérification explicite du paiement ou motif de refus. Recette serveur à faire |
| [`/admin/alertes`](../src/app/admin/alertes/page.tsx) | — | À rapprocher |
| [`/admin/configuration`](../src/app/admin/configuration/page.tsx) | — | À rapprocher |
| [`/admin/examens`](../src/app/admin/examens/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/gardes`](../src/app/admin/gardes/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/geolocalisation`](../src/app/admin/geolocalisation/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/journal`](../src/app/admin/journal/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Consultation via les registres |
| [`/admin/livraisons`](../src/app/admin/livraisons/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/messagerie`](../src/app/admin/messagerie/page.tsx) | — | À rapprocher |
| [`/admin`](../src/app/admin/page.tsx) | [NativeAdminDashboardScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminDashboardScreen.kt) | Tableau de bord |
| [`/admin/pharmaciens`](../src/app/admin/pharmaciens/page.tsx) | — | À rapprocher |
| [`/admin/pharmacies/[id]`](../src/app/admin/pharmacies/[id]/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Consultation via les registres |
| [`/admin/pilotage`](../src/app/admin/pilotage/page.tsx) | — | À rapprocher |
| [`/admin/pilotage/rapports`](../src/app/admin/pilotage/rapports/page.tsx) | — | À rapprocher |
| [`/admin/pilotage/reglements/configuration`](../src/app/admin/pilotage/reglements/configuration/page.tsx) | — | À rapprocher |
| [`/admin/pilotage/reglements`](../src/app/admin/pilotage/reglements/page.tsx) | — | À rapprocher |
| [`/admin/pilotage/reservations`](../src/app/admin/pilotage/reservations/page.tsx) | — | À rapprocher |
| [`/admin/pilotage/validite`](../src/app/admin/pilotage/validite/page.tsx) | — | À rapprocher |
| [`/admin/prestations/conventions`](../src/app/admin/prestations/conventions/page.tsx) | — | À rapprocher |
| [`/admin/prestations/demandes`](../src/app/admin/prestations/demandes/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/prestations`](../src/app/admin/prestations/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/produits`](../src/app/admin/produits/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/profil`](../src/app/admin/profil/page.tsx) | [NativePersonal](../android/app/src/main/java/cm/naxa/app/NativePersonal.kt) | Partiel · Lecture et modification du profil administrateur |
| [`/admin/promoteurs`](../src/app/admin/promoteurs/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Consultation via les registres |
| [`/admin/promoteurs/partenaires/[id]`](../src/app/admin/promoteurs/partenaires/[id]/page.tsx) | — | À rapprocher |
| [`/admin/rappels-lots`](../src/app/admin/rappels-lots/page.tsx) | — | À rapprocher |
| [`/admin/suivi-professionnels`](../src/app/admin/suivi-professionnels/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/admin/support-agents`](../src/app/admin/support-agents/page.tsx) | — | À rapprocher |
| [`/admin/univers`](../src/app/admin/univers/page.tsx) | [NativeAdminWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeAdminWorkspaceScreen.kt) | Partiel · Consultation des registres sous droits serveur. Couverture des commandes de gestion non établie |
| [`/aide`](../src/app/aide/page.tsx) | [NativeHelp](../android/app/src/main/java/cm/naxa/app/NativeHelp.kt) | Partiel · Centre d’aide et recherche parmi 26 réponses. Vérifier le contenu propre aux professionnels |
| [`/assistance`](../src/app/assistance/page.tsx) | [NativeSupportScreen](../android/app/src/main/java/cm/naxa/app/NativeSupportScreen.kt) | Assistance intégrée |
| [`/bebe-maman`](../src/app/bebe-maman/page.tsx) | [NativeMarketplace](../android/app/src/main/java/cm/naxa/app/NativeMarketplace.kt) | Partiel · Catalogue authentifié et panier limité à un établissement, réservation selon le propriétaire du stock. Accès invité à compléter |
| [`/centre-examens/agenda`](../src/app/centre-examens/agenda/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre du centre |
| [`/centre-examens/comptabilite`](../src/app/centre-examens/comptabilite/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation des événements financiers, écritures à compléter |
| [`/centre-examens/equipements`](../src/app/centre-examens/equipements/page.tsx) | [NativePlan](../android/app/src/main/java/cm/naxa/app/NativePlan.kt) | Partiel · Équipements, création et maintenance selon le rôle. Photos non prises en charge |
| [`/centre-examens/ia`](../src/app/centre-examens/ia/page.tsx) | — | À rapprocher |
| [`/centre-examens/messages`](../src/app/centre-examens/messages/page.tsx) | [NativeCare](../android/app/src/main/java/cm/naxa/app/NativeCare.kt) | Partiel · Lecture des conversations et réponse autorisée, déclaration des incidents. Cycle complet à qualifier |
| [`/centre-examens`](../src/app/centre-examens/page.tsx) | [InventoryPages](../android/app/src/main/java/cm/naxa/app/InventoryPages.kt) | Transitions des rendez-vous |
| [`/centre-examens/personnel`](../src/app/centre-examens/personnel/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre du centre |
| [`/centre-examens/resultats`](../src/app/centre-examens/resultats/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre du centre |
| [`/centre-examens/securite`](../src/app/centre-examens/securite/page.tsx) | [NativeCare](../android/app/src/main/java/cm/naxa/app/NativeCare.kt) | Partiel · Lecture des conversations et réponse autorisée, déclaration des incidents. Cycle complet à qualifier |
| [`/client/examens`](../src/app/client/examens/page.tsx) | [PatientFilePage](../android/app/src/main/java/cm/naxa/app/PatientFilePage.kt) | Consultation depuis le dossier |
| [`/client/historique`](../src/app/client/historique/page.tsx) | [ClientHistoryScreen](../android/app/src/main/java/cm/naxa/app/ClientHistoryScreen.kt) | Historique des achats |
| [`/client/messages`](../src/app/client/messages/page.tsx) | [DeliveryConversation](../android/app/src/main/java/cm/naxa/app/DeliveryConversation.kt) | Échanges liés à une livraison uniquement |
| [`/client/ordonnances`](../src/app/client/ordonnances/page.tsx) | [PatientFilePage](../android/app/src/main/java/cm/naxa/app/PatientFilePage.kt) | Consultation depuis le dossier |
| [`/client`](../src/app/client/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Accueil, raccourcis et navigation |
| [`/client/posologie`](../src/app/client/posologie/page.tsx) | [NativePersonal](../android/app/src/main/java/cm/naxa/app/NativePersonal.kt) | Partiel · Création, modification et suppression des horaires du compte. Rappels sur appareils déjà abonnés, pas de Push Alpha parallèle |
| [`/client/profil/[section]`](../src/app/client/profil/[section]/page.tsx) | [PatientFilePage](../android/app/src/main/java/cm/naxa/app/PatientFilePage.kt) | Modification du nom et du prénom |
| [`/client/profil/adresse`](../src/app/client/profil/adresse/page.tsx) | [PatientFilePage](../android/app/src/main/java/cm/naxa/app/PatientFilePage.kt) | Partiel · Modification de l’adresse par défaut, sans carnet multi-adresses |
| [`/client/profil/apparence`](../src/app/client/profil/apparence/page.tsx) | [NaxaTheme](../android/app/src/main/java/cm/naxa/app/NaxaTheme.kt) | Choix du thème sur cet appareil |
| [`/client/profil/favoris`](../src/app/client/profil/favoris/page.tsx) | [PatientFilePage](../android/app/src/main/java/cm/naxa/app/PatientFilePage.kt) | Consultation depuis le dossier |
| [`/client/profil/langue`](../src/app/client/profil/langue/page.tsx) | — | À rapprocher |
| [`/client/profil`](../src/app/client/profil/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Accès au dossier patient |
| [`/client/profil/paiement`](../src/app/client/profil/paiement/page.tsx) | — | À rapprocher |
| [`/commande/bebe-maman`](../src/app/commande/bebe-maman/page.tsx) | [NativeMarketplace](../android/app/src/main/java/cm/naxa/app/NativeMarketplace.kt) | Partiel · Catalogue authentifié et panier limité à un établissement, réservation selon le propriétaire du stock. Accès invité à compléter |
| [`/commande/nouvelle`](../src/app/commande/nouvelle/page.tsx) | [NativePatientCart](../android/app/src/main/java/cm/naxa/app/NativePatientCart.kt) | Panier et parcours de commande |
| [`/completer-profil`](../src/app/completer-profil/page.tsx) | — | À rapprocher |
| [`/conditions-utilisation`](../src/app/conditions-utilisation/page.tsx) | [NativeAccountFlow](../android/app/src/main/java/cm/naxa/app/NativeAccountFlow.kt) | Lecture depuis le formulaire |
| [`/demo/otp`](../src/app/demo/otp/page.tsx) | — | À rapprocher |
| [`/equipe-support/dossiers/[ticketId]`](../src/app/equipe-support/dossiers/[ticketId]/page.tsx) | — | À rapprocher |
| [`/equipe-support`](../src/app/equipe-support/page.tsx) | — | À rapprocher |
| [`/examens`](../src/app/examens/page.tsx) | [NativeMarketplace](../android/app/src/main/java/cm/naxa/app/NativeMarketplace.kt) | Partiel · Centres, examens et packs, créneaux ouverts et réservation. Vérifier la concurrence et les rôles |
| [`/faq`](../src/app/faq/page.tsx) | [NativeHelp](../android/app/src/main/java/cm/naxa/app/NativeHelp.kt) | Partiel · Centre d’aide et recherche parmi 26 réponses. Vérifier le contenu propre aux professionnels |
| [`/gardes`](../src/app/gardes/page.tsx) | [NativeMarketplace](../android/app/src/main/java/cm/naxa/app/NativeMarketplace.kt) | Partiel · Gardes actives vérifiées depuis moins de 24 h. Source externe non intégrée |
| [`/invitation/livreur`](../src/app/invitation/livreur/page.tsx) | [NativeAccess](../android/app/src/main/java/cm/naxa/app/NativeAccess.kt) | Partiel · Acceptation par lien collé, contrôle de l’origine et relecture de session. Ouverture automatique depuis un courriel non intégrée |
| [`/invitation/personnel-examen`](../src/app/invitation/personnel-examen/page.tsx) | [NativeAccess](../android/app/src/main/java/cm/naxa/app/NativeAccess.kt) | Partiel · Acceptation par lien collé, contrôle de l’origine et relecture de session. Ouverture automatique depuis un courriel non intégrée |
| [`/naxa/cumuls`](../src/app/naxa/cumuls/page.tsx) | — | À rapprocher |
| [`/notifications`](../src/app/notifications/page.tsx) | [NativeNotificationsScreen](../android/app/src/main/java/cm/naxa/app/NativeNotificationsScreen.kt) | Notifications |
| [`/offre/[pharmacieId]/[produitId]`](../src/app/offre/[pharmacieId]/[produitId]/page.tsx) | [NativeReceipt](../android/app/src/main/java/cm/naxa/app/NativeReceipt.kt) | Partiel · Fiche et actualisation de l’offre dans la recherche authentifiée. Liens directs et images à compléter |
| [`/`](../src/app/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Entrée et déclaration locale |
| [`/panier`](../src/app/panier/page.tsx) | [NativePatientCart](../android/app/src/main/java/cm/naxa/app/NativePatientCart.kt) | Panier et parcours de commande |
| [`/parapharmacie`](../src/app/parapharmacie/page.tsx) | [NativeMarketplace](../android/app/src/main/java/cm/naxa/app/NativeMarketplace.kt) | Partiel · Catalogue authentifié et panier limité à un établissement, réservation selon le propriétaire du stock. Accès invité à compléter |
| [`/partenaire/abonnement`](../src/app/partenaire/abonnement/page.tsx) | [NativeAccess](../android/app/src/main/java/cm/naxa/app/NativeAccess.kt) | Partiel · Lecture propriétaire et déclaration selon le contrat. Bloqué par la résolution serveur de l’espace partenaire |
| [`/partenaire/affectations`](../src/app/partenaire/affectations/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Accès partenaire bloqué côté serveur |
| [`/partenaire/catalogue`](../src/app/partenaire/catalogue/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Accès partenaire bloqué côté serveur |
| [`/partenaire/examens`](../src/app/partenaire/examens/page.tsx) | — | À rapprocher |
| [`/partenaire/paiements`](../src/app/partenaire/paiements/page.tsx) | — | À rapprocher |
| [`/partenaire/prestations/convention`](../src/app/partenaire/prestations/convention/page.tsx) | — | À rapprocher |
| [`/partenaire/prestations`](../src/app/partenaire/prestations/page.tsx) | [NativeCare](../android/app/src/main/java/cm/naxa/app/NativeCare.kt) | Partiel · Lecture des offres et demandes, planification et clôture. Publication à compléter |
| [`/partenaire/prestations/parametres`](../src/app/partenaire/prestations/parametres/page.tsx) | — | À rapprocher |
| [`/partenaire/reservations`](../src/app/partenaire/reservations/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Accès partenaire bloqué côté serveur |
| [`/pharmacie/affectations`](../src/app/pharmacie/affectations/page.tsx) | [NativeManagement](../android/app/src/main/java/cm/naxa/app/NativeManagement.kt) | Invitations d’équipe |
| [`/pharmacie/aide`](../src/app/pharmacie/aide/page.tsx) | [NativeHelp](../android/app/src/main/java/cm/naxa/app/NativeHelp.kt) | Partiel · Centre d’aide et recherche parmi 26 réponses. Vérifier le contenu propre aux professionnels |
| [`/pharmacie/assistant`](../src/app/pharmacie/assistant/page.tsx) | — | À rapprocher |
| [`/pharmacie/assurance`](../src/app/pharmacie/assurance/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation des dossiers, événements et conventions. Règles et traitement des dossiers non couverts |
| [`/pharmacie/caisse/[section]`](../src/app/pharmacie/caisse/[section]/page.tsx) | [CashDesk](../android/app/src/main/java/cm/naxa/app/CashDesk.kt) | Session et vente au comptoir |
| [`/pharmacie/caisse/maquette-visuelle`](../src/app/pharmacie/caisse/maquette-visuelle/page.tsx) | — | À rapprocher |
| [`/pharmacie/caisse`](../src/app/pharmacie/caisse/page.tsx) | [CashDesk](../android/app/src/main/java/cm/naxa/app/CashDesk.kt) | Session et vente au comptoir |
| [`/pharmacie/caisse/parcours-ui`](../src/app/pharmacie/caisse/parcours-ui/page.tsx) | — | À rapprocher |
| [`/pharmacie/caisses`](../src/app/pharmacie/caisses/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation par établissement. Actions et privilèges à compléter |
| [`/pharmacie/caisses/privileges`](../src/app/pharmacie/caisses/privileges/page.tsx) | — | À rapprocher |
| [`/pharmacie/commandes`](../src/app/pharmacie/commandes/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/comptabilite/plan`](../src/app/pharmacie/comptabilite/plan/page.tsx) | [NativePlan](../android/app/src/main/java/cm/naxa/app/NativePlan.kt) | Partiel · Comptes, correspondances, journaux et périodes. Création et validations individuelles selon les droits, édition et validation globale restantes |
| [`/pharmacie/comptable/clotures`](../src/app/pharmacie/comptable/clotures/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Lecture des périodes et contrôles. Clôture définitive non raccordée |
| [`/pharmacie/comptable/creances-bordereaux`](../src/app/pharmacie/comptable/creances-bordereaux/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation filtrée avec pagination. Mutations et exports non démontrés |
| [`/pharmacie/comptable/documents`](../src/app/pharmacie/comptable/documents/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation filtrée avec pagination. Mutations et exports non démontrés |
| [`/pharmacie/comptable/journal-audit`](../src/app/pharmacie/comptable/journal-audit/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation filtrée avec pagination. Mutations et exports non démontrés |
| [`/pharmacie/comptable/journal-ventes`](../src/app/pharmacie/comptable/journal-ventes/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/comptable`](../src/app/pharmacie/comptable/page.tsx) | [NativeProfessionalWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeProfessionalWorkspaceScreen.kt) | Partiel · Écrans du poste et registres dédiés. Rapports et cas dégradés à vérifier |
| [`/pharmacie/comptable/profil`](../src/app/pharmacie/comptable/profil/page.tsx) | [NativePersonal](../android/app/src/main/java/cm/naxa/app/NativePersonal.kt) | Partiel · Profil personnel et affectations autorisées, opérations spécifiques au poste à vérifier |
| [`/pharmacie/comptable/rapports-exports`](../src/app/pharmacie/comptable/rapports-exports/page.tsx) | — | À rapprocher |
| [`/pharmacie/comptable/rapprochements`](../src/app/pharmacie/comptable/rapprochements/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/comptable/referentiels`](../src/app/pharmacie/comptable/referentiels/page.tsx) | — | À rapprocher |
| [`/pharmacie/comptable/rejets-relances`](../src/app/pharmacie/comptable/rejets-relances/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation filtrée avec pagination. Mutations et exports non démontrés |
| [`/pharmacie/comptable/service`](../src/app/pharmacie/comptable/service/page.tsx) | [NativeOperations](../android/app/src/main/java/cm/naxa/app/NativeOperations.kt) | Partiel · Historique, début et fin de service filtrés par titulaire et officine |
| [`/pharmacie/gestionnaire-stock/commandes`](../src/app/pharmacie/gestionnaire-stock/commandes/page.tsx) | [InventoryPages](../android/app/src/main/java/cm/naxa/app/InventoryPages.kt) | Préparation |
| [`/pharmacie/gestionnaire-stock/fournisseurs-receptions`](../src/app/pharmacie/gestionnaire-stock/fournisseurs-receptions/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/gestionnaire-stock/historique-rapports`](../src/app/pharmacie/gestionnaire-stock/historique-rapports/page.tsx) | [NativeProfessionalWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeProfessionalWorkspaceScreen.kt) | Partiel · Écrans du poste et registres dédiés. Rapports et cas dégradés à vérifier |
| [`/pharmacie/gestionnaire-stock/inventaires`](../src/app/pharmacie/gestionnaire-stock/inventaires/page.tsx) | [InventoryPages](../android/app/src/main/java/cm/naxa/app/InventoryPages.kt) | Inventaire et comptage |
| [`/pharmacie/gestionnaire-stock/lots-peremptions`](../src/app/pharmacie/gestionnaire-stock/lots-peremptions/page.tsx) | [InventoryPages](../android/app/src/main/java/cm/naxa/app/InventoryPages.kt) | Actions sur les lots |
| [`/pharmacie/gestionnaire-stock`](../src/app/pharmacie/gestionnaire-stock/page.tsx) | [NativeProfessionalWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeProfessionalWorkspaceScreen.kt) | Partiel · Écrans du poste et registres dédiés. Rapports et cas dégradés à vérifier |
| [`/pharmacie/gestionnaire-stock/profil`](../src/app/pharmacie/gestionnaire-stock/profil/page.tsx) | [NativePersonal](../android/app/src/main/java/cm/naxa/app/NativePersonal.kt) | Partiel · Profil personnel et affectations autorisées, opérations spécifiques au poste à vérifier |
| [`/pharmacie/gestionnaire-stock/reservations`](../src/app/pharmacie/gestionnaire-stock/reservations/page.tsx) | [NativeProfessionalWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeProfessionalWorkspaceScreen.kt) | Partiel · Écrans du poste et registres dédiés. Rapports et cas dégradés à vérifier |
| [`/pharmacie/gestionnaire-stock/service`](../src/app/pharmacie/gestionnaire-stock/service/page.tsx) | [NativeOperations](../android/app/src/main/java/cm/naxa/app/NativeOperations.kt) | Partiel · Historique personnel uniquement |
| [`/pharmacie/gestionnaire-stock/stock-logistique`](../src/app/pharmacie/gestionnaire-stock/stock-logistique/page.tsx) | [NativeProfessionalWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeProfessionalWorkspaceScreen.kt) | Partiel · Écrans du poste et registres dédiés. Rapports et cas dégradés à vérifier |
| [`/pharmacie/livreur`](../src/app/pharmacie/livreur/page.tsx) | [NativeCourierWorkspaceScreen](../android/app/src/main/java/cm/naxa/app/NativeCourierWorkspaceScreen.kt) | Missions et livraison |
| [`/pharmacie/livreur/profil`](../src/app/pharmacie/livreur/profil/page.tsx) | [NativePersonal](../android/app/src/main/java/cm/naxa/app/NativePersonal.kt) | Partiel · Profil personnel et affectations autorisées, opérations spécifiques au poste à vérifier |
| [`/pharmacie/messages`](../src/app/pharmacie/messages/page.tsx) | — | À rapprocher |
| [`/pharmacie`](../src/app/pharmacie/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/paiements`](../src/app/pharmacie/paiements/page.tsx) | — | À rapprocher |
| [`/pharmacie/pharmacien/[section]`](../src/app/pharmacie/pharmacien/[section]/page.tsx) | — | À rapprocher |
| [`/pharmacie/pharmacien`](../src/app/pharmacie/pharmacien/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/pharmacien/service`](../src/app/pharmacie/pharmacien/service/page.tsx) | [NativeOperations](../android/app/src/main/java/cm/naxa/app/NativeOperations.kt) | Partiel · Historique, début et fin de service filtrés par titulaire et officine |
| [`/pharmacie/pharmacien/suivi-patients`](../src/app/pharmacie/pharmacien/suivi-patients/page.tsx) | — | À rapprocher |
| [`/pharmacie/pilotage`](../src/app/pharmacie/pilotage/page.tsx) | — | À rapprocher |
| [`/pharmacie/pilotage/rapports`](../src/app/pharmacie/pilotage/rapports/page.tsx) | — | À rapprocher |
| [`/pharmacie/promoteur/aide`](../src/app/pharmacie/promoteur/aide/page.tsx) | [NativeHelp](../android/app/src/main/java/cm/naxa/app/NativeHelp.kt) | Partiel · Centre d’aide et recherche parmi 26 réponses. Vérifier le contenu propre aux professionnels |
| [`/pharmacie/promoteur/comptabilite/droits`](../src/app/pharmacie/promoteur/comptabilite/droits/page.tsx) | — | À rapprocher |
| [`/pharmacie/promoteur/comptabilite`](../src/app/pharmacie/promoteur/comptabilite/page.tsx) | [NativePlan](../android/app/src/main/java/cm/naxa/app/NativePlan.kt) | Partiel · Comptes, correspondances, journaux et périodes. Création et validations individuelles selon les droits, édition et validation globale restantes |
| [`/pharmacie/promoteur/convention`](../src/app/pharmacie/promoteur/convention/page.tsx) | [NativeManagement](../android/app/src/main/java/cm/naxa/app/NativeManagement.kt) | Consultation des conventions |
| [`/pharmacie/promoteur/credits`](../src/app/pharmacie/promoteur/credits/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation par établissement. Actions et privilèges à compléter |
| [`/pharmacie/promoteur/livraisons`](../src/app/pharmacie/promoteur/livraisons/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation par établissement. Actions et privilèges à compléter |
| [`/pharmacie/promoteur`](../src/app/pharmacie/promoteur/page.tsx) | [NativeManagement](../android/app/src/main/java/cm/naxa/app/NativeManagement.kt) | Indicateurs réseau |
| [`/pharmacie/promoteur/paiements`](../src/app/pharmacie/promoteur/paiements/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation par établissement. Actions et privilèges à compléter |
| [`/pharmacie/promoteur/parametres`](../src/app/pharmacie/promoteur/parametres/page.tsx) | — | À rapprocher |
| [`/pharmacie/promoteur/profil`](../src/app/pharmacie/promoteur/profil/page.tsx) | [NativePersonal](../android/app/src/main/java/cm/naxa/app/NativePersonal.kt) | Partiel · Profil personnel et affectations autorisées, opérations spécifiques au poste à vérifier |
| [`/pharmacie/promoteur/reseau`](../src/app/pharmacie/promoteur/reseau/page.tsx) | [NativeManagement](../android/app/src/main/java/cm/naxa/app/NativeManagement.kt) | Indicateurs réseau |
| [`/pharmacie/promoteur/securite`](../src/app/pharmacie/promoteur/securite/page.tsx) | — | À rapprocher |
| [`/pharmacie/promoteur/services`](../src/app/pharmacie/promoteur/services/page.tsx) | — | À rapprocher |
| [`/pharmacie/rappels-lots`](../src/app/pharmacie/rappels-lots/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Partiel · Consultation filtrée avec pagination. Mutations et exports non démontrés |
| [`/pharmacie/responsable/credits`](../src/app/pharmacie/responsable/credits/page.tsx) | [ProfessionalRegister](../android/app/src/main/java/cm/naxa/app/ProfessionalRegister.kt) | Registre métier partagé |
| [`/pharmacie/suspendue`](../src/app/pharmacie/suspendue/page.tsx) | — | À rapprocher |
| [`/pharmacien/validations`](../src/app/pharmacien/validations/page.tsx) | — | À rapprocher |
| [`/politique-confidentialite`](../src/app/politique-confidentialite/page.tsx) | [NativeAccountFlow](../android/app/src/main/java/cm/naxa/app/NativeAccountFlow.kt) | Lecture depuis le formulaire |
| [`/politique-securite`](../src/app/politique-securite/page.tsx) | [NativeHelp](../android/app/src/main/java/cm/naxa/app/NativeHelp.kt) | Partiel · Rubrique de huit entrées adaptée au scanner local, dans le centre d’aide |
| [`/prestations/demande/[id]`](../src/app/prestations/demande/[id]/page.tsx) | [NativeCare](../android/app/src/main/java/cm/naxa/app/NativeCare.kt) | Partiel · Liste, détail et annulation via le profil. Lien direct restant |
| [`/prestations`](../src/app/prestations/page.tsx) | [NativeMarketplace](../android/app/src/main/java/cm/naxa/app/NativeMarketplace.kt) | Partiel · Catalogue, demande avec adresse et téléphone. Partage GPS facultatif non raccordé |
| [`/produit/[id]`](../src/app/produit/[id]/page.tsx) | [NativeReceipt](../android/app/src/main/java/cm/naxa/app/NativeReceipt.kt) | Partiel · Fiche et actualisation de l’offre dans la recherche authentifiée. Liens directs et images à compléter |
| [`/promoteur/paiements/[id]/recu`](../src/app/promoteur/paiements/[id]/recu/page.tsx) | — | À rapprocher |
| [`/promoteur/paiements`](../src/app/promoteur/paiements/page.tsx) | — | À rapprocher |
| [`/recherche`](../src/app/recherche/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Recherche au catalogue |
| [`/reservation/[id]`](../src/app/reservation/[id]/page.tsx) | [NativePatientOrderActions](../android/app/src/main/java/cm/naxa/app/NativePatientOrderActions.kt) | Actions depuis la commande |
| [`/reservation/[id]/recu`](../src/app/reservation/[id]/recu/page.tsx) | [NativeReceipt](../android/app/src/main/java/cm/naxa/app/NativeReceipt.kt) | Partiel · Ticket de caisse contrôlé, assurance, QR et code manuel. Impression et export à compléter |
| [`/resultats`](../src/app/resultats/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Recherche au catalogue |
| [`/scanner`](../src/app/scanner/page.tsx) | [NaxaOpticalCapture](../android/app/src/main/java/cm/naxa/app/NaxaOpticalCapture.kt) | Capture et recherche |
| [`/suivi`](../src/app/suivi/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Mesures Bluetooth |
| [`/suivi/professionnel/demande`](../src/app/suivi/professionnel/demande/page.tsx) | — | À rapprocher |
| [`/suivi/professionnel/disponibilites`](../src/app/suivi/professionnel/disponibilites/page.tsx) | — | À rapprocher |
| [`/suivi/professionnel`](../src/app/suivi/professionnel/page.tsx) | — | À rapprocher |
| [`/suivi/professionnel/patients`](../src/app/suivi/professionnel/patients/page.tsx) | — | À rapprocher |
| [`/univers-reservation/[id]`](../src/app/univers-reservation/[id]/page.tsx) | [PartnerPayment](../android/app/src/main/java/cm/naxa/app/PartnerPayment.kt) | Partiel · Reçu, annulation sous conditions, choix du canal et déclaration manuelle. Rapprochement réel non testé |
| [`/verification-age`](../src/app/verification-age/page.tsx) | [MainActivity](../android/app/src/main/java/cm/naxa/app/MainActivity.kt) | Entrée et déclaration locale |
