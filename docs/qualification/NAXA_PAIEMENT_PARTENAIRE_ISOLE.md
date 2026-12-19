# NAXA+ — qualification isolée : autorisation de paiement partenaire

Ce dossier et le script SQL associé ne sont ni une migration ni une route publique. Ils nécessitent
le pilote Livraison (garde de compte active, vérifié et majeur), le contrat existant des réservations
partenaires et le service canonique de rapprochement Orange Money/MTN MoMo.

- Le marchand habilité (propriétaire ou gestionnaire actif de ce partenaire, non payeur du dossier)
  dispose de cinq minutes. Le code est attribué à sa décision et la fenêtre de paiement dure dix
  minutes. Une autorisation suivante garde le même ticket, mais la destination n'est figée que pour
  la fenêtre correspondante. Une annulation garde le ticket consultable sans autre déclaration.
- Source du montant : réservation partenaire confirmée/prête. Un montant divergent ou un paiement
  en dehors de la fenêtre va en vérification, sans émettre d'ordre de paiement ni de reçu.
- Une déclaration ou une réclamation signalant un débit empêche de rouvrir le paiement. Après ouverture d’une fenêtre, le payeur doit en plus attester explicitement qu’il n’a pas été débité avant annulation ou réautorisation ; un doute doit être traité en réclamation. Il n'y a
  aucun remboursement automatique. Le reçu n'est lu qu'après la confirmation canonique exacte
  du même dossier, de la même intention et de la même référence ; ceci ne signifie pas une remise.
- Le test charge le SQL canonique, sur un PostgreSQL jetable, puis simule deux SMS distincts.
  Le crédit envoyé dans le test est fictif. Il ne prouve ni un webhook opérateur ni un paiement réel.

## Conditions avant activation

Le futur raccord Web doit obligatoirement faire passer le choix du canal, toute déclaration, le
changement de méthode et l'annulation par cette autorisation pour les dossiers enrôlés. Sinon les
anciennes routes, leurs fenêtres propres et les appels directs côté service pourraient contourner
la limite ; il ne faut pas exposer ce pilote en parallèle de l'ancien parcours. Doivent également
être qualifiés : justificatif SMS traité par le parseur canonique (jamais un simple booléen client),
accès du payeur authentifié et contrôle d'origine côté API, et unicité transversale des références
entre paiement partenaire, livraison, abonnements et caisse. Le registre du pilote n'est unique
que pour ce périmètre ; les anciennes réservations et leurs reçus ne sont ni déplacés ni modifiés.
Le reçu d'un rapprochement doit être refusé si la ligne canonique et le statut du dossier
divergent (ex. ordre d'arrivée des preuves non qualifié). Aucun invité ni espèces n'est ajouté.
