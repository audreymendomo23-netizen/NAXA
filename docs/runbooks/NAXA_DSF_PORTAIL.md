# NAXA+ Android · Dépôt DSF sur le portail et suivi de l’accusé

## État de clôture du parcours manuel — 17 décembre 2026

- **Qualification technique sur le candidat `0c9a0f135300d` : 3/3.** [Application Android](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50095484614/job/154452937231), [classeur et contrats](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50095484614/job/154452937346), [recette fonctionnelle](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/50095484614/job/154452936640), avec preuves distinctes Normal et SMT sur des dossiers synthétiques. Ce n'est ni une preuve de dépôt, ni une qualification de la production.
- **Lien officiel vérifié en lecture seule.** Le lien DSF du site de la DGI ouvre la page de connexion, pas directement un dossier ni le bouton Soumettre. Le [guide DGI de transmission](https://www.impots.cm/fr/document/guide-de-soumission-de-la-dsf-en-ligne) distingue l'import Excel, le contrôle des pages et annexes, puis la soumission. Les [liens publics vers les formats Normal et SMT](https://www.impots.cm/fr/actualites/formats-de-la-dsf-en-ligne) portent encore des noms datés du 09/03/2021 ; cela ne confirme pas le fichier proposé dans l'espace authentifié pour l'exercice visé.
- **Critère de clôture côté métier sans dépôt réel.** Pour chaque régime visé, consigner l’exercice et comparer le fichier vierge récupéré depuis le portail authentifié au modèle utilisé dans NAXA+ (référence, feuilles, champs et formules). Sur un dossier de test, vérifier que le fichier exporté se rouvre, conserve les valeurs choisies et les annexes attendues, puis que le bouton ouvre le portail officiel. Si les modèles diffèrent, ne pas déclarer l’export compatible : reprendre les valeurs contrôlées dans le modèle de l’exercice et vérifier avant dépôt.
- **Hors périmètre de cette clôture :** télétransmission automatique et clic final sur Soumettre. Aucun compte DGI utilisé, aucun dossier ni paiement fiscal créé, aucune modification de production.

## Avant de déposer

1. Ouvrir le service DSF sur [le site de la DGI](https://www.impots.cm/fr) ou depuis le bouton Android [Consulter mes déclarations DGI](https://teledeclaration-dgi.cm/?d=DSF). Vérifier le domaine et utiliser son propre compte. Le lien Android ne contient ni NIU, ni jeton, ni dossier.
2. Contrôler l’officine, l’exercice et le régime. Consulter les déclarations existantes avant toute création, notamment après une interruption. En cas d’incertitude, vérifier directement avec la DGI avant de recommencer.
3. Récupérer le modèle proposé pour l’exercice sur le portail. Ne pas présumer l’acceptation des classeurs du 09/03/2021 intégrés dans l’application. Si le modèle diffère, reprendre les valeurs contrôlées dans le modèle en vigueur et refaire la vérification. Ne pas forcer l’acceptation en changeant simplement le nom.
4. Recalculer et fermer le fichier. Conserver le nom exact du modèle fourni par le portail. Android peut ajouter un suffixe en cas de doublon. Vérifier le nom du fichier enregistré et les pièces complémentaires exigées. Les 61 et 17 feuilles relues dans NAXA+ ne remplacent pas les justificatifs demandés sur le portail.

## Dépôt et contrôle

Le comptable habilité vérifie les données reprises et les soldes sur le portail avant de décider de la soumission. L’ouverture du navigateur, le téléversement d’un fichier et la relecture interne ne prouvent aucun dépôt. En cas de doute sur la réponse du portail, ne pas renvoyer automatiquement le dossier.

Après confirmation par la DGI, conserver l’accusé et la déclaration définitive. Dans NAXA+, ouvrir le classeur correspondant, puis **Dépôt sur le portail DGI et suivi**. Vérifier l’identité du dossier avant de choisir le PDF de l’accusé. L’application compare une empreinte SHA-256 calculée localement. Un fichier identique ne prouve ni son origine ni sa conformité. La vérification du préfixe PDF et de la limite de 12 Mo ne valide pas le contenu. Le document reste à conserver séparément.

Seul le comptable disposant des droits d’écriture peut enregistrer une empreinte. Le promoteur autorisé peut consulter le suivi et comparer un PDF. Une correction ajoute une révision. Une version concurrente différente impose une actualisation. Le registre NAXA+ ne donne aucun statut officiel et ne communique pas avec la DGI.

## Demande technique à adresser au support DGI

Objet proposé · Spécifications API DSF Normal et SMT — soumission définitive et accusé

Bonjour,

Nous intégrons le parcours DSF à un logiciel de gestion d’officine. Le guide de la DGI distingue la soumission définitive des opérations de création et de mise à jour des pages. Pourriez-vous nous communiquer la documentation en vigueur pour les exercices concernés, notamment les éléments suivants ?

- L’adresse HTTPS et la méthode de soumission, les paramètres, le corps, les droits et les prérequis par régime.
- Les identifiants de déclaration et de dépôt, un exemple anonymisé de réponse définitive, les statuts intermédiaires et les erreurs.
- La consultation d’un dépôt après une interruption, le traitement des doublons et la récupération de l’accusé.
- L’environnement de qualification sans effet fiscal et les versions des modèles Normal et SMT admises pour chaque exercice.

Merci de nous indiquer la procédure officielle pour qualifier cette intégration.

## Sources et limites

- [Guide DGI, sections 7, 9, 18 et 22](https://impots.cm/sites/default/files/documents/GUIDE%20UTILISATEUR%20DSF%202025%20DU%2003-03-2025.pdf). Section 7 pour la distinction entre pages et soumission, sections 9 et 22 pour Excel, section 18 pour l’accusé.
- [Assistance téléphonique DGI](https://impots.cm/fr/assistance) au 8200. Cette demande est préparée, aucun message externe envoyé.
- La télétransmission directe reste non qualifiée. Aucune tentative de dépôt réel ne doit servir de test.
