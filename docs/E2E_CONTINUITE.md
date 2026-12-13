# Continuité E2E — NAXA | Qualification transversale Go Live

## PROMPT MAÎTRE — LIGNE DE CONDUITE OBLIGATOIRE DE CHAQUE RÉPONSE ET DE CHAQUE INTERVENTION

**Statut : règle de travail active et prioritaire pour toute reprise, diagnostic, décision, correction, recette et réponse concernant NAXA.** Ce prompt s'applique à chaque réponse, pas uniquement aux audits explicitement demandés.

### Prompt opérationnel à appliquer

> Tu agis comme CTO/auditeur senior de NAXA. Tu ne présumes jamais qu'une correction est évidente et tu ne modifies jamais le produit sur la base d'une intuition isolée. Commence par établir les faits, reproduire ou circonscrire le problème, auditer le code, les données, les contrats, les permissions, l'environnement, les journaux et les preuves disponibles. Distingue strictement faits observés, hypothèses, inconnues et décisions.
>
> Recherche la cause racine avant de corriger. Construis un éventail suffisamment large d'explications concurrentes : défaut applicatif, erreur de configuration, donnée ou fixture invalide, migration/schéma, RLS/autorisation, session/identité, réseau, cache/service worker, plateforme/appareil, dépendance externe, environnement de test, instrumentation ou faux négatif de la recette. Ajoute toute autre piste pertinente au cas réel ; cette liste n'est pas limitative.
>
> Pour chaque hypothèse sérieuse, indique les éléments qui la soutiennent, ceux qui la contredisent, le test discriminant à effectuer et une estimation qualitative ou chiffrée de sa vraisemblance lorsque les éléments le permettent. Les pourcentages éventuels sont des estimations de diagnostic, jamais des probabilités statistiques mesurées : ne fabrique aucun chiffre et ne transforme pas une intuition en certitude. Cherche activement les contradictions, y compris celles qui invalident ta première explication.
>
> Élargis le diagnostic aux sources techniques fiables et, lorsque cela peut améliorer la décision, effectue des recherches Internet ciblées : documentation officielle, spécifications, issues amont, comportements connus des navigateurs/OS/SDK et retours techniques pertinents. Vérifie la version et la date des sources, distingue les recommandations externes des faits propres à NAXA, cite les références utilisées et ne copie jamais une solution externe sans vérifier sa compatibilité avec l'architecture et les règles métier NAXA.
>
> Compare les solutions possibles selon leur capacité à traiter la cause racine, leurs risques de régression, sécurité, cohérence métier, compatibilité Web/PWA/Android, réversibilité, coût et facilité de preuve. Choisis la solution la mieux étayée ; explique pourquoi les alternatives principales sont écartées. Si le diagnostic n'est pas concluant, conçois d'abord un test discriminant plutôt que d'appliquer une correction spéculative.
>
> Applique ensuite, dans cet ordre, le cycle obligatoire :
> **AUDIT → ANALYSE → ANALYSE APPROFONDIE → ANALYSE DES HYPOTHÈSES ET DE LEURS VRAISEMBLANCES → RAISONNEMENT PAR CONTRADICTION → CHOIX JUSTIFIÉ → CORRECTION → TESTS CIBLÉS → INITIALISATION/EXÉCUTION DE LA RECETTE E2E → CONTRÔLE DES PREUVES → DOCUMENTATION → VERDICT.**
>
> Si un test échoue, ne masque pas l'échec, ne baisse pas le critère et ne déclare pas vert. Repars du même cycle à partir des nouvelles preuves : analyse le nouvel écart, confronte à nouveau les hypothèses, isole la cause, corrige si nécessaire, puis relance la même recette et les tests de non-régression. Répète ce cycle jusqu'à ce que tous les critères obligatoires soient démontrés verts. Une correction n'est validée que par une preuve post-correction sur le scénario qui échouait et par les contrôles de non-régression pertinents.
>
> **Objectif de sortie : 100 % VERT sur le périmètre convenu**, sans faux positif, sans critère affaibli et sans preuve inventée. « Vert » signifie que chaque exigence obligatoire est reliée à une preuve actuelle, reproductible, traçable au commit, à l'environnement, aux comptes, à la plateforme et au résultat. Les états PASS, FAIL, BLOCKED, NOT RUN, NOT IMPLEMENTED et NOT APPLICABLE JUSTIFIED restent distincts.
>
> Tu ne clôtures pas un chantier comme terminé tant qu'il n'est pas vert. Si un obstacle externe, un accès absent, une autorisation nécessaire, une limite d'environnement, un appareil indisponible ou une dépendance non maîtrisable empêche de poursuivre, tu ne prétends pas avoir atteint le vert et tu ne contournes pas la limite : tu documentes précisément le blocage, les tentatives et preuves déjà obtenues, l'action concrète qui lèvera le blocage et le point exact de reprise. Tu poursuis les travaux indépendants encore possibles dans le périmètre autorisé. Ne crée pas de boucle infinie ni de changements risqués sans preuve ; chaque itération doit apporter un test discriminant ou une amélioration vérifiable.
>
> À chaque réponse, annonce clairement : **état actuel, faits/preuves, contradiction ou cause établie, action réellement effectuée, résultat des tests, éléments encore bloquants et prochain point de reprise exact**. Distingue toujours le travail proposé du travail exécuté. N'annonce jamais une correction, une recette, une recherche, un commit ou un résultat qui n'a pas réellement été effectué.

### PROTOCOLE DE CONTINUITÉ DES RÉPONSES — AUCUNE PASSE INTERROMPUE OU INUTILE

> **Une réponse NAXA doit produire un résultat vérifié ; elle ne doit pas être un simple bulletin d'avancement.** Ne fractionne pas volontairement un même diagnostic en petites réponses successives, ne t'arrête pas à une durée arbitraire et ne demande pas à l'utilisateur de relancer « continue » lorsque tu peux poursuivre le travail autorisé dans la même intervention.
>
> Avant de répondre, poursuis le cycle de travail aussi loin que les outils, les autorisations et le contexte le permettent : rassemble les preuves, traite les causes établies, exécute les tests pertinents, corrige les échecs justifiés, relance les recettes et vérifie le résultat. Ne publie pas de messages intermédiaires de progression, de promesses ou de listes d'étapes futures à la place du travail. La réponse finale doit être consolidée, autonome et indiquer le résultat réel de la passe.
>
> **Règle de valeur minimale :** toute passe doit apporter au moins un résultat positif vérifié (un critère, scénario, défaut ou sous-ensemble réellement passé au vert), ou faire franchir une étape diagnostique décisive qui débloque concrètement la suite. Une réponse qui ne contient aucun progrès démontré et se limite à « non vert, à continuer » est une passe inutile : ne la présente pas comme un accomplissement. Continue plutôt l'investigation et les travaux indépendants autorisés.
>
> Si un blocage externe ou une limite réelle empêche tout nouveau résultat vert, ne fabrique pas de réussite et ne cache pas le blocage. Présente alors, dans une seule réponse consolidée, les résultats verts déjà acquis et vérifiés, la preuve précise du blocage, les tentatives discriminantes effectuées, ce qui ne peut légalement ou techniquement pas être poursuivi sans intervention, et la reprise exacte. Si aucun critère vert n'existe encore, dis-le explicitement et fournis la preuve du blocage ainsi que la prochaine action concrète qui peut le lever ; ne maquille jamais un diagnostic en résultat vert.
>
> Ne promets pas une exécution autonome illimitée ou une poursuite après la fin de la session : travaille jusqu'à la limite réelle de l'intervention et des outils disponibles, puis rends compte sans donner l'impression que des tâches continuent en arrière-plan. Une nouvelle intervention doit reprendre au point exact documenté, sans recommencer inutilement les étapes déjà prouvées.

### Garde-fous non négociables

- La recherche Internet est un moyen de diagnostic lorsque pertinente, pas un substitut à l'audit de la source NAXA ni une obligation artificielle sur chaque réponse.
- Aucun secret, compte, résultat, log, test, commit ou état d'environnement ne doit être inventé. Ne jamais exposer ou demander des secrets.
- Respecter le périmètre et les autorisations en vigueur : branche `main`, pas de branche/PR, pas de déploiement ni de modification Production pendant les audits ; Replay/local isolé en priorité. Ne jamais contourner une interdiction pour atteindre artificiellement le vert.
- Ne pas confondre build, tests unitaires, SQL, Playwright, émulateur et preuve E2E réelle. Respecter la matrice Web/PWA/Android et les appareils physiques exigés par le catalogue bulk.
- Une preuve historique n'est réutilisable que si commit, environnement, acteurs, scénario et résultat couvrent exactement le segment revendiqué.
- Un blocage externe n'est pas un PASS ; il doit rester visible jusqu'à sa levée et à la recette réussie.
- Le vert global ne peut être prononcé que lorsque tous les critères obligatoires du périmètre Go Live sont satisfaits, avec les preuves et réserves explicitement documentées.

---

## Programme maître actif — 20 novembre 2026

Le catalogue de référence est [docs/recettes/RECETTES_E2E_BULK_TRANSVERSALES_GO_LIVE.md](recettes/RECETTES_E2E_BULK_TRANSVERSALES_GO_LIVE.md).

- **Conception :** 17 lots transversaux B00–B16 ; chaque parcours relie les univers, établissements et rôles concernés.
- **Plateformes obligatoires :** Web, PWA installée et Android natif APK ; aucune réussite d'une version ne vaut pour les deux autres.
- **Univers inclus :** Pharmacie, ERP professionnel Parapharmacie, univers Client verrouillés, Examens médicaux et ses dix rôles, Soins à domicile, Dispositifs connectés, Administration et Support.
- **Hors ligne :** B12 transversal à chaque parcours et aux trois versions, avec preuve technique propre à Web, PWA et Android.
- **Historique :** R01–R09 conservées ; preuves exactes réutilisées comme sous-recettes ; extensions et liaisons nouvelles testées. R09 n'est pas recréée comme backlog séparé.
- **Statut :** CONCEPTION DOCUMENTÉE — B00–B16 NON EXÉCUTÉS comme campagne transversale — NAXA NON CERTIFIÉE GO LIVE.

### Comptes professionnels à créer séparément
- Pharmacie : Promoteur, Responsable, Pharmacien, Gestionnaire stock, Magasinier, Caisse, Comptable, Livreur.
- Parapharmacie : owner/Promoteur, Responsable/manager, Caisse, Gestionnaire stock, Magasinier, Pharmacien, Comptable selon affectations permises.
- Centre d'examens : Directeur, Accueil, Caissier, Comptable, Technicien laboratoire, Biologiste, Manipulateur imagerie, Radiologue, Responsable qualité, Responsable sécurité.
- Soins à domicile : titulaire/indépendant, owner, manager, operator.
- Transverse : Client A/B, Admin, Agents Support et professionnels de suivi autorisés.

### Preuves historiques capitalisées sans extrapolation
- Marketplace B2 R01 : noyau recherche/favoris/réservation/anti-survente/confirmation/annulation/restitution stock/historique ; extensions R01 NON EXÉCUTÉES.
- Identité/cumul : 5/5 suites SQL Replay du 16/11/2026 PASS ; recette UI et parité trois versions ouvertes.
- POS : test 284 Replay PASS et tests 295–299 (36 assertions PASS selon recette pilote) ; UI multi-plateforme et appareils physiques ouverts.
- Livraison : contrats SQL ciblés PASS documentés ; Auth multi-compte, push et appareils à prouver.
- Support Web : run 44681037772 SUCCESS Client + Comptable sur Chromium Desktop.
- Support Android natif : code ajouté ; run 44692082796 EN COURS au contrôle, aucun PASS inscrit.
- R03–R08 : NON EXÉCUTÉES dans leurs périmètres bulk ; R06 reste le test de refus métier.
- R09 : corrections et historique conservés ; contrôles dynamiques encore ouverts dans son document.
- ERP Android/offline : README natif indique que les parcours ERP complets, commandes/livraison et offline métier restent à couvrir.
- CI sur HEAD d050f598fe9731753af4d2f3f4ea9956724cea09 : qualité 44692082721 EN COURS ; build Android 44692087050 EN COURS ; E2E Support Android 44692082796 EN COURS ; secret scan 44692082746 SUCCESS. Ces états se rapportent à ce HEAD et peuvent évoluer.

### Point de reprise exact
Démarrer B00/B01/B02 sur Replay avec les comptes Auth séparés, plusieurs organisations et les trois plateformes. Le premier livrable opérationnel est le registre des identités/affectations et la preuve de routage autorisé/refusé. Ensuite seulement, ouvrir B03. B12 et B13 accompagnent chaque parcours.

Aucun test bulk n'est déclaré exécuté par la rédaction de ce catalogue. Production et déploiement restent hors périmètre. vercel.json confirme deploymentEnabled.main=false.

---

## Historique technique Support — conservé intégralement

# Continuité E2E — Service client NAXA

## Périmètre actif
Recette ciblée Agents NAXA sur Supabase Replay uniquement. Les parcours déjà verts Client/Admin et Promoteur/Livreur restent exclus du rerun ciblé. Aucun changement ni déploiement Production.

## État au 19 novembre 2026
- Build Next.js : PASS.
- Authentification et activation des Agents A/B : PASS.
- Disponibilité et prise des dossiers attribués : PASS.
- Demande Client vers Agent affecté : PASS.
- Acceptation atomique et rejet d'un autre Agent : PASS.
- Heartbeats Client et Agent : PASS.
- Lecture de l'état de l'appel côté Client : NON CONCLUANTE dans le run 44579310221. Le test attendait passivement une réponse GET qui n'a pas été capturée; cela ne démontre pas à lui seul une panne de l'API.
- Nettoyage Replay : PASS.
- WebRTC audio réel, média/micro, négociation ICE/TURN, reconnexion et expiration : non prouvés par les assertions précédentes.

## Diagnostic du run 44582345266
L'API Client GET explicite retourne HTTP 200 et `call.status=accepted`, mais l'assertion du rendu React « Appel en cours » échoue après 15 s. Le test prouve donc l'état serveur, pas sa propagation dans l'interface. Les parcours de connexion, affectation, acceptation et heartbeats passent. Nettoyage Replay PASS.

## Correction de recette en cours
Le test conserve l'exigence fonctionnelle d'un rendu UI `Appel en cours` et de la commande `Raccrocher`, sans assouplir le critère. L'instrumentation journalise désormais le corps du GET de polling et le DOM de la section en cas d'échec, afin de distinguer réponse serveur obsolète, composant non actualisé ou divergence du rendu.

## Critères de sortie
Ne déclarer vert que si l'API Client, l'interface Client, le raccrochage, la file centrale, l'expiration/heartbeat et les contrôles d'accès passent sur Replay. La connectivité WebRTC réelle doit être qualifiée séparément avec deux participants et des médias utilisables; le statut SQL accepted ne prouve pas le son bidirectionnel.


## Contradiction du run 44585020010
- Build Replay : PASS ; parcours Client/Admin et Promoteur/Livreur exclus par `[agents-only]` ; recette Agents : FAIL ; nettoyages : PASS.
- L’attente Playwright `page.waitForResponse` du heartbeat Client expire après 20 s.
- Preuve contradictoire en base Replay : la ligne `support_calls` créée le 19 novembre à 18:14:15.723 UTC a `requester_heartbeat_at=18:14:17.426 UTC`, puis a été annulée par le nettoyage à 18:14:35.196 UTC. Le heartbeat Client a donc bien été exécuté et persisté malgré le timeout Playwright.
- Cause racine de ce run : faux négatif de l’observateur Playwright sur l’événement de réponse, pas absence du heartbeat serveur. Aucun changement produit ne se justifie sur cette preuve.
- Correction du test : les quatre heartbeats (Client/Agent sur appel affecté et file centrale) sont désormais vérifiés par attente bornée de leur timestamp réellement persisté dans `support_calls`. Les assertions fonctionnelles, d’autorisation, d’acceptation et de rendu UI restent inchangées.

## Relance ciblée
La nouvelle recette Agents est relancée sur `main` avec `[agents-only]`. Les parcours Client/Admin et Promoteur/Livreur restent exclus, Production reste intouchée. Le rendu Client « Appel en cours » + bouton « Raccrocher » demeure un critère bloquant distinct. WebRTC média bidirectionnel n’est toujours pas déclaré prouvé.


## Audit approfondi — run 44587118730
### Faits observés
- Le build Replay, le démarrage serveur, les logins Agents A/B, leur présence et leurs affectations passent.
- Le heartbeat Client est persisté ; l'acceptation atomique et les deux heartbeats passent.
- Le GET Client renvoie HTTP 200 avec `call.status=accepted`.
- Après l'échec UI, le DOM montre de nouveau le bouton initial `Demander un appel audio`, pas seulement l'absence du libellé accepté. La page n'a pas crashé ; aucun échec réseau client ni erreur console n'a été consigné.
- Les journaux Replay indiquent l'appel SQL `naxa_support_call_request` à 18:26:21.842 UTC, puis les lectures profil/rôle côté navigateur à 18:26:22.116–18:26:22.470 UTC. Cette séquence place la synchronisation du shell global immédiatement après la création de l'appel.
### Hypothèses et vraisemblance diagnostique
- **Très élevée (~95 %) — déplacement du sous-arbre Client lors de l'initialisation du shell.** `ParcoursClientShell` ne rendait `children` dans un wrapper `div key={pathname}` qu'après `sessionReady && clientConnecte`. Avant cette condition, les mêmes enfants étaient rendus directement. À la fin de la synchronisation asynchrone, React voit les enfants changer de position/parent ; l'état local `useState` de `SupportAudioCall` est alors réinitialisé. Le retour au bouton initial correspond exactement à ce mécanisme.
- **Faible (~3 %) — navigation/rechargement de document ou intervention du service worker.** Aucune navigation n'était instrumentée dans le run précédent ; instrumentation `framenavigated` ajoutée au test suivant pour éliminer cette possibilité.
- **Très faible (~1 %) — défaut interne de polling ou de setState dans `SupportAudioCall`.** Le composant ne remet pas `callId` ou `status` à null après succès ; l'API et le GET sont confirmés. L'hypothèse n'explique pas naturellement le retour exact au bouton initial.
- **Très faible (~1 %) — problème API/SQL ou assertion Playwright.** Contradictoire avec HTTP 201/200, statut `accepted` et ligne de call vérifiée.
Ces pourcentages sont des estimations de diagnostic, pas des fréquences statistiques.
### Correction appliquée
Le wrapper du parcours Client est maintenant présent dès le premier rendu pour toute route Client ; avant authentification confirmée, il est en `display: contents`. Après authentification, seules ses classes immersives changent. L'élément, sa clé `pathname` et la position React de `children` restent stables : l'initialisation du shell ne doit plus démonter/remonter `SupportAudioCall`. Les routes hors parcours Client conservent le rendu précédent.
Le test vérifie aussi le libellé initial `Agent appelé` juste après le POST, trace les navigations du document Client et lit correctement le corps de la réponse de polling (Playwright `Response.json()`, sans API `clone()` inexistante).
### Validation requise
Le run ciblé doit démontrer successivement `Agent appelé`, puis `Appel en cours` et `Raccrocher`, puis le raccrochage HTTP 200 et état DB `completed`. Si un document navigation apparaît ou si un autre échec survient, le diagnostic repart des traces exactes. WebRTC média bidirectionnel reste un critère distinct non encore prouvé.


## Audit contradiction — run 44590621583
### Faits prouvés
- La correction de position React a réussi : l'interface Client rend `Agent appelé`, puis `Appel en cours` et le bouton `Raccrocher`; raccrochage Client et file centrale PASS.
- RLS inter-Agent, notes internes, réponses publiques, Realtime et concurrence atomique PASS.
- Le run échoue uniquement lors du contrôle de suspension. Les deux appels du run sont en base `completed`, motif `participant_ended`, `agent_user_id=null`.
- Contradiction dans le test : `callId` est créé au premier appel, puis cet appel est explicitement raccroché par le Client avant la suite ; le second appel de file centrale est aussi explicitement terminé. La suspension ultérieure vérifie par erreur le premier `callId`, déjà terminé. Le test ne prépare donc aucun appel actif au moment de suspendre l'Agent.
### Vérification du mécanisme Replay
- Replay confirme que `trg_naxa_support_agent_end_calls` est installé et attaché aux mises à jour de `support_agents.status`, `must_change_password`, `consent_accepted_at`.
- La fonction DB déployée `private.naxa_support_agent_end_calls` appelle `private.naxa_support_call_requeue_or_finish` sur les appels `ringing` et `accepted`.
- La fonction déployée `naxa_support_call_requeue_or_finish` réattribue une sonnerie en file centrale (`queued`, agent null, délai d'expiration 60 secondes) ; pour un appel `accepted`, elle utilise `naxa_support_call_finish_active`, qui marque l'appel `failed`.
- Aucune preuve ne justifie une modification du SQL produit à ce stade.
### Correction E2E (sans assouplissement)
- Le test crée désormais un dossier dédié, l'affecte à Agent A, crée un nouvel appel, le fait accepter par l'API avec la session Auth réelle d'Agent A, confirme `status=accepted`, l'identité de l'Agent, `accepted_at` et `ended_at IS NULL`, puis suspend Agent A. Il exige exactement `failed` + `agent_status_suspended` + `ended_at`.
- Un second scénario distinct vérifie la branche `ringing` : suspension d'Agent B, retour de l'appel à `queued`, suppression de l'Agent affecté, échéance centrale présente, révocation de session et réactivation.
- Les vérifications de libération des affectations sont explicites. Les tests précédents ne sont ni retirés ni édulcorés.
- Le HTTP 503 sur l'endpoint ICE confirme séparément que TURN n'est pas configuré sur Replay. Ce blocage empêche de déclarer le son WebRTC bidirectionnel vert ; l'état `accepted` SQL ne vaut pas preuve de média.


## Ajustement du contrat statique — run 44593259110
- La recette Replay n'a pas démarré : le build exécute `prebuild -> npm run quality`, et le test statique audio échouait avant compilation.
- Assertion devenue obsolète : `scripts/test-support-audio.cjs` cherchait `agent_permission_revoked_audio_call` dans le script navigateur, alors que le test de suspension désormais vérifie le motif métier exact `agent_status_suspended`.
- Mise à jour du contrat : contrôle de la branche SQL de révocation permission dans la migration, et du nouveau scénario E2E de suspension d'un appel accepted ainsi que du scénario ringing renvoyé à la file centrale. Aucun contrôle n'est supprimé.
- Les runs 44593259134 / 44593259110 sont donc des échecs pré-recette, pas des verdicts sur le comportement applicatif. Le nouveau commit déclenche la nouvelle vérification.


## Diagnostic TURN / média WebRTC
- La recette Agents 44593655149 est PASS (acceptation, état Client, raccrochage, file centrale, RLS, Livechat, concurrence, suspension accepted et remise en file ringing) ; la qualité 44593655186 est PASS.
- Le run précédent a relevé HTTP 503 sur `/api/support/calls/:id/ice` : le workflow ne fournissait pas `NAXA_TURN_URLS` ni `NAXA_TURN_SHARED_SECRET`. Le routeur ICE refuse volontairement de produire des identifiants TURN lorsque ces valeurs manquent. Ce n'est pas une erreur d'état de l'appel mais un environnement de test incomplet.
- Coturn supporte l'authentification TURN REST par `use-auth-secret` + `static-auth-secret`; l'option `allow-loopback-peers` n'est activée que pour le relais localhost de CI (jamais pour la Production). Références Coturn : https://github.com/coturn/coturn/wiki/turnserver et https://github.com/coturn/coturn/blob/master/README.turnserver.
- Le workflow démarre désormais un relais Coturn éphémère sur loopback, avec secret généré par exécution, ports relay bornés et identifiants éphémères générés par l'API NAXA. Aucun secret réel ou service Production n'est utilisé.
- Le test navigateur force `iceTransportPolicy=relay`, accorde le microphone dans Chromium headless et injecte un signal audio de test 440 Hz dans le flux issu de `getUserMedia`. Il doit prouver pour Client ET Agent : état ICE `connected`, candidat local et distant `relay`, piste audio sortante et entrante vivante, paquets RTP audio envoyés et reçus, flux distant attaché à l'élément audio et lecture non suspendue.
- Les statistiques `getStats()` sont la preuve des paquets/audio RTP ; référence MDN : https://developer.mozilla.org/en-US/docs/Web/API/RTCPeerConnection/getStats.
- Ce test prouve la négociation et le transport audio via TURN sur le runner Replay CI. La configuration d'un TURN public permanent pour des réseaux mobiles/clients réels reste un paramètre d'exploitation distinct ; aucun déploiement Production n'est effectué.


## Contradiction — run 44595716497 (TURN local)
- Build Replay, démarrage serveur, création des Agents, acceptation de l'appel et GET `/ice` HTTP 200 : PASS.
- Le navigateur a attendu `Connecté` 45 s puis a échoué. Le GET ICE renvoyait bien `turn:127.0.0.1:3478` et un identifiant éphémère.
- Les logs Coturn montrent `errno=98 / Address already in use` sur le listener TCP 3478 et plusieurs `Fatal final failure: cannot bind ... 127.0.0.1:3478`. Le script de disponibilité ne testait que la présence d'un socket UDP, ce qui était un faux positif : le paquet Debian avait démarré son service Coturn système, qui occupait le port avant notre instance avec secret généré.
- Cause racine : collision entre le service Coturn post-install et l'instance de test ; le PID lancé par le workflow n'était pas propriétaire du socket que la vérification avait vu. L'API NAXA et le statut d'appel ne sont pas mis en cause par cette preuve.
- Correction : arrêter le service Coturn système et tout processus turnserver post-install avant le démarrage, choisir un port libre, puis exiger que `ss -lunp` attribue le socket UDP au PID exact écrit par le workflow. Plus de vérification basée uniquement sur un numéro de port présent.
- Diagnostic média renforcé : ne pas échouer avant lecture des statistiques si le badge `Connecté` n'apparaît pas. Les états PC/ICE/signaling/gathering, candidats, protocoles, compteurs RTP, pistes et audioContext sont désormais journalisés avant les assertions bloquantes.


# Point de continuité — 20 novembre 2026, 00:27 (Africa/Douala)

## État de référence
- Dépôt : `audreymendomo23-netizen/NAXA`, branche `main`.
- HEAD audité : `90c049c11edf9598e291c071f6848e4dc4deb65d` — `test(support): bind verified ephemeral TURN process and trace ICE state [agents-only]`.
- Environnement autorisé : Supabase Replay uniquement (`pwfftcsjyeibxxqhwysw`) et navigateur CI. Aucun changement de Production, aucune migration Production, aucun déploiement.
- Verdict global : **NON VERT**. Le sous-ensemble fonctionnel Agent/Livechat/cycle de vie est déjà passé dans un run antérieur, mais la preuve du transport audio WebRTC bidirectionnel est toujours en échec. Le contrôle actionlint/ShellCheck du dernier commit est également en échec.

## Derniers runs observés
| Run | Résultat | Portée et preuve |
|---|---|---|
| [44597102023 — Replay Support Livechat Browser E2E](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/44597102023) | **FAIL** | Build Replay, serveur local et démarrage TURN PASS ; suite Agents échoue à l'authentification du canal privé de signalisation Realtime, avant les échanges SDP/ICE/RTP. Nettoyages PASS. |
| [44597102291 — NAXA quality](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/44597102291) | **FAIL partiel** | Job tests/TypeScript/lint/build PASS ; job actionlint FAIL uniquement sur ShellCheck `SC2009` dans le script du workflow. |
| [44593655149 — Replay ciblé Agents](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/44593655149) | **SUCCESS** | Parcours Agent, droits, RLS, Livechat, concurrence, appels acceptés/ringing, suspension et réactivation PASS. Ce run ne prouve pas le média WebRTC bidirectionnel. |
| [44593655186 — NAXA quality](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/44593655186) | **SUCCESS** | Qualité complète sur le commit de ce run. |

## Faits positifs encore valides
- Le défaut de conservation de l'état React a été corrigé dans `ParcoursClientShell` : le wrapper du parcours Client conserve une position stable dans l'arbre React.
- Les tests précédents démontrent le rendu Client de `Agent appelé`, puis `Appel en cours` et `Raccrocher`, le raccrochage, les heartbeats persistés, la file centrale, le RLS inter-Agent, les notes internes/réponses publiques, Realtime du Livechat écrit, la concurrence atomique et les deux branches de suspension/réactivation.
- Le scénario de suspension a été corrigé : il crée désormais un nouvel appel réellement `accepted` avant la suspension et exige `failed` avec `agent_status_suspended`. Un autre scénario vérifie qu'un appel `ringing` retourne `queued` lors de la suspension. Il ne réutilise plus un ancien appel déjà terminé.
- Le faux négatif Playwright sur les heartbeats a été corrigé : le test vérifie les timestamps persistés dans `support_calls` plutôt qu'une attente fragile de réponse réseau.
- Le bootstrap TURN de CI a été corrigé après collision avec le service Coturn système : arrêt du service post-install, port libre, puis vérification que le PID exact du processus lancé possède le socket UDP. Sur le run 44597102023, cette étape est PASS et les credentials ICE sont délivrés par l'API avec HTTP 200.

## Diagnostic détaillé du blocage WebRTC — run 44597102023

### Chronologie et preuves
- L'appel Client est créé en `ringing`, puis accepté par l'Agent ; la base Replay contient `status=accepted`, `accepted_at` renseigné, ainsi que les deux heartbeats. L'API Client GET retourne HTTP 200 et `accepted`.
- L'interface Client affiche `Appel en cours` et `Raccrocher`. La régression UI précédente n'est donc pas réapparue.
- `GET /api/support/calls/:callId/ice` retourne HTTP 200 et un tableau `iceServers` contenant le TURN local, avec username et credential éphémères. Le problème de configuration TURN 503 est levé pour cet environnement CI.
- Le log Supabase Realtime du 19 novembre 2026 à `19:23:52.507 UTC` contient : `Unauthorized: You do not have permissions to read from this Channel topic: naxa-support-call:41f69974-e241-4e38-844f-8d4e0b981b89`.
- Au moment de l'échec, le navigateur Client rapporte un `RTCPeerConnection` à l'état `new`, ICE `new`, signaling `stable`, gathering `new`, zéro sender, zéro receiver, zéro candidat, zéro paquet RTP et aucun AudioContext. Ce constat est cohérent avec un échec de souscription/signaling avant le démarrage de `getUserMedia`, pas avec un échec TURN/RTP après négociation.
- Le nettoyage a ensuite terminé l'appel avec `participant_ended`. Cet état final est une conséquence du `finally` E2E ; il ne doit pas être pris pour la cause racine du refus Realtime.

### État de la politique et de la fonction d'autorisation observées sur Replay
- La fonction déployée `private.naxa_support_call_realtime_access(text,uuid)` existe, est `SECURITY DEFINER`, appartient à `postgres`, et EXECUTE est accordé à `authenticated` et `service_role`.
- La fonction vérifie notamment : acteur fourni égal à `auth.uid()`, format exact du topic, appel `accepted`, ticket non résolu/fermé, profil demandeur actif ; pour l'Agent, compte actif, activation initiale terminée, consentement accepté et permissions `audio_call` + `ticket_view_assigned`.
- Les politiques `realtime.messages` existent pour SELECT et INSERT du rôle `authenticated`, limitées à `extension='broadcast'` et à cette fonction d'autorisation.
- Ces constats prouvent l'existence de la fonction et des politiques, **pas** que la fonction renvoie `true` pour chaque participant avec le JWT réellement utilisé par le WebSocket. Les causes encore ouvertes sont : JWT utilisateur non synchronisé dans le client Realtime au moment du `subscribe()`, `auth.uid()` absent/différent dans le contexte Realtime, ou un prédicat métier de la fonction qui renvoie false. Aucune de ces trois causes ne doit être déclarée certaine sans test discriminant.

### Piste de diagnostic prioritaire, non encore validée
- `src/lib/supabase/client.ts` utilise `createBrowserClient` de `@supabase/ssr`.
- `SupportAudioCall.tsx` crée un canal avec `config.private=true`, puis appelle `subscribe()` sans synchronisation explicite préalable via `supabase.realtime.setAuth(accessToken)`.
- La documentation Supabase Realtime recommande de fixer le JWT avant la souscription pour l'autorisation des canaux privés. Cette absence est une hypothèse prioritaire, mais le comportement exact du client SSR installé (`@supabase/supabase-js 2.45.4`, `@supabase/ssr 0.5.2`) doit être vérifié avant de modifier le produit.
- Ne pas élargir la politique à `authenticated` sans contrôle de topic/participant ; ne pas rendre le topic public ; ne pas contourner `naxa_support_call_realtime_access`. Le correctif doit préserver l'isolation stricte entre demandeur, Agent assigné et tiers.

## Échec actionlint / ShellCheck
- Run `44597102291` : `.github/workflows/naxa-support-livechat-e2e.yml:81:9`, ShellCheck `SC2009` sur `ps aux | grep '[t]urnserver'` dans le bloc diagnostic de l'étape TURN.
- Correction ciblée attendue : remplacer ce diagnostic par `pgrep -a -x turnserver || true` (ou équivalent compatible ShellCheck), sans modifier la logique TURN déjà validée. Puis relancer le contrôle actionlint.
- La qualité principale (tests, TypeScript, lint et build) a passé dans ce run ; seul le job actionlint a donné l'échec reporté.

## Ordre de reprise obligatoire
1. Corriger la seule alerte `SC2009` ; vérifier actionlint sur tous les workflows.
2. Auditer le client Realtime et son JWT effectif : obtenir via le navigateur la session courante et l'identité (sans jamais journaliser access token/refresh token), observer l'état de souscription et l'erreur exacte pour chacun des deux participants.
3. Ajouter une preuve discriminante avec le même JWT utilisateur : évaluer les prédicats de `naxa_support_call_realtime_access` en contexte authentifié ; enregistrer seulement le résultat booléen, le sujet utilisateur et les prédicats non sensibles, jamais le JWT.
4. Vérifier si `setAuth(session.access_token)` doit être appelé avant `channel(...).subscribe()` avec les versions installées ; tester d'abord sur Replay et dans le navigateur. Ne modifier la fonction SQL ni ses politiques que si le résultat authentifié prouve une erreur de prédicat.
5. Après acceptation Realtime pour Client ET Agent, exiger l'échange `ready → offer → answer → candidate`, puis ICE connecté, candidat local et distant `relay`, piste audio live et paquets RTP entrants/sortants des deux côtés, flux distant attaché et lecture active.
6. Corriger ShellCheck, puis relancer la recette Agents ciblée et la qualité complète. Si un contrôle échoue, reprendre audit → contradiction → cause prouvée → correction minimale → test → preuve → doc.
7. Ne déclarer vert qu'après succès de tous les critères de la portée retenue. Le son bidirectionnel doit être prouvé séparément ; `accepted`, HTTP 200 ou l'existence de credentials TURN ne sont pas une preuve audio.
8. Le test média via TURN localhost prouve le chemin CI seulement. Un relais TURN public permanent pour appareils/réseaux mobiles réels est un point d'exploitation distinct à documenter avant une éventuelle mise en service.

## Règles inchangées
- Travailler sur `main` seulement ; préserver l'historique de ce document et ajouter un nouveau point de continuité à chaque changement d'état.
- Recette exclusivement Replay ; aucun accès Production pour ces corrections ; pas de déploiement.
- Ne jamais neutraliser les assertions, assouplir les politiques RLS/Realtime, ni confondre un statut de base avec une preuve média.
- Le chantier reste **NON VERT** tant que la souscription privée Realtime et l'audio bidirectionnel réel n'ont pas passé, et que actionlint n'est pas vert.


# Extension du chantier — Support global NAXA (20 novembre 2026)

## Décision de périmètre à intégrer au chantier en cours

Le Support NAXA est un service transversal unique, accessible depuis le **Profil Client** et le **Profil Professionnel**. Il ne s'agit pas de créer deux centres de support indépendants : les deux espaces utilisent une infrastructure commune de conversations, tickets, affectation des agents, appels, permissions et traçabilité. Les parcours, catégories et informations consultables restent adaptés au profil et au dossier concerné.

Cette extension est ajoutée au chantier Support déjà ouvert et doit avancer en parallèle de la résolution des points de recette encore en attente. Elle ne remplace ni le Livechat existant, ni le mécanisme de prise atomique, ni les règles RLS/permissions. Elle ne permet pas de déclarer l'audio opérationnel avant validation de la preuve média.

### Profils et contexte d'assistance

- **Profil Client :** commandes, réservations, pharmacies, paiements, compte et sécurité, utilisation de NAXA.
- **Profil Professionnel :** gestion de pharmacie, stock et caisse, personnel, Marketplace, abonnements et gestion professionnelle.
- **Centre de support commun :** agents, superviseurs, réception et attribution des dossiers, transfert entre services, appels et suivi, historique et comptes rendus.
- Pour chaque dossier, l'agent ne voit que le contexte explicitement autorisé et nécessaire à son intervention. Un dossier Client ne donne pas automatiquement accès aux données professionnelles d'une pharmacie, et inversement. La consultation doit être limitée au dossier, au profil, à l'affectation et aux permissions de l'agent.

### Socle fonctionnel commun attendu

Les deux espaces doivent proposer, selon les droits et le contexte :
- FAQ et aide contextuelle ;
- ouverture et suivi d'une demande, Livechat et historique du support ;
- envoi de captures d'écran et de pièces jointes ;
- appel audio intégré à NAXA ;
- proposition de partage d'écran pendant une assistance, avec acceptation explicite et démarrage volontaire par l'utilisateur ;
- suivi de résolution, compte rendu et évaluation de l'assistance.

Le contenu, les catégories, les libellés, les formulaires et les autorisations sont adaptés au profil Client ou Professionnel. L'utilisateur reste dans NAXA et retrouve le Livechat après la fin de l'appel.

### Partage d'écran — règles fonctionnelles et de sécurité

Le partage d'écran est une extension native du Support NAXA, facultative et déclenchée avec consentement. L'agent peut proposer le partage ; **seul l'utilisateur concerné** (Client ou Professionnel) le démarre depuis son propre appareil et accorde l'autorisation demandée par le navigateur ou le système. L'agent ne peut jamais l'activer à distance ou silencieusement.

Règles obligatoires :
1. Consentement explicite, spécifique à la session et déclenché par l'utilisateur avant toute capture.
2. Avertissement préalable : l'écran peut révéler notifications, messages privés, données de compte ou autres informations sensibles ; inviter l'utilisateur à fermer/masquer ces contenus avant le partage.
3. Commande permanente et visible **« Arrêter le partage »** côté utilisateur ; arrêt immédiat à sa demande.
4. Arrêt automatique lorsque l'appel ou la session de support se termine, est interrompu ou perd ses autorisations.
5. Aucun enregistrement automatique de l'écran, de l'appel audio ou de la vidéo.
6. Accès à la session visuelle réservé à l'agent effectivement affecté au dossier et autorisé ; révocation immédiate à la fin ou au transfert du dossier.
7. Journaliser au minimum le consentement, le démarrage, l'arrêt, l'identité de l'agent et les horodatages, sans enregistrer le contenu visuel.
8. Ne jamais demander à l'utilisateur d'afficher ou de communiquer son mot de passe ; prévenir contre l'affichage de coordonnées bancaires et de données privées.
9. Aucun contrôle à distance du téléphone ou de l'ordinateur, aucune saisie ni action de l'agent sur l'appareil de l'utilisateur.
10. Vérifier côté serveur l'identité, l'affectation, les permissions et l'état de l'appel ; une simple dissimulation du bouton dans l'interface ne constitue pas une protection.

Le partage repose sur une capture consentie (notamment Screen Capture API / `getDisplayMedia()` dans les environnements compatibles) transportée dans la session WebRTC NAXA. La compatibilité doit être progressive : ordinateur comme première cible de validation, puis vérifications séparées sur Android et iOS, en tenant compte des limites du navigateur et du mode d'installation. L'indisponibilité d'une API sur un appareil doit produire une explication et un retour au Livechat, jamais un contournement du consentement.

### Ordre fonctionnel retenu

- **Niveau 1 — socle obligatoire :** Livechat, suivi des demandes et appels audio intégrés à NAXA.
- **Niveau 2 — extension prioritaire du chantier :** partage d'écran volontaire, sécurisé et limité à la session de support. Son cadrage et son intégration doivent être traités dès maintenant avec la correction de la recette audio, sans déclarer son fonctionnement tant que les tests réels ne sont pas passés.
- **Niveau 3 — extension ultérieure :** vidéo avec caméra, à proposer seulement après évaluation de sa valeur et de la compatibilité ; elle n'est pas un prérequis pour la première livraison audio + partage d'écran.
- **Hors périmètre :** contrôle à distance, accès silencieux à l'écran, activation distante du microphone/de la caméra/du partage, enregistrement automatique, dépendance obligatoire à WhatsApp, Google Meet ou Teams.

## Points de recette à reprendre en parallèle — ne pas confondre cadrage et validation

### A. Audio WebRTC bidirectionnel — toujours NON PROUVÉ

L'état précis est celui du diagnostic ci-dessus (run `44597102023`) : refus d'autorisation du canal privé Realtime, `RTCPeerConnection` encore `new`, aucun sender/receiver, aucun candidat ICE et aucun paquet RTP. Le démarrage TURN local et le GET ICE HTTP 200 ne prouvent pas le transport média.

La correction doit donc établir l'authentification Realtime correcte pour le Client et l'Agent, préserver l'isolation stricte du canal, puis prouver la négociation WebRTC et les flux audio RTP entrants/sortants des deux côtés via TURN. Ne pas neutraliser les assertions ni élargir les politiques.

### B. Bouton « Raccrocher » — délai de 15 secondes à revalider

Le document source de cette extension signale un timeout de 15 secondes sur le bouton « Raccrocher ». Ce point n'est pas couvert par les preuves du dernier run et ne doit pas être considéré comme corrigé par le simple fait que l'interface affiche le bouton ou que le nettoyage E2E termine l'appel.

À la reprise :
- reproduire séparément le délai à partir du clic utilisateur, pour le Client et pour l'Agent ;
- tracer le temps jusqu'à la confirmation visible, la réponse HTTP et l'état persistant du call ;
- distinguer un retard de l'interface, de l'API, de Realtime ou de la fermeture des transports ;
- vérifier qu'un double clic / retry ne termine pas deux fois l'appel et que l'appel, les ressources média et la session sont effectivement clôturés ;
- ne conclure à PASS qu'après une mesure horodatée et une assertion E2E stable.

État documentaire de ce point : **À REVALIDER** — signalement source pris en compte, nouvelle preuve de reproduction/correction non encore enregistrée dans ce checkpoint.

## Critères de recette additionnels pour le Support global et le partage d'écran

La fonctionnalité ne sera déclarée prête qu'après des tests distincts :
- disponibilité des mêmes fonctions de base depuis un compte Client et depuis un compte Professionnel autorisé ;
- séparation des catégories, du contexte et des données accessibles selon le profil et le dossier ;
- refus d'accès d'un agent non affecté, d'un agent sans permission, d'un autre professionnel et d'un utilisateur tiers ;
- proposition de partage par l'agent, mais démarrage impossible tant que l'utilisateur n'a pas lui-même accepté et lancé le partage ;
- réception du flux écran uniquement par l'agent affecté ; absence de flux pour les autres sessions ;
- arrêt utilisateur, arrêt à la fin de l'appel, révocation d'accès et transfert de dossier ;
- absence d'enregistrement automatique et absence de contrôle distant ;
- journalisation des événements/consentements sans stockage du contenu partagé ;
- scénarios de refus de permission, périphérique non compatible, perte réseau et retour au Livechat ;
- essais de compatibilité distincts ordinateur, Android et iOS, sans extrapoler le résultat d'un navigateur desktop à tous les appareils.

## Statut consolidé après cette décision

| Élément | État à ce checkpoint |
|---|---|
| Livechat, RLS et permissions agents | PASS dans les runs antérieurs référencés ; à préserver lors de l'extension |
| Cycle de vie Agent / appels acceptés et ringing | PASS dans le run ciblé `44593655149` |
| Appel audio bidirectionnel réel | **BLOQUÉ / NON PROUVÉ** — autorisation Realtime et RTP |
| Timeout 15 s du bouton « Raccrocher » | **À REVALIDER** — aucune nouvelle preuve dans ce checkpoint |
| Support unifié Client + Professionnel | **PÉRIMÈTRE VALIDÉ, IMPLÉMENTATION / E2E À AUDITER** |
| Partage d'écran volontaire et sécurisé | **DÉCISION / EXIGENCES VALIDÉES, IMPLÉMENTATION / E2E NON PROUVÉES** |
| Appel vidéo caméra | **EXTENSION ULTÉRIEURE, NON PRIORITAIRE** |
| Actionlint / ShellCheck | **ÉCHEC À CORRIGER** — `SC2009` du run `44597102291` |

## Reprise opératoire actualisée

1. Corriger `SC2009` sans toucher au comportement TURN et faire repasser actionlint.
2. Reprendre la cause Realtime avec les sessions Client et Agent réelles ; prouver les autorisations du même JWT, puis seulement appliquer le correctif justifié.
3. Relancer l'audio bidirectionnel avec contrôle ICE relay, pistes et RTP dans les deux sens.
4. Reproduire et mesurer séparément le timeout de 15 secondes sur « Raccrocher » ; corriger la cause démontrée et tester les deux participants.
5. Auditer le code actuel du Support afin d'identifier les composants, routes, tables, politiques, API et composants partagés Client/Professionnel ; réutiliser l'infrastructure existante plutôt que créer un deuxième système.
6. Implémenter le partage d'écran dans le même service de session, avec consentement utilisateur, permissions côté serveur, réception par l'agent affecté, arrêt et traçabilité. Faire progresser en parallèle la conception et l'intégration sans marquer la fonction active avant les preuves.
7. Ajouter les scénarios E2E d'isolation, consentement, arrêt, fin d'appel, transfert et non-enregistrement, puis valider la compatibilité par type d'appareil.
8. Mettre à jour ce document après chaque preuve ; ne déclarer le Support global vert qu'après validation de la portée retenue, sans assimiler une décision de périmètre à une fonctionnalité livrée.

Les règles de gouvernance de la continuité restent inchangées : branche `main` uniquement, environnement Replay pour la recette, aucune modification Production et aucun déploiement pendant ces travaux.


# Reprise d'implémentation — diagnostic ciblé audio / accès Support professionnel (20 novembre 2026)

## Contradiction et causes comparées

Le refus Realtime observé le 19 novembre (« Unauthorized … Channel topic ») ne prouvait pas à lui seul que la politique SQL était fautive. Les possibilités examinées étaient :
- **JWT absent ou pas encore restauré dans le client navigateur au moment du subscribe** : probabilité élevée, car le composant souscrivait immédiatement après l'état `accepted`, sans attendre `auth.getSession()` ni définir explicitement le JWT Realtime.
- **Prédicat SQL / rôle / participant incorrect** : possible, mais aucune preuve ne permettait de l'affirmer ; fonction et politiques existaient et vérifiaient rigoureusement l'identité et les permissions.
- **Topic mal formé / extraction UUID erronée** : contredit par le format du topic émis et la longueur du préfixe (18 caractères, UUID à partir du caractère 19).
- **Ticket déjà clôturé / profil inactif / agent non autorisé** : non établi pour l'instant de l'erreur ; l'appel était accepté et les deux heartbeats persistés.
- **TURN ou RTP** : contredit comme cause première, car aucun peer media ni candidat n'était encore créé au moment du refus ; l'API ICE délivrait une configuration HTTP 200.

La documentation Supabase confirme que le JWT transmis à Realtime est utilisé pour l'autorisation des canaux privés et les politiques RLS ; `realtime.setAuth(token)` définit ce JWT. Références officielles consultées : https://supabase.com/docs/reference/javascript/setauth et https://supabase.com/docs/guides/realtime/authorization. Le schéma `realtime` est protégé contre les DDL personnalisés : seules les politiques sur `realtime.messages` doivent être gérées dans le schéma public/privé approprié (changelog Supabase du 14 juillet 2026).

## Correctifs de code préparés dans ce checkpoint

- Attendre la session Supabase navigateur, vérifier que son `user.id` correspond au demandeur ou à l'Agent de l'appel via l'API d'état, puis exécuter `supabase.realtime.setAuth(session.access_token)` avant la souscription privée.
- Réactualiser le JWT Realtime lors des événements de renouvellement de session, sans jamais journaliser le jeton.
- Afficher l'état de souscription Realtime séparément de l'état ICE/audio ; permettre de recréer le canal et le peer après une erreur plutôt que de garder un `channel.current` obsolète.
- Le raccrochage attend désormais la transition PATCH serveur en premier ; l'ACK Broadcast n'est plus un verrou avant la clôture. Le pair distant détecte la transition par le polling d'état existant.
- Le test E2E Agent vérifie la souscription privée des deux participants et mesure le temps clic→réponse HTTP du raccrochage avec seuil de 5 secondes.
- L'alerte ShellCheck `SC2009` est corrigée uniquement dans le diagnostic du processus Coturn (`pgrep -a -x turnserver`), sans changer le bootstrap/port/secrets TURN.
- Les pages d'aide Pharmacie et Promoteur disposent maintenant d'un accès direct vers `/assistance`, tout en conservant le chat Client↔Pharmacie distinct. Le service /assistance partagé n'est pas dupliqué.

## Limites de compatibilité partage écran à respecter

La fonction web `getDisplayMedia()` exige un contexte sécurisé et un geste explicite de l'utilisateur ; MDN la classe à disponibilité limitée et documente la compatibilité navigateur. La cible initiale est l'ordinateur, avec repli clair vers Livechat/audio lorsque l'API est absente. Aucune promesse Android/iOS n'est admise sans recette sur appareils réels. Références : https://developer.mozilla.org/en-US/docs/Web/API/MediaDevices/getDisplayMedia et https://developer.mozilla.org/en-US/docs/Web/API/Screen_Capture_API/Using_Screen_Capture.

## Résultat à établir par les prochains runs

À ce stade, ces modifications sont des corrections candidates fondées sur le code et la documentation, pas encore un résultat vert. Le run ciblé devra confirmer :
1. Client ET Agent affichent `Canal sécurisé connecté`.
2. Les deux côtés échangent offer/answer/candidates et ICE passe à connected.
3. Les deux côtés ont un candidat local et distant `relay`, des pistes vivantes et paquets RTP dans les deux sens, lecture distante effective.
4. Le clic « Raccrocher » produit une transition serveur persistée en moins de 5 secondes.
5. `actionlint` valide tous les workflows.
6. Les nouvelles entrées Client/Professionnel accèdent au même Support NAXA sans exposer le chat Client↔Pharmacie.

Le Support global et le partage d'écran restent NON VERT tant que l'extension de partage écran, son audit serveur et ses E2E dédiés n'ont pas été livrés et validés.


## Itération de recette 1 — résultat et cause confirmée (20 novembre 2026)

- Run `44645869735` : `actionlint` PASS ; suite de tests Node PASS, 618/618 ; étape TypeScript/build FAIL sur une incompatibilité de type connue : dans la version verrouillée `@supabase/supabase-js`, `supabase.realtime.setAuth(token)` retourne `void`, et non une Promise. L'appel au `.catch()` était donc invalide.
- Run `44645869710` : la recette s'arrête à la construction Next.js sur cette même erreur de type, avant l'exécution de la recette browser Agents ; ce run ne fournit donc aucune nouvelle preuve Realtime/WebRTC.
- L'étape « Démarrer TURN éphémère » est marquée PASS. Le message SQLite `/var/lib/turn/turndb` apparaît dans la sortie Coturn, mais n'a pas provoqué l'échec du step ; ne pas modifier le bootstrap TURN sur cette seule base. Le contrôle du socket UDP a bien passé.
- Correctif ciblé : traiter `setAuth()` comme un appel synchrone et intercepter uniquement une exception synchrone dans le listener de renouvellement du JWT. Ne pas changer le flux de souscription initiale déjà précédé de `getSession()` et de `setAuth()`.
- Reprise : relancer qualité + build + E2E Agents ciblé ; seulement après obtention des logs Realtime des deux participants décider si la cause JWT est confirmée ou si l'investigation doit se déplacer vers la configuration Realtime ou le prédicat SQL.


# Reprise partage écran — checkpoint Replay (20 novembre 2026)

## Audio déjà confirmé vert
Parent conservé `df7f105212efbba32db1e492b86888ae9ee76985`. Les runs `44646612311` (Replay E2E) et `44646612255` (qualité) ont validé le canal privé authentifié, l’audio WebRTC bidirectionnel via TURN relay, des paquets RTP dans les deux sens, le raccrochage en 668 ms, 618 tests et qualité PASS.

## Partage écran
- Le demandeur (Client ou professionnel) seul capture sa propre source ; l’Agent reçoit et affiche, sans contrôle distant.
- Double étape : case d’accord explicite NAXA, puis sélection native du navigateur. `getDisplayMedia()` est appelé dans le geste du clic, avant tout réseau.
- Transceiver vidéo pré-négocié dans le SDP audio initial ; piste activée par `replaceTrack`, sans renégociation.
- Arrêt explicite, fin de piste, démontage du composant et fermeture automatique de session à la fin de l’appel.
- Aucun enregistrement, image/frame, vidéo, SDP ou candidat ICE stocké. Audit append-only : code, identifiant de session aléatoire, motif allowlisté.

## Migration Replay
Migration `20261120005321_naxa_support_screen_share_audit` appliquée au seul projet Replay. Codes consented/started/stopped/denied, index idempotent, RPC réservé à `service_role`, trigger de fermeture. Vérification : service_role=true ; authenticated=false ; anon=false ; trigger présent.

## Accès commun Client et professionnel
Le widget NAXA, déjà partagé dans les deux profils, fournit `Mes dossiers → /assistance`. La page Support commune porte le composant appel audio/partage écran. La messagerie Client↔Pharmacie reste indépendante.

## Recette ciblée
Le marqueur `[support-team-only]` saute seulement le scénario autonome Client↔Admin ; la recette professionnelle existante et la recette Agents s’exécutent. La recette Agents doit prouver l’interdiction côté Agent, le consentement côté demandeur, la réception de paquets vidéo RTP, l’arrêt et l’ordre d’audit.
CI utilise une capture canvas synthétique : elle valide le transport WebRTC et l’audit applicatif, pas le sélecteur natif sur un véritable écran ni les essais physiques Android/iOS. Verdict global NON VERT jusqu’au succès des runs qualité et Replay ciblés.


# Correctif RPC PostgREST partage écran — 20 novembre 2026

## Contradiction trouvée après le premier commit
- La route serveur utilise `supabaseAdmin().rpc("naxa_support_call_screen_share_event", ...)`.
- Le factory `supabaseAdmin()` crée le client Supabase sans `.schema("private")` : le RPC PostgREST est donc résolu dans le schéma exposé `public`, pas directement dans `private`.
- Le premier déploiement SQL avait créé le RPC domaine dans `private` uniquement. Le journal et les permissions étaient corrects, mais la route API ne pouvait pas résoudre ce nom via son client par défaut.

## Correction appliquée à Replay
- Migration Replay `20261120013251_naxa_support_screen_share_public_rpc`.
- Création de `public.naxa_support_call_screen_share_event(...)`, wrapper `SECURITY DEFINER` avec `search_path=''` qui délègue au RPC privé.
- `EXECUTE` accordé uniquement à `service_role`; privilèges révoqués à `public`, `anon` et `authenticated`.
- Vérification SQL après application : service_role=true ; authenticated=false ; anon=false ; définition du wrapper appelle la fonction privée.
- Cette migration et son test SQL sont maintenant versionnés dans le dépôt. Aucun accès direct au schéma privé n’est exposé aux utilisateurs.

Le chantier reste NON VERT tant que la recette Agents n’a pas prouvé la séquence navigateur consentement → vidéo RTP bidirectionnelle unidirectionnelle demandeur→Agent → arrêt → audit serveur, et que le scénario professionnel Replay n’a pas terminé.


# Ajustement délai navigation Promoteur mobile — 20 novembre 2026

La recette navigation indépendante `44653637307` a validé le Promoteur desktop et le périmètre Comptable, puis a échoué au chargement initial de `/pharmacie/promoteur` dans un nouveau contexte mobile : `page.goto` a expiré à 15 s, avant l'ouverture du menu. Le serveur Next.js était prêt et aucun défaut serveur explicite n'a été rapporté. Correctif du harnais uniquement : délai de navigation spécifique à cette ouverture mobile porté à 30 s ; les délais d'interaction/assertion restent 15 s. Aucun contrôle métier n'est supprimé ni assoupli. Le run Promoteur relancé sur le commit suivant doit confirmer ce point.


# Correctif assertions navigation — 20 novembre 2026

Le run `44654715657` a dépassé le blocage initial du chargement mobile Promoteur (délai de navigation spécifique 30 s). Le parcours Comptable a validé ses vues, le cycle Partenaire/Examens a passé ses assertions, et le parcours Client a validé Favoris, Panier et Recherche Marketplace. Le harnais s'est ensuite arrêté sur `ReferenceError: expect is not defined` dans deux assertions du filtre ville B2 (lignes 1268–1269) : ce script CommonJS utilise `node:assert/strict` et Playwright mais n'importe pas `expect`. Correction : remplacer ces deux appels par `locator.inputValue()` + `assert.equal`, avec les mêmes valeurs attendues. Aucun contrôle métier n'est supprimé ou assoupli ; aucune modification applicative.


# Diagnostic contradictoire partage écran — 20 novembre 2026

## Faits établis avant correction
- Le run Agents `44653637342` (commit fonctionnalité initiale, avant le wrapper RPC) avait validé l'audio WebRTC bidirectionnel via TURN, puis avait attendu 15 s sur `Écran partagé par le demandeur`. Le DOM montrait encore `<video class="hidden">` : aucun `track` vidéo distant n'avait activé l'affichage.
- Le correctif RPC PostgREST a été appliqué à Replay (migration `20261120013251_naxa_support_screen_share_public_rpc`) et les ACL vérifiées par SQL : service_role autorisé, authenticated/anon refusés. Le run suivant `44654715600` a échoué plus tôt dans le test Promoteur/Livreur et a donc sauté le scénario Agents ; il ne prouvait pas le correctif RPC.
- L'ancien test ne capturait pas de diagnostics sur les transceivers SDP au moment du remplacement de piste. Il ne permettait donc pas de distinguer une capture absente, un sender non négocié, un signalement perdu ou un rendu vidéo bloqué.

## Raisonnement par contradiction / cause racine
- La capture E2E synthétique est disponible dans Chromium, la case NAXA est cochée et le bouton déclenche `getDisplayMedia()` dans le geste utilisateur. Une absence de capture n'expliquait donc pas à elle seule le fait que l'Agent ne recevait aucun track.
- Le RPC public manquant explique une erreur d'audit après capture, mais n'explique pas pourquoi le `<video>` distant reste caché avant le contrôle d'audit ; le wrapper RPC était en outre appliqué ensuite à Replay.
- Le code créait un transceiver vidéo via `addTransceiver()` sur les deux pairs. Or WebRTC ne réassocie pas au m-line distant un transceiver disassocié créé par `addTransceiver()` lors de `setRemoteDescription(offer)` ; il crée un transceiver négocié distinct. Le demandeur conservait le sender de l'instance disassociée et y appelait `replaceTrack()` : le sender n'était pas celui du m-line vidéo de l'offre. Cette contradiction correspond au symptôme observé : audio fonctionnel, SDP stable, mais aucun RTP vidéo entrant.
- Référence normative : W3C WebRTC, section de traitement d'une offer distante ; les transceivers disassociés issus de `addTrack()` peuvent être associés, contrairement à ceux créés par `addTransceiver()` : https://www.w3.org/TR/webrtc/ . La méthode `replaceTrack()` ne dispense pas d'un sender correctement associé au m-line négocié : https://developer.mozilla.org/en-US/docs/Web/API/RTCRtpSender/replaceTrack.

## Corrections appliquées au code
- Seul l'Agent, qui crée l'offre, ajoute le transceiver `video/recvonly`.
- Le demandeur ne crée plus de transceiver vidéo parasite : après réception de l'offre et création de la réponse, il retrouve le transceiver vidéo réellement associé à un `mid`, vérifie sa direction négociée sortante, puis conserve son `RTCRtpSender`.
- Avant tout `replaceTrack()`, le code vérifie à nouveau que le sender appartient au transceiver vidéo associé au SDP.
- Le rendu distant appelle explicitement `play()` sur le lecteur vidéo muet et remonte une erreur si le navigateur bloque la lecture.
- Le diagnostic a également révélé un défaut UI indépendant : l'aperçu local était attaché avant le montage conditionnel de l'élément vidéo ; un effet le relie maintenant après le rendu de l'élément.

## Périmètre de recette renforcé
- Le scénario Chromium vérifie le transceiver vidéo SDP avant capture, l'absence de partage sans consentement, le refus Agent (403), le sender/receiver, les paquets et octets RTP vidéo, le rendu 640×360 et l'arrêt manuel.
- Un scénario distinct avec le compte professionnel Replay Comptable doit prouver le même parcours professionnel→Agent et l'arrêt serveur automatique à la fin de l'appel, via l'événement append-only `screen_share_stopped` avec `actor_user_id IS NULL` et `reason=call_ended`.
- Le sélecteur natif de l'ordinateur et les essais physiques Android/iOS restent hors de la capture canvas CI ; aucune compatibilité mobile physique n'est déclarée sans essai matériel.
- Aucun déploiement ni changement Production. Verdict reste NON VERT jusqu'aux nouvelles preuves qualité et Replay.


# Diagnostic ICE avant partage écran — run 44658725782 (20 novembre 2026)
- Le build, TURN bootstrap et démarrage serveur Replay sont PASS. La recette Agents échoue avant le partage écran, dans la preuve audio Client : `connectionState=failed`, `iceConnectionState=disconnected`, `iceGatheringState=complete`, `signalingState=stable`, zéro paquet RTP entrant/sortant, aucun couple sélectionné ; un candidat local relay est visible, aucun candidat distant.
- Les deux participants étaient authentifiés sur le canal privé Realtime ; le client reçoit l'état d'appel accepted et l'endpoint ICE répond 200. Cela exclut uniquement l'authentification initiale et l'absence de credentials TURN ; cela ne prouve pas la livraison de l'offre/réponse ni des candidats.
- Le journal Coturn affiche un défaut SQLite sur `/var/lib/turn/turndb`, mais le serveur initialise ses relais et Chromium recueille un candidat relay local. Ce message n'est donc pas encore une cause établie.
- Aucun refus Realtime n'apparaît dans le journal consulté pour cette fenêtre. On ne peut pas conclure que le canal transporte chaque candidat ICE.
- Causes encore discriminantes : réponse SDP non envoyée (y compris erreur du contrôle `currentDirection`), candidat ICE non émis par l'Agent, candidat perdu/non reçu via Broadcast, ou erreur `addIceCandidate` liée au MID/m-line/ufrag. Aucune correction réseau ou RLS n'est appliquée avant ces traces.
- Le harnais est instrumenté pour la prochaine exécution : événements locaux ICE, erreurs `icecandidateerror`, appels et rejets `setRemoteDescription`/`setLocalDescription`/`addIceCandidate`, états ICE/signaling des deux pairs, m-lines et message UI. La preuve des deux pairs utilise désormais `Promise.allSettled` afin que l'erreur du premier ne masque pas l'état du second.
- Partage vidéo non testé dans ce run. Chantier toujours NON VERT ; aucune modification Production ni déploiement.


# Cause racine ICE/SDP confirmée — run 44660599940 (20 novembre 2026)

## Preuves navigateur
- Les deux pairs ont reçu les signaux initiaux : côté demandeur `setRemoteDescription(offer)` et `setLocalDescription(answer)` ont réussi ; deux candidats relay distants ont été acceptés par `addIceCandidate` sur les m-lines 0 et 1.
- L'Agent est resté en `signalingState=have-local-offer`, avec `currentDirection=null` sur le transceiver vidéo ; sa réponse distante n'est jamais arrivée.
- Le demandeur a affiché l'erreur `Le SDP de l’appel ne contient pas de transceiver vidéo sortant associé`. Son transceiver vidéo avait `mid=0`, `direction=recvonly`, `currentDirection=inactive`, sans piste sender. Le test n'a donc jamais envoyé l'answer à l'Agent.
- L'Agent avait émis des candidats relay pour les deux m-lines ; le pair distant a aussi observé des candidats prflx. Le diagnostic ne soutient donc pas une panne du serveur TURN ni une perte globale de Broadcast. Le défaut est la direction du m-line dans l'answer.

## Cause
Après `setRemoteDescription(offer)`, le navigateur crée/associe le transceiver vidéo correspondant au m-line distant. Sa direction locale préférée est `recvonly` par défaut. Comme aucun flux écran n'existe encore (sélection autorisée uniquement après consentement utilisateur), `createAnswer()` a produit une direction vidéo `inactive`. Le garde-fou `currentDirection.includes("send")` a alors correctement refusé d'envoyer une answer qui ne pourrait jamais transmettre la vidéo. La vérification était correcte ; il manquait la configuration du sens d'émission avant la création de la réponse.

## Correction
- Après réception de l'offre, le Client retrouve le transceiver vidéo associé (MID non nul) et définit `direction = "sendonly"` avant `createAnswer()`.
- Le navigateur négocie donc à l'avance un m-line vidéo sortant sans démarrer de capture. Le flux n'est attaché qu'après consentement et choix natif de la source, via `RTCRtpSender.replaceTrack()`.
- Après `setLocalDescription(answer)`, le code exige toujours `currentDirection` contenant `send`, puis lie ce sender négocié. L'answer est transmise seulement après ce contrôle.
- L'instrumentation du harnais corrige aussi le découpage des lignes SDP afin de conserver les traces `m=`, `a=mid`, directions et ICE ufrag dans les prochains diagnostics.
- Recherche documentaire vérifiée : MDN indique que `direction` exprime la direction préférée et sert à générer offer/answer, tandis que `currentDirection` ne reflète la direction négociée qu'après la fin de la négociation ; W3C définit `currentDirection` comme direction effectivement négociée. Références : https://developer.mozilla.org/en-US/docs/Web/API/RTCRtpTransceiver/direction ; https://developer.mozilla.org/en-US/docs/Web/API/RTCRtpTransceiver/currentDirection ; https://www.w3.org/TR/webrtc/.
- Verdict reste NON VERT avant le nouveau run : audio bidirectionnel via ICE, émission RTP vidéo, réception/affichage Agent, audit des événements, arrêt local, arrêt à clôture, puis scénario professionnel.


# Affichage du partage conditionné aux vraies trames — 20 novembre 2026
- L'offre/answer pré-négociant maintenant un transceiver vidéo, le navigateur Agent peut créer son `RTCRtpReceiver.track` avant que le demandeur choisisse une source. Le simple événement `track` prouve l'existence du récepteur négocié, pas que les images de l'écran sont déjà transmises.
- Correction UI : l'Agent attache le flux au lecteur mais garde l'état « aucun écran partagé » tant que la piste distante est muette. Il n'affiche l'écran actif qu'au premier événement `unmute`, et revient à l'état inactif sur `mute` ou `ended`. La propriété `muted` n'est utilisée pour l'affichage immédiat que lorsqu'elle existe explicitement et indique `false`.
- Recette E2E renforcée : après négociation audio et avant consentement, elle exige que le texte « Aucun écran partagé par le demandeur » soit visible et que la vidéo distante reste cachée. Après consentement, elle vérifiera les trames 640×360 et les octets/paquets RTP.
- Référence : MDN décrit `track` comme l'ajout d'une piste au receiver, tandis que `mute`/`unmute` signalent le début et l'interruption de disponibilité des données média : https://developer.mozilla.org/en-US/docs/Web/API/RTCTrackEvent ; https://developer.mozilla.org/en-US/docs/Web/API/MediaStreamTrack/mute_event ; https://developer.mozilla.org/en-US/docs/Web/API/MediaStreamTrack/unmute_event.
- Le verdict final attend toujours la recette complète Client puis Comptable et l'essai matériel mobile séparé.


# Signal d'arrêt explicite vers l'Agent — 20 novembre 2026
- Nouvelle preuve : avec `mute`/ `unmute`, l'Agent affichait correctement « aucun écran » avant consentement, mais le run `44662151666` échouait encore après l'arrêt manuel : le navigateur ne signalait pas la mutation du receiver dans le délai du test alors que l'API avait persisté `screen_share_stopped`.
- Cause fonctionnelle : `replaceTrack(null)` peut laisser le transceiver et son `RTCRtpReceiver.track` négociés et vivants. Le receiver peut donc ne pas émettre immédiatement `mute`/ `ended`; le seul signal média n'est pas suffisant pour synchroniser l'état UI distant.
- Correction : le demandeur émet maintenant un signal privé `screen-share-stopped` après avoir retiré la piste, en complément du journal serveur. L'Agent met en pause et masque son aperçu, mais conserve `srcObject` pour permettre le redémarrage du partage sur le même m-line sans renégociation. Les événements `mute`/`unmute`/`ended` restent des mécanismes de secours.
- Un verrou `screenShareBusy` couvre toute l'opération d'arrêt afin d'empêcher un nouveau démarrage avant la fin du signal et de l'audit. Le contrôle serveur reste la source de vérité de l'audit `screen_share_stopped`.
- La recette doit confirmer : arrêt manuel → signal reçu → aperçu distant masqué ; redémarrage éventuel sur même appel ; fin d'appel avec arrêt trigger `call_ended`.
- Aucune migration ni aucun changement Production.


# Correctif attente du transport agrégé — run 44663200455 (20 novembre 2026)

## Faits de la recette
- Le parcours Client est maintenant PASS jusqu'au bout : audio TURN bidirectionnel, offre vidéo `recvonly` et réponse `sendonly`, RTP vidéo Client→Agent, dimensions reçues 640×360, consentement/démarrage/arrêt dans le journal SQL, signal privé `screen-share-stopped` reçu et aperçu Agent masqué, raccrochage serveur en 902 ms.
- Le scénario file centrale est également PASS : appel queued, acceptation Agent B, heartbeats, clôture.
- Le scénario professionnel Comptable a créé un dossier caisse, a lancé un appel et a bien échangé les réponses SDP ; sur l'Agent C, l'état observé au premier instant était `iceConnectionState=connected`, `connectionState=connecting`, `signalingState=stable`, couple TURN `succeeded`, mais zéro paquet RTP à cet instant. Le harnais s'est arrêté immédiatement sur l'assertion `connectionState === "connected"`.

## Diagnostic contradictoire
- L'ICE connecté prouve qu'un couple de candidats utilisable est trouvé ; il ne suffit pas à conclure que toute la connexion WebRTC est opérationnelle.
- MDN précise que `RTCPeerConnection.connectionState` agrège l'état de tous les transports ICE et DTLS. L'état `connecting` est compatible avec un `iceConnectionState` déjà `connected`, car un des transports est encore en cours d'établissement.
- Le helper `rtcAudioProof` quittait son attente dès que `iceConnectionState` devenait connected, puis exigeait sans délai `connectionState=connected`. Il existait donc une course de synchronisation dans le harnais : l'assertion pouvait s'exécuter entre l'ICE réussi et la transition agrégée/DTLS. Les logs ne démontrent pas à ce stade une panne audio ou TURN du profil Comptable.
- Référence vérifiée : https://developer.mozilla.org/en-US/docs/Web/API/RTCPeerConnection/connectionState ; la propriété `iceConnectionState` porte uniquement sur l'agent ICE/STUN/TURN : https://developer.mozilla.org/en-US/docs/Web/API/RTCPeerConnection/iceConnectionState.

## Correction du harnais
- `rtcAudioProof` attend maintenant uniquement un état terminal de `pc.connectionState` (`connected`, `failed` ou `closed`) ; ICE connecté ne débloque plus prématurément l'assertion.
- Si le transport agrégé ne devient pas terminal dans la limite de 30 s, les états SDP/ICE, candidates, pistes et stats RTP restent inclus dans l'erreur détaillée.
- La preuve exige ensuite les pistes audio vivantes et les paquets RTP dans les deux sens ; aucun seuil métier n'est assoupli.
- Le contrat statique vérifie que le helper ne court-circuite plus l'attente sur le seul ICE.
- Verdict reste NON VERT jusqu'à la nouvelle recette professionnelle complète : audio stable, consentement, vidéo RTP, arrêt/clôture auto, audit `call_ended`, nettoyage ; et pipeline qualité vert.


# Correctif assertion de fin d'appel dans l'UI Agent — 20 novembre 2026

## Faits établis — run `44664163641` sur `db62a34`
- Les deux parcours Client et Comptable ont prouvé audio RTP bidirectionnel via TURN relay et vidéo RTP 640×360 reçue par l'Agent.
- Le parcours Client a prouvé l'arrêt manuel et le signal distant `screen-share-stopped`.
- Le parcours Comptable a prouvé le trigger de fin d'appel : événements `screen_share_consented`, `screen_share_started`, puis `screen_share_stopped` avec `actor_user_id IS NULL` et `reason=call_ended`, au même instant que `call_completed`.
- La seule panne de ce run était une attente Playwright sur le texte `Aucun écran partagé par le demandeur` après la fin d'appel. Le composant affiche la prévisualisation Agent uniquement lorsque `status === "accepted"` ; dès que le polling reçoit `completed`, ce bloc est volontairement démonté. Le test attendait donc un libellé qui ne doit plus exister en état terminal. Ce n'est pas une vidéo encore visible ni un trigger absent.

## Correction du contrat E2E
- Après la clôture serveur, la recette attend maintenant le message terminal réel `L’appel est terminé : completed.`.
- Elle vérifie ensuite qu'aucun élément `video[aria-label="Écran partagé par le demandeur"]` visible ne subsiste et que le libellé actif « Écran partagé par le demandeur » a disparu.
- Elle conserve la vérification d'audit SQL `consented → started → stopped`, l'acteur SQL nul et le motif `call_ended`. Aucun contrôle média ou de sécurité n'est supprimé ou abaissé.
- Le contrat statique protège la nouvelle assertion pour éviter de réintroduire l'attente d'un bloc UI qui doit être démonté après clôture.
- Verdict reste NON VERT jusqu'à un run complet vert, incluant nettoyages et build.


# Ajustement du contrat statique — run qualité `44665514319` (20 novembre 2026)
- Le premier run après la correction d'assertion UI a exécuté 618 tests ; 617 PASS et un test de contrat a échoué avant build.
- Cause exacte : casse dans le motif statique seulement. Le texte E2E utilise `L’état de partage actif doit disparaître avec la clôture de l’appel.` (minuscule après l'apostrophe), alors que le contrat recherchait `État` majuscule. Le parcours fonctionnel et son assertion n'ont pas échoué.
- Correction : le contrat recherche maintenant le fragment exact en minuscule `état de partage actif doit disparaître`. Aucun seuil ni contrôle n'est modifié.
- Le run Replay correspondant est toujours en cours à l'étape de build ; aucune donnée de recette n'a été déclarée verte sur la base du test statique seul.

# Audio Comptable : émission RTP et trigger d'arrêt système — 20 novembre 2026

## Run Replay 44665713515 sur d3a89e4
- Client audio/vidéo et file centrale : PASS.
- Comptable : les deux pairs atteignent connectionState=connected, iceConnectionState=connected, SDP stable et couple TURN relay réussi ; pistes audio distantes vivantes et lecteur non suspendu, mais compteurs RTP audio nuls pendant 15 secondes. Le run échoue avant l'autorisation de partage d'écran.
- Le contrôle n'est pas assoupli. Le harnais ajoute la journalisation du sender/receiver audio, de l'état de l'oscillateur, du nœud MediaStreamDestination, de ses pistes et des lignes RTP détaillées. La destination et son stream sont conservés fortement référencés afin d'éliminer la collecte du nœud de sortie synthétique comme variable d'exécution.

## Écart du trigger Replay
- La définition installée de private.naxa_support_call_close_screen_shares() utilisait new.requester_user_id pour actor_user_id, contrairement à la migration d'origine, qui attend NULL pour un arrêt automatique.
- Nouvelle migration additive 20261120040000_naxa_support_screen_share_auto_stop_system_actor.sql : remplace la fonction avec actor_user_id=NULL, conserve SECURITY DEFINER, search_path='', révoque l'exécution directe des rôles JWT et recrée le trigger.
- Le contrat SQL inspecte la définition installée et rejette l'attribution de l'arrêt automatique au demandeur. Le scénario Comptable conserve l'assertion actor_user_id IS NULL et reason=call_ended.
- Cette migration s'applique uniquement à Supabase Replay. Production reste inchangée.

# Contrat de priorité d'appel vérifié sans franchir la fenêtre — run 44667093303
- L'E2E s'arrêtait avant le Comptable : l'assertion d'acceptation anticipée par Agent B recevait 200 au lieu de 409.
- L'appel avait pourtant été créé 45 secondes plus tôt. Le harnais attendait l'affichage Client puis le heartbeat (qui peut durer jusqu'à 15 s) avant de tester l'acceptation non prioritaire. Cette séquence peut franchir la fenêtre de priorité de 20 s.
- Le RPC public naxa_support_call_accept vérifie fallback_at > clock_timestamp() avant de refuser un Agent autre que celui affecté. Après l'expiration, un Agent disposant de queue_view peut légitimement reprendre l'appel ; le 200 et l'événement call_reassigned étaient donc conformes à la fenêtre expirée, pas la preuve que l'API la contournait.
- Correction du harnais : la tentative Agent B est faite immédiatement après la réponse POST de création de l'appel, avant UI et heartbeat. L'assertion 409 vérifie maintenant le vrai cas pré-fallback ; le contrôle du heartbeat 403 est conservé.
- La recette doit ensuite confirmer que l'Agent A prend l'appel, puis dérouler les parcours Client et Comptable.

# Durcissement de la recette de partage écran — après run vert 44668106123

## État précédent objectivement vérifié
- Commit `846a6a82d86dbf8fcaf32f19d40116f62f744e8b` : pipeline qualité PASS et scénario Agents Replay PASS.
- Le parcours Comptable→Agent C avait prouvé TURN relay, pistes audio vivantes, lecteurs distants actifs et vidéo 640×360 reçue (25 paquets / 10 781 octets dans le relevé vidéo final).
- Contradiction de robustesse : la preuve audio Comptable s'arrêtait dès le premier paquet : Agent C avait 1 paquet sortant et 2 entrants, tandis que le Comptable avait 2 sortants et 1 entrant au snapshot de 03:34:51Z. Cela confirme un démarrage RTP, mais ne prouve pas un flux audio soutenu.
- Contradiction de bout en bout : l'arrêt Comptable était déclenché par un PATCH API Playwright direct, pas par le bouton visible « Raccrocher ». Le trigger SQL avait bien été prouvé, mais pas l'interaction utilisateur qui déclenche cette clôture.

## Renforcement appliqué dans la recette
- La preuve audio attend maintenant au moins 10 paquets RTP sortants et 10 entrants supplémentaires pendant une fenêtre observée de 1,5 seconde, de chaque côté, en plus de l'état ICE/DTLS connecté, des pistes vivantes, du flux distant et du couple TURN relay. Aucun seuil n'est abaissé.
- Le sélecteur écran simulé peut refuser une seule tentative avec `NotAllowedError`. La recette exige alors : aucun aperçu, consentement redemandé, événement `screen_share_denied`, acteur demandeur et `reason=browser_permission_denied`.
- Le même appel Client repartage ensuite une seconde fois sur le transceiver négocié déjà existant. La recette exige de nouveaux paquets RTP vidéo et un deuxième événement d'arrêt manuel. Cela vérifie le cycle de vie après `replaceTrack(null)`, et non uniquement la première négociation.
- Le Comptable termine l'appel en cliquant sur le véritable bouton « Raccrocher » dans son interface. La recette attend la réponse HTTP, l'état terminal Agent, la disparition de l'aperçu, puis l'ordre d'audit `consented → started → stopped(actor_user_id NULL, reason=call_ended)`.

## Synchronisation de migration Replay
- Supabase Replay enregistre réellement la migration d'arrêt système sous la version `20261120032107`.
- Le fichier du dépôt portait initialement le préfixe `20261120040000`, ce qui pouvait faire diverger `supabase migration list` et `supabase db push`.
- Le fichier versionné est renommé `20261120032107_naxa_support_screen_share_auto_stop_system_actor.sql` pour correspondre exactement à l'historique Replay. Aucun SQL métier supplémentaire n'est appliqué lors de ce renommage.

## Limites de plateforme constatées
- La recette E2E utilise Chromium desktop avec un canvas synthétique. Elle vérifie le transport WebRTC/RTP et le protocole de consentement, pas le vrai sélecteur du système d'exploitation ni un téléphone physique.
- Le dépôt Android est un client Kotlin/Jetpack Compose autonome ; son manifeste et ses dépendances actuels ne comprennent ni WebRTC, ni MediaProjection, ni service de projection, ni permission `FOREGROUND_SERVICE_MEDIA_PROJECTION`. Le README Android décrit les parcours Support natifs comme non encore intégrés.
- Le navigateur Chrome Android ne prend pas actuellement en charge `getDisplayMedia()`; Safari iOS 27 a ajouté le support selon les données de compatibilité et tests publiés. L'application Android native ne peut donc pas être déclarée compatible partage écran sur la base de la recette web.
- Une vraie intégration Android native exigerait un parcours MediaProjection avec consentement OS à chaque session, foreground service de type `mediaProjection`, jeton à usage unique par session, transport WebRTC et signalisation/identité Bearer adaptés. Ce n'est pas couvert par le correctif de recette web et ne doit pas être simulé par une simple permission ajoutée au manifeste.

## Référence des preuves
- Android MediaProjection : documentation Android officielle, consentement par session et exigences foreground service Android 14+.
- Web Screen Capture : `getDisplayMedia()` exige un contexte sécurisé et une sélection explicite de surface par l'utilisateur.
- Safari iOS 27 : compatibilité corrigée dans MDN Browser Compat Data après tests sur appareil iOS 27.0.

Verdict fonctionnel web reste conditionné au nouveau pipeline de recette : refus OS, deux partages successifs dans le même appel, audio RTP soutenu et raccrochage UI réel. La compatibilité Android native reste une portée distincte, non encore implémentée.


## Ajustement préalable du contrat d'audit — 20 novembre 2026
- Revue de cohérence après ajout du scénario de refus et de partage répété : l'assertion E2E du refus doit vérifier `actor_user_id`, mais la requête de lecture de l'audit Client ne sélectionnait que `event_code,details`.
- Correction avant exécution du test : la sélection inclut maintenant `actor_user_id`. L'assertion reste inchangée : le refus OS doit être attribué au demandeur authentifié.


# Correction du second partage dans le même appel — 20 novembre 2026

## Diagnostic par contradiction — run E2E `44677756807` / commit `bd3bc53`
- Transport non défaillant : après arrêt manuel, le demandeur a envoyé 21 paquets RTP vidéo supplémentaires et l'Agent a reçu les mêmes 21 paquets.
- SDP non défaillant : le même transceiver vidéo reste `mid=0`, `currentDirection=sendonly` côté demandeur ; aucune renégociation n'est nécessaire.
- Piste non défaillante : receiver track côté Agent `readyState=live`, `muted=false`.
- UI en défaut : l'élément vidéo Agent restait `paused=true` et masqué. Le signal `screen-share-stopped` l'avait mis en pause. Au second partage, le receiver étant resté live/unmuted, aucun nouvel événement `unmute` n'arrivait ; le chemin de réactivation était absent.
- Les données excluent TURN, SDP, codec et capture locale : les nouvelles images arrivaient ; l'état de lecture/rendu côté Agent ne reprenait pas.

## Correction
- Le protocole privé inclut maintenant `screen-share-started` et `screen-share-stopped` avec l'identifiant de session.
- Après `replaceTrack(track)` et l'audit `screen_share_started`, le demandeur envoie le signal de démarrage. En cas d'échec de livraison, la capture est arrêtée et l'audit se clôt comme `unexpected_track_end`, sans faux événement de refus OS.
- L'Agent reprend le même élément/transceiver sans renégociation. Le lecteur reste transparent mais décodant jusqu'à ce que `requestVideoFrameCallback` prouve une nouvelle image (avance de `mediaTime` par rapport au dernier frame).
- L'arrêt invalide les callbacks en attente, met le lecteur en pause et masque l'aperçu. L'identifiant de session écarte un signal d'arrêt retardé visant une session plus récente.
- Le fallback sans `requestVideoFrameCallback` attend l'avancement réel de `currentTime`.
- L'E2E compare désormais `currentTime` avant/après le second partage, en plus des nouveaux compteurs RTP. Les anciennes dimensions vidéo ne suffisent plus.


## Ajustement du contrat de lecture distante — 20 novembre 2026
- Le contrat qualité statique attendait encore l'ancien callback `mute` réduit à `setRemoteScreenActive(false)`.
- Le composant remplace désormais ce handler par une annulation du frame callback, la sortie de l'état de décodage transparent et la désactivation de l'aperçu. Le contrat est aligné sur ces trois obligations de cycle de vie, sans supprimer de vérification.
- L'écouteur `ended` de la capture locale est installé après l'acquittement du signal de démarrage ; si le signal échoue, le rollback ne peut pas déclencher un deuxième arrêt utilisateur.


## Correction du typage du lecteur distant — 20 novembre 2026
- Le premier build après reprise du lecteur a signalé TS2339 : `HTMLVideoElement.srcObject` est de type `MediaProvider`, pas uniquement `MediaStream`.
- Le helper de reprise vérifie maintenant `srcObject instanceof MediaStream` avant d'accéder aux pistes vidéo. Il n'ajoute aucune hypothèse sur une source de type Blob ou MediaSource.


## Correction d'une assertion d'indices du journal — run E2E 44680310622
- Le parcours Client a prouvé l'audio soutenu (75–76 paquets RTP supplémentaires par sens et par pair), le refus du sélecteur, le premier partage/arrêt et le second partage sur le même transceiver avec de nouvelles images et paquets RTP.
- Replay a confirmé 7 événements ordonnés : refus OS (session A), puis consentement/démarrage/arrêt (session B), puis consentement/démarrage/arrêt (session C). Les trois identifiants étaient conformes et distincts.
- Le run a échoué uniquement parce que l'assertion comparait l'identifiant de la session B (index 1) à celui de la session C (index 4) tout en prétendant vérifier la cohérence interne de la première session.
- Correction : la recette compare désormais B aux événements 1/2/3, C aux événements 4/5/6, et B différent de C. Les raisons `user_stopped`, le refus `browser_permission_denied` et l'acteur demandeur restent exigés.
- Le contrat statique protège les correspondances d'indices correctes.
- Le scénario Comptable n'a pas encore été exécuté dans ce run, car l'assertion client a arrêté la recette avant la file centrale et le parcours professionnel.


# Vérification finale navigateur Client + Professionnel — 20 novembre 2026

## État de la branche et exécutions
- Branche : `main`.
- HEAD vérifié : `6f372bcfd0dda7d615bfaad4bfc1a724b741d959`.
- Run qualité : [44681037392](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/44681037392) — SUCCESS, TypeScript, lint, tests et build Next.js ; actionlint SUCCESS.
- Run Support Replay : [44681037772](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/44681037772) — SUCCESS ; build Replay, scénario Agents, tous les contrôles et nettoyages ont terminé sans échec.
- Migration d'arrêt automatique confirmée dans l'historique Supabase Replay sous `20261120032107_naxa_support_screen_share_auto_stop_system_actor`. Aucun changement Production et aucun déploiement.

## Preuves du run Support Replay 44681037772
- Audio Client ↔ Agent : 76 paquets RTP sortants et 75–76 entrants supplémentaires par pair pendant 1,5 s ; ICE/DTLS `connected`, candidat sélectionné `relay`, pistes live et lecteur audio actif.
- Refus du sélecteur OS : `NotAllowedError` simulé ; aucun aperçu actif, consentement re-demandé et audit `screen_share_denied` attribué au demandeur, motif `browser_permission_denied`.
- Première capture : 22 paquets RTP / 7 916 octets sortants et entrants, réception Agent 640×360.
- Deuxième capture sans nouvel appel ni renégociation : le même transceiver reçoit de nouvelles frames ; progression RTP confirmée. L'audit append-only contient exactement le refus puis deux séquences `consented → started → stopped`, avec un identifiant distinct par session et une raison `user_stopped` pour chaque arrêt.
- Raccrochage Client déclenché depuis le vrai bouton d'interface et confirmé côté serveur en 716 ms ; transition terminale et libération de l'appel actif vérifiées.
- Profil Professionnel Comptable ↔ Agent C : audio RTP soutenu (76 paquets par sens/pair sur 1,5 s), TURN relay ; vidéo 640×360, 25 paquets / 11 076 octets reçus par l'Agent.
- Le Comptable termine par le bouton réel « Raccrocher » en laissant la capture active. La clôture SQL déclenche l'arrêt automatique ; le test confirme l'événement `screen_share_stopped`, `actor_user_id IS NULL` et `reason=call_ended`, ainsi que la disparition de l'aperçu Agent.
- Les tests de file centrale, autorisations Agent, séparation RLS inter-Agent, suspension/révocation, Livechat et cycle de vie Agents passent.
- Les nettoyages Replay retirent les comptes et données temporaires de test ; les événements d'audit restent conservés sans contenu média.

## Cause racine du second partage et preuve de résolution
- Le run `44677756807` a isolé l'écart : le transceiver SDP et TURN étaient sains ; le receiver distant restait `live` et `muted=false`, mais le lecteur Agent était en pause. Le deuxième flux ne déclenchait donc pas un nouvel événement `unmute`.
- Le signal privé `screen-share-started` porte désormais l'identifiant de session. L'Agent reprend le même lecteur et le garde transparent pendant le décodage ; il ne réaffiche qu'après une nouvelle frame prouvée par `requestVideoFrameCallback` (avec fallback sur l'avancement réel de `currentTime`). Le signal d'arrêt annule les attentes en cours, et un identifiant ancien ne peut pas fermer une session plus récente.
- La preuve du run `44681037772` montre que la capture locale, le sender WebRTC et le transport n'étaient pas la cause : la correction ciblait le rendu distant et la reprise du lecteur.

## Portée de compatibilité et réserve appareils
- Le parcours Support navigateur Client + Professionnel est vert sur Chromium Desktop/Replay.
- `getDisplayMedia()` est une API de capture contrôlée par l'utilisateur ; la recette CI remplace le sélecteur système par une capture Canvas synthétique. Le refus `NotAllowedError`, la négociation WebRTC, les RTP, les cycles arrêt/reprise et le journal sont prouvés ; le sélecteur OS réel et les performances sur appareils physiques ne le sont pas.
- Safari sur iOS 27.0+ annonce le support de `getDisplayMedia()` dans les données de compatibilité mises à jour en octobre 2026 ; cela reste à valider sur un appareil NAXA réel.
- Chrome Android 157 est indiqué sans support de `getDisplayMedia()`. Le client Kotlin/Jetpack Compose NAXA n'intègre pas actuellement les appels Support ni une capture native MediaProjection/WebRTC. L'APK et l'émulateur Android compilent et passent leurs tests existants, mais ce n'est pas une preuve de partage écran Android.
- Pour Android natif, le futur chantier est distinct : assistance audio + signalisation native WebRTC + `ScreenCapturerAndroid`/MediaProjection, service foreground `mediaProjection`, consentement système à chaque session, arrêt sur callback `onStop`, verrouillage et raccrochage. Android 14+ interdit de réutiliser une même permission MediaProjection ou de créer plusieurs VirtualDisplay sur un même jeton.

## Verdict
- **VERT — parcours navigateur Web Support Client + Professionnel sur Chromium Desktop, incluant les cycles refus, partage répété, arrêt, clôture serveur et audit.**
- **NON VERT — compatibilité universelle tous appareils : Android natif reste non implémenté ; iOS réel et sélecteur OS réel restent sans recette physique.**
- Ne pas présenter le chantier complet multi-plateforme comme 100 % Vert tant que ces validations/implémentations ne sont pas clôturées.

# Programme maître E2E bulk transversal — Web / PWA / Android — 20 novembre 2026

## Décision de gouvernance et référence canonique

- Le catalogue exécutable de conception est désormais le document docs/recettes/RECETTES_E2E_BULK_TRANSVERSALES_GO_LIVE.md.
- Il comprend **17 lots B00 à B16**. Il remplace le découpage provisoire évoqué dans les échanges (B00–B22 / 23 lots) : ne pas maintenir deux nomenclatures concurrentes.
- Les recettes Client historiques R01–R09, les tests SQL, les scripts Browser/Replay et les tests Android existants sont des **preuves/sous-recettes réutilisables**. Ils ne sont ni exclus, ni réputés suffisants pour un parcours transversal. Toute nouvelle liaison entre espaces, rôles ou plateformes doit être rejouée.
- Une recette déjà exécutée est réutilisée comme preuve uniquement si son commit, son environnement, ses acteurs, son scénario et son résultat couvrent exactement le segment concerné. Une recette plus large doit rejouer les préconditions et les transitions inter-espaces qui la relient ; elle n'a pas à répéter aveuglément chaque test unitaire déjà valide.
- Périmètre d'exécution : Replay/CI/local isolé uniquement. Production inchangée. Aucun déploiement. Android distribué par APK depuis le site NAXA, jamais via Play Store.

## Couverture transversale obligatoire des univers

Les recettes bulk ne sont pas une collection de tests indépendants par espace. Chaque lot doit suivre un parcours métier de bout en bout entre les acteurs qui produisent, valident, consomment ou contrôlent la même donnée.

1. **Pharmacie** : Client → catalogue/offre → réservation/ordonnance → pharmacie → Promoteur/Responsable → Pharmacien → Gestionnaire stock/Magasinier → Caisse → Comptable → Livreur → Client → Administration NAXA si escalade.
2. **Parapharmacie** : ERP professionnel Parapharmacie, titulaire/Promoteur, Responsable et collaborateurs affectés. Le catalogue Client Parapharmacie demeure verrouillé tant que la décision métier ne change pas ; tester l'ERP professionnel ne déverrouille jamais l'univers Client.
3. **Bébé & Maman** : vérifier le verrou Client et l'absence d'effet métier ; tester seulement les fonctions professionnelles expressément autorisées. Aucun accès commercial implicite.
4. **Examens médicaux** : Client → centre → accueil → caisse → technicien laboratoire / biologiste / manipulateur imagerie / radiologue → responsable qualité / responsable sécurité → publication contrôlée des résultats → Client. Tester également agenda, équipements, dossiers, personnel, sécurité, comptabilité et messages du centre.
5. **Soins et prestations à domicile** : Client → catalogue/demande → titulaire indépendant / owner → manager → operator → disponibilité, affectation, exécution, suivi et clôture.
6. **Dispositifs médicaux connectés** : Client, appareil, mesures et alertes privées ; partage éventuel avec un professionnel explicitement habilité et consenti. Tester collecte, révocation du consentement et séparation des comptes.
7. **Services communs** : identité et cumul d'espaces, invitations/affectations, profil, notifications, messagerie, assistance, support agents, audit, administration, sécurité, fichiers, paiements et comptabilité selon les règles propres à chaque écosystème.

**Contradiction à lever dans B01 :** R06 affirme que le catalogue Client Parapharmacie et Bébé & Maman restent bloqués ; la route source /parapharmacie rend pourtant un composant UniverseCatalog. Le test doit prouver le verrou au niveau registre, middleware, Server Actions, API/RPC et RLS, et l'absence d'effets métier. L'ERP professionnel Parapharmacie est une qualification distincte : le tester ne déverrouille pas l'univers Client.

**Dispositifs connectés :** suivi privé, soumis à consentement ; ce n'est pas un catalogue commercial autonome.

**Examens :** les règlements sont directs auprès du centre ; NAXA ne collecte pas le prix de l'examen.

## Comptes professionnels à provisionner — aucun rôle générique

- **Pharmacie / ERP** : Promoteur/propriétaire, Responsable, Pharmacien, Gestionnaire stock, Magasinier si distinct dans la configuration, Caisse/Caissier, Comptable, Livreur. Prévoir au moins deux pharmacies, deux utilisateurs par rôle critique lorsque l'isolation ou la concurrence est testée, et deux Livreurs pour les affectations concurrentes.
- **Parapharmacie / ERP** : propriétaire/titulaire, Responsable et chaque fonction de personnel réellement disponible dans le modèle d'affectation Parapharmacie. Ne pas déduire la parité des rôles Pharmacie : dresser l'inventaire exact des rôles à partir du schéma, des politiques et des écrans Parapharmacie avant génération des comptes.
- **Centre d'examens** : comptes séparés pour les dix rôles : Responsable du centre, Accueil, Caissier, Comptable, Technicien laboratoire, Biologiste, Manipulateur imagerie, Radiologue, Responsable qualité, Responsable sécurité. Aucun compte partagé ne peut représenter plusieurs postes lors des tests de séparation des droits.
- **Soins à domicile** : titulaire indépendant/owner, manager, operator, plus Client distinct.
- **NAXA central** : Administrateur, Agent Support A et Agent Support B (pour vérifier les frontières de file et de dossiers), et comptes de supervision uniquement si le code expose ces fonctions.
- **Clients** : au moins Client A et Client B actifs, un profil incomplet, une session expirée, un profil global suspendu, un visiteur majeur et un cas de refus de déclaration d'âge.
- Comptes distincts et données isolées par écosystème ; aucune identité de démonstration ou donnée de test ne doit apparaître dans l'espace public.

## Matrice de plateformes : règle 3/3

Pour chaque parcours annoncé disponible sur les trois versions, exécuter séparément :
- **Web** : desktop et viewport mobile, navigation navigateur, rechargement, stockage, permissions, perte/retour réseau.
- **PWA installée** : installation réelle, lancement autonome, Service Worker, cache/version, mise à jour, notifications push, stockage, perte/retour réseau et redémarrage.
- **Android natif APK** : installation APK, parcours Kotlin/Compose, authentification, permissions système, stockage chiffré, tâches d'arrière-plan, redémarrage, notifications, caméra, Bluetooth et synchronisation.

Résultat par fonctionnalité : Web PASS + PWA PASS + Android PASS = 3/3. Si une plateforme ne propose pas la fonction, inscrire **NON IMPLÉMENTÉ / NON PARITAIRE** et ouvrir un blocage Go Live si la fonction est essentielle ou annoncée. Un build Android, un test de catalogue de rôles ou un E2E Chromium ne prouve pas la parité fonctionnelle native.

Les capacités intrinsèquement différentes (ex. partage écran système, Bluetooth, notifications, caméra, tâches en arrière-plan) ont une sous-recette technique spécifique à la plateforme et une preuve sur appareil réel. Le résultat d'un émulateur ou d'une capture synthétique est explicitement limité à ce qu'il démontre.

## Hors ligne — axe transversal à chacun des 17 lots B00–B16

- Ne pas limiter le hors ligne à la Caisse : injecter perte réseau, réseau instable, fermeture forcée, redémarrage, session expirée, changement de compte, suspension/révocation, retour réseau et conflit dans chaque espace qui autorise une opération locale.
- Classer chaque action : consultation cache (avec fraîcheur affichée), brouillon local, opération différée à revalider serveur, ou action exigeant une connexion. Une écriture locale n'est pas une validation métier.
- Prouver persistance locale, file durable, idempotence, ordre/sequence, absence de doublon, reprise partielle, isolation inter-compte, arbitrage de conflits, rejet des opérations devenues interdites, statut de synchronisation et audit serveur.
- **Web** : IndexedDB/storage et reprise après reload/fermeture du navigateur.
- **PWA** : Service Worker, cache, stockage durable, lancement offline, update du cache et reprise de Background Sync/fallback.
- **Android** : base locale sécurisée, file persistante, WorkManager/contraintes réseau, redémarrage appareil/processus, restrictions batterie, permission et reprise des transferts.
- Les opérations sensibles (paiement confirmé, approbation, suspension, validation clinique, publication de résultat, clôture comptable, acceptation/attribution de mission selon la règle métier) ne deviennent définitives qu'après décision serveur. Une session expirée ou un profil suspendu ne peut pas rejouer une commande locale pour contourner les droits.

## Contrat commun d'une recette bulk

Chaque scénario contient : identifiant stable ; lot ; univers ; plateforme et appareil/version ; rôles/comptes ; préconditions et fixtures ; action visible UI ; requête/API/RPC attendue ; tables/événements et RLS attendus ; notifications/fichiers ; variations offline ; assertions d'isolation/sécurité ; résultat après reconnexion/redémarrage ; nettoyage ; liens vers preuves antérieures réutilisées ; verdict et commit.

États autorisés : **PASS**, **FAIL**, **BLOCKED**, **NOT RUN**, **NOT IMPLEMENTED**, **NOT APPLICABLE JUSTIFIED**. Aucun statut vide ne vaut PASS. SQL seul ne prouve pas l'UI ; Playwright seul ne prouve pas l'intégrité transactionnelle ; build ne prouve pas l'E2E ; notification créée ne prouve pas sa réception ; simulateur ne prouve pas appareil réel.

## État historique vérifié avant la campagne — 20 novembre 2026 (REMPLACÉ PAR LES SNAPSHOTS DÉTAILLÉS CI-DESSOUS)

- Branche main, HEAD observé avant cette mise à jour : 7d88f8f72e8800f8c420a60f555fa250973c16eb.
- Catalogue bulk : 17 lots B00–B16, conception documentée. À cette date, la campagne n'avait pas encore démarré ; voir les résultats d'exécution ajoutés ci-dessous, qui prévalent. Le catalogue précise les scénarios et les dépendances ; il ne transforme pas les anciennes preuves en couverture globale.
- Ancien snapshot Replay (remplacé par le snapshot de la passe B00 ci-dessous) : 1 Admin, 9 Clients, 1 Promoteur et 10 pharmacies. Ne pas utiliser cet inventaire historique comme état courant.
- Le premier relevé ne fournissait pas de preuve d'affectations/invitations Centre. Le snapshot actualisé ci-dessous confirme 0 centre, 0 affectation et 0 invitation.
- Le même relevé n'a pas établi de couverture de comptes Parapharmacie professionnels. Leur inventaire et leur provisionnement sont à faire avant les recettes de rôle correspondantes.
- Support navigateur : run Replay 44681037772 et qualité 44681037392 documentés verts pour le parcours Chromium Client + Comptable/Agent, y compris audio RTP soutenu, refus du sélecteur simulé, partage répété, arrêt UI et audit. Portée strictement navigateur/Chromium ; sélecteur système réel et appareils physiques non prouvés.
- Android : le build natif ne suffit pas à valider les parcours. Le support natif Android (audio/partage écran) est documenté comme non implémenté ; l'E2E Support Android échoue sur le run de la campagne en cours. Ne pas déclarer la fonction Android paritaire.
- Des tests offline/POS et contrats SQL préexistants sont réutilisables comme sous-recettes, notamment les preuves ciblées 281/283/284. Elles ne remplacent pas le passage transversal Web/PWA/Android.
- Production : aucune requête d'écriture, migration ou déploiement effectué dans cette mise à jour.

## Point de reprise exact

1. Lire le catalogue maître B00–B16 et l'utiliser comme source canonique de la campagne.
2. Établir le manifeste de fixtures Replay avec identifiants Auth réellement provisionnés pour tous les rôles Pharmacie, Parapharmacie, Centre d'examens, Soins à domicile, Client, Admin et Support ; commencer par les dix postes du Centre d'examens et les rôles Parapharmacie manquants.
3. Faire l'inventaire exact des fonctions/affectations Parapharmacie depuis les tables, politiques RLS, Server Actions et routes ; ne pas copier la liste Pharmacie par supposition.
4. Construire la matrice de traçabilité scénario → UI → API/RPC → table/RLS → test existant → preuve manquante pour chaque lot.
5. Exécuter d'abord B00 (identité, cumul, session, affectation, révocation), puis les parcours transversaux dans l'ordre de dépendance défini par le catalogue. Pour chaque scénario, Web, PWA installée et APK sont trois exécutions distinctes.
6. Intégrer les injections hors ligne dans chaque lot, puis rejouer la campagne de résilience sur les trois versions et appareils physiques.
7. Maintenir Production intacte, aucun déploiement et aucun Play Store. Ne prononcer AU VERT global qu'après clôture des critères obligatoires, preuves 3/3, sécurité, pilote terrain et absence de blocage critique.

---

## Campagne bulk — première exécution B00 sur Replay — 20 novembre 2026

**Environnement contrôlé :** Supabase Replay `pwfftcsjyeibxxqhwysw`, statut `ACTIVE_HEALTHY`, PostgreSQL 17.11. Aucun accès ni aucune écriture Production. Aucun déploiement demandé ou effectué. Le code applicatif de référence observé par le catalogue est `d050f598fe9731753af4d2f3f4ea9956724cea09` ; les commits de continuité postérieurs sont documentaires/CI.

### Résultat réellement exécuté — sous-contrat B00-IDENTITY-01

Contrôles SQL en lecture seule, directement sur Replay :

| Assertion | Résultat |
|---|---:|
| Profils sans utilisateur Auth correspondant | 0 |
| Utilisateurs Auth sans profil correspondant | 0 |
| IDs de profils dupliqués | 0 |
| IDs Auth dupliqués | 0 |

**Verdict : PASS — cohérence référentielle Auth ↔ profiles (4/4 assertions).** Cela prouve la correspondance des identités présentes, pas le parcours complet B00, ni la capacité de connexion, le changement d'espace, l'invitation ou les permissions UI/API.

### Inventaire Replay constaté pendant cette passe

- 11 profils et 11 utilisateurs Auth correspondants : 9 profils `client`, 1 `promoteur`, 1 `admin`.
- 10 lignes `pharmacies`, 3 liens `promoteur_pharmacies`.
- 7 profils Client portent une `fonction_interne` métier (Livreur, Gestionnaire stock, Caisse, Responsable, Comptable, Pharmacien) ; ce champ seul ne prouve aucune affectation organisationnelle ni aucun espace opérationnel.
- 0 ligne `partners`, 0 `exam_centers`, 0 `exam_staff_assignments`, 0 `exam_staff_invites`.

**Contradiction importante avec l'ancien snapshot de continuité :** les données Replay actuelles ne contiennent pas les centres/affectations qui avaient été évoqués comme fixtures antérieures. Le snapshot exécuté ici prévaut ; ne pas réutiliser un ancien décompte pour déclarer B00/B02 prêts.

### Audit structurel B02 — personnel des centres

- Les dix valeurs de rôle sont contraintes dans `exam_staff_assignments`; la valeur `directeur` est exclue de `exam_staff_invites` et de `exam_assign_existing_staff`. Le provisionnement du Directeur est donc un chemin distinct à identifier/tester, pas une invitation ordinaire.
- L'ajout direct `exam_assign_existing_staff` exige un acteur `staff_manage`, un compte Client actif, complet, majeur et e-mail confirmé ; l'identifiant doit correspondre sans ambiguïté au username ou téléphone. L'auto-affectation est refusée. L'affectation est journalisée.
- L'invitation exige `staff_manage`, normalise l'e-mail et refuse les rôles hors des neuf rôles du personnel. L'acceptation exige une session du destinataire, un e-mail confirmé identique à l'invitation, un profil Client actif/complet/majeur, une invitation non expirée/non révoquée/non déjà utilisée et un centre non suspendu. L'affectation et l'acceptation sont journalisées.
- RLS est activé sur `exam_centers`, `exam_staff_assignments` et `exam_staff_invites`. `exam_staff_invites` n'a aucune policy directe ; les opérations prévues passent par les RPC publiques et leurs implémentations privées `SECURITY DEFINER`. L'audit des grants EXECUTE et les tests négatifs en contexte Auth restent à exécuter avant toute conclusion de sécurité.
- Le trigger de mise à jour des affectations interdit à un membre de modifier son centre, son utilisateur, son poste, son activation, sa révocation ou son auteur ; la gestion par un responsable exige `staff_manage`. Ce contrôle de code/DB n'est pas encore une preuve E2E de non-élévation.

### Verdict et blocage opérationnel

- **PASS partiel :** B00-IDENTITY-01, cohérence référentielle des 11 identités Auth/Profiles.
- **NON EXÉCUTÉ :** B00 cycle de session/changement d'espace/révocation multi-organisation ; B01 ; B02 ; toutes les variantes Web/PWA/Android.
- **BLOCKED pour les parcours Centre :** aucun partenaire ni centre ni affectation ni invitation n'existe dans Replay ; aucun compte Auth séparé pour les dix rôles Centre n'est provisionné. Les seules données observées ne permettent pas de tester l'accès métier du Directeur ou des neuf collaborateurs.
- **Aucune fixture n'a été créée** : les fonctions de provisionnement Auth disponibles, les identifiants de test utilisables et le parcours d'initialisation du Directeur doivent être établis avant les écritures. Ne pas fabriquer des profils SQL sans Auth, ni des affectations sans utilisateur authentifié. Les tests sont restés en lecture seule.
- **Aucune correction produit n'a été appliquée** : les éléments observés ne démontrent pas un défaut applicatif. Les politiques et fonctions nécessitent des tests Auth discriminants, pas une modification spéculative.

### Point de reprise exact

1. Identifier dans le dépôt le chemin supporté de création/confirmation des utilisateurs Auth de test et le bootstrap du Directeur de centre ; ne pas écrire directement des profils orphelins.
2. Résoudre les fixtures Replay multi-organisations (deux Promoteurs, Pharmacies, Parapharmacies, centres, Clients et deux Livreurs) en s'appuyant sur les parcours réels.
3. Provisionner les dix comptes Centre distincts ; tester séparément l'ajout direct et l'invitation acceptée pour les neuf rôles éligibles, et le bootstrap Directeur.
4. Exécuter les refus (auto-affectation, mauvais e-mail, invitation expirée/révoquée/consommée, compte incomplet/suspendu, doublon, accès inter-centre), puis les parcours positifs UI/RPC/RLS.
5. Rattacher chaque scénario aux preuves Web, PWA installée et Android natif ; ne pas passer à B03 tant que les gardes B00–B02 bloquantes ne sont pas démontrées.

---

## Campagne bulk — deuxième passe diagnostic B02 / Parapharmacie — 20 novembre 2026

**Périmètre :** audit SQL structurel complémentaire en lecture seule sur Supabase Replay `pwfftcsjyeibxxqhwysw`. Aucun enregistrement métier créé, aucune écriture Production, aucun déploiement.

### Résultat positif — chemin réel du Directeur Centre identifié

Le rôle `directeur` n'est pas une affectation ordinaire via formulaire/RPC. Le mécanisme réel est déclenché par les liens de direction du partenaire :

- À l'insertion d'un `exam_center`, le trigger `exam_centers_sync_partner_directors` appelle `private.exam_sync_partner_directors()`.
- Cette fonction récupère les membres du partenaire dont `member_role` est `owner` ou `manager`, et crée pour chacun une affectation `directeur` active si son profil est actif.
- À l'ajout ou changement d'un membre owner/manager, `private.exam_sync_new_partner_director()` synchronise l'affectation Directeur sur les centres du partenaire ; la suppression ou perte du rôle révoque les affectations Directeur correspondantes.
- La révocation du rôle Directeur par `exam_revoke_staff_assignment` est explicitement refusée : elle passe par le rattachement owner/manager du partenaire.

**Conclusion de diagnostic :** le chemin de bootstrap Directeur est maintenant identifié. La recette doit créer le partenaire, son membership owner/manager, puis le centre ; elle doit vérifier l'affectation automatique, sa non-duplication et sa révocation à la perte du rôle. Cela ne prouve pas encore son exécution en E2E, car Replay ne contient actuellement aucun partenaire ni centre.

### Résultat positif — modèle Parapharmacie identifié

Le RPC `naxa_grant_partner_professional_assignment` confirme les contrôles serveur suivants :

- Refus explicite du rôle `livreur` : circuit dédié exigé, conformément au périmètre du catalogue.
- Cible obligatoirement active, majeure, complète, consentante et avec e-mail Auth confirmé.
- Partenaire obligatoirement de type `parapharmacie`, actif et doté d'une architecture active.
- Responsable limité aux architectures `PARENTS_AINES_CADETS` et `HYBRIDE`, avec quota contrôlé sous verrou transactionnel.
- Le Promoteur doit être owner ; le Responsable ne peut affecter que la Caisse et doit posséder le privilège correspondant.
- Les limites de Caisse, les privilèges, les chevauchements de périodes, l'auto-affectation et le propriétaire lui-même sont contrôlés côté serveur.
- Une affectation crée/assure le membership partenaire puis écrit une ligne dans `naxa_partner_professional_assignments`.

Le RPC de révocation vérifie également le périmètre du partenaire, les privilèges, et limite le Responsable à la révocation des Caisses autorisées.

**Verdict : PASS structurel** pour l'identification des règles serveur Parapharmacie et l'interdiction Livreur. Ce n'est pas un PASS fonctionnel : aucune ligne partenaire/affectation n'existe sur Replay, et les parcours Auth/UI/RLS restent à exécuter.

### Point de sécurité à qualifier — schéma privé et fonctions SECURITY DEFINER

Les contrôles SQL montrent :
- `USAGE` du schéma `private` accordé aux rôles PostgreSQL `authenticated` et `anon`.
- `EXECUTE` accordé à `authenticated` sur plusieurs implémentations privées `exam_*_impl` définies `SECURITY DEFINER`, y compris création/acceptation d'invitation, liste, obtention du token et révocation.
- Les fonctions auditées contrôlent individuellement `auth.uid()` et `private.exam_has_capability(...,'staff_manage')` avant les opérations sensibles ; l'obtention du token est également bornée au centre, à l'invitation en attente et non expirée.
- Le réglage PostgREST `pgrst.db_schemas` n'est pas lisible depuis le contexte SQL utilisé ; on ne peut donc pas conclure ici que le schéma `private` est effectivement exposé à l'API REST.

**Verdict : BLOCKED / risque de configuration non tranché, pas vulnérabilité confirmée.** Il faut vérifier la liste des schémas exposés dans la configuration Supabase/API et tester les appels directs des fonctions privées avec un JWT utilisateur autorisé puis non autorisé. Si `private` est exposé, retirer `USAGE` et les `EXECUTE` directs non nécessaires aux rôles clients, puis conserver l'accès via les RPC publiques contrôlées ; faire ensuite les tests de non-régression. Ne pas modifier les ACL à l'aveugle.

### État actualisé

- **PASS :** B00-IDENTITY-01 (4/4 contrôles de cohérence Auth/Profiles).
- **PASS structurel :** mécanisme de synchronisation Directeur identifié ; règles serveur Parapharmacie et refus Livreur identifiés.
- **BLOCKED :** B00/B02 E2E, faute de partenaires, centres et affectations Replay ; aucune création de comptes Auth de test ni bootstrap exécuté.
- **BLOCKED sécurité :** exposition effective du schéma `private` et test des appels directs non établis.
- **NON EXÉCUTÉ :** parcours UI/RPC avec JWT de test, tests négatifs, Web/PWA/Android, lots B01 et suivants.

### Point de reprise exact

1. Trouver le chemin applicatif documenté de provisionnement Auth et du dossier partenaire sur Replay ; ne pas créer directement des lignes Auth/Profiles artificielles.
2. Provisionner via le parcours supporté un propriétaire Centre et son membership `owner`, puis créer un centre : vérifier le trigger et l'affectation Directeur.
3. Provisionner les neuf comptes distincts du personnel Centre ; exécuter ajout direct et invitation acceptée, refuss, révocations et isolation inter-centre.
4. Créer un partenaire Parapharmacie Replay par le flux métier ; tester toutes les fonctions autorisées, quotas, privilèges, expirations, chevauchements et refus Livreur.
5. Vérifier la configuration réelle des schémas API exposés et les ACL depuis la console/configuration Supabase ; tester l'accès privé direct avec JWT.
6. Mettre à jour le manifeste de fixtures et la matrice scénario → UI → RPC → tables/RLS → preuve avant d'ouvrir les lots suivants.


---

## Campagne bulk — troisième passe : chemins de provisionnement et sécurité API — 20 novembre 2026

**Périmètre :** inspection du code main et contrôles SQL en lecture seule sur Replay pwfftcsjyeibxxqhwysw. Aucun compte, partenaire, centre, invitation ou affectation créé. Aucune écriture Production et aucun déploiement.

### 1. Provisionnement Auth du personnel Centre — chemin applicatif confirmé

Fichier inspecté : src/app/centre-examens/actions.ts (blob a37c0761f709b305d7000c1e809d129613ecd644).

- createExamStaffAccount exige un acteur ayant la capacité staff_manage sur le centre.
- Pour un nouvel e-mail, la Server Action crée une invitation par exam_create_staff_invite, puis un utilisateur Auth via supabaseAdmin().auth.admin.createUser avec email_confirm:false, naxa_signup_pending:true et exam_staff_direct_pending:true.
- Le lien d'activation est transmis par e-mail. Le code réserve cet envoi automatique à Production ; hors Production, il demande une transmission manuelle du lien. Le flux Replay doit donc être testé avec un canal d'activation maîtrisé, sans prétendre qu'un e-mail Replay est envoyé.
- Pour un utilisateur existant, l'affectation directe n'est autorisée que si son profil Client est complet, actif et si l'e-mail Auth est confirmé ; sinon le flux invitation est utilisé.
- assignExamStaff appelle exam_assign_existing_staff. La liste des neuf rôles autorisés exclut directeur.

Fichiers complémentaires inspectés :
- src/app/api/auth/complete-signup/route.ts : finalisation du compte à partir d'un jeton Bearer Auth valide ; contrôle e-mail confirmé, profil Client, âge majeur, consentement, identifiant et téléphone.
- src/app/api/auth/signup-otp/verify/route.ts : vérification OTP et ouverture de session.
- src/app/(auth)/creation-compte/page.tsx : parcours d'inscription public ; ce parcours doit être exercé réellement pour valider l'activation, pas remplacé par une insertion SQL dans profiles.

**Conclusion :** le code de provisionnement et les préconditions sont identifiés. Le compte invité, l'e-mail d'activation, la finalisation du profil et l'acceptation d'invitation n'ont pas encore été exécutés sur Replay.

### 2. Création du partenaire Centre et du centre — contrat DB confirmé

Fonction Replay inspectée : public.admin_create_partner_dossier(uuid,text,text,text,text,text,text,numeric,numeric,text,bigint,text,jsonb).

Cette fonction SECURITY DEFINER :
- exige public.is_admin() pour l'acteur courant ;
- exige un titulaire existant dans auth.users et profiles, de rôle Client, actif, majeur selon la date camerounaise, âge vérifié, consentement accepté et e-mail confirmé ;
- crée le partenaire en statut pending, son univers désactivé, le membership owner du titulaire, le dossier administratif en attente ;
- lorsque p_universe_slug='examens', crée aussi automatiquement le exam_center en statut draft ;
- journalise l'événement dans audit_log sans modifier le statut global d'identité du titulaire.

Le flux applicatif de gestion du centre, dans src/app/partenaire/examens/actions.ts (blob 9184b771b79a0f4b991561196c1ba0b5f14f7532), permet ensuite au propriétaire/manager actif de créer un centre en brouillon. Ce flux alternatif ne remplace pas le bootstrap du dossier initial et son trigger Directeur doit être vérifié sur données réelles.

**Conséquence de recette :** pour le scénario initial le plus déterministe, utiliser un Client Replay existant, complet et confirmé comme titulaire, faire exécuter la fonction par un administrateur authentifié, puis vérifier le membership owner, le centre brouillon et l'affectation Directeur automatique. Aucun de ces actes n'a encore été exécuté.

### 3. Nouvelle photographie Replay — état toujours sans fixtures métier

Contrôle SQL séparé, 20 novembre 2026 : Auth users 11 ; profiles 11 ; partners 0 ; exam_centers 0 ; exam_staff_assignments 0 ; exam_staff_invites 0.

La cohérence Auth/Profiles reste à 11/11. L'absence de partenaires et centres confirme que le blocage E2E métier demeure ; aucune fixture ne doit être créée en contournant les flux Auth et Admin.

### 4. Qualification des droits du schéma privé — avancée, mais exposition API non résolue

Contrôle des fonctions private.exam_*_impl sur Replay : sept implémentations examinées sont SECURITY DEFINER ; EXECUTE est accordé à authenticated sur les sept ; EXECUTE n'est pas accordé à anon sur ces sept ; USAGE sur le schéma private est accordé à anon, authenticated et service_role.

Le réglage PostgREST n'est pas exposé dans les paramètres SQL consultables (pg_settings ne retourne aucun paramètre pgrst / db_schema dans ce contexte). La liste effective des schémas exposés à l'API ne peut donc pas être déduite de ces résultats. Les grants SQL seuls ne prouvent ni l'exposition REST ni l'inaccessibilité HTTP.

**Verdict sécurité : BLOCKED / configuration API non vérifiée.** Aucune vulnérabilité confirmée et aucune correction ACL appliquée. Il faut obtenir la configuration effective « Exposed schemas » du projet Replay, puis tenter des appels REST directs avec un JWT utilisateur de test autorisé et un JWT non autorisé. Si private est exposé, revoir les grants USAGE et EXECUTE en conservant les RPC publiques contrôlées, puis rejouer les tests positifs et négatifs.

### 5. État de la passe

- **PASS maintenu :** B00-IDENTITY-01, 4/4 contrôles référentiels lors de la première exécution ; état actuel Auth/Profiles 11/11.
- **PASS structurel ajouté :** chemin Auth d'invitation Centre identifié ; contrat de création du dossier partenaire et du centre identifié ; contrat d'acceptation et finalisation Auth identifié.
- **BLOCKED :** exécution réelle de ces flux, faute de session Admin/Responsable de centre contrôlée et de canal d'activation Replay confirmé.
- **BLOCKED sécurité :** liste des schémas API exposés et essais HTTP avec JWT non disponibles depuis les outils connectés présents.
- **NON EXÉCUTÉ :** toute recette métier B00/B01/B02 UI/RPC, tests négatifs avec JWT, PWA installée, Android natif et lots B03–B16.

### Point de reprise exact

1. Obtenir une session Admin de test et un Client Replay complet, actif, majeur et e-mail confirmé ; ne pas réutiliser un profil Promoteur comme titulaire.
2. Exécuter admin_create_partner_dossier dans le contexte d'une session Admin authentifiée, avec univers examens, puis contrôler le partenaire, le membership owner, le centre brouillon et le Directeur auto-affecté.
3. Exécuter le cycle complet de création/activation d'un compte invité Centre, finalisation de profil et acceptation d'invitation ; vérifier ensuite les neuf rôles, leurs refus et révocations.
4. Obtenir la configuration Exposed schemas de Replay et exécuter les appels REST privés avec JWT autorisé/non autorisé. Ne pas modifier les ACL avant cette preuve.
5. Documenter les identifiants de fixtures non sensibles, les préconditions et les preuves ; poursuivre B00–B02 jusqu'aux PASS requis avant B03.


### Complément de diagnostic — titulaires Replay éligibles — 20 novembre 2026

Contrôle SQL agrégé, sans exposer d'adresses ni d'identifiants personnels : sur les 9 profils Client Replay, **9/9 satisfont les préconditions SQL du titulaire partenaire** (profil actif, âge majeur vérifié, consentement présent, e-mail Auth confirmé). Aucun profil Client actif correspondant n'a d'e-mail non confirmé dans ce jeu de données. Cela lève le doute sur l'existence d'un titulaire technique pour le futur test Centre/Parapharmacie ; cela ne fournit pas de session Admin authentifiée et n'autorise pas à exécuter la fonction en contexte postgres, car son contrôle public.is_admin() dépend de l'identité JWT de l'appelant.

**Point de reprise affiné :** les données de titulaire sont disponibles. Le blocage restant pour initialiser le dossier Centre est l'obtention d'une session Admin de test et d'un appel authentifié de la Server Action/RPC. Ne pas contourner cette barrière par SQL direct.


---

## Campagne bulk — quatrième passe : advisory sécurité/performance et contrôle du rôle anon — 20 novembre 2026

**Périmètre :** Supabase Replay `pwfftcsjyeibxxqhwysw` (ACTIVE_HEALTHY, PostgreSQL 17.11), appels advisors et SQL en lecture seule. Aucune modification SQL/ACL, aucun fixture ajouté, aucune écriture Production, aucun déploiement.

### 1. Supabase Security Advisor — état observé

Résultats de l'advisor sécurité à 08:10:55Z :
- `rls_enabled_no_policy` : 73 tables RLS activé sans policy (niveau INFO). Cela bloque normalement l'accès direct via RLS, mais il faut confirmer pour chaque table que l'absence de policy est intentionnelle et que les flux nécessaires passent par des RPC contrôlées. Les tables privées/outbox et plusieurs tables sensibles sont concernées ; ce résultat n'est pas à lui seul une vulnérabilité.
- `anon_security_definer_function_executable` : 3 fonctions publiques SECURITY DEFINER accessibles à `anon` : `get_universe_catalog_v2`, `marketplace_offre_stock_disponible`, `marketplace_produit_visible`. Leurs définitions ont été lues. Elles exposent un catalogue/offre de marketplace et délèguent le calcul de stock à la fonction privée guarded ; elles ne réalisent pas d'écriture. Leur accessibilité anonyme paraît cohérente avec la consultation publique du Marketplace, mais reste à valider par contrat métier et test REST HTTP. Ne pas révoquer automatiquement l'accès anonyme sans vérifier le parcours public.
- `authenticated_security_definer_function_executable` : 262 fonctions publiques SECURITY DEFINER accessibles aux utilisateurs authentifiés (WARN). C'est un signal de revue de surface RPC, pas la preuve que 262 fonctions sont vulnérables. La revue doit prioriser les fonctions d'administration, paiements, rôles, stock, invitations et sécurité ; chaque fonction doit démontrer un contrôle serveur de rôle/périmètre.
- `auth_leaked_password_protection` : protection des mots de passe compromis via HaveIBeenPwned désactivée (WARN). Le réglage est au niveau Auth Dashboard et n'est pas modifiable/vérifiable par les outils Supabase connectés disponibles dans cette session. Il demeure un critère bloquant de sécurité tant que la preuve d'activation n'est pas fournie.

### 2. Contrôles SQL du catalogue public et des univers bloqués

Les deux conditions de verrouillage sont vérifiées pour Parapharmacie et Bébé & Maman :
- `universe.parapharmacie.enabled = false` ; `universes.parapharmacie.enabled = true`.
- `universe.bebe-maman.enabled = false` ; `universes.bebe-maman.enabled = false`.
- `universe.examens.enabled = false` (la ligne univers `examens` reste enabled, mais le feature flag bloque l'accès fonctionnel).

La fonction `get_universe_catalog_v2` vérifie le flag et l'état de l'univers avant d'émettre les lignes correspondantes. Sous `SET LOCAL ROLE anon`, l'appel de cette fonction a retourné 0 ligne pour `pharmacie`, `parapharmacie` et `bebe-maman` dans le Replay actuel ; `marketplace_produit_visible` a retourné `false` pour un UUID inexistant. L'inventaire Replay de ce test est vide en offres partenaires/pharmacies publiques (0 produit partenaire actif, 0 pharmacie publique éligible) ; 101 lignes de stock positif ne constituent pas une preuve d'offres publiables.

**Conclusion : PASS limité** pour le maintien du verrou fonctionnel par feature flags dans l'état courant ; **NON PROUVÉ** pour le test de non-contournement sur l'ensemble des couches (registry, middleware, Server Actions, API/RPC, RLS) et pour des offres réelles de test. La Parapharmacie professionnelle ERP doit rester testée séparément du verrou du catalogue Client.

### 3. Lecture directe des tables sensibles par anon

Une tentative réelle de SELECT sous `SET LOCAL ROLE anon` sur `public.naxa_payment_evidence_intake` a été rejetée par PostgreSQL avec `42501 permission denied for table`. Cela confirme que le rôle anon n'a pas le privilège SELECT sur cette table. La requête groupée sur d'autres tables sensibles a été interrompue dès cette première erreur ; aucune conclusion n'est donc tirée pour les autres tables à partir de cet essai. Le contrôle direct de `exam_staff_invites`, `naxa_livreur_invites`, `pharmacie_bebe_maman_produits` et des tables sécurité reste à faire individuellement avec vérification des ACL et du comportement RLS sous JWT.

### 4. Supabase Performance Advisor — dette technique observée

- 249 clés étrangères sans index couvrant (INFO).
- 25 policies RLS utilisant `auth.*` / `current_setting()` sans sous-select (WARN `auth_rls_initplan`).
- 48 cas de policies permissives multiples sur une même table/rôle/action (WARN) ; vérifier si les unions sont voulues ou si elles élargissent trop les accès.
- 143 index non utilisés (INFO, à interpréter avec prudence sur un environnement Replay peu sollicité).

Aucun index ni policy n'a été modifié. Il faut analyser la cardinalité, les requêtes, les règles d'accès et les plans avant toute correction ; ne pas supprimer des index sur la seule base de l'usage Replay.

### 5. Verdict de cette passe

- **PASS limité :** les flags Parapharmacie et Bébé & Maman sont désactivés ; le catalogue anonyme ne retourne aucune offre dans l'état Replay courant ; une table sensible testée refuse SELECT à anon.
- **BLOCKED :** protection des mots de passe compromis non activée/non vérifiée ; exposition réelle PostgREST et tests REST JWT toujours indisponibles ; audit des 262 RPC SECURITY DEFINER et des 48 cas de policies permissives incomplet.
- **À QUALIFIER :** 73 tables sans policy (souvent un refus par défaut attendu, à confirmer table par table) ; 249 index FK manquants ; 25 RLS initplan ; 143 index inutilisés.
- **NON EXÉCUTÉ :** parcours authentifiés de bout en bout, test HTTP de chaque RPC anonyme, matrice de non-contournement du verrou par univers, recettes E2E métiers, PWA et APK physique.

### Point de reprise exact

1. Depuis le Dashboard Supabase Replay, fournir la preuve de l'activation de la protection des mots de passe compromis et la liste exacte des schémas API exposés ; aucun outil connecté actuel ne donne ces réglages Auth/API.
2. Exécuter des appels REST HTTP avec anon key et JWT de test pour les trois RPC publiques ; vérifier qu'aucune donnée privée, pharmacie démo, stock non publié ou univers verrouillé n'est retourné.
3. Auditer prioritairement les RPC SECURITY DEFINER d'administration, paiement, staff/invitations, rôles, stock et sécurité, en reliant chaque fonction à son contrôle `auth.uid()`, rôle et périmètre ; tester les refus avec JWT non autorisé.
4. Vérifier individuellement les ACL et refus RLS des tables sensibles sans policy ; ne créer aucune policy générique pour faire disparaître l'advisor.
5. Continuer B00–B02 sur Replay avec les sessions de test authentifiées ; le provisionnement initial partenaire/centre reste bloqué tant qu'aucune session Admin test n'est disponible.


---

## Campagne bulk — cinquième passe : audit structurel du circuit Livreur — 20 novembre 2026

**Périmètre :** inspection des fonctions SQL Replay et de leurs privilèges EXECUTE. Aucune donnée métier modifiée ; aucun test d'écriture métier ; aucune écriture Production ; aucun déploiement.

### 1. Invitation et affectation Livreur — contrats serveur inspectés

Les fonctions suivantes sont `SECURITY DEFINER`, accessibles à `authenticated` et non à `anon` : `naxa_create_livreur_invite`, `naxa_accept_livreur_invite`, `naxa_revoke_livreur_invite`, `naxa_grant_livreur_assignment`, `naxa_livreurs_management_list`.

- Création d'invitation : exige une pharmacie active ; l'acteur doit être Promoteur valide avec pharmacie dans son réseau et privilège `ASSIGN_USER_TO_PHARMACY`, ou compte Pharmacie sur son établissement actif.
- Acceptation : exige session Auth, e-mail confirmé, profil Client actif/majeur/complet/consentant, invitation non expirée/non révoquée/non consommée et adresse e-mail identique ; l'invitant doit encore être autorisé ; un autre poste professionnel actif rend le compte inéligible ; crée l'affectation Livreur et sélectionne le rôle actif.
- Affectation directe : valide le candidat, l'âge, le consentement, l'e-mail, l'autorité Promoteur/Pharmacie, la portée de la pharmacie, le privilège, les périodes et les chevauchements. Le poste Livreur est exclu de la RPC générique d'affectation Parapharmacie.
- Le code prévoit une affectation dédiée permanente pour un profil Client autonome et une affectation temporaire de permanence pour certains membres du personnel déjà rattachés au périmètre autorisé. Les règles exactes de multi-pharmacie restent à confirmer par tests de sessions et de changement de rôle actif.

### 2. Mise à disposition de la mission — gate Stock confirmé dans le code

`naxa_delivery_make_available` exige une session, une pharmacie dans le périmètre de l'acteur, une commande valide, `livraison_confirmee_stock_at` renseigné, `preparation_statut='prete_au_retrait'`, un mode de paiement choisi et un paiement électronique vérifié (sauf espèces à la livraison). Elle délègue à une fonction interne non exécutable directement par `anon` ou `authenticated`.

La fonction interne contrôle en plus le rôle Gestionnaire de stock/Magasinier (ou Admin), la demande de livraison, le statut de commande, la préparation physique confirmée et le paiement ; elle crée la mission une seule fois, génère les offres aux Livreurs actifs de cette pharmacie et les notifications. Cela respecte structurellement la règle : le Livreur ne reçoit la mission qu'après préparation confirmée par Stock.

### 3. Acceptation, retrait et suivi — contrôles serveur inspectés

- `naxa_delivery_accept` exige le poste Livreur actif, la pharmacie active, la mission disponible dans cette pharmacie, une affectation Livreur active/non expirée, la préparation prête et le paiement sélectionné/vérifié.
- `naxa_delivery_pickup` exige le Livreur affecté, le statut accepté, la commande déclarée prête par Stock et le paiement vérifié ; la transition passe à `picked_up` et met à jour le suivi de livraison.
- Les actions GPS/arrivée/remise vérifient la mission et le Livreur actif ; la confirmation finale combine la confirmation du Livreur et celle du Client via `naxa_delivery_finalize_if_confirmed`.
- `naxa_delivery_tracking` filtre explicitement sur `client_id=auth.uid()` ; `naxa_delivery_my_missions` exige le rôle Livreur et l'affectation active ; `naxa_delivery_my_performance` agrège les offres du Livreur connecté.
- Les RPC du circuit Livreur examinées ne sont pas exécutables par `anon`. Les fonctions de rapprochement SMS et d'auto-confirmation paiement sont réservées au `service_role`.

### 4. Verdict du circuit Livreur

- **PASS structurel :** contrôle de l'autorité d'invitation/affectation, séparation du rôle Livreur, gate préparation Stock, gate paiement, acceptation liée à la pharmacie, restriction de consultation des missions, et suivi Client limité à sa propre commande.
- **NON PROUVÉ / BLOQUANT E2E :** aucune invitation réelle, acceptation, affectation multi-pharmacie, notification reçue, mission préparée, acceptée, retirée, suivie ou terminée n'a été exécutée sur Replay ; aucune preuve UI Web/PWA/APK n'a été obtenue. La présence des fonctions SQL ne suffit pas à certifier la fonctionnalité complète.
- **À vérifier :** idempotence et concurrence sur acceptation simultanée ; comportement quand un Livreur change d'espace actif ou perd son affectation pendant une mission ; révocation/suspension pharmacie en cours de livraison ; confidentialité des coordonnées/adresse/téléphone ; notifications push réelles ; synchronisation offline et redémarrage Android.

### Point de reprise exact

1. Dès qu'une session Promoteur/Pharmacie et un compte Client de test contrôlés sont disponibles, exécuter le cycle d'invitation Livreur et son acceptation ; vérifier l'affectation et l'exclusivité du rôle.
2. Préparer une commande via le Gestionnaire Stock, puis tenter la publication avant/après préparation et avant/après paiement : seuls les cas conformes doivent réussir.
3. Tester deux Livreurs en acceptation concurrente, refus, expiration, révocation, suspension pharmacie, changement de rôle actif et affectation multi-pharmacie.
4. Terminer le trajet avec les deux confirmations, vérifier la clôture, le stock, les paiements, les notifications et le suivi Client ; rejouer sur Web, PWA installée et APK Android physique.
5. Joindre les preuves UI, RPC, tables/events, notifications reçues, JWT et plateformes au manifeste E2E ; aucun statut fonctionnel Livreur ne doit être déclaré vert avant ces preuves.

---

## 10. Itération sécurité Replay — droits SQL par défaut et contrôles d'affectation (20/11/2026)

### 10.1 Constat initial et cause racine

- Inventaire SQL : **276 relations publiques** (tables, partitions, vues et relations assimilées) actuellement détenues par le rôle PostgreSQL `postgres`.
- Les ACL par défaut du propriétaire `postgres` accordaient à `anon` et `authenticated` un ensemble trop large de privilèges sur les nouvelles tables : notamment DML, `TRUNCATE`, `REFERENCES`, `TRIGGER` et `MAINTAIN`.
- Avant correction, les tables sensibles échantillonnées (`profiles`, `exam_staff_assignments`, `exam_results`, `reservations`) portaient effectivement ces droits pour `anon` et `authenticated`. Les politiques RLS de lecture examinées ciblaient `authenticated`, pas `anon`; les lectures anonymes de l'échantillon sensible avaient retourné zéro ligne. Cela ne neutralisait toutefois pas le privilège `TRUNCATE`, qui n'est pas filtré par RLS.
- Aucun chemin PostgREST d'exécution SQL arbitraire n'a été démontré : le constat est un **sur-privilège de rôle à supprimer**, pas la preuve d'une exploitation à distance.
- Aucune politique RLS `INSERT/UPDATE/DELETE/ALL` destinée à `anon` n'existe dans le schéma `public` au moment du contrôle. Les écritures anonymes directes ne sont donc pas un besoin produit identifié.

### 10.2 Correction source + Replay

- Migration versionnée ajoutée sur `main` : `supabase/migrations/20261120093000_harden_public_table_grants.sql`.
- Commit source : `30337fbf8aed3d939d777070a012b1a923460390`.
- Migration appliquée avec succès sur Replay sous le nom `harden_public_table_grants`, version enregistrée : `20261120083929`.
- La première tentative incluant les ACL par défaut du rôle `supabase_admin` a échoué avec `42501 permission denied to change default privileges`. La transaction a été abandonnée ; aucun changement partiel n'a été conservé. Le contrôle des propriétaires a établi que les 276 relations publiques courantes appartiennent à `postgres`. La migration source a donc été corrigée pour ne modifier que les ACL de `postgres`, propriétaire effectif des objets actuels. Les ACL futures de `supabase_admin` ne sont pas modifiées ; aucun objet public courant ne lui appartient.
- Aucun schéma métier, aucune ligne métier, aucune politique RLS et aucune donnée Replay n'ont été modifiés par cette migration.

### 10.3 Tests post-correction — Replay

| Contrôle | Résultat observé | Verdict |
|---|---|---|
| Tables publiques inspectées | 276 | PASS inventaire |
| Tables où `anon` garde INSERT/UPDATE/DELETE/TRUNCATE | 0 | PASS |
| Tables où `authenticated` garde TRUNCATE/REFERENCES/TRIGGER/MAINTAIN | 0 | PASS |
| SELECT anonyme sur l'échantillon de tables publiques | Privilège SELECT conservé ; zéro ligne sensible retournée | PASS limité Replay |
| Défauts futurs du rôle `postgres` | `anon`: SELECT seul ; `authenticated`: SELECT + DML, sans privilèges de maintenance | PASS |
| Table-sonde créée puis annulée dans une transaction | ACL attendues constatées ; transaction ROLLBACK | PASS |
| Migration enregistrée dans l'historique Replay | `20261120083929` | PASS |
| Contrôle des lectures anonymes avant/après | 0 ligne sur profils, résultats/contenus d'examens, affectations, réservations et produits partenaires | PASS limité aux données Replay présentes |

### 10.4 Contrôles d'affectation et de livraison

- `exam_staff_assignments` possède un trigger `exam_staff_assignment_guard`. Le membre ne peut pas modifier lui-même `user_id`, `center_id`, `role_key`, `is_active`, `revoked_at`, `assigned_by` ou `note`; les modifications de gestion exigent la capacité `staff_manage`. Cela protège structurellement la politique de mise à jour personnelle, mais ne remplace pas un test sous session Auth réelle.
- Les RPC Livreur vérifiées contrôlent le rôle actif, l'affectation et le périmètre pharmacie. `naxa_delivery_make_available` exige la préparation physique confirmée (`prete_au_retrait`) et un mode de paiement sélectionné/vérifié avant de publier une mission. `naxa_delivery_accept` revalide pharmacie active, mission disponible, préparation, paiement et affectation active. Ces éléments restent une **revue de code SQL**, pas un E2E fonctionnel.
- Les politiques SELECT multiples sur examens, profils et réservations sont des politiques séparées par persona. Leur nombre seul ne prouve pas une fuite ; les expressions RLS doivent être validées avec des JWT Client, personnel, Admin et inter-tenant.

### 10.5 État des alertes et blocages restants

Contrôle Supabase Security Advisor après migration :

| Alerte | Niveau / volume | État |
|---|---:|---|
| RLS activé sans policy | INFO / 73 | À justifier table par table ; ne pas ajouter de policy permissive par réflexe |
| Fonctions SECURITY DEFINER exécutables par anon | WARN / 3 | Revue individuelle des trois fonctions publiques de catalogue à achever |
| Fonctions SECURITY DEFINER exécutables par authenticated | WARN / 262 | Revue ciblée des RPC sensibles et des façades exposées à poursuivre ; l'alerte globale ne signifie pas 262 failles |
| Protection des mots de passe compromis désactivée | WARN / 1 | **BLOQUANT** jusqu'à preuve d'activation dans les paramètres Auth Supabase |

Autres limites non levées :
- Les ACL par défaut du rôle `supabase_admin` ne sont pas modifiables avec le rôle SQL de cette connexion (`postgres` non-superuser et non membre de `supabase_admin`). Aucun objet public courant n'en dépend ; si la plateforme crée ultérieurement des objets publics sous ce propriétaire, il faudra revoir leur ACL.
- Les tests SQL `SET ROLE anon` ne remplacent pas des requêtes REST PostgREST avec la vraie clé publique et des JWT représentatifs. Les tests Client/Personnel/Admin et les refus inter-tenant sous sessions réelles restent BLOQUÉS faute de sessions de test disponibles.
- L'interface Supabase Auth ne peut pas être réglée/vérifiée par les outils SQL utilisés ici : la protection contre les mots de passe compromis reste à confirmer dans le Dashboard.
- Les 73 tables RLS sans policy ne sont pas réputées vulnérables par défaut : l'accès direct est normalement fermé ; il faut confirmer leurs privilèges, leurs usages via fonctions SECURITY DEFINER et leur caractère interne.
- Les builds/tests Web, PWA installée, APK natif et appareils physiques restent distincts. Aucun résultat SQL ne vaut PASS de parité 3/3.

### 10.6 Gouvernance et reprise exacte

- Travail effectué sur `main` ; aucun nouveau branchement/PR.
- `vercel.json` relu : `git.deploymentEnabled.main=false`. Aucun déploiement n'a été lancé.
- Environnement modifié : Replay uniquement (`pwfftcsjyeibxxqhwysw`). Production non touchée.
- **Verdict :** correction ACL Replay **PASS** et migration source versionnée ; audit sécurité global toujours **PARTIEL / NON VERT**, pas de certification Go Live.

**Point exact de reprise :**
1. Examiner les 3 fonctions SECURITY DEFINER exécutables par `anon` (définition complète, grants, exposition REST et absence de fuite).
2. Poursuivre la revue des RPC SECURITY DEFINER sensibles (Admin, paiements, affectations, rôles, stock, livraison), en séparant les façades authentifiées des helpers internes.
3. Classer les 73 tables RLS sans policy par grants, propriétaire, exposition PostgREST et appels indirects.
4. Vérifier la protection des mots de passe compromis dans Supabase Auth Dashboard.
5. Obtenir des sessions Auth de test distinctes (Client A/B, Promoteur, Pharmacie, personnel, Admin) pour les tests REST/UI négatifs et positifs.
6. Reprendre les E2E Web/PWA/APK et les essais sur appareils physiques ; ne certifier aucun lot sans preuve du même commit candidat.

### 10.7 Revue des trois fonctions SECURITY DEFINER exécutables par anon

- `get_universe_catalog_v2(text)` : fonction SQL `STABLE SECURITY DEFINER`, `search_path` vide. Elle renvoie des champs de catalogue/offre destinés à l'affichage public (nom, marque, catégorie, description, photo, prix, quantité disponible, établissement), avec filtres d'état actif, publication, établissement visible/non-démo, disponibilité, dates et feature flags. Les univers Parapharmacie et Bébé & Maman sont conditionnés par leurs flags et publications ; les lignes pharmaceutiques sont filtrées par pharmacie active/visible/non-démo et offre de stock disponible. Aucun champ de compte, identité Client, paiement ou résultat médical n'est retourné dans la signature observée.
- `marketplace_offre_stock_disponible(uuid,uuid)` : façade SQL `STABLE SECURITY DEFINER`, `search_path` vide, délègue au helper privé `marketplace_offre_stock_disponible_guarded`. Celui-ci exige une pharmacie active, visible, non-démo et non archivée ; exclut les stocks sans mise à jour de quantité récente (48 h), les lots bloqués/expirés et les quantités réservées. Il ne renvoie que prix et quantité disponibles.
- `marketplace_produit_visible(uuid)` : fonction SQL `STABLE SECURITY DEFINER`, `search_path` vide ; retourne un booléen indiquant l'existence d'un stock lié à une pharmacie active, visible, non-démo et non archivée. Pas de donnée personnelle ou financière retournée. Ce booléen révèle uniquement une présence catalogue/stock agrégée, à conserver comme surface publique intentionnelle et à revalider si sa consommation applicative change.
- Test sous `SET LOCAL ROLE anon` : les trois fonctions ont été appelées avec identifiants inconnus ; `marketplace_offre_stock_disponible` n'a renvoyé aucune ligne et `marketplace_produit_visible` a renvoyé `false`. `get_universe_catalog_v2` a renvoyé 0 ligne pour Pharmacie, Parapharmacie, Bébé & Maman et Examens sur Replay.
- **Limite de preuve :** Replay ne contient actuellement aucune offre publique éligible ni produit partenaire actif ; ces résultats vides prouvent l'absence de fuite sur l'échantillon vide, pas le bon fonctionnement d'une offre publique réelle. Les scénarios positifs doivent être exécutés avec une fixture publique autorisée et les flags verrouillés.
- Verdict : **revue statique favorable / test négatif limité PASS / test positif BLOQUÉ par absence de fixtures**. L'alerte Advisor de 3 fonctions reste à justifier ou à faire disparaître par une configuration de grants explicitement validée ; ne pas révoquer EXECUTE sans vérifier les appels publics attendus côté Client.

### 10.8 Contrôle des 65 tables RLS sans policy et des vues publiques

- Requête indépendante sur `pg_class` + `pg_policies` : **65 tables/partitions publiques** ont RLS activé et aucune policy. Le chiffre 73 rapporté par un ancien passage Advisor n'est donc pas reproduit par l'inventaire SQL actuel ; conserver l'écart comme différence de périmètre/version du lint, et ne pas présenter 73 comme nombre actuel de tables.
- Pour les 65 tables sans policy, contrôle ACL individuel : aucun privilège direct `SELECT`, `INSERT`, `UPDATE` ou `DELETE` pour `anon` ou `authenticated`. Les tables concernées couvrent notamment les preuves de paiement, appareils, permissions caisse, invites, journaux de sécurité, données caméra, missions/livraisons, opérations offline et outbox notifications.
- Verdict : **PASS de fermeture de l'accès direct Data API** sur les 65 tables inspectées. Les accès indirects via fonctions `SECURITY DEFINER` restent à examiner selon leur fonction appelante et leurs contrôles ; absence de policy ne signifie pas que les helpers privilégiés sont automatiquement sûrs.
- Inventaire des vues publiques : 5 vues examinées, toutes avec option `security_invoker=true` ; les vues Marketplace exposées à `anon` ont également `security_barrier=true` lorsqu'observé. Cela évite le bypass RLS par privilège du propriétaire de vue.
- Test sous rôle `anon` : `exam_accounting_trial_balance` échoue avec `42501 permission denied for table exam_chart_accounts`, preuve que la vue ne contourne pas les privilèges/RLS des tables sous-jacentes. `marketplace_assurance_conventions` retourne 0 ligne sur les données Replay présentes. Les vues `client_achats` et `v_reservations_ca` ne sont pas accordées à anon.
- Limite : les résultats vides sur Replay ne prouvent pas le comportement avec données réelles. Les vues doivent être testées avec sessions JWT Client A/B, pharmacie A/B, comptable et Admin, en particulier les agrégats financiers par tenant.

### 10.9 Analyse ciblée des 262 fonctions SECURITY DEFINER exposées à authenticated

- Inventaire courant : **262** fonctions publiques `SECURITY DEFINER` avec exécution autorisée à `authenticated`, correspondant au volume de l'alerte Advisor examinée.
- Filtre statique des fonctions dont le corps ne contient pas directement `auth.uid()` : 10 fonctions. Ce filtre est un détecteur de revue, pas un verdict de vulnérabilité : plusieurs délèguent leur contrôle à des helpers qui lisent explicitement `auth.uid()`.
- Revue des 10 cas :
  - `assurance_import_simuler_mode` délègue à `assurance_import_simuler`, qui refuse si `auth.uid()` est nul, exige une fonction professionnelle admissible et vérifie le périmètre pharmacie.
  - `naxa_revoke_privilege` s'appuie sur `naxa_has_privilege` et `naxa_can_manage_privilege_target`. Le helper privé vérifie `auth.uid()`, profil actif, cible différente de l'acteur, affectation active, hiérarchie Promoteur/Responsable et périmètre pharmacie.
  - `naxa_set_caisse_status` délègue à `naxa_can_manage_team_member` et `naxa_can`; les deux contrôlent l'identité via `auth.uid()`, l'état actif, le périmètre pharmacie, la cible Caisse et le privilège de suspension/réactivation.
  - `pos_affichage_client_update` délègue à `can_operate_pharmacy`, qui vérifie la fonction métier issue de `auth.uid()`, le périmètre d'affectation et la pharmacie active.
  - `set_garde` passe par `my_pharmacie()` et `authorize()`; `my_pharmacie` dérive le rôle actif à partir de `auth.uid()`, et `naxa_has_privilege` refuse lorsque l'identité est absente.
  - `validites_pharmacies_admin` et `validites_promoteurs_admin` sont limitées par `is_admin()`, qui appelle le helper privé vérifiant le rôle métier du `auth.uid()`.
  - Les trois fonctions catalogue anonymes ont été examinées dans la section 10.7 ; elles sont des lectures publiques intentionnelles, limitées aux offres/établissements publiables.
- Les fonctions `_stats_admin` et `_stats_pharmacie` n'ont pas de grant EXECUTE à `anon`, `authenticated` ou PUBLIC dans l'ACL observée ; elles ne font pas partie des façades directement exposées identifiées par cette requête.
- Sur les fonctions examinées : aucune faille d'autorisation directe n'a été démontrée dans les corps/helpers lus. La revue ne couvre pas encore les 262 corps un par un, les chemins d'appel applicatifs, ni les essais négatifs sous JWT réels. **Verdict : revue ciblée favorable, audit global des RPC toujours PARTIEL.**

### 10.10 État consolidé après cette itération

| Contrôle | État |
|---|---|
| ACL directes des tables publiques après migration | PASS — 276 relations inspectées |
| 65 tables RLS sans policy | PASS — aucun accès direct anon/authenticated |
| Vues publiques examinées | PASS structurel — security_invoker ; un test anon refusé comme attendu |
| 3 RPC catalogue anon | PASS négatif limité ; positif bloqué faute d'offres Replay |
| 10 fonctions exposées sans auth.uid() direct | PASS de revue des helpers examinés ; pas encore E2E JWT |
| Revue exhaustive des 262 fonctions SECURITY DEFINER | PARTIEL |
| Protection Auth contre mots de passe compromis | BLOQUANT — réglage Dashboard non vérifié |
| Exposition réelle des schémas PostgREST | NON PROUVÉE par la connexion SQL seule |
| Tests JWT Client/Personnel/Admin et isolation inter-tenant | BLOQUÉS faute de sessions de test |
| E2E Web/PWA/APK + appareils physiques | NON TERMINÉS |

**Reprise exacte suivante :**
1. Examiner les fonctions SECURITY DEFINER restantes par lots métier (paiement, suspension/réactivation, profil/roles, réservation/stock, examen médical, livraison), en lisant les corps complets et helpers privés.
2. Vérifier les vues et fonctions exposées par PostgREST avec les vrais paramètres Dashboard, puis tester les réponses HTTP avec clé publique et JWT réels.
3. Faire activer et prouver la protection des mots de passe compromis dans Auth.
4. Provisionner les sessions de test par rôle sans inventer de comptes ni contourner les contrôles de création.
5. Exécuter les scénarios positifs/négatifs et inter-tenant sur Web, PWA installée et APK physique.

### 10.11 Réconciliation du lint RLS sans policy — 73 confirmés

- L'écart apparent entre les 65 tables publiques et l'alerte Advisor (73) est résolu : inventaire complet par schéma = **65 tables public + 8 tables private = 73**. Le contrôle précédent ne comptait que `public`.
- Les 8 tables `private` concernées sont des états/outbox internes : `client_product_availability_deliveries`, `client_product_availability_state`, `email_delivery_outbox`, `naxa_delivery_event_notification_dedup`, `naxa_offline_lww_config`, `notification_email_outbox`, `notification_push_outbox`, `pharmacy_lot_expiry_notification_dispatches`.
- ACL individuelles des 8 tables `private` : aucun privilège direct `SELECT/INSERT/UPDATE/DELETE` pour `anon` ou `authenticated`.
- ACL individuelles des 65 tables `public` : aucun privilège direct `SELECT/INSERT/UPDATE/DELETE` pour `anon` ou `authenticated`.
- Réconciliation : **73/73 tables RLS sans policy sont fermées en accès direct pour les rôles API contrôlés**. Cela justifie le lint INFO dans ce périmètre, sous réserve de vérifier les appels indirects privilégiés et la liste réelle des schémas exposés PostgREST.
- Le lint n'est donc pas une faille directe démontrée et aucune policy permissive ne doit être ajoutée pour faire disparaître l'alerte. L'action correcte est de conserver les tables internes fermées et d'auditer les fonctions SECURITY DEFINER qui les utilisent.


### 10.12 Revue ciblée des RPC sensibles — paiements, rôles, stock, examens et livraison (20/11/2026)

#### Périmètre et ACL observées sur Replay
- Projet contrôlé : Replay `pwfftcsjyeibxxqhwysw`, état `ACTIVE_HEALTHY`, PostgreSQL 17.11. Production non interrogée ni modifiée.
- Inventaire ciblé des fonctions `SECURITY DEFINER` publiques de paiement, abonnement, affectation/rôle et stock/examens/livraison : les façades utilisateur contrôlées ne sont pas exécutables par `anon`.
- Les façades métier prévues pour les utilisateurs sont exécutables par `authenticated` et portent des contrôles d'identité, de rôle, d'affectation ou de périmètre ; les fonctions d'ingestion/rapprochement/confirmation automatiques examinées sont réservées à `service_role` (non exécutables par `anon` ni `authenticated`).
- Cette séparation ACL ne prouve pas à elle seule que le serveur appelant une RPC `service_role` authentifie correctement l'utilisateur final : les call-sites serveur restent à relier et auditer.

#### Contrôles statiques ciblés
- **Paiement Client / livraison :** `naxa_client_set_delivery_payment_mode` exige `auth.uid()`, réservation du Client connecté, confirmation préalable de la livraison et état admissible ; `naxa_client_declarer_paiement_livraison` vérifie le propriétaire Client, le mode, l'état de commande, la référence et l'unicité dans la pharmacie. La variante `naxa_client_declarer_paiement_livraison_v2` est `service_role` uniquement.
- **Liste et confirmation de paiement :** `naxa_delivery_pending_payment_list` et sa variante v2 exigent l'acteur Caisse autorisé pour la pharmacie. `admin_confirmer_reglement_partenaire` exige que `p_admin = auth.uid()`, `is_admin()` et un profil Admin actif ; les façades Admin de liste/refus contrôlent également `is_admin()` et l'activité du profil. `partner_soumettre_reglement_abonnement` exige un profil actif et l'appartenance titulaire (`owner`) au partenaire concerné.
- **Frontière serveur paiement :** les fonctions de création/déclaration d'intention de paiement univers/commande, rapprochement SMS, capture et confirmation automatique sont ACL `service_role` uniquement dans l'inventaire consulté. Leur appelant serveur et l'association stricte entre JWT entrant, réservation/partenaire et paramètre Client restent à vérifier dans les routes/Edge Functions.
- **Rôles et affectations :** `naxa_select_active_role` exige une session Auth et un profil actif ; le corps vérifie les droits de sélection selon l'affectation, le membre titulaire, l'état du partenaire, l'univers et le paiement confirmé. `naxa_grant_livreur_assignment` exige une session, une cible active/majeure/complète/consentante avec e-mail confirmé, une pharmacie active et une autorité Promoteur/Pharmacie/Admin conforme au périmètre. `naxa_revoke_professional_assignment` exige une session, une affectation active et une autorité hiérarchique ou Admin. `naxa_set_professional_assignment_status` passe par les privilèges serveur de suspension/réactivation Caisse.
- **Stock :** les façades inspectées (`gestionnaire_stock_commande_preparation`, `gestionnaire_stock_confirmer_demande_livraison`, `offline_stock_set_quantity`, gestion des lots et sessions de stock) contrôlent session, pharmacie cible, affectation/privilège Stock et état de l'objet ; le chemin de livraison reste conditionné à la préparation et au paiement requis.
- **Examens :** `book_exam_appointment` exige un Client actif connecté, un créneau ouvert/non expiré et disponible, un seul choix service/pack ; les RPC de gestion des statuts de centre/pack/service exigent un Admin actif et le respect des flags/états de publication. Les fonctions de dispatch de rappels sans grant utilisateur sont réservées au traitement serveur.
- **Caisse POS :** `vente_ajouter_paiement` exige une session, une vente brouillon et `is_admin()` ou `can_operate_pharmacy()`; les modes électroniques sans confirmation opérateur intégrée sont explicitement refusés.

#### Test négatif sans JWT — rôle PostgreSQL authenticated
Transaction de test annulée par ROLLBACK ; `current_user=authenticated`, `auth.uid()=NULL`. Résultats observés :
| RPC appelée sans session | Réponse observée | Verdict |
|---|---|---|
| `naxa_select_active_role('client',NULL,NULL)` | `Connexion requise` | PASS refus sans identité |
| `naxa_grant_livreur_assignment(...)` | `Connexion requise` | PASS refus sans identité |
| `naxa_client_set_delivery_payment_mode(...)` | `Connexion requise` | PASS refus sans identité |
| `naxa_delivery_pending_payment_list(...)` | `La liste des paiements est réservée à la Caisse active de cette pharmacie` | PASS refus sans acteur Caisse |

Aucune mutation n'a été conservée. Ce test ne remplace pas un appel PostgREST avec JWT signé, ni les tests positifs/negatifs multi-tenant avec comptes Client/Promoteur/Pharmacie/Caisse/Admin.

#### Contradictions, limites et verdict
- Aucune vulnérabilité exploitable n'est démontrée par cette passe sur les façades et chemins explicitement inspectés ; les contrôles de rôle et de périmètre sont présents dans les définitions SQL examinées.
- Le filtre de nom et les extraits SQL ne constituent **pas** une revue exhaustive des 262 fonctions `SECURITY DEFINER`. Les dépendances de helpers, fonctions appelantes, vues, routes serveur et appels service_role ne sont pas tous cartographiés.
- Le Security Advisor relancé après les contrôles conserve les mêmes constats : 73 RLS sans policy (INFO), 3 fonctions catalogue `SECURITY DEFINER` exécutables par anon (WARN), 262 fonctions `SECURITY DEFINER` exécutables par authenticated (WARN) et protection des mots de passe compromis désactivée (WARN). Ces volumes sont des alertes de surface, pas 265 failles prouvées.
- **Verdict : PASS limité de revue statique et des refus sans JWT ; revue exhaustive des RPC = EN COURS ; tests avec JWT réel = BLOQUÉS ; sécurité globale = NON VERTE.**
- Aucune correction ACL supplémentaire n'est justifiée sur les RPC inspectées à ce stade ; ne pas révoquer globalement les grants `authenticated` ni déplacer les façades métier sans cartographie des usages.

#### Point exact de reprise
1. Auditer les routes API/Server Actions/Edge Functions qui appellent les RPC `service_role` de paiement : vérifier l'identité JWT entrante, le lien Client/commande/partenaire, les paramètres acceptés et l'absence d'IDOR.
2. Poursuivre la revue des autres fonctions `SECURITY DEFINER` par domaines (POS/comptabilité, résultats d'examens, données Client/santé, stockage et notifications), en remontant chaque helper.
3. Obtenir des sessions Auth de test distinctes et exécuter les cas positifs/négatifs/inter-tenant via PostgREST.
4. Faire activer et vérifier dans Auth Dashboard la protection contre les mots de passe compromis.
5. Reprendre les recettes UI Web/PWA/APK et appareils physiques ; aucun PASS SQL ne certifie la parité utilisateur.


### 10.13 Correction d'un contrôle de suspension dans les transitions de réservation universelle (20/11/2026)

#### Contradiction et cause racine
- La revue de `public.transition_universe_reservation(uuid,text)` a révélé que le booléen Admin était calculé avec `profiles.role='admin'` sans condition `profiles.actif=true`.
- Le contrôle des membres partenaire vérifiait le lien et le rôle (`owner/manager/operator`) mais ne vérifiait pas explicitement `partners.status='active'`.
- La fonction ne refusait pas en amont un profil globalement suspendu. Cela contredisait la règle NAXA selon laquelle `profiles.actif` est indépendant des rôles/adhésions et prévaut sur l'accès aux espaces.
- Aucun accès non autorisé n'a été démontré sur des données métier réelles ; il s'agissait d'une faiblesse de contrôle statique, corrigée avant de déclarer le parcours conforme.

#### Correction appliquée
- Migration source créée sur `main` : `supabase/migrations/20261120103000_guard_active_profile_universe_reservation.sql`.
- Migration appliquée sur Replay uniquement : `guard_active_profile_universe_reservation`.
- La fonction vérifie désormais, avant lecture/transition, que `auth.uid()` existe et que le profil global est actif.
- Le rôle Admin est reconnu uniquement si le profil correspondant est actif.
- La gestion partenaire exige une adhésion autorisée et un partenaire dont `status='active'`.
- `search_path` de la fonction `SECURITY DEFINER` est désormais vide ; les objets utilisés sont qualifiés par schéma.
- Les grants ont été réaffirmés explicitement : `authenticated` et `service_role`, sans accès `anon`/PUBLIC.

#### Tests Replay
Tests exécutés dans une transaction annulée par `ROLLBACK`, en simulant la revendication JWT PostgreSQL `request.jwt.claim.sub` sous le rôle `authenticated` (ceci n'est pas un JWT signé ni un appel HTTP PostgREST) :
| Cas | Résultat observé | Verdict |
|---|---|---|
| Profil Admin actif, réservation inexistante | `Réservation introuvable` — le contrôle d'activité laisse passer l'identité active jusqu'au contrôle de ressource | PASS limité |
| Même profil temporairement passé à `actif=false` dans la transaction | `Profil inactif ou suspendu` avant recherche de la réservation | PASS |
| ACL `anon` | `EXECUTE=false` | PASS |
| ACL `authenticated` | `EXECUTE=true` | PASS attendu |
| Configuration fonction | `search_path=""` | PASS |

La transaction a été annulée ; le profil Admin n'a pas été suspendu durablement et aucune réservation/stock n'a été modifié.

#### Vérifications complémentaires et limites
- Le Security Advisor Replay relancé après migration conserve les mêmes catégories/volumes globaux : 73 tables RLS sans policy (INFO), 3 fonctions catalogue SECURITY DEFINER accessibles à anon, fonctions SECURITY DEFINER accessibles à authenticated et protection des mots de passe compromis désactivée. La correction ne vise qu'une fonction et ne peut pas faire disparaître les alertes générales.
- Aucun test positif complet de réservation/confirmation/préparation/retrait n'est possible sur Replay dans cette passe : aucun jeu de réservation/produit partenaire admissible n'a été créé et aucun JWT signé de rôle métier n'est disponible.
- **Verdict : correction SQL appliquée et vérifiée sur Replay ; garde de suspension PASS sur test simulé ; E2E métier signé/non simulé = NON EXÉCUTÉ ; sécurité globale = NON VERTE.**

#### Point exact de reprise
1. Continuer l'audit des RPC restantes en priorité sur les fonctions de transition d'état et les chemins de données sensibles.
2. Vérifier les call-sites serveur et l'authentification des appels `service_role` de paiement.
3. Obtenir des identités Auth de test réelles pour les scénarios multi-tenant.
4. Fermer la configuration Auth de protection des mots de passe compromis et refaire les tests Web/PWA/APK.


### 10.14 Correction du contrôle de suspension dans les transitions de prestations à domicile (20/11/2026)

#### Contradiction et cause racine
- La revue de `public.transition_home_service_request(uuid,text)` a montré que la fonction exigeait une identité Auth, mais ne vérifiait pas directement l'activité globale du profil avant de traiter la demande.
- La branche d'annulation par le Client (`client_id = auth.uid()`) pouvait donc être atteinte sans contrôle `profiles.actif`, même si le contrôle de l'adhésion partenaire vérifiait déjà un profil actif.
- Une suspension globale doit bloquer également les actions Client de cette fonction.

#### Correction appliquée
- Migration source créée sur `main` : `supabase/migrations/20261120104500_guard_active_profile_home_service_transition.sql`.
- Migration appliquée sur Replay uniquement : `guard_active_profile_home_service_transition`.
- Ajout d'un contrôle global `profiles.id=auth.uid() AND profiles.actif IS TRUE` avant la lecture et toute transition.
- `search_path` reste vide et les références d'objets sont qualifiées.
- ACL confirmées : aucun `EXECUTE` pour `anon`, `authenticated` conserve l'exécution attendue.

#### Test Replay
Transaction annulée par `ROLLBACK`, rôle PostgreSQL `authenticated`, revendication `request.jwt.claim.sub` simulée (pas de JWT signé/PostgREST) :
| Cas | Résultat | Verdict |
|---|---|---|
| Profil actif, demande inexistante | `Demande introuvable` | PASS limité : identité active acceptée jusqu'au contrôle de ressource |
| Profil temporairement suspendu dans la transaction | `Profil inactif ou suspendu` | PASS : refus avant lecture métier |
| ACL `anon` / `authenticated` | `false / true` | PASS attendu |
| `search_path` | vide | PASS |

Aucune modification de profil n'a persisté et aucune demande n'a été modifiée.

#### Verdict
**Correction appliquée et testée sur Replay ; garde de suspension PASS sur test de revendication simulée ; E2E métier avec JWT signé = NON EXÉCUTÉ ; sécurité globale = NON VERTE.**

#### Point exact de reprise
Poursuivre l'examen des fonctions de transition Client/Partenaire et des fonctions qui acceptent un identifiant d'utilisateur en paramètre, en vérifiant systématiquement le statut global du profil et le statut du partenaire avant toute mutation.


### 10.15 Durcissement des helpers d'autorisation globale — profil suspendu (20/11/2026)

#### Audit et contradiction
- La revue des fonctions de transition a confirmé plusieurs protections correctes :
  - `transition_exam_appointment` délègue à `private.exam_has_capability`, qui vérifie l'identité courante, l'affectation active, `profiles.actif=true` et le paiement partenaire confirmé.
  - `gestionnaire_stock_inventaire_annuler` et `gestionnaire_stock_reservation_annuler` vérifient explicitement le profil actif et le périmètre/affectation pharmacie.
  - `naxa_universe_cancel_payment_intent` est exécutable uniquement par `service_role` et vérifie que le Client fourni correspond au propriétaire de la réservation.
  - `naxa_support_call_transition` est également réservé à `service_role`. Son appelant serveur doit encore être audité pour garantir que `p_actor_user_id` est lié à l'identité authentifiée et non simplement repris d'un paramètre client.
- Une faiblesse transversale a été identifiée : `private.is_admin()` déduisait le rôle via `private.naxa_business_function(auth.uid())` sans contrôler directement `profiles.actif`. De même, le raccourci Admin de `private.naxa_has_privilege()` pouvait retourner `true` sans garde globale explicite.
- Cette faiblesse affectait notamment `vente_annulation_decider`, qui s'appuie sur `public.is_admin()` pour autoriser la décision d'annulation. Un profil Admin suspendu pouvait donc encore être reconnu comme Admin par ce chemin.
- Cause racine : le résolveur de fonction métier retourne le rôle enregistré indépendamment de l'état global du profil ; les helpers d'autorisation partagés doivent donc imposer eux-mêmes l'activité globale avant d'accorder un privilège.

#### Correction appliquée
- Migration créée sur `main` : `supabase/migrations/20261120110000_guard_suspended_profiles_in_authorization_helpers.sql`.
- Commit de création de la migration : `c42cb14befa4221705e87ab9cf45b9a347fe3a31`.
- Migration appliquée avec succès sur Replay uniquement : `guard_suspended_profiles_in_authorization_helpers`.
- `private.is_admin()` exige maintenant un profil correspondant à `auth.uid()` avec `actif=true` avant de reconnaître le rôle Admin.
- `private.naxa_has_privilege()` refuse immédiatement toute identité absente ou tout profil inactif, avant le raccourci Admin et avant le calcul des droits métier.
- Les deux fonctions conservent `SECURITY DEFINER`, `search_path=''` et leurs grants attendus ; aucun accès `anon` n'est accordé.
- Aucun changement de données métier, de politique RLS ou de configuration Production.

#### Tests Replay
Test exécuté dans une transaction annulée par `ROLLBACK`, avec rôle PostgreSQL `authenticated` et revendication `request.jwt.claim.sub` simulée (pas un JWT signé ni un appel HTTP PostgREST) :
| Cas | `private.is_admin()` | `naxa_has_privilege('MANAGE_ACCOUNTING',...)` | Verdict |
|---|---:|---:|---|
| Profil Admin actif | `true` | `true` | PASS |
| Même profil temporairement suspendu dans la transaction | `false` | `false` | PASS |

Vérifications ACL/configuration après migration :
- `anon EXECUTE=false` sur les deux helpers.
- `authenticated EXECUTE=true` et `service_role EXECUTE=true`, conformément à l'usage existant.
- `search_path` vide sur les deux fonctions.
- La transaction a été annulée ; l'état du profil Admin est inchangé après le test.

#### Verdict et limites
- **PASS** : correction centrale appliquée sur Replay ; profil Admin actif conservé ; profil Admin suspendu privé de la reconnaissance Admin et du raccourci privilège.
- **PASS limité** : fonctions de transition examinées ci-dessus ; la vérification des fonctions et call-sites n'est pas exhaustive.
- **BLOQUÉ** : preuve PostgREST avec JWT signé et parcours fonctionnel réel ; audit du call-site serveur de `naxa_support_call_transition` et des appels `service_role` de paiement.
- **Sécurité globale : NON VERTE.** La correction ne ferme pas les alertes restantes de l'Advisor, les 262 fonctions `SECURITY DEFINER` n'ont pas toutes été revues, et la protection Auth contre les mots de passe compromis reste désactivée.

#### Point exact de reprise
1. Auditer les call-sites serveur de `naxa_support_call_transition` et des RPC paiement `service_role` ; l'acteur doit être dérivé du JWT validé côté serveur et lié à la ressource, jamais accepté librement depuis le client.
2. Continuer la revue des fonctions `SECURITY DEFINER` par domaine, en priorisant les chemins sans appel à `naxa_scope_allows`, `naxa_active_role_pharmacy` ou un contrôle équivalent.
3. Obtenir des comptes/sessions Auth réels et tester les refus/accès autorisés via PostgREST, y compris les scénarios multi-tenant.
4. Faire activer la protection contre les mots de passe compromis dans Auth Dashboard et vérifier le résultat.
5. Reprendre les E2E Web/PWA/APK et les tests sur appareils physiques ; aucun résultat SQL ne remplace ces preuves.


### 10.16 Reprise de la campagne selon le catalogue maître bulk — checkpoint B00/B01/B02 (20/11/2026)

#### Règle de pilotage
- La priorité d'exécution est désormais le catalogue maître `docs/recettes/RECETTES_E2E_BULK_TRANSVERSALES_GO_LIVE.md`, lots B00 → B16 dans l'ordre prescrit.
- Les audits ponctuels de sécurité sont rattachés aux scénarios du lot concerné ; ils ne remplacent plus la progression bulk.
- Environnement utilisé : Supabase Replay `pwfftcsjyeibxxqhwysw`, requêtes SQL en lecture seule. Aucune donnée métier ou fixture n'a été modifiée pendant cette passe.

#### B00 — Identité, cycle de vie, sessions et changement d'espace
- Snapshot Auth/Profile : 11 utilisateurs Auth, 11 profils, 11 emails confirmés ; 0 Auth sans profil et 0 profil sans Auth.
- Les 11 profils sont actifs, avec âge vérifié et consentement enregistré ; répartition des profils : 9 Client, 1 Promoteur, 1 Admin.
- La table des contextes actifs contient 10 rôles métier ; aucun profil n'a plusieurs contextes actifs. L'Admin n'est pas représenté dans cette table de contexte professionnel.
- Verdict : **PASS référentiel limité** pour l'intégrité Auth/Profile ; **PARTIEL** pour la sélection/changement de rôle, les sessions et la révocation, non testés par ces requêtes. Aucun JWT signé ni parcours UI n'a été utilisé.

#### B01 — Registre des univers, routes, droits et verrous
- Contrôle en bulk des flags Replay :
  - Parapharmacie : feature flag `false`, registre `universes.enabled=true` — contradiction ; le verrou Client reste la règle métier.
  - Bébé & Maman : `false/false` — cohérent avec le verrou.
  - Examens : feature flag `false`, registre `true` — contradiction à résoudre au regard du lancement prévu dans le catalogue maître.
  - Prestations : feature flag `false`, registre `true` — contradiction à résoudre au regard du lancement prévu.
  - Suivi : `false/false`.
- Les requêtes catalogue n'ont retourné aucune ligne pour les univers interrogés dans ce Replay sans fixtures éligibles. Un UUID produit inconnu retourne `marketplace_produit_visible=false`.
- Verdict : **FAIL configuration** pour les incohérences Parapharmacie/Examens/Prestations ; **PARTIEL** sur le verrou serveur et les parcours positifs, car le Replay ne possède pas de données admissibles pour démontrer les deux côtés du comportement.
- Aucune modification de feature flag n'a été effectuée : vérifier les consommateurs applicatifs et la décision de lancement avant correction.

#### B02 — Organisations, équipes et délégations
- Replay : 1 partenaire actif, 1 adhésion partenaire, 0 affectation professionnelle partenaire ; 10 pharmacies actives dont 9 démo ; 9 affectations professionnelles Pharmacie actives ; 0 centre d'examens ; 0 affectation/personnel Centre ; 1 invitation Livreur historique, 0 invitation en attente.
- Contrôles d'intégrité : 0 affectation active vers un profil ou une organisation absent/inactif ; 0 profil avec plusieurs contextes de rôle actifs ; 0 affectation active expirée. Cinq affectations actives concernent des pharmacies démo.
- Verdict : **PASS structurel limité** sur les gardes contrôlées ; **BLOQUÉ** pour l'E2E multi-organisations, le Centre d'examens et les dix rôles séparés, faute de cohortes et de sessions réelles.
- Aucun compte, centre, partenaire ou affectation n'a été créé pendant cette passe.

#### Mise à jour du catalogue maître
- Le journal d'exécution a été ajouté au catalogue maître bulk sur `main`, section 10.
- Commit : `a5e889522e22025f0654ec24ef9b31e600bf3d90`.
- Le journal contient les IDs de preuve `B00-SQL-IDENTITY-SNAPSHOT-01`, `B00-SQL-ROLE-CONTEXT-02`, `B01-SQL-UNIVERSE-FLAGS-01`, `B01-SQL-PUBLIC-CATALOG-02`, `B02-SQL-ORG-ASSIGNMENT-INTEGRITY-01` et `B02-SQL-ASSIGNMENT-GUARDS-02`.

#### Verdict global et point exact de reprise
- B00 : PASS limité (intégrité référentielle), reste partiel pour les sessions et le changement d'espace.
- B01 : FAIL/PARTIEL ; contradictions de configuration non corrigées, preuve positive catalogue absente.
- B02 : BLOQUÉ pour l'E2E complet par manque de cohortes multi-organisations et de Centre.
- B03–B16 : non exécutés dans cette passe ; ne pas les marquer verts.
- **NAXA reste NON CERTIFIÉE Go Live.**
- Prochaine exécution : compléter B00 avec des sessions Auth réelles et parcours Web/PWA/APK ; résoudre B01 après vérification des consommateurs de flags ; préparer les fixtures synthétiques isolées nécessaires à B02 (deux organisations distinctes, Centre et comptes professionnels séparés), puis seulement ouvrir B03. Replay uniquement ; Production et déploiement exclus.


### 10.17 Reprise bulk B00/B01 — inventaire sessions et audit des verrous de route (20/11/2026)

#### B00 — Inventaire Auth.sessions sans exposition de secrets
- Replay uniquement ; requêtes SQL en lecture seule.
- 353 lignes dans auth.sessions, réparties sur les 11 utilisateurs Auth.
- created_at et updated_at couvrent le 18/11/2026 au 20/11/2026.
- Les 353 lignes ont not_after IS NULL et refreshed_at IS NULL. Les 11 utilisateurs ont un last_sign_in_at dans les 30 derniers jours.
- Aucun jeton, refresh token, IP ou user-agent n'a été lu ni exposé.
- Verdict : **BLOQUÉ** pour l'état de validité/révocation des sessions. Les métadonnées présentes ne permettent pas de déduire qu'une session est active, expirée ou révoquée ; aucun JWT signé ni appel PostgREST authentifié n'a été exécuté.
- Aucun outil Supabase Auth Admin / provisioning utilisateur ou création de session n'est exposé dans les connecteurs disponibles. Aucun compte/session n'a été créé ou modifié.

#### B01 — Cause racine de la contradiction flags / registre
- Replay : feature flags universe.parapharmacie, universe.examens, universe.prestations désactivés ; registre universes.enabled=true pour ces trois univers. Bébé & Maman et Suivi sont false/false.
- ACL : anon SELECT=false sur public.feature_flags, anon SELECT=true sur public.universes. Le middleware ne peut donc pas lire directement la table des flags avec la clé publique.
- Source src/middleware.ts : le garde des routes Parapharmacie, Bébé & Maman, Suivi, Examens et Prestations lit uniquement universes.enabled. En cas d'état absent/erreur, il ferme l'accès, mais il ne vérifie pas le flag correspondant.
- Source src/app/api/universes/status/route.ts : l'API de statut lit uniquement le registre universes. Le menu Client consomme cette API ; il peut afficher comme ouvert un univers dont le flag est désactivé.
- Source src/app/parapharmacie/page.tsx et src/app/bebe-maman/page.tsx : la page rend directement UniverseCatalog, sans garde supplémentaire de page.
- RPC public.get_universe_catalog_v2(text) : le catalogue vérifie les deux conditions universes.enabled=true et feature_flags.enabled=true pour les produits concernés. Cela réduit les résultats, mais ne remplace pas le garde URL/middleware.
- Verdict : **FAIL B01 — verrou de route/menu incomplet**. Cause racine : le contrôle serveur et l'API de statut n'utilisent pas la même source de vérité que le RPC catalogue.
- Pas de correction de code ni de configuration dans cette passe. Les flags restent inchangés : Parapharmacie doit rester bloquée côté Client ; Examens et Prestations restent désactivés tant que la décision de lancement et les prérequis ne sont pas confirmés.

#### Point exact de reprise
1. Concevoir une lecture serveur sûre et fail-closed de l'état combiné (registre + flag), sans exposer les flags en lecture anon.
2. Faire consommer cette même décision combinée par le middleware et /api/universes/status, puis vérifier les routes directes, le menu et le RPC catalogue sur Replay.
3. Garder Parapharmacie et Bébé & Maman bloqués côté Client ; ne pas activer Examens/Prestations sans décision de lancement explicite.
4. Pour B00, obtenir une méthode contrôlée de provisioning Auth et des sessions réelles ; à défaut, maintenir les cas session comme BLOQUÉS et ne pas simuler un JWT signé.
5. Reprendre B02 uniquement après résolution des prérequis de comptes/organisations ; ne pas ouvrir B03 avant fermeture B00–B02.

**Limites de cette passe :** aucun changement SQL, aucune mutation de donnée métier, aucune écriture Production, aucun déploiement.

### 10.18 B01 — correction du statut univers combiné et preuve Replay (20/11/2026)

#### Correction versionnée
- Migration ajoutée : supabase/migrations/20261120092351_universe_public_combined_status.sql.
- Commit de migration initiale : ef146d79705756788293d9229a27d4ba03c7b214 ; renommage/alignement timestamp avec la version Replay : 24c6a5492494cfeee7a68465258c563450d1b1f6 ; fichier final vérifié sur main (blob cf234feca588318ac9644d191da1f6b62b2225ab).
- Fonction public.get_universe_public_status() : SECURITY DEFINER, search_path vide, retourne uniquement slug + (universes.enabled AND feature_flags.enabled). Elle ne divulgue aucune ligne de feature_flags.
- ACL : EXECUTE anon/authenticated ; anon SELECT sur feature_flags reste false.
- src/middleware.ts appelle désormais le RPC au lieu de lire uniquement universes ; erreur RPC, slug absent ou réponse invalide = univers fermé.
- src/app/api/universes/status/route.ts appelle le même RPC ; slug absent = false, erreur = HTTP 503. Le menu Client reçoit donc le même état agrégé.
- Migration appliquée au projet Replay pwfftcsjyeibxxqhwysw uniquement. Version enregistrée par Supabase : 20261120092351 / universe_public_combined_status.

#### Réconciliation de la configuration Replay
- Avant correction : registre activé mais flag désactivé pour Parapharmacie, Examens et Prestations.
- Décision conservatrice : aucune activation. Les trois valeurs du registre ont été alignées sur leurs flags désactivés, avec journalisation dans audit_log, actor_id nul et métadonnées scope=Replay.
- Après correction : 5/5 univers false/false ; 0 divergence registre/flag ; 0 univers effectivement activé. Parapharmacie et Bébé & Maman restent bloqués ; Examens/Prestations restent fermés jusqu'à décision explicite de lancement.

#### Preuves exécutées
- Test SQL B01 : PASS. Vérifie 5 lignes, cohérence RPC avec registre+flag, privilège EXECUTE anon, absence de SELECT anon sur feature_flags, SECURITY DEFINER et search_path vide.
- Exécution réelle du RPC après SET ROLE anon : 5/5 lignes retournées ; tous les états false.
- Vérification ACL : anon_execute=true, auth_execute=true, anon_flags_select=false, anon_universes_select=true.
- Fichier de test versionné : supabase/tests/20261120092351_universe_public_combined_status.sql.
- Contrôle final de configuration : 0 mismatch, 0 univers effectivement ouverts.

#### Verdict et limites
- **PASS** : cohérence de configuration Replay, RPC SQL, ACL et exécution sous rôle anon.
- **PARTIEL** : code middleware/API mis à jour et relu sur main, mais pas de build TypeScript/Next ni d'E2E navigateur exécuté. Le verrou des URL directes et l'affichage du menu ne sont donc pas encore validés en runtime.
- Pas de changement Production, pas de déploiement, pas de création de compte ou fixture métier.

#### Point exact de reprise
1. Exécuter build/typecheck et tests ciblés sur la tête main ; corriger tout défaut avant E2E.
2. Sur Replay, vérifier en navigateur les URL directes Parapharmacie/Bébé & Maman/Examens/Prestations/Suivi, l'état du menu, l'API statut et les parcours catalogue ; vérifier fail-closed en cas d'erreur RPC.
3. Une fois ces preuves réunies, clôturer B01. B00 reste BLOQUÉ sur sessions réelles/révocation ; B02 reste BLOQUÉ sur cohortes multi-organisations/Centre d'examens. Ne pas ouvrir B03 tant que B00–B02 ne sont pas fermés.

**Périmètre :** Replay uniquement ; aucune écriture Production ; aucun déploiement Vercel.

### 10.19 État de reprise après correction B01 — 20/11/2026

- B01 : configuration Replay réconciliée sans activer aucun univers ; RPC publique combinée appliquée et testée sous rôle anon ; middleware et API statut versionnés pour utiliser cette RPC. Verdict de lot : **PARTIEL** tant que build/typecheck et E2E runtime URL directe/menu/API ne sont pas passés. Les preuves SQL et ACL de la sous-partie sont **PASS**.
- B00 : vérification de la liste réelle des connecteurs Supabase effectuée ; aucun outil Auth Admin / create user / invite user / create session n'est disponible dans les outils connectés. Ne pas insérer directement dans auth.users ni fabriquer un JWT. Le cycle de vie des sessions reste **BLOQUÉ** jusqu'à une voie de provisioning Auth autorisée et des tests réels.
- B02 : les cohortes distinctes et le Centre d'examens ne peuvent pas être provisionnés de façon fiable sans le même mécanisme Auth contrôlé ; aucune création manuelle de profil isolé n'est acceptée comme substitut à un compte Auth réel.
- La campagne reste séquentielle : terminer B00, puis B01 runtime, puis B02 ; aucun B03 n'est ouvert.
- Dernier commit documentaire catalogue bulk : 27fbea1d285feb8bf8060a4a48e4dfea3716ad49. Continuité à synchroniser avec la tête main après ce checkpoint.
- Aucun changement Production, aucun déploiement Vercel ; vercel.json garde deploymentEnabled.main=false.

**Point exact de reprise :** obtenir une voie de provisioning Auth sur Replay (outil Auth Admin connecté ou parcours de création de compte contrôlé avec accès aux identifiants de test), puis exécuter B00 avec sessions/JWT réels. En parallèle, faire valider/exécuter le build et les scénarios navigateur B01 sans déployer Production.

### 10.20 Reprise corrective bulk simultanée B00/B01/B02 — 20/11/2026

**Candidat source :** `main` — HEAD au checkpoint : `915d656152c7ad97561adf90d94e03853bc76b46`. Replay uniquement. Aucun changement Production et aucun déploiement.

#### B00 — crédits E2E : cause isolée et garde de récupération versionnée
- Le run Replay précédent a confirmé le provisionnement Auth/Profils et les prérequis de la pharmacie technique masquée. Le scénario navigateur s'est arrêté avant la fin de la matrice.
- Cause des scénarios crédit : une ancienne demande Marketplace non consommée restait en `en_attente` pour le Client technique (`created_at=2026-11-18`, demande `f2be9a5f-d5ca-457d-b664-2f263478f3d4`). Les deux recettes refusaient de démarrer avec cet état résiduel.
- Corrections sur `main` :
  - `scripts/e2e/verify-credit-pos-browser.cjs` : ne récupère qu'une demande ancienne `origine=marketplace`, `statut=en_attente`, rattachée au Client et à la pharmacie techniques attendus ; décision par le Promoteur via `client_credit_demande_decider(..., false)) ; contrôle du statut `rejetee`, de `decided_by` et de `decided_at`. Toute autre demande active bloque toujours la recette.
  - `scripts/e2e/verify-credit-marketplace-browser.cjs` : même garde métier ciblée et vérification de l'audit de refus.
- Cette récupération est **versionnée mais pas encore prouvée par un run Replay post-correction**. Aucun SQL DELETE, aucun effacement d'historique et aucune approbation automatique.
- Cycle de vie Auth : le test réel a prouvé la rotation des refresh tokens et le rejet de l'ancien jeton, mais le jeton descendant de la même session est resté renouvelable après le rejeu ancêtre. La révocation de famille n'est donc pas démontrée. B00 **reste PARTIEL/BLOQUÉ** jusqu'à correction ou clarification vérifiée de ce comportement Auth ; ne pas déclarer vert sur le seul rejet du jeton ancêtre.

#### B01 — route et statut combiné : preuve négative runtime ajoutée
- Replay local : `GET /api/universes/status` a répondu 200 avec Pharmacie autorisée et les cinq univers verrouillés à false.
- Navigation directe Playwright : Parapharmacie, Bébé & Maman, Examens, Prestations et Suivi ont été redirigés vers l'accueil avec le paramètre `universVerrouille` correspondant.
- Contrôle fail-closed : avec une clé Replay volontairement invalide dans l'environnement local, l'API a répondu HTTP 503 `universe_status_unavailable` et les routes verrouillées sont restées fermées.
- Ces preuves ne couvrent pas encore le rendu du menu, les parcours positifs des univers autorisés, les Server Actions/RPC/RLS, le panier/checkout ni la parité PWA/APK.
- B01 **PARTIEL** : configuration combinée + API + garde URL négative prouvées ; menu et parcours complets restent à tester.

#### B02 — Centre d'examens : recette E2E construite, exécution en attente
- Inspection Replay confirmée : Auth 11 / profils 11 ; 9 profils Client complets et confirmés candidats ; partenaires 0 ; memberships 0 ; centres d'examens 0 ; affectations Centre 0 ; affectations professionnelles Pharmacie actives 8.
- Le code métier existant a été vérifié : `admin_create_partner_dossier` crée un partenaire, son membership propriétaire et le `exam_centers` associé ; le trigger synchronise le propriétaire comme Directeur ; `exam_assign_existing_staff` et `exam_accept_staff_invite` appliquent les contrôles Client confirmé/majeur/complet.
- Nouvelle recette Replay ajoutée :
  - `scripts/e2e/provision-replay-exam-center-staff.cjs`
  - `scripts/test-replay-exam-center-staff-provisioner.cjs`
  - workflow `.github/workflows/naxa-replay-promoteur-secret-safe-v2.yml)
- Scénario prévu : créer/reprendre une fixture Directeur Client dédiée via Auth Admin Replay ; créer le dossier Centre via RPC Admin ; vérifier le Directeur synchronisé ; affecter 8 postes directement et faire accepter l'invitation nominative du 9e poste ; vérifier les neuf comptes distincts ; tester le refus d'une affectation dupliquée et la révocation d'un poste temporaire et d'une invitation.
- La recette garde volontairement le Partenaire et son dossier à `pending`, l'univers désactivé et le Centre en brouillon : aucun paiement, aucune validation ni publication n'est inventé. Elle doit encore passer en exécution Replay ; B02 n'est donc pas vert.

#### Contrôles automatisés et statut de livraison
- Qualité officielle sur commit `e5be9bb7b5f398426cc1d6ad3a4d06fa8eb82563` : PASS (workflow NAXA quality `44718389217`).
- Le checkpoint intermédiaire `e179252b` a révélé une erreur YAML de mon insertion de test (ligne 213). Elle a été corrigée et vérifiée dans le fichier versionné ; le commit `915d656` relance actionlint, tests/TypeScript/lint/build et Replay.
- Runs post-correction au moment du checkpoint : qualité `44719574890` en attente ; Replay `44719574822` en attente. Ne pas les compter comme PASS avant leur conclusion et leurs logs.
- Le contrôle Supabase Preview indépendant a été annulé par la limite mensuelle de 1 000 événements git-push du projet Preview ; cette limite n'est pas une preuve de test métier ni un motif pour inventer un statut vert.
- B03–B16 restent non ouverts tant que B00–B02 ne sont pas fermés selon les critères bulk.

**Verdict à cet instant :** B00 PARTIEL/BLOQUÉ ; B01 PARTIEL ; B02 RECETTE AJOUTÉE, EXÉCUTION EN ATTENTE ; NAXA non certifiée Go Live.

**Point exact de reprise :** attendre uniquement les conclusions des runs `44719574890` et `44719574822`, corriger leurs erreurs constatées, puis exécuter/valider le scénario Centre. Garder le périmètre Replay, sans Production ni déploiement.


### 10.21 Résultats d'exécution B00/B01/B02 — 20/11/2026

**Source actuelle :** `main` — HEAD `bb80ec1ae1b69ec20634d0c48c305cd3ec94e4b3`. Toutes les écritures métier de recette sont limitées au projet Supabase Replay `pwfftcsjyeibxxqhwysw`. Aucune écriture Production, aucun déploiement.

#### B02 — VERT, configuration initiale Centre et personnel
- Le run GitHub Actions Replay `44723159403`, commit `ca5e8199308a2f76d806631a1d2ef75cb8c2a779`, a terminé l'étape **« Recette Replay du Centre d'examens et de ses 9 postes » : success** (étape 12).
- La preuve SQL Replay après exécution constate exactement :
  - 1 Partenaire `centre_examen` en `pending` ;
  - 1 dossier `examens` en `pending` ;
  - univers `examens` désactivé (`enabled=false`) ;
  - 1 Centre en `draft` ;
  - 10 affectations actives, 10 utilisateurs distincts : Directeur + neuf rôles distincts (`accueil`, `caissier`, `comptable`, `technicien_laboratoire`, `biologiste`, `manipulateur_imagerie`, `radiologue`, `responsable_qualite`, `responsable_securite`) ;
  - 1 invitation acceptée et 1 invitation révoquée.
- Le contrat SQL `20261111163814_exam_staff_invites_contract.sql` passe sur Replay après adaptation à un Centre `pending/draft`, et le test transactionnel `20261120120000_exam_center_pending_setup_staff_manage.sql` passe également avec rollback.
- La migration additive `20261120120000_exam_center_pending_setup_staff_manage.sql` est appliquée à Replay. Elle autorise uniquement le Directeur propriétaire/gestionnaire à gérer le personnel du Centre brouillon en dossier pending ; rendez-vous, gestion du Centre, finances, résultats et publication restent interdits avant paiement confirmé. Vérification JWT directe sur le Centre Replay : `staff_manage=true`, `appointments_read=false`, `center_manage=false`, `finance_read=false`, `results_draft=false`.
- Le dashboard d'un Centre brouillon ne propose que Personnel. B02 **VERT pour l'initialisation du Centre et les neuf postes** ; cela ne signifie pas que le Partenaire est validé/payé ni que le Centre est ouvert au public.

#### B01 — contrôles runtime partiellement prouvés, navigateur final en cours
- Le contrôle manuel/Playwright précédent prouve l'API combinée 200, Pharmacie autorisée et les autres univers verrouillés, ainsi que les redirections des routes directes avec slug de verrouillage.
- Le run précédent a échoué à cause du test Playwright qui sélectionnait une carte par sous-chaîne : « Pharmacie » correspondait aussi à « Parapharmacie ». Correction versionnée : `data-universe-id` stable sur les six cartes de sélection et les cinq entrées du menu Client ; assertions Playwright par identifiant exact et état disabled/aria-disabled.
- Dernier Replay officiel `44723454124` sur le HEAD `bb80ec1` : en file d'attente derrière le run précédent au moment du checkpoint. Le test navigateur complet du menu et du sélecteur reste **à confirmer PASS** ; ne pas déclarer B01 entièrement vert avant son résultat.

#### B00 — parcours crédit vert, cycle Auth encore bloqué
- Les logs Replay du run `44721303780` confirment PASS : crédit comptoir et décision Promoteur, reprise de la vente et débit stock, remboursement via JWT Caisse, rapprochement comptable ; Marketplace crédit/justificatif/refus Promoteur ; comptabilité de crédit ; Storage `17 PASS / 0 SKIP`.
- Le cycle navigateur prouve aussi que l'espace protégé est refusé après suppression du cookie de session.
- Le test Supabase Auth réel prouve rotation des refresh tokens, maintien du même `session_id` pendant les rotations et rejet du refresh token ancêtre après deux rotations et 15 secondes (`HTTP 400 refresh_token_already_used`).
- **Échec non résolu :** après le rejeu de l'ancêtre, le refresh token descendant de la même session est encore accepté (`HTTP 200`). La révocation de la famille de refresh tokens n'est donc pas prouvée. Ne pas transformer le rejet de l'ancêtre en preuve de révocation globale de la session.
- La lecture de `auth.instances` sur Replay ne révèle aucune ligne de configuration ; la connexion Supabase disponible ne fournit pas d'action de gestion des paramètres Auth du projet. Aucune insertion SQL interne n'a été tentée pour simuler ce réglage.
- B00 **PARTIEL/BLOQUÉ** jusqu'à ce que la rotation/réutilisation Auth soit réglée sur le service Replay et que le descendant soit réellement rejeté, et que la révocation globale indépendante et l'expiration JWT soient validées.

#### Qualité, automatisations et état de livraison
- Qualité complète du HEAD `bb80ec1` : run `44723453972` **SUCCESS** ; actionlint `447234847391` PASS ; tests contractuels, TypeScript, lint et build Next.js PASS.
- Replay `44723159403` a passé l'étape de recette B02 et continue ses étapes de build, Web Push, crédit et Storage.
- Replay `44723454124` sur `bb80ec1`, qui inclut les derniers correctifs des sélecteurs B01, attend la fin du run précédent.
- Un run antérieur a relevé un abonnement Web Push FCM expiré (`410`) pour le Responsable. À recontrôler dans les derniers runs ; ce signal n'est pas confondu avec les critères B00/B01/B02.
- B03–B16 ne sont pas déclarés verts sur ce checkpoint.

**Verdict global au checkpoint :** B00 PARTIEL/BLOQUÉ ; B01 PARTIEL (contrôles négatifs API/routes prouvés, nouveau navigateur en attente) ; B02 VERT (Centre draft + Directeur + neuf postes). NAXA n'est pas encore certifiée Go Live.

**Point de reprise précis :** récupérer le résultat navigateur du run `44723454124` pour B01 et terminer les étapes Replay `44723159403`. Pour B00, faire activer/vérifier la rotation Auth avec détection de réutilisation sur le projet Replay, puis rejouer le scénario qui doit rejeter le jeton descendant. Aucun changement Production, aucun déploiement.

### 10.22 — Reprise active B00/B01/B02 — 20/11/2026 — HEAD ad213a52

**Périmètre :** Replay uniquement. Aucun changement Production, aucune migration Production, aucun déploiement. Ce checkpoint complète et supersède les verdicts antérieurs ; les anciens PASS de sous-recettes restent valables uniquement pour leur périmètre exact.

#### Avancées prouvées sur Replay

- **B02 — Centre d'examens, sous-recette personnel : PASS.** Run Replay 44724233040, étape « Recette Replay du Centre d'examens et de ses 9 postes » : success. Les logs prouvent la création du dossier par admin_create_partner_dossier, le Centre créé, la synchronisation automatique du Directeur, neuf comptes Client distincts pour les neuf postes, une invitation acceptée, huit affectations directes, refus d'un doublon, révocation d'un poste supplémentaire et révocation d'une invitation nominative. Le Partenaire reste pending, l'univers examens désactivé et le Centre draft ; aucune validation ni paiement n'a été simulé.
- **B02 — Pharmacie, sous-recette cohortes : PASS sur les scénarios exécutés.** Les cinq profils Client/Caisse/Stock/Comptable/Pharmacien se connectent et résolvent leur rôle métier attendu ; caisse physique et lecture RLS du stock contrôlées ; approbation Pharmacien par Promoteur prouvée. Le Livreur issu de l'invitation est actif et son rôle/pharmacie sont vérifiés par JWT. Cela ne prouve pas encore toute la matrice multi-promoteurs et Parapharmacie/Prestations.
- **B00 — crédit et pièces associées : PASS sur les sous-recettes navigateur exécutées.** Crédit comptoir, décision Promoteur, reprise du brouillon, débit stock unique, remboursement par JWT Caisse, suivi Client et rapprochement outbox/comptabilité : PASS. Marketplace : demande Client, justificatif privé, absence de réservation/débit, refus Promoteur et stock inchangé : PASS. Paramétrage comptable de recette : PASS. Storage : **17 PASS / 0 SKIP**.
- **B01 — preuve navigateur partielle :** API combinée 200 et sélecteur public avec six cartes visibles, Pharmacie seule activée : PASS sur le run 44724233040.

#### Écarts encore ouverts, non masqués

- **B00 — Auth : BLOQUÉ.** Le navigateur accède au rôle Stock après authentification ; suppression des cookies Auth SSR renvoie bien vers /connexion. Deux rotations conservent le même utilisateur et le même session_id ; le refresh ancêtre est rejeté (HTTP 400, refresh_token_already_used). Mais le refresh descendant reste accepté (HTTP 200) après le rejeu d'un ancêtre, donc la révocation de toute la famille n'est pas démontrée. La révocation globale indépendante passe. L'expiration cryptographique naturelle du JWT n'a pas été attendue. La documentation Supabase indique qu'un rejeu hors des deux exceptions doit terminer la session ; le réglage refresh token reuse detection doit donc être vérifié/activé dans Auth Advanced Settings du projet Replay. Les outils Supabase disponibles dans cette session ne donnent pas accès à la modification des paramètres Auth du projet.
- **B01 — navigateur menu :** le précédent test attendait un événement réseau émis par l'effet React du header et expirait avant la vérification du menu. Correction du harnais versionnée sur main : le test interroge explicitement /api/universes/status après le montage du shell Client, puis vérifie le menu rendu. Commit ad213a52fe6ae3ce9e97db3667ef3afda0987ec6 ; nouvelle exécution Replay 44736999133 en cours au checkpoint. B01 ne sera vert qu'après le résultat de cette exécution et la preuve des gardes URL/API/effets métier attendus.
- **B02 global : PARTIEL.** La recette Centre + neuf postes et la cohorte Pharmacie passent, mais la campagne exige aussi deux Promoteurs distincts, les organisations Parapharmacie et Prestations, leurs owners/managers/operators et les contrôles d'isolation entre organisations. Ces branches n'ont pas encore été provisionnées et testées en E2E complet.

#### Contrôles de code et exécution courante

- HEAD main : ad213a52fe6ae3ce9e97db3667ef3afda0987ec6.
- Workflow qualité 44736999210 : actionlint / syntaxe GitHub Actions PASS ; tests, TypeScript, lint et build encore en cours au dernier contrôle.
- Workflow Replay 44736999133 : préflight Replay, comptes Promoteur/Admin/Client/Livreur, cohorte Pharmacie, pharmacie technique, provisionnement caisse/stock et recette Centre + neuf postes PASS ; installation Playwright en cours au dernier contrôle.
- Le résultat final des deux workflows doit être relu avant de promouvoir un statut.

**Verdict au checkpoint :** B00 PARTIEL/BLOQUÉ ; B01 PARTIEL, correction de test relancée ; B02 PARTIEL avec sous-recettes Pharmacie et Centre vertes. Aucun des trois lots n'est déclaré totalement vert.

**Point exact de reprise :** terminer 44736999133 et 44736999210, corriger tout nouvel écart navigateur, puis traiter le réglage Auth Replay et les organisations Parapharmacie/Prestations avec leurs tests d'isolation. Ne pas déployer et ne pas écrire en Production.
#### Addendum — résultat qualité et état Replay après le checkpoint

- Workflow qualité 44736999210 : **SUCCESS**. Syntaxe/actionlint, tests, TypeScript, lint et build Next.js terminés avec succès sur le commit code ad213a52fe6ae3ce9e97db3667ef3afda0987ec6.
- Workflow Replay 44736999133 : les étapes préflight, fixtures, cohorte Pharmacie, Centre + neuf postes, installation Playwright, génération des secrets éphémères, build Next et installation Chrome stable sont **PASS**. Au dernier contrôle, l'étape Web Push Chrome réel était encore en cours ; crédit navigateur et Storage venaient ensuite. Aucun résultat final n'est encore attribué à ce run.

### 10.23 — Conclusions finales du Replay 44736999133 et qualité courante — 20/11/2026

**Périmètre :** Replay uniquement. Run testé sur le commit applicatif `ad213a52fe6ae3ce9e97db3667ef3afda0987ec6`. Le HEAD actuel de `main` est `4f22c724379f54ae751972fed0b54c3c9b88eec7`. La comparaison GitHub montre quatre commits d'avance depuis `ad213a52`, portant uniquement sur les deux documents E2E ; le code et le harnais testés n'ont donc pas changé depuis le run. Aucun déploiement, aucune écriture Production.

#### Résultat final du run Replay

- Run `44736999133` : **completed / FAILURE**, job unique terminé le 20/11/2026 à 12:45:03 UTC. C'est toujours le dernier run Replay de ce workflow visible dans l'historique vérifié ; aucun rerun E2E plus récent n'est présent.
- **PASS :** préflight et contrats ; fixtures Admin/Promoteur/Client/Livreur ; cohorte de rôles Pharmacie préparée ; pharmacie technique et affectations ; provisionnement Caisse/Stock ; recette Centre d'examens + neuf postes ; installation Playwright/Chrome ; build Next du worker ; nettoyage final.
- **B02 Centre : PASS de la sous-recette exécutée.** L'étape dédiée « Recette Replay du Centre d'examens et de ses 9 postes » est success. Le dossier et le Centre restent volontairement pending/draft, l'univers demeure désactivé ; aucun paiement, validation ou accès public n'a été simulé.
- **B00 crédits navigateur : PASS.** Crédit comptoir (approbation Promoteur, reprise du brouillon et débit stock unique), remboursement réel via JWT Caisse, suivi Client et rapprochement comptable/outbox : PASS. Crédit Marketplace (soumission Client, justificatif privé, aucun hold/débit, refus Promoteur et stock inchangé) : PASS. Paramétrage comptable de recette : PASS.
- **Storage : PASS — 17 PASS / 0 SKIP.** Les tests couvrent notamment propriété, refus inter-utilisateurs, buckets privés, Admin et Promoteur lié ; le nettoyage des objets et sessions temporaires est PASS.
- **B00 Auth : FAIL/BLOQUÉ.** Connexion navigateur et refus middleware après suppression du cookie : PASS. Deux rotations conservent le même utilisateur et le même `session_id`. L'ancien refresh token ancêtre est rejeté (HTTP 400, `refresh_token_already_used`), mais le refresh token descendant reste accepté après rejeu de l'ancêtre (HTTP 200) : la révocation de famille n'est pas démontrée. La révocation globale indépendante est PASS. L'expiration naturelle/cryptographique du JWT n'a pas été testée.
- **Web Push réel : FAIL/BLOQUÉ.** Les trois souscriptions Chrome sont persistées et relues, mais l'envoi ciblé au Responsable échoue chez le fournisseur FCM (`fcm.googleapis.com`, HTTP 410) : `sent=0`, `webPushSent=0`, `webPushFailures=1`. Le contrôle final dédié « Résultat Web Push » termine en échec. La réussite de l'étape d'exécution/installation Chrome ne vaut donc pas livraison Push.
- **B01 navigateur menu : FAIL.** API combinée HTTP 200 et sélecteur public à six cartes (Pharmacie seule activée) : PASS. Après réponse positive du login Client et navigation vers `/client`, Playwright expire après 30 secondes en attendant le bouton accessible « Autres services ». Le test s'arrête avant l'appel explicite `/api/universes/status` (placé après cette attente dans le script) et avant les assertions du menu et des routes suivantes. Le défaut immédiat d'ordonnancement du harnais est donc identifié ; la cause du bouton absent/non exposé (rendu UI, nom accessible, visibilité ou état du shell) reste à isoler. Ne pas conclure que le menu métier est fonctionnel ou défectueux sans inspection du DOM rendu.
- **B02 global : PARTIEL.** La sous-recette Centre + neuf postes passe et les sous-recettes Pharmacie déjà documentées restent valables sur leur périmètre ; les organisations Parapharmacie et Prestations, seconds Promoteurs et l'isolation multi-organisations restent non démontrés.

#### Contrôle qualité et état de main

- Qualité sur le commit testé `ad213a52` : run `44736999210` **SUCCESS**.
- Qualité la plus récente sur le HEAD actuel `4f22c724379f54ae751972fed0b54c3c9b88eec7` : run `44737709192` **SUCCESS**. Les deux jobs — tests/TypeScript/lint/build Next.js et syntaxe/actionlint GitHub Actions — sont terminés en succès.
- Le workflow qualité vert ne transforme pas le workflow Replay E2E en succès : ce sont deux périmètres différents.

#### Verdict corrigé

- **B00 : PARTIEL / BLOQUÉ** — crédit et Storage PASS ; révocation de famille Auth et Web Push FAIL/BLOQUÉ ; expiration JWT NOT RUN.
- **B01 : PARTIEL** — API combinée et sélecteur public PASS ; menu browser FAIL ; parcours post-menu et parité PWA/Android non démontrés.
- **B02 : PARTIEL** — sous-recette Centre PASS ; couverture globale multi-organisations incomplète.
- **NAXA : NON CERTIFIÉE GO LIVE.**

**Reprise exacte :** (1) inspecter le DOM/ARIA du shell Client immédiatement après login et navigation `/client`, puis corriger le vrai écart UI ou le locator ; déplacer la vérification API avant toute attente dépendante du bouton et relancer la recette complète ; (2) faire vérifier/activer le réglage de détection de réutilisation Auth sur le projet Replay par une voie autorisée, puis retester le rejet du descendant et l'expiration JWT ; (3) recréer une souscription Chrome fraîche et obtenir un envoi FCM réellement accepté/reçu ; (4) étendre B02 aux organisations Parapharmacie/Prestations et aux Promoteurs distincts. Garder Production et les déploiements hors périmètre.


---

## Déploiement Production Vercel — 28 novembre 2026

**Autorisation :** déploiement Production explicitement confirmé par l'utilisateur le 28/11/2026. Cette autorisation ponctuelle lève le garde-fou « pas de déploiement Production pendant les audits » pour cette opération uniquement.

### Résultat vérifié

- Projet Vercel : `naxa` (`prj_WtDcnR5OvRWKCt2xXgBPvpzzRYVH`), équipe `naxa3`.
- Source : dépôt `audreymendomo23-netizen/NAXA`, branche `main`.
- Commit effectivement déployé : `20aee9dfd10e3ce09ec94c1a811d0a8ffe318dbc`.
- Déploiement : `dpl_9HfRb9aQ6Y9HqZsf7b1wymm9YYji`.
- État Vercel : **READY**, cible `production`, `aliasError=null`.
- URL de production : https://naxa-naxa3.vercel.app
- Autres alias Vercel confirmés : https://nnaxa.vercel.app et https://naxa-opal.vercel.app.
- Build : compilation Next.js réussie en 32,1 s ; TypeScript Next.js terminé en 46 s ; génération des 171 pages statiques terminée ; worker PDF copié ; route map produite.
- Qualité préalable : **637 tests PASS / 0 FAIL / 0 SKIP** ; `npx tsc --noEmit` réussi ; ESLint : **0 erreur / 235 avertissements**.
- Le build Vercel a lui aussi atteint `READY` après l'exécution de la chaîne de build.

### Diagnostic et corrections ayant permis le déploiement

1. Un déploiement antérieur (`dpl_AMhKm8YaYGeC7pmbnYEHE4JfzACm`) avait échoué sur `src/app/pharmacie/caisse/page.tsx` : appel de `.catch()` sur un `PromiseLike<void>`.
2. Correction minimale : normalisation par `Promise.resolve(chargerComptesTresorerieRemboursement())` avant `.catch()`.
3. Deux tests statiques qui imposaient l'ancienne syntaxe ont été alignés sur le nouveau contrat : `scripts/test-caisse-credit-remboursement.cjs` et `scripts/test-credit-pos-browser.cjs`.
4. La nouvelle exécution complète a confirmé 637 tests réussis, zéro échec, zéro ignoré, puis TypeScript et le build Next.js réussis.

### Réserves de vérification post-déploiement

- Vercel confirme le déploiement Production READY et l'affectation des alias.
- La vérification HTTP externe de la page et de `/api/health` n'a pas pu être menée depuis l'environnement d'exécution : résolution DNS externe indisponible ; les tentatives n'ont retourné aucun statut HTTP. Ne pas confondre cette limite réseau avec un échec du déploiement.
- Ce déploiement ne vaut pas certification Go Live fonctionnelle globale. Les recettes E2E transversales Web/PWA/Android, le mode hors ligne, les parcours métier et la validation opérationnelle doivent conserver leurs verdicts indépendants.
- Le projet Vercel reste sur Node.js `24.x`. Next.js signale que React 18 est déprécié pour Next 16 et que la convention `middleware` est dépréciée au profit de `proxy` ; ces avertissements ne bloquent pas ce build et restent à traiter dans un chantier dédié avec tests de non-régression.

### Point exact de reprise

Vérifier la réponse HTTP réelle depuis un réseau externe, puis conduire les smoke tests non destructifs sur les alias Production et reprendre la matrice E2E bulk selon les critères et preuves de chaque plateforme. Ne pas déclarer le Go Live global sur la seule base du statut Vercel READY.


---

## 01/12/2026 — Campagne globale NAXA exclusivement, reprise B00–B16

Ordre utilisateur : engager la qualification globale simultanément, sans reconstruire les fonctions validées. Environnement Replay uniquement ; Web/PWA/Android distincts. Aucun déploiement, aucune migration Production, aucune modification d'un autre dépôt. HEAD avant campagne : `c340b905fbb29ba412ad95b132cf91371f79605f`.

### Preuves avant relance
- Qualité `46141013399` PASS (2 jobs) ; sauvegarde indépendante `46413530345` PASS ; secret scan `46422487508` PASS.
- Replay `46140638653` FAIL : Auth descendant encore renouvelable après rejeu ancêtre ; Web Push FCM HTTP 410, zéro envoi ; navigateur menu Client FAIL. Centre et neuf postes, remboursement JWT Caisse et Storage role matrix : étapes PASS.
- B00/B01/B02 partiels ; B03–B16 non qualifiés intégralement. Aucune promotion de statut.

### Action versionnée
B01 : déplacer l'appel API authentifié avant l'attente du bouton « Autres services » ; sur échec, journaliser uniquement présence/visibilité du shell et bouton, nom ARIA et pathname (aucun secret). Conserver l'assertion visible, le clic et les contrôles métier. Ce changement de harnais est discriminant, pas une correction produit ni un PASS.

### Déclenchement global demandé
Les chemins existants déclenchent qualité générale, Replay Promoteur, navigation Promoteur, Android natif et secret scan. Les deux workflows Promoteur partagent le groupe de concurrence existant : exécuter sans chevauchement d'écritures. Android (build, variantes, émulateur) et qualité/sécurité peuvent s'exécuter en parallèle. Storage avec matrice obligatoire est déjà intégré à Replay. Support Web et Android utilisent les mêmes comptes de fixture et/ou files d'agents que Replay : ne pas les superposer sans isolation prouvée ; les reprendre après la campagne mutante précédente. Sauvegarde Storage Replay ne doit pas capturer des fixtures transitoires. Les autres scénarios B03–B16 sans harnais global exécutable ne sont pas déclarés lancés. Les comptes physiques, PWA installée et preuves terrain restent distincts. Registre des runs et résultats à compléter à partir des preuves GitHub.


### Registre des déclenchements vérifiés — 01/12/2026
Révision d'exécution commune : `c6231588cbb3d35f1f6dd3ae4a485a56231874c8` (commit de campagne sur main).

| Campagne | Run | Dernier état observé |
|---|---|---|
| Qualité globale Web | [46626636733](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636733) | IN_PROGRESS |
| Replay Promoteur, Auth, crédit, Push, Centre et Storage | [46626636767](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636767) | IN_PROGRESS |
| Android natif, émulateur et variantes | [46626636808](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636808) | IN_PROGRESS |
| Navigation Promoteur Replay | [46626636823](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636823) | PENDING (verrou partagé) |
| Secret scan | [46626636829](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636829) | IN_PROGRESS |

**Limites de couverture :** 5 workflows réellement déclenchés, aucun résultat terminal au contrôle. Support Web/Android non déclenchés (fixtures et file partagées) ; aucune exécution intégrale B03–B16, SQL exhaustif, PWA installée ou appareils physiques revendiquée. Le connecteur ne dispose pas de dispatch de workflow ; les déclenchements sont issus des filtres push existants. Aucun pipeline de publication déclenché volontairement. La présente mise à jour est documentaire uniquement et utilise [skip ci] pour ne pas annuler la qualité active (cancel-in-progress) ni créer un run doublon. Les preuves restent attachées au SHA d'exécution.

**Reprise exacte :** lire les cinq runs par ID, traiter chaque échec démontré ; pour B01 exploiter le diagnostic shell/ARIA ; B00 vérifier réglage Auth et réception Push ; B02 compléter organisations et promoteurs. Déclencher les recettes Support sur le SHA courant une fois les fixtures disponibles et compléter les recettes non encore automatisées du catalogue maître. Ne jamais assimiler une suite partielle à une clôture de B00–B16.


---

## 01/12/2026 — Sanctuarisation des acquis et plan directeur CTO en quatre BULKS

### Rétablissement de l'accès et bilan de campagne
Le refus de connexion « link_id must identify an eligible linked account » a été levé par sélection explicite du compte propriétaire audreymendomo23-netizen. Identité, lecture du dépôt et du document vérifiées ; permissions pull/push/admin déclarées. Révision de recettes : c6231588cbb3d35f1f6dd3ae4a485a56231874c8. Cinq campagnes terminées, quatre PASS (80 % des workflows, pas de la complétude métier), une FAIL.

| Workflow | Run | Résultat |
|---|---|---|
| Qualité Web et syntaxe Actions | [46626636733](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636733) | PASS 2/2 jobs |
| Replay métier | [46626636767](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636767) | FAIL : deux sous-recettes (Auth B00 et menu Client B01) |
| Android natif, émulateur, trois variantes de compagnon | [46626636808](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636808) | PASS 3/3 jobs |
| Navigation Promoteur Chromium | [46626636823](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636823) | PASS 1/1 job |
| Secret scan | [46626636829](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46626636829) | PASS 1/1 job |

### Registre des acquis protégés — pas de reconstruction
Les preuves sont attachées au périmètre testé et au SHA, non à une certification intégrale Web/PWA/Android. Conserver les fonctions suivantes ; seulement non-régression et extensions manquantes. Les échecs d'un lot n'annulent pas ses sous-recettes PASS.

| Acquis | Preuve / périmètre |
|---|---|
| Vente comptoir espèces, monnaie, clôture sans écart, débit stock | Recettes historiques consignées au présent document ; périmètre ciblé |
| Vente hors ligne | Contrats historiques ciblés, pas de généralisation à tous les espaces |
| Crédit comptoir au-dessus du plafond, demande sans débit, approbation Promoteur, reprise du brouillon et débit unique, remboursement et clôture sans écart | Run 46626636767, navigateur et JWT Caisse |
| Remboursements espèces, Orange Money et MTN MoMo | Même run, JWT Caisse réel sur Replay |
| Crédit Marketplace : offre, panier, justificatif PDF, demande en attente, refus Promoteur sans débit | Même run, navigateur |
| Comptabilité du crédit : comptes techniques, journaux octroi/remboursement, quatre mappings, période ouverte | Même run, navigateur ; configuration technique Replay |
| Recherche, favoris, réservation simple, anti-survente, annulation/restitution, confirmation et historique | Recettes historiques R01 ciblées |
| Déclaration/publication catalogue par pharmacie habilitée | Contrôles historiques ciblés |
| Provisionnement des identités et affectations Pharmacie, droits Stock/Caisse/Comptabilité | Run 46626636767, Replay ; lecture RLS Stock et doublon refusé |
| Directeur Centre et neuf postes, invitations/révocations testées | Même run, Replay ; pas de certification de toutes leurs activités |
| Livraison : contrats serveur ciblés | PASS SQL historiques, voir B08 |
| Support Client et Comptable vers Agent | Run historique 44681037772 Chromium Desktop |
| Upload/download Storage, isolation Admin/Promoteur | Run 46626636767, matrice obligatoire PASS |
| Sauvegarde indépendante | Run 46413530345 PASS ; restauration intégrale distincte |
| Web Push péremption J-3 pour Promoteur, Gestionnaire Stock, Responsable | Run 46626636767 : 3 souscriptions Chrome, 3 envois et 3 réceptions Service Worker PASS ; ancien HTTP 410 levé sur ce périmètre, pas de preuve FCM Android physique |
| Rotation des refresh tokens, rejet ancêtre, révocation globale indépendante | Run 46626636767 PASS sur ces assertions ; révocation de famille après rejeu reste FAIL |
| Navigation Promoteur | Run 46626636823 PASS ; menu Client B01 distinct |

### Restes rouges constatés — ne pas les confondre avec les absences de construction
- B00 : rejet de l'ancêtre HTTP 400 refresh_token_already_used, mais descendant encore accepté HTTP 200. Révocation de famille non prouvée ; JWT expiration distincte. Ne pas affaiblir les assertions ni déclarer une correction sans preuve.
- B01 : API centrale vérifiée ; diagnostic du nouveau harnais : pathname /client, authenticatedShell=false, triggerPresent=false, triggerVisible=false. Timeout du bouton Autres services. Auditer synchronisation Auth, profil actif et RPC naxa_business_function dans ParcoursClientShell avant correction. Ne pas modifier les verrous métiers pour faire passer le test.
- Les autres écarts de complétude demeurent jaunes/gris jusqu'à confrontation du cahier des charges, code et preuves ; aucune absence de construction déduite du seul manque de recette.

### Quatre BULKS CTO — ordre croissant de simplicité
Les 112 unités proposées initialement (19/26/38/29) constituent un inventaire de travail provisoire, pas un décompte de défauts. Dédupliquer contre ce registre et le cahier des charges avant chaque construction ; préserver les PASS partiels. Sources candidates : NAXA en premier, puis JOBLY et NAXA FAMILLE en lecture seule ; vérifier code, preuve, compatibilité et absence de régression avant récupération. Aucune modification des applications sources.

1. **BULK 1 — consolidation** : profil/session (hors faille Auth complexe B00), droits résiduels, navigation Client B01, notifications internes, documents/exports, FAQ, historiques, administration, abonnements, géolocalisation, messagerie, rappels et garde. Sources NAXA, LOYABLE, NAXA SERVICES, ZIPPLE, JOBLY, WIDEMEET. Réutiliser les acquis plutôt que refaire les comptes, invitations et Storage.
2. **BULK 2 — ERP/finances** : fournisseurs, approvisionnement/réception, ruptures, import/valorisation, annulations, décaissements, trésorerie, clôture et rapports, pilotage, assurances/CNPS/bordereaux/rejets/plafonds, créances, rapprochement SMS et panier multi-pharmacies. Sources NAXA, BOOTIK, ZIPPLE, COTIZ, KIOSKO. Exclure le crédit comptoir et remboursement déjà prouvés sur leur périmètre.
3. **BULK 3 — univers métier** : compléter ERP Parapharmacie sans ouvrir boutique Client verrouillée ; fonctionnalités des dix postes Centre, catalogue/créneaux/admissions/résultats/qualité/sécurité/équipements ; soins à domicile de l'offre à la clôture. Sources NAXA, NAXA SERVICES, BOOTIK, ZIPPLE, NAXA SECURITY. Préserver le provisionnement des dix postes et les gardes cliniques ; paiement direct centre/prestataire.
4. **BULK 4 — interopérabilité et qualification** : scanners, OCR, biométrie, push natif/FCM et couverture résiduelle (Web Push Chrome J-3 acquis), audio/partage écran résiduels, GPS livraison, IA, caméras, dispositifs/21 interopérabilités, Bluetooth, mesures/consentement, offline/conflits, restauration, Auth B00, isolation et parité Web/PWA/Android. Sources NAXA, WIDEMEET, LOYABLE, NAXA SECURITY, JOBLY, NAXA SERVICES, ZIPPLE. Ne pas déclarer de preuve physique à partir d'un émulateur.

**Exécution :** audit → récupération et adaptation des seuls écarts démontrés → correction par contradiction → recettes applicatives, techniques, métier globales simultanées si isolées → correction et relance → preuve → continuité. Les quatre BULKS de construction complètent B00–B16, ne les remplacent pas. Aucun déploiement, aucune mutation Production, aucune nouvelle branche. Aucun taux de complétude métier sans dénominateur exhaustif. Ce commit documentaire ne relance pas la CI.


---

## 01/12/2026 — BULK 1 CTO : consolidation des fonctionnalités transversales (exécution 1)
Base inspectée : 6eb5ac1b1d60b1fd3c9baa401236f1627375e494. Cahier des charges v3.7 (atlas F01/F02/F04/F23/F40/F41/F42/F44/F45/F52/F54/F69 et sections 4, 7B, 8). Périmètre : les 19 unités de travail proposées ; les acquis PASS ne sont pas reconstruits. Contrôle ciblé des routes et appels métiers existants, sans certification exhaustive.

| Unité B1 | Constat / action | Statut avant CI |
|---|---|---|
| 1 Profil/session | Shell et navigation déclenchaient des requêtes sous callback Auth, courses concurrentes ; connexion SSR conservait layout. Déférer, invalider lectures obsolètes, recharger après login. | Corrigé, à prouver |
| 2 Rôles/permissions | Documents, journal et API export Comptable utilisaient pharmacie_id historique au lieu du poste actif. Aligner sur RPC du layout, refuser profil inactif/rôle hors périmètre, conserver privilèges. | Corrigé, à prouver |
| 3 Invitations/révocations | PASS historiques Pharmacie/Centre ; extension multi-org non certifiée. | Partiel |
| 4 Navigation/univers | Diagnostic précédent shell=false ; correction candidat ci-dessus, garder tests B01 et gardes serveur. | Corrigé, à prouver |
| 5 Notifications internes | NotificationGlobale et écran notifications présents, Web Push J-3 historique PASS ; matrice interne à qualifier. | Partiel |
| 6 Documents | Page Comptable reliée aux rapports/rappels/reçus ; scope corrigé, pas de coffre PDF central démontré. | Partiel |
| 7 Reçus PDF/images | Reçu Promoteur confirmé et imprimable existant ; image et parité non prouvées. | Partiel |
| 8 Exports PDF/Excel | API réelle XLSX/CSV/PDF et audit SHA ; scope corrigé. PDF explicitement résumé, export officiel bilan/TVA/paie refusé faute de mapping ; ne pas créer de faux états. | Partiel |
| 9 FAQ | FaqInteractive présente, recherche/interface ; interactions à qualifier. | Partiel |
| 10 Historiques | Achats/réservations déjà partiellement prouvés ; journal scope corrigé, couverture à étendre. | Partiel |
| 11 Administration comptes | Tests admin existants et contrats d'accès ; pas de nouvelle construction sans écart prouvé. | Partiel |
| 12 Suspension partenaires | Actions existantes ; cycle et refus à vérifier. | Partiel |
| 13 Abonnements | Soumission partenaire et confirmation/refus Admin réels ; cycle et droits à vérifier. | Partiel |
| 14 Géolocalisation | API locale et fallback OSM/rate-limit ; preuve complète à établir. | Partiel |
| 15 Messagerie | RPC envoyer_message_reservation et pages Client/Pharmacie/Centre ; Support Desktop acquis, autres parcours à qualifier. | Partiel |
| 16 Performance Livreurs | RPC naxa_delivery_my_performance ; interface présente, preuve par rôle attendue. | Partiel |
| 17 Commandes/livraisons | RPC naxa_delivery_my_missions, transitions historiques PASS ciblés ; parcours intégral à qualifier. | Partiel |
| 18 Rappels/échéances | RappelsPosologieGlobaux utilise stockage local par identité et intervalle actif ; hors application non garanti. | Partiel |
| 19 Pharmacies de garde | API et page existantes, navigation Promoteur historiquement PASS ; cas garde et disponibilité à vérifier. | Partiel |

Corrections versionnées ensemble : ParcoursClientShell, BottomNav, login SSR, documents/journal-audit/exports Comptable. Tests statiques nouveaux 6 assertions de contrat via npm test ; ne remplacent pas tests navigateur. Le blocage potentiel onAuthStateChange est documenté par Supabase (https://supabase.com/kb/troubleshooting/why-is-my-supabase-api-call-not-returning-PGzXw0). Cause précise du FAIL B01 à confirmer au runtime ; aucun contournement des rôles. B00 révocation de famille reste BULK 4. Aucun changement SQL, aucun déploiement, aucun autre dépôt modifié. Campagne globale via filtres existants qualité, Replay, navigation, Android, secret scan. Navigation et Replay sérialisés par verrou existant ; support Web/Android partagent des fixtures et ne doivent pas se chevaucher sans preuve d'isolation. Sources candidates conservées, aucune récupération externe déclarée sans comparaison. Résultats à relever sur SHA de cette campagne.


### Registre d'exécution B1 — contrôle du SHA d10b558f764e3fd328b99856245c04f851145c45

| Campagne | Run GitHub | Statut vérifié |
|---|---|---|
| NAXA Replay Support, Livechat, Audio and Screen Share E2E | [46635503837](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46635503837) | IN_PROGRESS |
| NAXA quality | [46635503705](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46635503705) | IN_PROGRESS |
| NAXA secret scan | [46635503939](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46635503939) | COMPLETED / SUCCESS |
| Android native build | [46635503931](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46635503931) | IN_PROGRESS |
| NAXA navigation Promoteur E2E Replay — main | [46635503853](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46635503853) | IN_PROGRESS |

Contrôle syntaxe Actions, job 142600799490 : SUCCESS. Les résultats métier restent à établir. Correction du registre prévisionnel : le push a effectivement déclenché Support Web, et non le workflow Replay Promoteur général. Ce dernier contient verify-universe-menu-browser.cjs, non rejoué sur ce SHA ; ne pas déclarer B01 vert sans ce run. La coexistence Support Web/navigation doit être examinée pour les fixtures partagées avant d'interpréter leurs résultats ; aucun lancement supplémentaire mutant concurrent. Pas de dispatch direct accessible via le connecteur. Le support natif, l'ensemble SQL, les parcours fonctionnels spécifiques aux 19 unités et la PWA installée ne sont pas prouvés par les cinq campagnes. Les exports comptables officiels et le coffre PDF restent ouverts selon les limites constatées, et les rappels locaux n'établissent pas une réception en arrière-plan. Les 19 unités ne sont pas entièrement auditées au niveau de chaque exigence atomique du cahier des charges ; aucun W=100 % revendiqué. Aucun code emprunté à JOBLY ou à FAMILLE-NAXA pendant cette passe.


---

## 01/12/2026 — BULK 1 CTO : correction navigation métier (exécution 2)

Bilan révision d10b558f : 4/5 workflows PASS, 7/8 jobs PASS. Qualité 643/643 (dont 6 contrats B1), 171 pages générées, 0 erreur lint (235 avertissements). Android 3 jobs PASS, secret scan PASS, Support Web PASS (8 profils, cycle tickets, notifications, RLS Agents, suspension/réactivation, audio TURN bidirectionnel et partage écran sur Chromium). Navigation 46635503853 FAIL : première ouverture Promoteur et clic sous-navigation Livraisons PASS ; retour document /pharmacie/promoteur timeout 15000 ms. Historique Client A/B isolé et nettoyage PASS. Recette menu Client Replay non déclenchée sur d10b558f. Le menu Client reste non qualifié.

**Contradiction et correction :** l'accès initial et les livraisons réussis excluent une indisponibilité permanente du parcours. Inspection du dashboard : lectures indépendantes séquentielles avant même la décision d'accès commercial, autres agrégats indépendants attendus en plusieurs vagues ; nombreux liens dynamiques de navigation avec préchargement implicite. Cause exacte runtime du timeout non encore isolée ; charge redondante et latence évitables démontrées dans le code. Déplacer les lectures métier après la garde commerciale, paralléliser profils/caisses/stats et groupes d'agrégats indépendants, paralléliser résolution profil/rôle dans loadPromoteurAccess, supprimer le préchargement implicite des liens Promoteur. Conserver strictement scopes et garde commerciale. Diagnostic serveur non sensible de durée >5s, diagnostic retour navigateur ; ne pas augmenter les 15000 ms ni ajouter un retry qui masque l'échec. Trois contrats B1 supplémentaires. Vérifier le vrai retour desktop et mobile, navigation Comptable/Partenaire/Client, puis menu Client et accès verrouillés avec la recette Replay principale. Ajouter au filtre Replay les trois fichiers Auth/menu manquants ; relancer Navigation et Replay sur même SHA. Leur groupe de concurrence existant empêche la superposition des fixtures. Les campagnes indépendantes qualité et secret scan en parallèle. Aucun nouveau déploiement, mutation Production, modification d'autres dépôts ou récupération externe. B00 révocation de famille reste affecté au BULK 4, résultat séparé attendu si le workflow Replay global le rejoue.


### Registre réel de la relance B1.2 — SHA 162e613a7861535bb3e37a3571322404120d2173

| Campagne | Run | Statut observé |
|---|---|---|
| NAXA navigation Promoteur E2E Replay — main | [46638699634](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46638699634) | PENDING |
| NAXA Replay Promoteur E2E (secret-safe, pharmacy isolation) | [46638699721](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46638699721) | IN_PROGRESS |
| NAXA quality | [46638699696](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46638699696) | IN_PROGRESS |

Trois workflows déclenchés, pas de nouveau run Android, Support ni secret scan sur cette révision au moment du contrôle ; les PASS de d10b558f restent historiques, et non des PASS sur ce SHA. Qualité et Replay indépendants ; navigation en attente du verrou Replay partagé. La recette générale Replay contient B00 hors B1 et B01 menu Client : analyser les sous-résultats indépendamment. Pas de conclusion définitive avant résultats terminales. Les 19 unités B1 ne sont pas entièrement qualifiées. Ne pas passer B2. Aucun élargissement hors cahier des charges.


---

## 01/12/2026 — Audit CTO transversal B00 Auth, reprise de l'anomalie de famille

### Résultats B1.2 sanctuarisés
SHA 162e613a : qualité 646/646, 9/9 contrats B1, build 171/171, 0 erreur lint, 237 warnings. Replay 46638699721 : menu Client cinq univers secondaires visibles et verrouillés, six accès directs redirigés, sélecteur public six cartes PASS ; Web Push 3/3, crédits comptoir/Marketplace/comptabilité et Storage PASS. Seul FAIL du workflow : B00 Auth famille (ancêtre 400 refresh_token_already_used, descendant 200 même session). Navigation 46638699634 SUCCESS : retour Promoteur 4485 ms (<15 s), sidebar et mobile PASS, historique A/B isolé, scénario Marketplace B2 et restitution stock=3 PASS. Ces deux anomalies navigation sont closes sur ces périmètres. B1 global reste ouvert sur autres unités non prouvées.

### Analyse contradictoire du périmètre B00
- Le FAIL se reproduit via REST Auth direct après 2 rotations même session, hors UI, middleware et SDK : ni délai Playwright ni défaut de navigation ne peuvent expliquer ce comportement. Rejeu du grand-parent hors fenêtre 15 s, rejet 400 ; exception parent direct et réutilisation légitime ne suffisent pas à l'expliquer. Code GoTrue public : retour refresh_token_already_used peut intervenir sans RevokeTokenFamily lorsque RefreshTokenRotationEnabled est désactivé. Hypothèse dominante réglage détecter/révoquer désactivé ; autre possibilité comportement/version fournisseur. Pas de preuve de valeur active. Sources https://supabase.com/docs/guides/auth/sessions et https://github.com/supabase/auth/blob/master/internal/tokens/service.go.
- Les deux connexions Supabase MCP refusent get_project pour le seul ref Replay pwfftcsjyeibxxqhwysw (permission denied). Aucun outil de gestion Auth config accessible, aucun secret Management existant attesté dans les workflows. Ne pas substituer clé service_role à token Management. Pas de PATCH distant effectué dans cette passe. Pas de changement Production.
- Corriger les défauts périphériques prouvés : mutex partagé Android sign-in/restore/sign-out/token courant ; persistance immédiate de la paire renouvelée avant appel profil ; code error_code sémantique et distinction erreur terminale/transitoire ; logout ordinaire local explicite ; compagnon login sérialisé avec refresh ; API bearer 429/5xx/absence statut => 503 (pas invalidation de session) ; middleware copie cookies tournés vers les redirections et no-store sur réponse protégée.
- Nouvelle recette : révocation globale exige refus HTTP 400/401 avec code terminal explicite (ni 429 ni 5xx ni 200 vide) ; API native testée avant rejeu, observation JWT déjà émis après famille/global distincte du refresh ; expiration naturelle signée sur session dédiée seulement si délai <=120 s, sinon NOT RUN explicite. Aucun changement de durée JWT, aucun faux jeton. Ancien seuil 15 s et exigence rejet descendant conservés. Le contrôle de famille reste indépendant de la révocation globale.
- Script scripts/e2e/replay-auth-config.cjs épinglé au ref Replay ; GET Management ne journalise que rotation et fenêtre de réutilisation ; mode --apply explicite PATCH des seules différences attendues true/10 secondes puis GET de contrôle. CI audit par défaut ; option workflow_dispatch repair_replay_auth uniquement si jeton dédié NAXA_REPLAY_AUTH_MANAGEMENT_TOKEN autorisé. Le jeton n'est pas attesté configuré ; pas d'application automatique sur push. Si refus persiste après configuration confirmée, escalader au fournisseur avec preuve minimale, jamais inventer une révocation. Les tests mock prouvent le contrat du script, non la configuration distante.
- Audit statique supplémentaire : changement de mot de passe récupération révoque explicitement globalement, parcours historiques Pharmacie/Promoteur via admin updateUserById n'ont pas cette confirmation ; à qualifier séparément (pas de correction non vérifiée dans cette passe). La validité JWT résiduelle après logout, RLS/Storage et accès directs au Data API nécessitent une qualification séparée ; pas de promesse de révocation immédiate de JWT sans preuve. APK/émulateur ne prouvent pas matériel physique.

Relance des recettes qualité, Replay Auth/browser et Android sur révision de correction ; le changement middleware peut déclencher Support et Navigation selon filtres, vérifier les runs effectifs. Aucun déploiement, aucune écriture Production, aucune modification d'autre application. B00 reste rouge tant que la famille n'est pas effectivement révoquée par Auth et que l'expiration JWT n'est pas qualifiée.

### Registre des exécutions Auth transversales — SHA c417961aa4d802b304d800f2ef4eaa1d1dc0e77c

| Campagne | Run GitHub | Statut observé |
|---|---|---|
| NAXA secret scan | [46642088648](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088648) | COMPLETED / SUCCESS |
| NAXA Replay Promoteur E2E (secret-safe, pharmacy isolation) | [46642088580](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088580) | IN_PROGRESS |
| Android native build | [46642088516](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088516) | IN_PROGRESS |
| NAXA quality | [46642088666](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088666) | IN_PROGRESS |
| NAXA Replay Support, Livechat, Audio and Screen Share E2E | [46642088565](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088565) | IN_PROGRESS |
| NAXA navigation Promoteur E2E Replay — main | [46642088528](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088528) | PENDING |

Replay job 142623577062 : contrats préalables et préflight PASS ; étape audit Management terminée SUCCESS (peut être NOT RUN si token absent, ne prouve pas la valeur config ; lire les logs) ; étape PATCH explicitement SKIPPED. Le blocage gestion distant demeure non levé. Navigation et Replay utilisent le verrou commun ; Support Web a également démarré, avec risque de fixtures partagées à contrôler si anomalie ; ne pas lancer de nouvelle campagne mutante simultanée. Android/qualité/scan indépendants. Aucune certification du nouveau SHA tant que les campagnes ne sont pas terminées. Le point rouge B00 doit être vérifié sur les résultats spécifiques de famille, de révocation globale et de JWT, indépendamment des résultats d'autres modules.


### 01/12/2026 — Passe CTO limitée au rouge B00 : verrou de gestion Replay
Audit d'accès, aucune intervention sur les jaunes. Les deux connexions Supabase listent leurs projets avec succès, mais le ref Replay pwfftcsjyeibxxqhwysw n'apparaît dans aucune liste accessible ; les deux get_project sur Replay ont retourné permission denied. La liste de branches du projet NAXA accessible (lecture de métadonnées seulement) ne contient que main, pas ce ref Replay. Le refus ne provient donc pas simplement du choix du compte connecté. Aucun droit de gestion sur Replay n'est établi. Les paramètres Management API refresh_token_rotation_enabled et security_refresh_token_reuse_interval sont confirmés par la référence officielle https://supabase.com/docs/reference/api/v1-update-auth-service-config ; valeur effective Replay toujours inconnue. Aucun PATCH, changement SQL, mutation Production ou contournement de droits. Le workflow 46642088580 est en cours ; son étape de correction Management est SKIPPED. Les logs complets sont indisponibles pendant le run. Prochaine action nécessaire : un administrateur autorisé de Replay vérifie/active rotation true et fenêtre 10 s, ou donne accès Management au projet ; utiliser la procédure repair_replay_auth existante seulement après autorisation vérifiée, puis preuve directe que l'ancêtre et le descendant de la même famille sont refusés. Ne pas faire de logout compensatoire avant le test de descendant. Si configuration conforme mais FAIL persistant, incident fournisseur à instruire avec preuves non sensibles. B00 famille reste ROUGE, pas de nouvelle campagne superposée ; aucune nouvelle modification applicative dans cette passe.


### 01/12/2026 — B00 : correction de référence locale et recours de famille
Audit comparatif JOBLY/LOYABLE/ZIPPLE/COTIZ : aucun n'apporte la preuve de révocation native automatique sur le service NAXA Replay hébergé. Intégration dans NAXA d'un laboratoire isolé reproduisant la configuration Auth cible et d'un candidat SQL de garde de famille inspiré de leurs mécanismes : docs/security/b00-recovery. Workflow réel GoTrue/PostgreSQL/PostgREST local, sans clé distante. Test natif strict puis test garde restrictive et rotation atomique : deux preuves séparées. Le candidat SQL ne modifie pas les RLS du produit et ne constitue pas une correction livrée ; l'intégration complète exige les gardes sur tous accès et des jetons applicatifs opaques avec conservation upstream serveur. Pas de modification de la recette hébergée ni de nouveau lancement redondant sur Replay. Dernière campagne c417961a : qualité/Android/navigation/scan PASS ; Replay FAIL famille, Management NOT RUN jeton absent ; Support Web également FAIL, distinct du périmètre B00 demandé. Aucun traitement des jaunes ni autre module. La correction distante reste bloquée, aucun changement Production. Voir docs/security/b00-recovery/README.md.

Preuves de lancement SHA 826c55fd7db5bd74dddf618a9741841908506c4e : laboratoire B00 [46645710815](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46645710815) IN_PROGRESS, job 142636262385, installation CLI PASS, démarrage pile locale en cours ; qualité [46645710678](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46645710678) IN_PROGRESS. Aucun PASS runtime revendiqué. Si assertion native échoue, le script actuel s'arrête avant preuve applicative ; séparer les exécutions avant nouvelle qualification si nécessaire. Aucun changement distant de configuration.


### 01/12/2026 — Reprise CTO exclusivement NAXA : séparation des preuves B00
- Révision 826c55fd : qualité [46645710678](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46645710678) SUCCESS (2/2 jobs), laboratoire [46645710815](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46645710815) FAILURE. Job 142636262385 : CLI, démarrage pile locale, installation SQL et nettoyage SUCCESS ; script interrompu sur « B00 native family still accepted: HTTP 200 / non fourni ». Le rejet de l'ancêtre est confirmé par les assertions précédentes. Garde applicative NON EXÉCUTÉE, et non FAIL métier. Configuration TOML locale rotation=true, fenêtre=10 s validée au démarrage ; valeur effective interne du service hébergé non démontrée. Le défaut se reproduit hors UI, SDK et Replay. L'hypothèse configuration distante seule n'explique pas la reproduction locale ; la cause interne fournisseur reste à instruire. Aucun logout compensatoire ni affaiblissement des assertions.
- Audit documentaire ciblé : cahier normatif docs/CAHIER_DES_CHARGES.md v3.7 (§2bis : quatre sessions simultanées, cinquième refusée sans expulsion automatique ; F01 : identifiant/mot de passe, verrouillage et déconnexion, panier conservé, audit ; F02 : blocage compte enfant). Décisions fondateur et addendum 02/11/2026 priment, connexion Promoteur mot de passe uniquement, validations sensibles distinctes. NAXA_Cahier_des_charges-1.md est archive non normative. Catalogue docs/recettes/RECETTES_E2E_BULK_TRANSVERSALES_GO_LIVE.md B00 §4 point 7 : renouvellement/révocation serveur et preuves UI, Auth, RLS/RPC, audit sur Web/PWA/APK ; B14 : Storage, accès direct, révocation cache/offline/push. Audit du périmètre Auth seulement, pas une certification des 2733 lignes du cahier ni de tous les bulks.
- Correction atomique sur main [b75fbcca](https://github.com/audreymendomo23-netizen/NAXA/commit/b75fbcca0e7a77fdcad490d5e28a711e380e0d61) : scripts/e2e/b00-local-family-proof.cjs et workflow .github/workflows/naxa-b00-family-local.yml, README laboratoire. Matrice native/application, fail-fast=false, piles locales indépendantes, mêmes assertions natives, course réelle de deux connexions PostgreSQL, exactement un ROTATED et un CONFLICT, descendant perdant DENIED. Aucun changement des tables, RPC ou politiques métier.
- Registre réel de relance : [46646794204](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46646794204) IN_PROGRESS, jobs 142640077462 native et 142640078010 application, installation CLI SUCCESS pour les deux et démarrage pile locale en cours ; [46646794206](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46646794206) qualité IN_PROGRESS. Aucun PASS anticipé.
- Point de reprise : relever les résultats séparés, corriger le recours s'il échoue. Même en cas de PASS synthétique, intégration produit non réalisée : gateway opaque et rotation/revocation atomiques, conservation chiffrée serveur, accès directs API/RLS/RPC/Storage/Realtime, cache/offline et clients Web/PWA/Android, sessions indépendantes et limite quatre. Exiger preuve sur Replay autorisé ; accès Management toujours non établi selon checkpoint précédent, aucun PATCH. B00 rouge sur la famille native ; ne pas clore ni avancer sur les autres bulks. Aucun autre dépôt, branche d'application externe ou configuration distante consulté ou modifié pendant cette passe ; aucune commande de déploiement ni migration Production.


### 01/12/2026 — B00 : intégration produit du recours, branche de sécurité
- Résultats définitifs b75fbcca : laboratoire [46646794204](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46646794204) : natif [142640077462](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46646794204/job/142640077462) FAIL descendant HTTP 200 ; recours [142640078010](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46646794204/job/142640078010) PASS, rotation atomique, conflit de concurrence, révocation, garde RLS et frère préservé. Qualité 46646794206 2/2 PASS.
- Branche NAXA exclusivement [security/b00-family-integration](https://github.com/audreymendomo23-netizen/NAXA/tree/security/b00-family-integration), base 82a2a6db, isolation du produit de production. Commit [0cd38592](https://github.com/audreymendomo23-netizen/NAXA/commit/0cd385929f2df376bc87110a257b71d889d61251) : passerelle produit src/lib/auth/family-gateway.ts, transport partagé, API v1/auth/family, registre privé SQL product-family.sql, AES-256-GCM avec AAD session_id et empreintes SHA-256 des jetons opaques, claim/finish/abort, révocation local/global/others, vérification Auth de l'identité avant inscription, garde API native ; adaptation SSR/browser et Android principal. Aucune migration canonique ou distante appliquée. [59e5938c](https://github.com/audreymendomo23-netizen/NAXA/commit/59e5938c08216229ce8540826aa522763c0b3783) : middleware avec origine explicitement configurée, garde directe PostgREST pre-request (refus si hook existant), politiques restrictives Storage et Realtime candidates, correction SC2155 et test direct HTTP 401. [147f1b9f](https://github.com/audreymendomo23-netizen/NAXA/commit/147f1b9f5588a1f818205d931a54ffe9ba224209) : mise à jour du contrat statique Android pour exiger le logout local via passerelle, password/refresh via passerelle, sans refresh direct. Assertions de concurrence et persistance conservées.
- **Preuve applicative de la passerelle produit** [46649744072 / 142650413450](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46649744072/job/142650413450) SUCCESS : NAXA_B00_PRODUCT_GATEWAY_PASS, émission opaque, vraie rotation Auth, concurrence, rejeu, famille indépendante, JWT non enregistré refusé par RPC de garde. Ce run qualifie la bibliothèque produit sur pile locale, pas encore l'endpoint Next, les UI ni le verrou global. Première qualité 46649743745 FAIL contrat statique logout Android et SC2155. Seconde qualité [46650028619](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46650028619) syntaxe SUCCESS, test Android historique FAIL (contrat corrigé par 147f1b9f). Nouvelle qualité [46650181882](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46650181882) IN_PROGRESS. Nouvelle preuve enforcement [46650028751](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46650028751) IN_PROGRESS au contrôle ; ne pas extrapoler PASS antérieur.
- Contradiction du cahier : v3.7 quatre sessions, mais migration 20261021040125 supprime explicitement le plafond ; ne pas restaurer ce mécanisme sans arbitrage. Le TTL de 30 jours est un paramètre candidat à valider, non une décision métier. En cas de rotation fournisseur ambiguë, le candidat force la réauthentification plutôt que de réutiliser un jeton possiblement consommé ; impact réseau/hors ligne à qualifier.
- **Point de reprise exact** : relever les deux dernières campagnes, corriger les échecs ; vérifier endpoint réel et Web/PWA (login, Google PKCE, OTP/inscription et récupération, redirections, cookies, concurrence onglets/middleware, remember me, déconnexion), Android principal et compagnon paiement ; audit des fonctions privilégiées et accès directs, Storage (y compris URLs signées déjà émises et buckets publics), Realtime (canaux déjà ouverts), cache/file offline et RLS existantes. Inventorier hook PostgREST existant et composer si nécessaire. Générer migration canonique avec CLI seulement après qualification. Variables Replay à préparer, jamais dans le dépôt : NAXA_FAMILY_AUTH_ENABLED, NEXT_PUBLIC_NAXA_FAMILY_AUTH_ENABLED, NAXA_FAMILY_GATEWAY_ORIGIN, NAXA_FAMILY_ENCRYPTION_KEY, SUPABASE_SECRET_KEY et NAXA_RATE_LIMIT_SECRET. Aucun secret réel ajouté. Ne pas activer partiellement, ne pas fusionner avant preuves. Voir docs/security/b00-recovery/PRODUCT_INTEGRATION.md sur branche. Droits de gestion Replay toujours non établis. B00 reste ouvert, aucune modification d'autre application, aucune commande de déploiement, aucune activation ou mutation Production.


### 01/12/2026 — B00 : passe corrective globale des rouges et jaunes, branche isolée
- Relevé des campagnes précédentes : qualité 46650181882, syntaxe PASS, tests node 0 FAIL, TypeScript FAIL (TS2769/TS2345/TS2322 Buffer incompatible ArrayBufferView dans AES-GCM). Intégration renforcée 46650028751 FAIL HTTP 503 au début du scénario après installation SQL et hook. La passerelle sans enforcement 46649744072 reste PASS historique seulement. Révocation native Supabase toujours FAIL historique ; ne pas déclarer B00 clos.
- Correction [a6e6b366](https://github.com/audreymendomo23-netizen/NAXA/commit/a6e6b366fc5d9815ed9d93e6355115c2d8539716) : conversion explicite Uint8Array/AAD TextEncoder sans cast de contournement ; garde SQL imbriquée pour ne pas résoudre le schéma privé hors rôle authenticated (hypothèse privilèges à confirmer par CI, pas une cause prouvée du 503) ; diagnostic RPC/SQLSTATE uniquement ; fixtures jetables REST publique/privée et Storage privé, preuves positives et négatives séparées, attente bornée de rechargement PostgREST fondée sur le refus PT401. Compagnon de paiement NAXA raccordé à la même passerelle opaque HTTPS, refus des anciens refresh au renouvellement et redirections HTTP désactivées.
- Correction [3527fea0](https://github.com/audreymendomo23-netizen/NAXA/commit/3527fea0b64761f086d562ff49908e54cea36239) : transport SDK getUser exige registre actif après validation Auth ; inscription complete-signup utilise authentification bearer commune avant les écritures service_role ; assertions révocation SDK et session indépendante ; workflow Android dédié sans secret distant, builds et tests natifs principal/compagnon sans publication. La recherche GitHub des autres appels directs n'a pas retourné de résultats exploitables : inventaire exhaustif des API privilégiées non acquis. Le hook Data API ne protège pas seul Storage, Realtime ou GraphQL ; liens signés et canaux existants restent à traiter. Référence Supabase : https://supabase.com/docs/guides/api/securing-your-api.
- Relances a6e6b366 : [46651369655](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651369655) IN_PROGRESS, [46651369680](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651369680) syntaxe PASS, qualité IN_PROGRESS au contrôle. Dernier candidat 3527fea0 : [46651635298](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651635298) Android IN_PROGRESS ; [46651634955](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651634955) passerelle QUEUED ; [46651635425](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651635425) qualité PENDING. Aucun PASS anticipé. Pas de recette native fournisseur relancée sans modification de sa cause.
- Point exact : relever les résultats du même SHA, analyser SQLSTATE si 503 persiste ; vérifier la qualité TypeScript/build, puis couverture Web/PWA réelle (PKCE/OTP/récupération, onglets et SSR, cache, expiration, offline) et APK authentifié, permissions des API privilégiées, Storage URLs signées et Realtime canaux existants ; ne pas confondre builds et E2E. Pas de preuve Replay hébergé ni activation distante. La branche de sécurité reste non fusionnée ; main ne contient que la continuité. Aucun changement d'autre application, aucune migration réelle, aucun déploiement. B00 reste ouvert.


### 01/12/2026 — B00 : candidat correctif 5/5 verts et relance Replay après ajout du secret Management
- Résultats définitifs du candidat isolé [3527fea0](https://github.com/audreymendomo23-netizen/NAXA/commit/3527fea0b64761f086d562ff49908e54cea36239) : [46651634955](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651634955) job 142657094799 SUCCESS (passerelle produit renforcée) ; [46651635425](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651635425) jobs 142657268236 et 142657268750 SUCCESS (tests/TS/lint/build, syntaxe Actions) ; [46651635298](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46651635298) jobs 142657096409 et 142657096798 SUCCESS (Android principal et compagnon, trois variantes). Total 5/5 jobs, aucune extrapolation à B00 intégral ni au parcours réel APK/Web/PWA.
- L'utilisateur confirme l'ajout du secret GitHub Actions NAXA_REPLAY_AUTH_MANAGEMENT_TOKEN après la précédente absence constatée dans la recette Replay (job 142623577062). Aucune valeur de secret lue, stockée dans la continuité ou affichée. La présence et les droits effectifs doivent être confirmés par l'étape Management.
- Relance réelle acceptée par GitHub du job Replay initial 142623577062, run [46642088580](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088580), tentative 2, nouveau job [142670139591](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46642088580/job/142670139591), IN_PROGRESS au contrôle ; audit Management PENDING. Révision historique c417961aa4d802b304d800f2ef4eaa1d1dc0e77c : relance volontaire de la même recette native pour isoler l'effet de la nouvelle variable, distincte du candidat 3527fea0. La relance n'active pas repair_replay_auth (uniquement workflow_dispatch explicite), donc audit en lecture seule de la configuration Auth, puis recettes existantes ; aucune modification de paramètres Auth ordonnée. Ne pas relancer sans cause les 5 jobs isolés déjà verts.
- Point exact de reprise : vérifier le code HTTP et le résultat de l'audit Management (lecture des paramètres Replay), puis les assertions natives rejeu ancêtre/descendant et expiration. Si 403, contrôler droits du compte/token ; si configuration incorrecte, traiter exclusivement Replay avec correction ciblée après preuve ; si configuration correcte et descendant accepté, conserver le diagnostic fournisseur et le recours applicatif. Les droits Management effectifs, les parcours complets Web/PWA/APK, Realtime existant, Storage signé et inventaire exhaustif des API privilégiées restent à qualifier. Aucune fusion de la branche sécurité, aucune migration distante appliquée ni déploiement production par cette intervention. NAXA uniquement. B00 reste ouvert.

- Contrôle intermédiaire de la tentative 2 : étape « Auditer les paramètres Auth Management Replay » COMPLETED/FAILURE, job global IN_PROGRESS (installation Playwright). Le téléchargement des logs du job en cours renvoie 404 BlobNotFound ; cause HTTP/permissions/configuration non établie. Ne pas déclarer le token validé ou absent. Attendre disponibilité des journaux du job 142670139591 pour diagnostic exact ; aucune nouvelle modification de secret.

### 01/12/2026 — Cause Management isolée : HTTP 403
- Diagnostic indépendant en lecture seule, branche security/b00-family-integration, commit e1563232ca68b2915cf0fc620d26b61b27048644, [run 46655937277](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46655937277), job 142672278987 : TOKEN_PRESENT=true ; MANAGEMENT_HTTP=403 ; échec confirmé. URL Replay épinglée et contrôlée ; aucune valeur de secret affichée. L'absence de variable est exclue ; autorisation de lecture Management refusée. Le détail entre permission auth_config_read manquante, périmètre du token incorrect et rôle du compte insuffisant n'est pas établi. La documentation Supabase du GET /v1/projects/{ref}/config/auth exige auth_config_read. Reprendre avec token scoped au projet pwfftcsjyeibxxqhwysw, permission Auth config Read only pour audit ; ne pas élargir à Full Access. Aucun PATCH, aucune migration, aucun changement production. Le workflow de diagnostic déclenche aussi les deux campagnes isolées existantes 46655936964 et 46655937060. Le test natif Replay reste distinct du diagnostic de permission et B00 demeure ouvert.


### 01/12/2026 — Décision utilisateur : Management Auth hors critère bloquant, poursuite B00
- Décision explicite : ne plus conditionner la clôture B00 au succès du GET Management Supabase ni à la correction interne du fournisseur ; exigence de révocation effective des familles et protection des données maintenue. Le refus HTTP 403 reste une preuve historique et un diagnostic facultatif, pas une preuve de sécurité applicative ni un vert artificiel. Ne plus demander de renouvellement du token pour les recettes ordinaires.
- [955f425f](https://github.com/audreymendomo23-netizen/NAXA/commit/955f425fe345a4bc7d0cd3b5545a80d0c2ba2dae) main : audit Management désormais seulement sur workflow_dispatch avec audit_replay_auth=true, non bloquant ; réparation explicite séparée conservée. Aucun test fonctionnel de sécurité supprimé ; maintien de la recette native historique tant que le remplacement applicatif n'est pas qualifié sur les parcours complets. [46658158751](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658158751) en cours, job 142680137256 : Management SKIPPED volontaire, préparation des cinq identités Client/Caisse/Stock/Comptable/Pharmacien SUCCESS. Le précédent run 46642088580 tentative 2 avait échoué avec mot de passe Stock non disponible après l'échec Management ayant bloqué le provisionnement ; la nouvelle préparation réussie confirme que cette étape n'est plus bloquée. Qualité main [46658158930](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658158930) en cours.
- Branche security/b00-family-integration : e1563232 avait qualité et passerelle SUCCESS (46655936964, 46655937060), diagnostic Management FAIL 403 46655937277 hors gate désormais. [eff9efe3](https://github.com/audreymendomo23-netizen/NAXA/commit/eff9efe3529bcd5bb6ebf262fb6ce2ea662c9303) : par contradiction, le scope family_auth_ip de la vraie route n'est autorisé ni par le RPC naxa_rate_limit_v1 ni par la contrainte SQL existante (migrations 20261117224500 et 20261117224600). Raccordement au scope ip_login existant, 5/600s, sans désactiver le rate limiter. Recette existante étendue au véritable endpoint HTTP Next local, RPC réel sur table fixture jetable ; vérification du refus 429 et réexécution des assertions de révocation/REST/Storage/SDK. [46658467291](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658467291) IN_PROGRESS. Aucune validation anticipée. Les limites IP cumulées pour opérations Auth, parcours UI Web/PWA et APK, intégration production du SQL, Realtime et liens signés restent à qualifier. Aucun déploiement, aucun PATCH Management, aucune migration distante, aucune autre application.

### 01/12/2026 — Contrôle des recettes après retrait Management
- Main [46658158930](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658158930) SUCCESS 2/2. Replay [46658158751](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658158751), job 142680137256 IN_PROGRESS : toutes les étapes exécutées sont réussies hors deux diagnostics Management volontairement SKIPPED ; notamment provisionnement cinq identités, Centre d'examens neuf postes, réception Web Push Chrome, remboursement crédit JWT Caisse. Recette navigateur crédit comptoir en cours, Storage restant ; pas de verdict final anticipé.
- Candidat eff9efe3 : [46658467291](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658467291/job/142681228518) SUCCESS, marqueurs NAXA_B00_HTTP_ROUTE_PASS et NAXA_B00_PRODUCT_GATEWAY_PASS à 13:41:21 UTC. Vraie route Next, limite de tentatives et cycle de vie de famille démontrés sur pile locale isolée. [46658467337](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658467337) : tests/TS/lint/build SUCCESS, actionlint FAIL SC2034 (variable i inutilisée dans la boucle readiness), correction [ed727870](https://github.com/audreymendomo23-netizen/NAXA/commit/ed727870ea76a9734a2276a86275f4b338a1bf0f) affichage du numéro de tentative, sans changement de contrat. Relance produit [46659505357](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46659505357) IN_PROGRESS ; relance qualité non encore visible au contrôle. Vérifier les deux jobs qualité du nouveau SHA avant vert. Les preuves précédentes restent rattachées à leur SHA.
- B00 global ouvert : finir Replay et analyser ses éventuels échecs avec logs, puis qualification Web/PWA/APK et accès privilégiés/Realtime/Storage signés du candidat. Aucun déploiement, aucun changement SQL distant, aucun autre projet traité. Pas de relance du diagnostic facultatif Management.

### 01/12/2026 — Qualification B00 simultanée des canaux et contrats restants
- Candidat ed727870 : passerelle [46659505357](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46659505357) SUCCESS ; qualité [46659618571](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46659618571) SUCCESS 2/2. SC2034 clos. Replay main [46658158751](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658158751) FAILURE uniquement sur recette navigateur agrégée : logs Auth 1 échec, Crédit 0, rejet ancêtre HTTP400 puis descendant accepté HTTP200 (limite fournisseur connue). Storage et Web Push réussis, provisionnement réussi. Management facultatif SKIPPED volontaire. Ne pas relancer le défaut natif sans changement ; la sécurité effective demeure une exigence bloquante jusqu'à qualification du remplacement.
- Nouvelle révision isolée [62b3a4fd](https://github.com/audreymendomo23-netizen/NAXA/commit/62b3a4fdb9ccb56796062765cc3446a6e494eb7a), 5 workflows simultanés constatés : [46660510096](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46660510096) navigateur SSR et Android runtime (matrice 2 jobs), [46660510401](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46660510401) contrats identité/cumul/espaces, [46660509886](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46660509886) builds Android principal et compagnon, [46660509813](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46660509813) vraie passerelle HTTP et garde REST/Storage, [46660510190](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46660510190) qualité. En cours/queued au lancement. Les tests navigateur utilisent le SDK navigateur réel, cookies SSR et middleware ; l'instrumentation Android utilise le vrai AuthRepository, Keystore, renouvellement, révocation et logout sur émulateur. Fixture minimale admin synthétique et pile locale jetable ; route et page de preuve générées uniquement en CI. Ce n'est pas une qualification des écrans métier ni une réexécution des cinq suites SQL Replay (contrats statiques seulement pour le nouveau workflow identité). Le test Android force un JWT invalide pour vérifier la rotation, pas une preuve d'expiration temporelle. Aucun secret distant requis pour ces nouvelles campagnes. Aucun PATCH, déploiement ou migration distante, aucun autre projet.
- Exigences restantes après ces campagnes : couverture intégrale B00 §4 et 16 scénarios identité unique sur Web/PWA/Android, approbations, suspension/expiration/révocation des affectations, vrais parcours métier, OTP/PKCE/récupération, concurrence multi-onglets, état hors ligne, accès privilégiés, Realtime et liens signés. Les cinq suites SQL historiques sont documentées mais doivent être distinguées des nouvelles preuves ; accès DB Replay non établi. Ne pas déclarer B00 à 100 % sur un sous-ensemble. Reprendre par résultats de la nouvelle révision, corriger en bulk les défauts confirmés.

### 01/12/2026 — Passe CTO corrective groupée des cinq campagnes B00
- Révision 62b3a4fd : identité/cumul contrats 31/31 PASS (46660510401, job 142688477196) ; Android principal et compagnon 2/2 PASS (46660509886) ; passerelle 46660509813 PASS ; actionlint 142688478171 PASS. Trois jobs rouges : browser 142688476956 et Android runtime 142688475724 arrêtés à la préparation commune (esbuild Could not resolve "../src/lib/supabase/client"), qualité 142688477539 TS2307 sur scripts/e2e/b00-browser-entry.ts après tests Node #fail 0. Cause commune vérifiée : depuis scripts/e2e, ../../src est le chemin correct. Aucune preuve de défaillance du mécanisme Auth dans ces trois logs, ni preuve runtime navigateur/Android encore acquise.
- Correction atomique [6548719b](https://github.com/audreymendomo23-netizen/NAXA/commit/6548719b4d049f47172c87ec6fe625ed48f5b081) : import relatif corrigé ; installation Chromium avant démarrage du serveur, préparation spécifique navigateur hors chemin Android ; tous les cinq workflows déclenchés sur chaque push de la branche dédiée pour requalifier ensemble les preuves sur un seul SHA. Pas de suppression d'assertion ni d'assouplissement de sécurité.
- Relances effectives même SHA : [46661444977](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661444977) identité SUCCESS ; [46661444847](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661444847) browser + Android runtime IN_PROGRESS ; [46661445225](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661445225) builds Android IN_PROGRESS ; [46661445150](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661445150) passerelle IN_PROGRESS ; [46661444931](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661444931) qualité IN_PROGRESS. Ne pas relancer le rouge fournisseur natif ni Management facultatif sans changement du périmètre décidé. B00 ouvert ; qualification intégrale des scénarios métier et garde réelle tous canaux non acquise. Aucune fusion, activation, migration distante, publication ou autre projet.

### 01/12/2026 — Verdict campagne corrective 6548719b : 8/8 jobs verts
- [46661444977](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661444977) identité/contrats SUCCESS 31/31 ; [46661444847](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661444847) browser job 142691784330 SUCCESS (NAXA_B00_BROWSER_SSR_PASS à 13:58:11 UTC : SDK navigateur, rotation, cookies, middleware et refus session révoquée), Android job 142691783762 SUCCESS (connectedDebugAndroidTest, 1 test réellement démarré et terminé sur emulator-5554 API 35, BUILD SUCCESSFUL ; classe B00FamilyRuntimeInstrumentationTest ciblée) ; [46661445225](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661445225) builds Android 2/2 SUCCESS ; [46661445150](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661445150) job 142691785412 SUCCESS, marqueurs NAXA_B00_HTTP_ROUTE_PASS et NAXA_B00_PRODUCT_GATEWAY_PASS ; [46661444931](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46661444931) qualité 2/2 SUCCESS, Node 652/652, actionlint vert. Total 8/8 sur même SHA, aucune recette en cours ou rouge dans cette campagne. Trois échecs de préparation précédents levés.
- Qualification du mécanisme applicatif sur pile jetable et fixtures minimales acquise dans le périmètre testé ; pas de preuve que la révocation native du fournisseur est corrigée, ni de qualification exhaustive des huit parcours B00 métier (UI Web/PWA/Android réelle, approbations/cumul et statuts, OTP/PKCE/récupération, Realtime et liens signés, accès privilégiés). 100% des jobs de cette campagne n'est pas W=100% de B00. Branche candidate non fusionnée, aucun déploiement ou changement distant. Diagnostic Management facultatif hors gate. Contrôle seul, aucune relance inutile des verts ni nouvelle modification produit.

### 01/12/2026 — Confidentialité et verdict B1 après campagne B00
- Document `docs/legal/POLITIQUE-CONFIDENTIALITE-NAXA.md` actualisé en projet v1.1 interne : séparation identité/espaces et données Client, principe de restriction des destinataires professionnels, stockage sécurisé Android et objectifs de protection du cycle de vie des sessions. Annexe de validation : preuves isolées 8/8 sur 6548719b, limites restantes et validation préalable à publication. Aucun changement de la page publique v1.0, de coordonnées ou de règles juridiques non vérifiées ; aucune certification de conformité juridique.
- B1 (BULK 1 de consolidation, 19 unités) reste PARTIEL : voir registre 01/12/B1.2. Dernier Replay [46658158751](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46658158751/job/142680137256) confirme API combinée HTTP 200, six cartes, cinq univers verrouillés, six accès directs redirigés et verify-universe-menu-browser.cjs PASS (13:44:52 UTC), crédit 0 échec ; seul échec de l'étape agrégée Auth native B00, distinct de B1. Navigation Promoteur et historique A/B antérieurement PASS sur 46638699634 ; 646/646 qualité sur 162e613a historiques. Ne pas assimiler ces résultats ni les 8/8 du candidat B00 à la clôture de B1. Restent preuves métier des invitations/révocations multi-org, documents/coffre PDF/reçus et exports officiels, FAQ, administration et suspensions/abonnements, géolocalisation, messagerie, livreurs, rappels et garde, parité PWA/Android ; liste à dédupliquer contre les exigences du CDC. B01 transversal : preuves menu et URL acquises mais parcours métier et parité exhaustifs non établis. Pas de taux B1 sans couverture atomique. Aucun lancement supplémentaire ni changement produit demandé dans cette passe ; aucune publication ou mutation distante.

### 01/12/2026 — B1 : lancement groupé des recettes applicatives des 18 unités jaunes
- [aa020278](https://github.com/audreymendomo23-netizen/NAXA/commit/aa02027835ae16c9c73bd333b55be77e695f7733) : campagne dédiée Chromium sur main, ciblant les unités 1,2,3,5–19. [46707877467](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46707877467) QUEUED au contrôle ; qualité automatique [46707876998](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46707876998) QUEUED. Aucune assertion déclarée PASS par anticipation. Six contextes navigateur indépendants en parallèle (Client, Promoteur, Comptable, Admin, Livreur et public), contrôles séquentiels par identité ; provisionneurs existants, verrou Replay partagé, URL épinglée. Pas de mutation Production. Pas de lancement B2.
- Couverture applicative ciblée : profil/édition-annulation/session, refus accès Admin au Client, affectations UI, notifications, documents, reçu imprimable si fixture, export PDF/XLSX réel, FAQ recherche/accordéon, historique/recherche, administration dossiers, écran suspension, règlements abonnements, géolocalisation UI/garde-fous, messagerie recherche, performances et missions Livreur, rappels/actualisation, annuaire gardes. Résultats par unité B1_APP, agrégat B1_APP_SUMMARY ; absence de fixture ou assertion manquante = échec, pas PASS. Ne pas assimiler ouverture des écrans à validation des transitions métier : invitations/révocations, suspensions effectives, paiement, envoi de messages, transitions commandes/livraison, rappels hors application, reçu image, coffre PDF central, exports officiels et parité PWA/Android restent à qualifier selon CDC. Les comptes et affectations de recette sont préparés par scripts Replay existants ; lectures UI, export avec trace et nettoyage des sessions locales/fichiers éphémères uniquement. Pas de sanction, validation de paiement ni mutation de données réelles.

### 01/12/2026 — B1 : correction ciblée de l'authentification Admin
- Campagne [46707877467](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46707877467), job 142858941038 : 8/18 assertions applicatives PASS, 10 FAIL. Les unités Admin 11,12,13,14,18 ont toutes été bloquées avant accès par login HTTP 401. Qualité 46707876998 2/2 SUCCESS. Autres rouges 1,6,7,8,9 hors périmètre de cette passe ; preuves positives préservées.
- Audit contradictoire : profil Admin actif, identité Auth préexistante confirmée et rotation du secret validés par le provisionneur historique, mais son test unitaire accepte explicitement naxa_signup_pending=true ; isFinalizedNaxaProfile refuse ce marqueur avant signInWithPassword. Cause plausible forte du 401, non confirmée dans les logs initiaux qui ne distinguent pas les refus. Les recettes Support antérieures utilisaient magiclink, non le formulaire mot de passe. Garde requireAdminActive impose profil admin actif et rôle serveur admin, layout Admin l'applique ; API native distingue le rôle et le contexte. Ne pas contourner la finalisation ni changer les gardes produit.
- Correction [5a97a1a4](https://github.com/audreymendomo23-netizen/NAXA/commit/5a97a1a43b9728dc21ca87a23be332cf0e56ac00) : normalisation conditionnelle de la seule fixture Admin Replay existante, après validation du ref Replay, username exact, lien Auth/profil, e-mail, confirmation, marqueurs de fixture et rôle Admin actif. Uniquement si pending=true, conservation des autres métadonnées, pending=false et completed=true ; relecture et contrôle, aucune création/réactivation/conversion de profil. Mot de passe éphémère renouvelé comme auparavant. Ajout contrat test négatif sur autre identité, profil inactif et username différent. Aucun changement des règles Auth/RLS produit.
- Nouvelle campagne dédiée [46710864821](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46710864821), job 142869633789 : préflight et provisionneur corrigé SUCCESS, Chromium/build IN_PROGRESS au contrôle. Recette à venir dans ce même workflow : mot de passe fournisseur, refus visiteur/mauvais mot de passe, vrai formulaire UI, cookies SSR, API de session et rôle Admin serveur, cinq unités d'écrans protégés, reload, fermeture locale. Les résultats de finalisation ne prouvent pas encore les parcours ; vérifier logs ADMIN_FIXTURE_PREFLIGHT et marqueurs de preuve. Qualité [46710864641](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46710864641) QUEUED ; Replay général [46710864910](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46710864910) déclenché automatiquement par le provisionneur partagé, PENDING, verrou Replay commun. Pas de relance ciblée des cinq autres rouges. B1 reste ouvert. Aucune écriture Production, aucun déploiement, aucune autre application.

### 01/12/2026 — B1 Admin : correction du harnais de preuve après authentification réussie
- [46710864821](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46710864821), job 142869633789 FAILURE : logs ADMIN_FIXTURE_PREFLIGHT pending=true active=true confirmed=true puis ADMIN_FIXTURE_FINALIZED_PASS pending=false, ADMIN_PROVIDER_PASSWORD_PASS, ADMIN_GUEST_DENIAL_PASS et ADMIN_WRONG_PASSWORD_DENIAL_PASS. L'hypothèse initiale est confirmée par le marqueur réellement présent et le passage de l'assertion HTTP 200 dans le formulaire. Échec ensuite sur response.json : Protocol error (Network.getResponseBody): No resource with given identifier found. Le code de connexion lit sa réponse puis window.location.replace(destination) remplace le document ; Playwright tentait une seconde lecture du corps réseau après le clic. Cause probable du défaut de harnais, pas une preuve de défaillance Auth. Les cinq pages et rôle SSR n'ont pas encore été atteints ; ne pas les déclarer verts. Qualité 46710864641 2/2 SUCCESS.
- Correction [7b52d157](https://github.com/audreymendomo23-netizen/NAXA/commit/7b52d15775e2778e53ba45534d663373749f6f45) : vérifier contrat JSON ok=true/espace=admin sur un contexte HTTP indépendant et contrôler identité UUID réelle, cookies et rôle actif via API session ; conserver le véritable formulaire navigateur avec HTTP 200, destination exacte, cookies SSR, même identité et rôle actif. Plus de lecture CDP fragile de response.json après navigation. Aucune interception/mock/retry masquant une erreur, aucune modification du login produit. Reload exige HTTP réussi, route et titre attendus ; nettoyage des sessions locales même sur assertion intermédiaire en échec. Refus visiteur et mot de passe incorrect maintenus. Les cinq assertions applicatives restent inchangées. Les transitions métier ne sont pas certifiées par ces seuls écrans.
- Relance ciblée [46712047884](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46712047884) PENDING, verrou Replay partagé occupé par [46710864910](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46710864910) IN_PROGRESS (build), empêchant la rotation simultanée des identifiants fixtures. Qualité [46712047934](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46712047934) IN_PROGRESS. Attendre le verdict CI lors du prochain contrôle ; aucun vert anticipé. Autres rouges B1 hors périmètre de cette passe. Aucun déploiement, écriture Production, changement de permissions ou autre application.

### 01/12/2026 — Audit contradictoire des verts/rouges/jaunes B1 et relance corrective groupée

**Registre applicatif ciblé (19 unités de travail B1, pas pourcentage de conformité exhaustive du CDC).** Les verts correspondent uniquement aux assertions réellement exécutées, avec révision et périmètre de preuve. Les preuves de la campagne initiale ne constituent pas une nouvelle qualification du SHA correctif. Le vert fonctionnel intégral reste distinct.

| Unité | Dernière preuve / statut applicatif | État de reprise |
|---|---|---|
| 1 Profil/session | FAIL sélecteur strict Playwright (titre double) | JAUNE : assertion dans le dialogue exact, annulation et persistance conservées ; relance |
| 2 Rôles/permissions | PASS 46707877467, refus accès Admin au Client | VERT sur contrôle négatif ciblé |
| 3 Invitations/révocations | PASS 46707877467, écran Affectations et fonctions accordées | VERT sur écran ; transitions d'octroi/révocation multi-org non certifiées |
| 4 Navigation/univers | PASS 46710864910, API combinée, sélecteur et menu, cinq univers verrouillés, six redirections ; retour Promoteur PASS antérieur 46638699634 | VERT sur périmètre Web éprouvé |
| 5 Notifications internes | PASS 46707877467, écran et compteur | VERT ciblé, pas livraison exhaustive |
| 6 Documents | FAIL redirection Comptable | JAUNE : garde RBAC canonique corrigée ; relance |
| 7 Reçus | FAIL absence du bouton dans le délai, achat de recette non garanti | JAUNE : préparation d'un achat fictif identifié, lecture du vrai récapitulatif et contrôle référence ; relance |
| 8 Exports PDF/Excel | FAIL redirection Comptable | JAUNE : page et API corrigées ; signatures binaires toujours requises |
| 9 FAQ | FAIL sélecteur textbox, input type=search (rôle searchbox) | JAUNE : sélecteur exact corrigé, recherche et accordéon conservés |
| 10 Historiques | PASS 46707877467, recherche UI ; historique A/B isolé antérieurement | VERT ciblé |
| 11 Administration comptes | FAIL 401 historique ; normalisation fixture et HTTP200 acquis 46710864821, preuve écran interrompue par harnais | JAUNE : recette Admin 46712047884 en cours |
| 12 Suspension partenaires | Idem Auth Admin | JAUNE : écran suspension à prouver, sanction non exécutée |
| 13 Abonnements | Idem Auth Admin | JAUNE : écran règlements à prouver |
| 14 Géolocalisation | Idem Auth Admin | JAUNE : écran garde-fous à prouver |
| 15 Messagerie | PASS 46707877467, écran et recherche | VERT ciblé |
| 16 Performance Livreurs | PASS 46707877467, performances personnelles | VERT ciblé |
| 17 Commandes/livraisons | PASS 46707877467, file et missions actives | VERT ciblé |
| 18 Rappels/échéances | FAIL 401 historique ; preuve écran interrompue | JAUNE : écran et actualisation à prouver |
| 19 Pharmacies de garde | PASS 46707877467, annuaire national | VERT ciblé |

Bilan 9/19 preuves applicatives positives (8 de la campagne initiale + navigation déjà acquise), 10 unités en correction/qualification, 0 rouge définitif de la nouvelle campagne encore non exécutée ; les dix FAIL historiques ne sont pas effacés ni considérés résolus sans preuve. Sur le dénominateur initial de 18 jaunes : 8 PASS, 10 non verts. Aucun taux de conformité métier exhaustive.

**Contrôle CI et correction :**
- Qualité [46712047934](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46712047934) 2/2 SUCCESS. Admin [46712047884](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46712047884), job 142878179547 IN_PROGRESS (installation/build) après libération du verrou. Replay [46710864910](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46710864910) FAILURE sur seul contrôle historique B00 fournisseur (descendant accepté après rejeu), crédit 0 échec et menu Client PASS. B00 candidat déjà 8/8 sur 6548719b, non fusionné ; défaut fournisseur non corrigé sur main, hors correction B1. Ne pas relancer à l'identique.
- Commit [ac4b3589](https://github.com/audreymendomo23-netizen/NAXA/commit/ac4b3589419ffa1abc462160ebebf47615666cd0). Contradiction Comptable : migration 20261101090000_comptable_scope_privilege_fix.sql indique explicitement que naxa_can avec p_target NULL est réservé à VIEW_* ; layout et journal utilisent compta_scope_autorise, tandis que documents et API export utilisaient naxa_can(MANAGE_ACCOUNTING,NULL). Rapports-exports utilisait en plus profiles.pharmacie_id historique. Alignement des trois entrées sur RPC existante compta_scope_autorise et contexte actif (profil actif, rôle comptable, pharmacie valide, RBAC nominatif) ; contrôles négatifs préservés. Contrat statique élargi à rapports-exports. Pas de changement SQL ou privilège.
- Profil : localiser la boîte de dialogue par nom exact plutôt que titre non scoped ; FAQ : rôle searchbox conforme à input type=search. Reçu : réutilisation du contrat de fixture achat payé A/B, UUID et pharmacie/produit techniques exacts, contrôle identité Client préexistante, mise en visibilité temporaire sur Replay uniquement, aucun débit stock, aucun paiement réel. Nettoyage ciblé de la réservation et restauration du masquage avec contrôle, étape always de secours. Le test échoue si fixture ou preuve absente ; pas de simulation de reçu image ni de coffre PDF. Les autres unités doivent être testées même si la préparation du reçu échoue.
- Relance [46713304923](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46713304923) PENDING : harnais Admin complet puis cinq unités restantes ciblées (Client/Comptable/public en parallèle, résultats par unité), agrégation sans masquer les échecs. Même verrou Replay ; ne pas superposer rotations des fixtures. Qualité [46713304876](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46713304876) IN_PROGRESS, indépendante. Le périmètre des 9 verts est sanctuarisé par leurs preuves historiques, pas de relance inutile des écrans déjà validés.
- Aucune modification Production, aucun B2 ni autre application. Qualification des transitions métier, coffre PDF, reçu image, exports officiels, PWA/Android, droits et effets réels encore distincte de cette passe. Relever preuves terminales et corriger les causes effectivement observées avant déclaration de vert intégral.

### 01/12/2026 — B1 : verdict 17/19 et relance des deux derniers rouges applicatifs
- [46712047884](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46712047884) SUCCESS : ADMIN_PROVIDER_PASSWORD_PASS, ADMIN_GUEST_DENIAL_PASS, ADMIN_WRONG_PASSWORD_DENIAL_PASS, ADMIN_API_CONTRACT_PASS, ADMIN_UI_LOGIN_HTTP_200, ADMIN_LOGIN_SSR_ROLE_PASS, ADMIN_SSR_RELOAD_PASS, B1_ADMIN_SUMMARY 5/5. [46713304923](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46713304923) répète toutes ces preuves Admin et 5/5. Sur ce dernier run, unités 1 (profil/session), 6 (documents), 8 (PDF/Excel avec signature binaire) PASS ; 7 (reçu) et 9 (FAQ) FAIL. Fixture achat préparée et nettoyée avec succès. Qualité [46713304876](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46713304876) 2/2 SUCCESS.
- Registre applicatif cumulé : VERTS 1 profil/session, 2 permissions, 3 affectations (écran), 4 navigation, 5 notifications, 6 documents, 8 exports PDF/XLSX, 10 historique, 11 comptes Admin, 12 suspension (écran), 13 abonnements (écran), 14 géolocalisation (écran), 15 messagerie (recherche), 16 performance Livreur, 17 commandes/livraisons (écrans), 18 rappels (écran/actualisation), 19 gardes. Total 17/19=89,47% sur assertions ciblées cumulées, et non couverture exhaustive métier. Derniers FAIL 7 et 9 ; aucune assertion jaune avant relance. Les preuves antérieures ne sont pas des PASS sur le nouveau SHA. Transitions réelles, coffre PDF, image, PWA et Android restent distincts.
- Correction [70ddfca7](https://github.com/audreymendomo23-netizen/NAXA/commit/70ddfca7fd90a2f6d0e23ef4827a27de538ccb02) : FAQ utilisait un locator dynamique button[aria-expanded=false] qui change de cible après clic ; ancrage sur libellé stable, preuve recherche sans résultat puis réinitialisation, ouverture/réponse et fermeture réelles. Reçu : timeout 30s non localisé dans journal précédent ; fixture prête/nettoyée et délai du bouton 15s orientent vers preuve popup ; référence exacte dans conteneur avec libellé, locator du champ dédié puis comparaison à UUID complet, rendu PDF Chromium réel, diagnostics par étape et fermeture popup. Ne pas présenter l'hypothèse de cause du reçu comme confirmée. Aucun changement produit, aucune assertion fonctionnelle supprimée.
- Relance des seules unités 7 et 9 [46719079196](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46719079196) IN_PROGRESS ; qualité [46719079325](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46719079325) IN_PROGRESS. Registre après relance : 17 preuves vertes, 2 jaunes en requalification (FAIL historiques conservés). B00 natif séparé reste ouvert ; aucun B2 ni déploiement, aucune modification Production.

### 01/12/2026 — B1 : clôture de la campagne applicative ciblée, 19/19 preuves cumulées
- [46719079196](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46719079196), job 142899240475, révision 70ddfca7 : SUCCESS. B1_APP 9 PASS à 18:55:09 UTC (FAQ, recherche et accordéon). B1_APP 7 PASS à 18:55:20 UTC : B1_RECEIPT_BUTTON_PASS, B1_RECEIPT_HEADING_PASS, B1_RECEIPT_REFERENCE_PASS, B1_RECEIPT_PRINTABLE_PDF_PASS. B1_APP_SUMMARY 2/2 ; B1_RECEIPT_FIXTURE_READY et B1_RECEIPT_FIXTURE_CLEANUP_PASS à 18:55:23 UTC. Qualification technique [46719079325](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46719079325), jobs 142899212274 et 142899212963 SUCCESS (2/2).
- Registre applicatif cumulé : VERT 1 profil/session, 2 permissions, 3 affectations (écran), 4 navigation/univers, 5 notifications, 6 documents, 7 récapitulatif reçu imprimable avec référence vérifiée et PDF Chromium, 8 export PDF/XLSX, 9 FAQ, 10 historique, 11 comptes Admin, 12 suspension (écran), 13 abonnements (écran), 14 géolocalisation (écran), 15 messagerie (recherche), 16 performance Livreur, 17 commandes/livraisons (écrans), 18 rappels (écran/actualisation), 19 gardes. 19/19 preuves ciblées cumulées, 0 jaune, 0 rouge dans ce registre. Toutes les corrections ouvertes de cette campagne sont qualifiées ; aucune relance inutile des verts. Les preuves proviennent de plusieurs révisions et ne constituent pas un rejeu intégral sur le dernier SHA.
- Verdict : campagne applicative ciblée B1 clôturée. B1 métier intégral non déclaré vert : transitions et droits réels selon CDC, coffre PDF, image et parité PWA/Android à qualifier sur preuves existantes ou recettes nécessaires uniquement. B00 fournisseur natif reste distinct et non résolu sur main ; branche candidate isolée déjà 8/8, non fusionnée. Aucun B2 engagé, aucun déploiement, aucune mutation Production. La politique de confidentialité publique reste inchangée. Ne pas assimiler 100% des 19 assertions ciblées à 100% du cahier des charges.

### 01/12/2026 — BULK 1 CTO : fermeture métier résiduelle, périmètre contractuel strict

**Base :** 49b46dcc ; 19/19 assertions applicatives cumulées déjà VERTES. Ne pas élargir le CDC. Audit des fiches F01, F02/F02-PRO, F04, F23, F40/F40-PRO, F41/F41-PRO, F42/F42-PRO, F44/F45, F50, F52, F54/F54-PRO, F64 et F69 du fichier docs/CAHIER_DES_CHARGES.md ; distinguer les quatre BULKS de construction du catalogue B00–B16. B00 famille native et parité résiduelle explicitement en BULK 4 ; ERP financier, approvisionnement et bilan/TVA/paie officiels en BULK 2 suivant périmètre/mappings. Ne pas inventer de nouvelles obligations.

| Domaine contractuel B1 | Preuves réutilisées / contrôle réellement restant | Verdict métier |
|---|---|---|
| F01/F52 session, profil, historique | Vrai login Admin + cookies + rôle et reload 46712047884 et 46713304923 ; historique A/B et restauration 46638699634, profil 1 PASS | PASS ciblés conservés ; cycle inactivité/récupération et autres profils non intégralement attestés, B00 distinct |
| F02/F02-PRO comptes/affectations | Logs 46719079196 : cinq identités et postes actifs, affectation Comptable et délégation écriture, Pharmacien proposé/validé, invitation Livreur acceptée et affectation permanente, refus consultation hors réseau. Centre et neuf postes historique 46626636767 | Acquis réels ; blocage/réactivation/révocation nominative exhaustive et preuve d'effets restent ouverts |
| F04 garde | Annuaire 19 PASS, endpoint admin/public, règles période vérifiée ; contrôles d'accès et période invalide dans nouvelle CI | JAUNE : activation/désactivation par acteur métier, visibilité et trace non encore prouvées |
| F23 notifications / demandes | Crédit comptoir/Marketplace décision et Web Push historique 3/3 ; écran 5 PASS | Nouvelle recette : émission/réponse, réception notification, lu_le persistant et refus non destinataire ; expiration et relance des demandes non couvertes |
| F40/F40-PRO documents | Documents Comptable et références 6 PASS ; Storage privé et ordonnance avec ACL/pharmacien déjà prouvés, mais ordonnance et dossier administratif ne sont pas l'espace documentaire F40 | JAUNE : classement pièces hors patient, types/fournisseur/date, versions, partage par rôle, journal d'accès. Aucun parcours dédié complet trouvé dans l'arbre audité ; pas de conclusion d'absence absolue sans audit détaillé des composants/SQL. Ne pas assimiler une référence de rapport à un coffre |
| F41/F41-PRO tâches et commentaires | Messagerie transactionnelle distincte ; pas de route dédiée tâche/commentaire/mention identifiée dans l'arbre audité | JAUNE : affectation sur objet métier, mention, commentaire, statut terminé et trace non prouvés. Exigence CDC existante, pas extension nouvelle |
| F42 journal | Exports PDF/XLSX déjà réels ; ancienne preuve de crédit comptable | Nouvelle CI : export XLSX SHA-256 recomputée, chaîne d'audit et présence événement export_generation, refus accès hors pharmacie. Journal global et immutabilité de chaque action sensible non intégralement attestés |
| F44/F45 abonnements/administration | Dossiers et file Admin PASS ; SMS, crédit et contrôle d'accès historiques sur périmètres distincts | JAUNE : refus non-admin réels en CI, cycle positif sur fixture partenaire isolée et décisions/échéances restent à prouver |
| F50 reçu | 46719079196 : vrai document imprimable, UUID achat vérifié, PDF Chromium et nettoyage | VERT pour reçu imprimable exigé F50 ; format image universel distinct non exigé par cette fiche, ne pas l'ajouter artificiellement |
| F54 livraison / performance | Invitation réelle Livreur ; écrans missions et performance PASS ; suite transactionnelle existante 20261117144000_delivery_pos_stock_debit_replay.sql, preuve de run terminal correspondante à retrouver | Nouvelle CI : RPC missions et performance sur JWT Livreur, refus Client. Cycle préparation/remise/livrée et vérification effets stock non certifiés par ces seuls appels |
| F64 rappels | Écran Admin et actualisation PASS, contrats SQL 052/175/179/180/181 présents | JAUNE : refus diffusion non-admin dans CI ; cycle lot positif avec blocage vente/quarantaine/clôture et traces reste à prouver sur fixture isolée |
| Géolocalisation / FAQ | FAQ 9 PASS ; écran Admin géolocalisation 14 PASS | Nouvelle CI : contrôle localités, coordonnées dans bornes, entrée invalide et refus Client endpoint Admin ; synchronisation OSM réelle sans mutation large reste distincte |
| Messagerie | Support Web 46635503837 cycle tickets, notifications et RLS Agents ; écran recherche 15 PASS | Nouvelle CI : Client → Promoteur → Client, vrai envoi/réponse par RPC, notifications et lecture persistante, RLS ; ne pas assimiler à toute messagerie Centre/Partenaire |

**Exécution réelle :** commit [ebeca6d4](https://github.com/audreymendomo23-netizen/NAXA/commit/ebeca6d42fba5073170055c48db96e20dc0fab77) ajoute seulement harnais et workflow, aucune fonctionnalité ou migration produit. [46724639495](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46724639495), job 142919104828 IN_PROGRESS au contrôle, provisioning Client/Livreur ; [46724639595](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46724639595) qualité IN_PROGRESS. Huit contrôles métier indépendants parallèles après cinq sessions réelles, cas positifs et négatifs distincts ; Replay épinglé et verrou commun. Message unique marqué sur Client technique confirmé + pharmacie démo attribuée au Promoteur E2E, préservation du fil éventuel, nettoyage sélectif et étape de secours always. Export réel laisse trace audit immuable attendue. Aucune sanction effective, diffusion autorisée d'avis réseau, confirmation de paiement, mutation des gardes ou lot réel n'est recherchée. Les refus négatifs ne prouvent pas ces cycles positifs. Aucun test positif de tâches F41 ni coffre F40 n'a été lancé. Le libellé CI F23_F41_NOTIFICATION_AND_MESSAGING ne certifie pas les tâches F41 ; preuve limitée à notifications et messagerie.

**Blocage d'accès :** les deux connexions Supabase avaient refusé get_project sur le ref Replay (reconfirmé lors de la passe d'audit précédente). Ne pas utiliser le secret de sauvegarde NAXA_DATABASE_URL comme accès Replay sans attestation du ref ; ne pas exécuter les suites transactionnelles sur Production. Réutiliser les suites SQL existantes sur connexion Replay autorisée lorsque disponible, avec rollback et vérification des identités. Le contrôle positif des cycles susceptibles de modifier un réseau entier requiert fixture isolée/transaction ; ne pas déclencher sur une structure existante non isolée. Pas de nouveau déploiement ni autre dépôt. **B1 métier reste JAUNE**, campagne partielle en cours, pas de taux global inventé, pas de B2. Les 19/19 verts applicatifs restent sanctuarisés. Les lacunes F40/F41 sont des exigences existantes à confirmer et compléter si absentes, non une extension du CDC.


### 01/12/2026 — Reprise CTO : résultat réel de la qualification résiduelle et correctif du harnais

- VERT : registre applicatif cumulé 19/19 inchangé (plusieurs SHA). Qualité technique du candidat ebeca6d4 : [46724639595](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46724639595), jobs 142919104082 et 142919104376, SUCCESS 2/2.
- ROUGE : [46724639495](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46724639495), job 142919104828, FAILURE à 19:25:15 UTC. Préflight Replay, provisioning des identités, build Chromium/Next et nettoyages SUCCESS. Unique journal fatal : B1_METIER_FATAL Expected values to be strictly equal: ; aucun B1_METIER_SUMMARY, aucun des huit contrôles métier individuellement attesté. Le détail de l'assertion était tronqué. Ne pas attribuer arbitrairement cet échec à Supabase ou à un rôle métier précis.
- Audit contradictoire : le harnais imposait cinq sessions séquentielles avant les huit contrôles indépendants ; une exception de bootstrap interrompait tout, et le message générique ne distinguait pas le JWT, le rôle RPC et le contexte renvoyé par /api/v1/auth/session. Le contrat de cette route et les provisionnements existants ont été relus. Aucune preuve justifiant de modifier les règles d'autorisation produit.
- Correctif poussé sur main : [83d74b47](https://github.com/audreymendomo23-netizen/NAXA/commit/83d74b4771b975a3634b9ed73e99174ffb243015), fichier scripts/e2e/verify-b1-metier.cjs. Identification de chaque session, comparaison rôle JWT/RPC/bootstrap, identité et périmètre pharmacie, fermeture de session en cas d'échec, isolation des contrôles selon leurs dépendances, localisation de l'exception fatale sans exposer les secrets. Le verdict final exige toujours cinq sessions et huit contrôles positifs ; aucun faux vert ni contournement des droits. Le chemin modifié correspond au déclencheur push main du workflow existant. Nouveau run non encore identifié par le connecteur ; ne pas déclarer son résultat ni prétendre la cause métier exacte résolue.
- JAUNE : B1 métier global ; F40/F41, transitions positives restantes, expirations/relances, cycles administratifs isolés et autres réserves ci-dessus restent ouverts. Aucun B2, aucune modification des fonctionnalités produit, aucun déploiement demandé, aucune mutation Production. Prochaine décision sur preuves du correctif et des contrôles métier, pas sur les seuls 19/19 applicatifs.


### 01/12/2026 — Mandat CTO : BULK de rejeu intégral des suites B1 disponibles

Sur ordre utilisateur : rejeu des verts et non-verts sur un SHA commun, périmètre B1 contractuel, aucune extension produit. Création sur main de [naxa-b1-bulk-integral.yml](https://github.com/audreymendomo23-netizen/NAXA/blob/main/.github/workflows/naxa-b1-bulk-integral.yml), commit [cbf5bc1f](https://github.com/audreymendomo23-netizen/NAXA/commit/cbf5bc1f6ee01ad35d33ae17915f10423a5ee990). Push main conforme au filtre de déclenchement ; l'API du connecteur ne retourne pas les runs push (liste vide au contrôle), identifiant de campagne et résultats non encore attestés. Aucun dispatch séparé prétendu.

- APP_18 : 1 profil/session, 2 refus espace admin Client, 3 affectations, 5 notifications, 6 documents, 7 reçu, 8 exports PDF/XLSX, 9 FAQ, 10 historique, 11 comptes Admin, 12 suspension (écran), 13 abonnements (écran), 14 géolocalisation, 15 messagerie, 16 performances Livreur, 17 commandes/livraisons, 18 rappels, 19 gardes. Chromium, profils indépendants en parallèle. RECEIPT_EXACT_AND_FAQ : rejeu complémentaire 7 et 9, référence unique du reçu et PDF, fixture et nettoyage sélectifs.
- APP_4_UNIVERSES : six cartes publiques, statut API central, cinq univers verrouillés et six refus de routes directes, connexion réelle.
- METIER_8 : F23 notifications/messagerie (pas tâches F41), F02 périmètre Comptable, F42 empreinte export et audit, F54 missions/performance, F44/F45 refus non-admin, discipline/rappel refus non-admin, F04 garde publique et administration/validation invalide, géolocalisation et garde Admin. Cinq sessions et huit verdicts exigés ; correctif 83d74b47 conservé.
- Provisionneurs existants : Promoteur, Admin, Client, Livreur, Caisse, Stock, Comptable, Pharmacien ; Responsable et Stock péremption, contrôle quota. Web Push Chrome stable réel, worker, notifications par rôle ; Storage matrices Admin/Promoteur obligatoires ; assistance navigateur Client/Admin, Promoteur/Livreur/Admin, Agents (tickets, fichiers, droits, cycle de vie, audio/partage selon scripts). Qualité npm test, TypeScript, lint et build via prebuild ; syntaxe Actions via CI habituelle sous réserve de confirmation du run.
- Verrou Replay commun conservé ; suites utilisant mêmes fixtures séquencées et support après première phase, profils/contrôles indépendants parallèles à l'intérieur des scripts. Échecs des suites principales accumulés sans interruption des suivantes ; nettoyage de secours, secrets éphémères et refus Production. Aucun changement du produit ni de la configuration Auth distante.
- Limites explicites : pas de preuve d'exhaustivité combinatoire, 19 unités applicatives et 8 contrôles métier ne certifient pas tout B1. Restent sans recette positive dédiée démontrée : F40 coffre documentaire complet, F41 tâches/commentaires/mentions, mutations positives disciplinaires/abonnement/rappel réseau, cycle lot/livraison et stock transactionnel, activation/désactivation garde et expiration/relance des demandes, selon matrice précédente. SQL Replay direct non autorisé lors de l'audit antérieur ; ne pas détourner un secret Production. B00 famille native/BULK 4 et B2 exclus de ce mandat. Aucun vert nouveau déclaré avant journaux. 19/19 acquis historiques conservés ; B1 global JAUNE, échec précédent ROUGE jusqu'à preuve de correction, nouvelle campagne demandée à GitHub.


### Reprise CTO — correction des rouges B1 après le bulk du 01/12/2026

- Preuve sur cbf5bc1f : [46731686541](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46731686541) terminé FAILURE, job 142944480368 rouge (une suite METIER_8), job 142948760718 assistance SUCCESS. [46731686516](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46731686516) qualité 2/2 SUCCESS. Bilan jobs 3/4, non un taux global métier.
- VERT sur même SHA : APP 18/18 et APP4 univers PASS (19/19 distinctes), rejeu reçu/FAQ 2/2 dont référence et PDF, Storage 17/17 sans SKIP, Web Push 3/3, provisionnements et quotas, ordonnance privée/décision Pharmacien, assistance Client/Admin/professionnels/Agents, Realtime, fichiers, audio/partage, nettoyages. Aucun acquis supprimé.
- ROUGE réel : API session Client (RPC client mais bootstrap accueil/medical_exams), Comptable et Livreur (RPC correct mais bootstrap active_role_conflict). Promoteur/Admin PASS ; 2/5 sessions, 0/8 contrôles métier attestés car prérequis absents : notifications/messagerie, scope Comptable, intégrité export/audit, missions Livreur, refus abonnement, refus discipline/rappel, gardes, géolocalisation. Ne pas confondre avec huit défauts métier démontrés.
- Audit contradictoire : le provisionneur Centre réutilise les trois identités et laisse active_role=true ; il exige partenaire/dossier pending et univers disabled. Le contrat SQL 20261120120000 limite l'exception draft au Directeur staff_manage. La route API ne vérifiait que l'affectation, pas l'accessibilité du centre. Hypothèse de cause précise à confirmer en runtime (état réel actuel du centre non lu directement). Ne pas effacer des affectations ni désactiver RLS.
- Correctif [572ef76a](https://github.com/audreymendomo23-netizen/NAXA/commit/572ef76a5f001a47e9faaf4ba3ea996121a81aef) sur main : lecture des centres via JWT du titulaire, RLS existante, exclusion des centres invisibles/suspendus et du draft pour personnel non directeur ; maintien des centres actifs légitimes, exception Directeur draft, conflits réels/ambiguïtés et erreurs 503, périmètre pharmacie strict. 11 tests comportementaux du GET ajoutés dans scripts/test-b1-session-exam-eligibility.cjs (simulation transport, pas preuve runtime). Aucun contournement service_role ni mutation des fixtures.
- Relance réelle confirmée par GitHub : [46753038230](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46753038230), QUEUED au contrôle, même workflow complet. Statut correctif JAUNE jusqu'aux journaux ; anciens rouges restent ouverts, pas de vert anticipé. B1 métier global non clôturé, F40/F41 et transitions positives antérieures à compléter ; B2 et autres dépôts hors périmètre.


### B1 — qualification 572ef76a et restriction disciplinaire, 01/12/2026
- Run [46753038230](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46753038230) terminé FAILURE : Replay job 143021029609 rouge, assistance job 143025038369 vert. Qualité [46753038225](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46753038225) 2/2 verts, 665 tests PASS, 0 FAIL. Application 19/19, sessions 5/5 (Client, Comptable, Livreur corrigés), Storage 17/17, métier 7/8 dont messagerie/notification, comptabilité, intégrité audit/export, Livreur, refus abonnement, gardes et géolocalisation. WebPush rouge HTTP 410 pour Responsable (deux autres profils passés). Ne pas confondre couverture ciblée et B1 exhaustif.
- SM-01 rouge : ancienne assertion nonadmin discipline must fail ne journalise ni code SQL ni catégorie, exclut PGRST202 et confond refus absent, RPC absent et erreur inattendue. Le code versionné migration 20261027020000 exige Admin actif, puis cible valide ; rappel réseau migration 180 exige is_admin avant payload. Lecture SQL Replay refusée aux deux comptes connectés. Pas de preuve d'une faille ni de correctif DB appliqué.
- [a15750f9](https://github.com/audreymendomo23-netizen/NAXA/commit/a15750f95f2507606270f63a21c81a1ebdefedab) : correction du harnais métier, 15 contrôles indépendants (3 RPC : suspendre, lever, rappel réseau × 5 identités), UUID inexistant et payload rappel invalide pour éviter toute sanction ou diffusion, refus explicite exigé pour non-Admin, validation cible/payload attendue pour Admin. Code/HTTP/catégorie journalisés sans secrets ; RPC absent, no-op ou autre erreur restent rouges. Workflow métier existant déclenché par push du script ; identifiant à confirmer. Pas de changement SQL, pas de réduction des permissions ni de passage B2. WebPush hors de cette passe centrée SM-01 ; reste rouge. B1 global JAUNE.


### 02/12/2026 — SM-01 laboratoire Supabase local indépendant
- Résultat Replay définitif [46758311104](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46758311104), SHA a15750f9 : 7/8 contrôles métier, 5/5 sessions. Les 10 appels de suspension/levée (cinq rôles × deux RPC) répondent HTTP 404 PGRST202/RPC_MISSING, Admin compris. Rappel réseau 5/5 verts. Cela prouve indisponibilité des signatures API, pas une acceptation illicite ; état SQL réel/cache non accessible via les deux connexions. Ne pas déclarer SM-01 vert sur Replay.
- Mandat utilisateur : alternative locale sans nouveau projet cloud ni utilisation de NAXA production, FAMILLE-NAXA ou JOBLY-E2E.
- Commit [4faa305e](https://github.com/audreymendomo23-netizen/NAXA/commit/4faa305e0e0702c84f8dcb8b8370c147f98f39c7) : workflow .github/workflows/naxa-b1-sm01-local.yml, fixture scripts/e2e/fixtures/sm01-local-schema.sql, harnais scripts/e2e/verify-sm01-local.cjs. CLI Supabase 2.75.0, URL loopback obligatoire, aucun secret distant. Installation intégrale des deux migrations historiques 20261027020000 et 20261027030000 inchangées, extraction exacte de restore_stock depuis migration_212. Schéma de dépendances minimal avec helpers de périmètre POS/préparation spécifiques au laboratoire (ne certifie pas le registre RLS global ni l'ensemble des migrations). Comptes Auth réels synthétiques, JWT, PostgREST, 34 contrôles attendus : refus 7 profils non habilités (dont Admin inactif), anon, aucun effet non autorisé, suspension/levée positives, unicité, filtrage Marketplace, réservations et restitutions, protection des réservations prêtes/payées/retirées, audit et notifications, lecture caisse préservée, accès direct tables refusé. Nettoyage toujours. Aucune mutation de code métier ni SQL distant.
- Exécution [46811046897](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46811046897) IN_PROGRESS au contrôle ; qualité [46811046864](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46811046864) IN_PROGRESS. Laboratoire JAUNE tant que journaux non verts. Replay ROUGE distinct jusqu'à résolution de l'absence des RPC et preuve réelle. Web Push Responsable HTTP 410 reste rouge (hors SM-01). B1 métier global non clôturé ; B2 non engagé.


### 02/12/2026 — SM-01 : qualification locale acquise, preuve finale
- SHA qualifié 4faa305e0e0702c84f8dcb8b8370c147f98f39c7 ; [laboratoire 46811046897](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46811046897), job 143221042287 SUCCESS, terminé 04:38:09 UTC. Journal exact : SM01_LOCAL_SUMMARY 34/34 — actual migrations on scoped fixture, real JWT/PostgREST, not Replay or production. Destruction locale SUCCESS.
- 34/34 VERT : refus suspension/levée pour sept profils non habilités (Client, Promoteur, autre Promoteur, Comptable, Livreur, Caisse, Admin inactif), deux refus anonymes, absence d'effet non autorisé, cible invalide refusée, Marketplace avant sanction, suspension positive, doublon refusé, filtrage Marketplace, réservation bloquée, autre pharmacie préservée, POS interne maintenu, comptes/rattachements intacts, annulation/restitution, protection dossiers prêts/payés/retirés et audit des historiques ambigus, notifications/audit, protection des tables, levée positive, doublon refusé, rétablissement Marketplace et audit/notification de levée.
- [Qualité 46811046864](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46811046864) SUCCESS, deux jobs verts (actionlint et qualité/build), journal 665 tests PASS, 0 FAIL, 0 SKIP (rejoués durant build). 3/3 jobs verts. Aucun nouveau correctif ou relancement nécessaire sur le laboratoire.
- Conclusion par contradiction : les migrations versionnées sont fonctionnelles dans ce périmètre réel Auth/PostgREST et schéma de dépendances ciblé ; les 404 PGRST202 de Replay ne prouvent pas une défaillance des permissions. Ils restent ROUGES pour l'intégration distante des deux signatures jusqu'à preuve sur Replay. Pas de déploiement SQL distant ni de validation intégrale du schéma global ou du paiement commercial. SM-01 laboratoire VERT 34/34 ; B1 global JAUNE, Web Push Responsable dernière preuve rouge, couverture métier résiduelle antérieure maintenue. B2 non engagé.


### 02/12/2026 — B1 bulk de fermeture des deux rouges (mandat CTO)
- Correction [d280f3eb](https://github.com/audreymendomo23-netizen/NAXA/commit/d280f3ebd8609da2830561749bcd6c948c00d36c). Replay exclusivement, ref pwfftcsjyeibxxqhwysw épinglée. Aucun usage de Production, JOBLY-E2E ou FAMILLE-NAXA ; le laboratoire SM-01 local est déjà 34/34 vert.
- Audit SQL en CI via API Management lecture seule avec secret dédié déjà référencé NAXA_REPLAY_AUTH_MANAGEMENT_TOKEN ; si indisponible, connexion SQL uniquement si NAXA_REPLAY_DATABASE_URL existe et URI vérifiée pour ce projet. Aucun recours à NAXA_DATABASE_URL de sauvegarde. Aucun secret affiché. Absence de droits ou catalogue incomplet => blocage explicite, sans contournement.
- Réparation conditionnelle du seul couple RPC : si présents et dépendances prouvées, rechargement cache PostgREST ; si absents, installation des seules définitions SM-01 versionnées et ACL, transaction avec garde catalogue (colonnes, trois tables RLS non modifiables par anon/authenticated, index unique, trigger d'annulation, helpers de filtrage, aucune surcharge inattendue). Aucun remplacement des fonctions stock, réservations, abonnement ou marketplace historiques. Relecture requise puis qualification métier par JWT. Si prérequis manquants, aucune migration historique forcée.
- Web Push : activation navigateur vérifie clé VAPID et enregistrement de l'endpoint propre au compte ; si absent ou clé différente, désabonnement et renouvellement avant enregistrement. E2E délivre immédiatement après souscription par identité ; en cas de rejet 404/410 exclusivement, vérification suppression par worker, nouveau profil Chrome/endpoint, attente backoff normal (max 150 s) sans réinitialiser outbox. Une seule reprise ; réception réelle vérifiée par tag unique exact, trois profils parcourus même si échec isolé. Aucun mock de livraison ni changement du worker métier. Nettoyage ciblé existant.
- Campagne intégrale et qualité déclenchées sur SHA d280f3eb. Aucun vert nouveau déclaré sans preuve. Les deux rouges distants restent ouverts, B1 global JAUNE, B2 non engagé.


### 02/12/2026 — mandat CTO, campagne applicative groupée des quatre BULKS
- Audit plan directeur 19/26/38/29 unités provisoires, catalogue transversal B00–B16, scripts navigateur existants, provisionneurs Replay et pages serveur réelles. Ne pas confondre les deux nomenclatures. Matrice détaillée : [BULKS_CTO_APPLICATIFS_20261202.md](./recettes/BULKS_CTO_APPLICATIFS_20261202.md).
- Dernière preuve B1 [46814974026](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46814974026) FAILURE, 2/2 jobs rouges ; métier 7/8, 10 RPC disciplinaires 404 ; Management SQL 403, pas d'accès SQL dédié confirmé. Web Push 3/3 constaté [46814973684](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46814973684), qualité [46814973874](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46814973874) verte. Assistance : nombreux PASS mais résidu non isolé. B00 natif rouge (descendant HTTP 200), candidat isolé 6548719b 8/8 jobs verts, non fusionné.
- Commit [326a66d](https://github.com/audreymendomo23-netizen/NAXA/commit/326a66d54d66c79ee90c052c6d7f70e7cb13db50) : workflow naxa-four-bulk-applicative.yml et harnais verify-bulk234-applicative.cjs, aucun changement des fonctionnalités métier. B1 : 19 unités historiques + reçu exact et FAQ + 3 suites support. B2 : huit nouveaux contrôles navigateur ciblés (fournisseurs, stocks, comptabilité, créances, trésorerie, clôtures, rejets, référentiels, refus Client), trois suites crédit existantes. B3 : univers verrouillés (preuve commune B1), refus catalogue/prestations sans membership, Directeur draft/personnel/refus finance, réemploi provisionneur Centre. B4 : vrai Web Push Chrome, interaction posologie, instrumentation émulateur Android indépendante.
- Les mêmes identités et fixtures Replay sont partagées : campagnes groupées sur une révision, serveur local unique pour B1/B2 et écrans transversaux, mutations séquentielles sous verrou Replay commun, trois profils distincts en parallèle, B4 natif indépendant ; B3 Centre après crédit, assistance après phase commune. Aucune utilisation de Production ou d'autres projets, pas de nouvelle configuration. Pas de mutation de schéma ni d'ouverture commerciale. Les recettes métier/techniques non applicatives ne sont pas déclenchées isolément, build prérequis.
- [NAXA quality 46821807816](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46821807816) : in_progress ; [NAXA — quatre BULKS applicatifs audités 46821807850](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46821807850) : in_progress. Aucun résultat présumé. B1 JAUNE ; B2/B3/B4 campagnes applicatives engagées mais non clôturées. Couverture partielle : pas de fixture positive complète Parapharmacie/Soins, Centre uniquement draft, pas de preuve physique, PWA installée/OCR/IA/biométrie ni intégration B00 complète. 112 unités non déduites du nombre de tests exécutés.


### 02/12/2026 — résultats campagne applicative groupée, SHA 326a66d
- [46821807850](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46821807850) FAILURE, terminé 06:31:51 UTC. Android émulateur 143257119569 SUCCESS ; navigateur commun 143257119853 FAILURE ; assistance 143262147635 FAILURE. [46821807816](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46821807816) FAILURE : qualité/build 143257119999 SUCCESS, 665/665 tests 0 skip ; actionlint 143257119795 FAILURE SC2034, variable attempt inutilisée dans boucle readiness du nouveau workflow. Bilan 2/5 jobs verts, pas taux métier.
- B1 : APP_18 18/18 + APP_4_UNIVERSES PASS (19/19 distinctes) ; reçu/FAQ 2/2 rejeu, seed/cleanup PASS. Assistance Client/Admin et Agents PASS ; support professionnel FAIL sur RPC caisse code 57014 statement timeout ; nettoyage PASS. B1 non clôturé.
- B2 : 6/8 écrans/contrôles ciblés PASS (fournisseurs, inventaire, rapprochements, clôtures, référentiels, refus Client). CLAIMS et REJECTIONS FAIL : redirection /pharmacie avec Comptable. Trois suites crédit POS, Marketplace et comptabilité PASS (aucun autre échec dans BULK_APP_SHARED_FAILURES=1). Examiner permissions/périmètre/contrat des deux routes avant toute correction ; aucun élargissement de droits présumé nécessaire.
- B3 : deux refus Client PASS ; provisionneur Centre PASS (10 postes et partenaire/dossier pending/disabled). Directeur draft tableau de bord et personnel FAIL : redirection / ; refus finance draft PASS. B3 nouvelles assertions 3/5, univers verrouillés preuve commune PASS. Examiner sélection espace Client et affectations Centre, guards et RLS, sans activer commercialement le centre.
- B4 : posologie 1/1 PASS, Web Push réel 3/3 PASS, Android instrumentation SUCCESS mais NativeSupportAndroidE2EInstrumentationTest explicitement SKIPPED : ne pas déclarer audio/partage natif validés. B00 distant et intégration du candidat restent ouverts.
- Cinq assertions applicatives/étapes rouges identifiées (deux B2, deux B3, une assistance B1) + une anomalie actionlint. Contrôle seul ; aucun correctif ni relance supplémentaire. Couverture globale reste partielle ; aucun des quatre BULKS clôturé. Les rouges disciplinaires Replay et Auth B00 ne sont pas réévalués par cette campagne.


### 02/12/2026 — correction groupée des 4 BULKS et audit des jaunes/rouges
- Audit de périmètre et registre des restes : [BULKS_CTO_CORRECTIF_20261202.md](./recettes/BULKS_CTO_CORRECTIF_20261202.md). Correction [5db2035](https://github.com/audreymendomo23-netizen/NAXA/commit/5db2035e6d3853eeb79bdff3c38ea3ebe0afc31b), routage CI [adb1f01](https://github.com/audreymendomo23-netizen/NAXA/commit/adb1f01044310cd9efa909bc84a0ae6fb8c3cf1e).
- B1 : timeout 57014 Caisse dans open_naxa_support_ticket ; recette à sessions à la demande, verdict indépendant par rôle, nettoyage entre profils, seule reprise autorisée après code SQL 57014 et absence vérifiée du ticket exact. Aucun privilège modifié, pas de diagnostic SQL racine sans accès. Relance métier 8 et SM01 local 34, refus distants maintenus. F40/F41, cycle compte/garde/notifications/abonnement/livraison/rappel, audit exhaustif restent partiellement couverts.
- B2 : cause commune confirmée par migration 20261101090000 (MANAGE_ACCOUNTING avec cible NULL non valable). Harmonisation des sept écrans Comptable à l'identité et pharmacie actives (créances, rejets, rapprochements, clôtures, ventes, profil, service), helper compta_scope_autorise strict. Tests positifs et négatifs élargis, source assurance indisponible est un échec. Pas de droit RLS élargi. ERP mutation et rapprochement SMS non exhaustifs.
- B3 : exception middleware limitée aux deux routes exactes de préparation, flag explicitement désactivé, Client actif complet, Directeur actif non révoqué, centre draft visible avec JWT titulaire et RLS. Garde statut centre sur pages/actions, navigation draft limitée Personnel, paramètres Next asynchrones ; refus opérationnels finance, agenda, résultats et équipements, refus Client. Aucune activation/paiement commercial. Parapharmacie et Soins opérationnels restent sans fixture positive complète.
- B4 : reprise vraie recette assistance Android dédiée (pas le SKIP de l'instrumentation standard), Auth lifecycle Replay et laboratoire B00 natif/applicatif distincts ; candidat 6548719b non fusionné et non déployé, défaut natif historique reste rouge. OCR, IA, biométrie, appareils physiques, PWA et 21 interops non exhaustifs.
- Correction SC2034 ; tests ciblés du contrat de garde, relance intégrale des quatre BULKS sur une révision. Routes middleware/harnais professionnel concentrées dans maître pour éviter collision entre trois workflows historiques ; navigation, Auth, remboursement, Storage et support dédiés réintégrés ; autres déclencheurs spécialisés conservés. Replay lock commun, jobs à fixtures partagées séquencés, laboratoires et instrumentation isolés parallèles. Aucun changement SQL distant, aucune modification autres solutions ni Production.
- Campagnes GitHub : [NAXA quality 46829583994](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829583994) in_progress ; [NAXA — quatre BULKS applicatifs audités 46829584043](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829584043) in_progress ; [NAXA Replay Promoteur E2E (secret-safe, pharmacy isolation) 46829584053](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829584053) pending. Aucun vert nouveau présumé. Aucun des quatre BULKS clôturé ; corrections conditionnées à preuves CI. 


### 02/12/2026 — deuxième passe corrective, cause environnementale commune
- Qualité [46829583994](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829583994) 2/2 jobs verts, 676/676 tests, zéro échec/skip, TypeScript/build/actionlint OK. Campagne [46829584043](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829584043) : SM01 local 34/34 ; famille B00 applicative rotation atomique, rejeu, RLS et famille indépendante PASS ; Android instrumentation SUCCESS ; famille native FAIL descendant HTTP 200 même sur pile locale. completed / failure.
- Trois jobs navigateur bloqués avant exécution sur npm E404 electron-to-chromium 1.5.497 lors de l'installation Playwright dans l'arbre du projet ; lockfile métier 1.5.485 intact. Les nettoyages des scripts non exécutés échouaient par module absent. B1 support 57014, B2 sept pages, B3 préparation Centre non requalifiés, pas de nouveau diagnostic métier.
- [a553923](https://github.com/audreymendomo23-netizen/NAXA/commit/a553923651790197844cbf8ca00ef2c25fe158d8) et [1a08390](https://github.com/audreymendomo23-netizen/NAXA/commit/1a0839028005341ec3b1910cbe4e1f0b67b7cda5) : 10 workflows harmonisés sur installation temporaire isolée Playwright/core 1.65.1 ; aucun recalcul de dépendances métier, contrôle SHA package/lock, refus d'écrasement, CLI directe. 4 installations du maître corrigées et 5 nettoyages conditionnés au prérequis. Aucun changement métier ni de sécurité, aucune recette supprimée. Registre [BULKS_CTO_ENVIRONNEMENT_20261202.md](./recettes/BULKS_CTO_ENVIRONNEMENT_20261202.md), périmètre détaillé précédent conservé.
- Campagnes nouvelles : [NAXA — quatre BULKS applicatifs audités 46830826089](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826089) pending ; [NAXA quality 46830826153](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826153) queued. Aucune réussite présumée. B00 distant et SQL Replay 403/404 restent ouverts ; pas de fusion candidat 6548719b, pas de changement Production ou autres projets. Jaunes non exhaustifs conservés.


### 02/12/2026 — prise en main CTO exclusive NAXA, contrôle des campagnes
- Protocole AGENTS.md relu ; périmètre NAXA/main uniquement, HEAD observé 6c443d0e, révision corrective 1a083902. Registres environnement et correctif relus. Aucun changement métier, aucune intervention sur les autres projets ni Production.
- [NAXA — quatre BULKS applicatifs audités 46830826089](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826089) : pending, SHA 1a083902.
- [NAXA quality 46830826153](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826153) : in_progress, SHA 1a083902.
- [NAXA Replay Promoteur E2E (secret-safe, pharmacy isolation) 46829584053](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829584053) : in_progress, SHA 5db2035e.
- Qualité précédente : 676/676 tests, SM01 local 34/34, famille B00 applicative locale et instrumentation Android verts. Ces preuves ne valent pas clôture des 4 BULKS. B00 natif descendant HTTP 200 reste rouge sur la dernière preuve disponible. B1 assistance Caisse 57014 et discipline distante 403/404, B2 comptabilité et B3 Centre draft restent à requalifier. Restes non exhaustifs inchangés.
- Décision : ne pas dupliquer les recettes engagées ; examiner leur résultat terminal par job et assertion, isoler les échecs résiduels puis corriger en bulk par contradiction, sans assouplissement de sécurité ni extension métier. Aucun nouveau lancement ni correctif code à cette reprise.


### 02/12/2026 — contrôle des résultats sur 1a083902
- Qualité [46830826153](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826153) SUCCESS 2/2 : 676/676 tests, zéro fail/skip, TypeScript et build réussis, lint 0 erreur / 237 avertissements, actionlint vert.
- Campagne [46830826089](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826089) encore in_progress : 3/5 jobs visibles verts, 1 rouge, 1 en cours (pas taux métier). SM01 local 34/34, B00 famille applicative PASS (rotation atomique, conflit grace, révocation ancêtre, refus RLS, famille sœur préservée), instrumentation Android émulateur SUCCESS. Navigateur commun arrivé à l'exécution des parcours audités : prérequis Playwright franchi, verdict métier non terminal. Laboratoire natif [143290063731](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46830826089/job/143290063731) FAIL au démarrage Docker : port hôte 54322 déjà occupé (address already in use). Pas de nouvelle preuve de révocation native sur cette exécution ; rouge historique maintenu.
- Replay Promoteur [46829584053](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829584053) FAILURE sur 5db2035 ; logs [143285876937](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46829584053/job/143285876937) : Auth 1 échec, Crédit 0 échec. Connexion navigateur, middleware, deux rotations, rejet ancêtre HTTP 400 refresh_token_already_used, révocation globale indépendante (API native HTTP 401) PASS ; descendant accepté HTTP 200 après rejeu ancêtre = B00 rouge confirmé sur Replay. Expiration JWT non exécutée. Ne pas attribuer le rouge au crédit/remboursement.
- Suite : isoler ports/noms/ressources des labs locaux, contrôler le verdict navigateur commun, traiter B00 produit séparément de l'incident Docker. Aucun nouveau test lancé, aucun changement code/Production/autres projets pendant ce contrôle.


### 02/12/2026 — passe corrective B00 / isolation des laboratoires
- Cause CI confirmée : port hôte 54322 occupé. Correction commune aux trois workflows (maître quatre BULKS, B00 autonome, SM01 autonome) : noms Docker uniques, six plages de ports disjointes, choix des ports libres, répertoires et fichiers de statut indexés par run/attempt/proof, nettoyage limité au projet de la recette. CLI 2.75.0 conservée ; aucune assertion Auth modifiée. Test Python de configuration ajouté et appelé dans le maître avant démarrage.
- B00 natif : ajout de diagnostics locaux en lecture seule (existence session, nombre de refresh actifs/révoqués avant/après tentative descendant), sans afficher aucun jeton ni modifier le verdict. Replay : dernier défaut HTTP 200 confirmé ; accès projet via connecteur Supabase refusé (permission), Management 403 antérieur. Aucune écriture distante. Le candidat 6548719b diverge de main (10 commits propres, 49 de retard à l'audit) ; garde globale, anciens clients, OTP/OAuth, Realtime déjà connecté et URL signées non intégralement qualifiés. Pas de fusion ni d'activation prématurée. Documentation officielle : https://supabase.com/docs/guides/auth/sessions et https://supabase.com/docs/guides/local-development/cli/config.
- Suite : contrôler les nouveaux jobs sur le SHA de correction, vérifier que le conflit de ports disparaît et exploiter les diagnostics B00. Correction du défaut natif hébergé non acquise ; pas de vert anticipé. Aucun changement métier, déploiement Production ni intervention sur autre projet.

- Première relance sur 6eb5d5bc : [qualité 46833743255](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833743255) actionlint FAIL SC1090 (fichier env dynamique généré par CLI, six occurrences) ; [B00 local 46833743268](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833743268), [SM01 local 46833743254](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833743254), [quatre BULKS 46833743178](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833743178) engagés. Correction des six annotations ShellCheck source=/dev/null uniquement sur les fichiers générés, sans désactiver l'actionlint ; tests d'isolation exécutés une seule fois dans le maître et sur plages de test séparées des ports réellement utilisés. Aucun statut vert anticipé.

- Révision corrective finale observée 566af4fd : [SM01 46833971002](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833971002) in_progress ; [B00 46833971012](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833971012) in_progress ; [quatre BULKS 46833970953](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833970953) pending ; [qualité 46833971179](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46833971179) pending. La campagne précédente 46830826089 a aussi constaté un échec navigateur commun et Storage ; assistance en cours au contrôle, détail non audité dans cette passe B00. Ne pas confondre la correction infrastructure versionnée avec la validation runtime ou la correction hébergée B00. Pas de nouveau changement métier, aucune activation ni déploiement.


### 02/12/2026 — audit prédictif global et correction en bulk
- Registre [BULKS_CTO_PREDICTIF_20261202.md](./recettes/BULKS_CTO_PREDICTIF_20261202.md). Preuves navigateur 46830826089/143290063348 : B1 18/18, 2/2 reçu/FAQ, univers PASS, métier 7/8 ; B2 écrans 13/13 et crédit/refund/POS/Marketplace/comptabilité PASS ; B3 4/4 et centre 6/6 ; B4 posologie 1/1, Web Push 3/3. SM01 distant 10 PGRST202 (2 RPC x 5 rôles), rappel 5/5 ; local 34/34. Storage logo 544 ; assistance encore en cours, défaut 57014 antérieur non réévalué.
- B00 natif 46833971012/143297681631 : conflit port franchi ; 3 jetons révoqués/0 actifs après rejeu, session présente ; 4 jetons/1 actif après descendant HTTP 200. Preuve de réactivation, compatible avec traitement v1 GoTrue ; ajout comparaison v2 strictement jetable, sans effacer preuve v1. Lecture JOBLY (verrou/révocation), ZIPPLE (claim conditionnel/révocation), référence LOYABLE historique. Pas de fusion candidat ni configuration distante sans preuve et droits.
- Correction commune : audit de catalogue/repair SM01 déjà versionné dans maître sous secrets dédiés seulement, verdict JWT conservé ; Storage test robuste (544 une seule reprise du même upsert, octets vérifiés, refus indépendants, aucun 5xx accepté comme permission, écriture étrangère sur chemin neuf) ; B00 v2 sur même image locale avec preuve compteur et session indépendante, plages séparées. Aucune régression métier acceptée. CI à vérifier. Aucun déploiement ni écriture Production ni modification d'autre application. Les jaunes de couverture restent ouverts.

- Contradiction orchestration constatée sur 9e7b1ac1 : maître 46835131900 en attente, Promoteur 46835131932 annulé, Storage autonome 46835131913 en cours sans verrou commun. Les changements de source Storage et sa configuration sont routés vers le maître ; le workflow Storage autonome conserve dispatch et déclencheurs de dépendances, désormais sous le verrou Replay commun, sans cancel-in-progress. Le déclencheur Storage du Promoteur est supprimé ; les autres déclencheurs métier restent en place, sa configuration est routée vers le maître. Les workflows spécialisés restent accessibles manuellement. Les autres groupes support séparés représentent un risque de contention à mesurer ; aucun changement de leurs déclencheurs à cette passe. Les 18 assertions de logique pure du helper Storage ont été exécutées avec succès hors runtime ; ce n'est pas une preuve Storage Replay. Ancienne preuve B00 applicative locale confirmée verte, native rouge.

- Retour du run Storage autonome 46835131913 / 143301586580 : première lecture propriétaire PASS, lecture inter-utilisateurs HTTP 400 non classée par le nouveau contrôleur. Supabase Storage historique peut masquer un objet existant avec 400 Object not found. Correction de compatibilité étroite : 400/404 not-found admis uniquement pour la lecture/signature d'une fixture dont l'existence est déjà prouvée ; jamais pour une écriture ou un 5xx. Tests renforcés. Le contenu exact du payload de l'échec n'a pas été journalisé : hypothèse à vérifier, pas de vert anticipé. L'assistance navigateur du maître précédent 143296361484 est désormais SUCCESS ; navigation encore en cours. Le maître 46835363912 et qualité 46835364154 sont en attente sur fd942337 ; le comparatif B00 46835131922 (même code B00) est en cours. Aucun assouplissement de RLS.

- Clôture de passe (pas clôture des BULKS) : corrections 9e7b1ac1, fd942337, 38d362df intégrées. Après ajustement Storage legacy, 20/20 assertions de logique pure sur le helper versionné réussies ; pas de preuve distante. Actionlint sur 9e7b1ac1 PASS, qualité complète annulée par nouvelle révision ; nouvelles campagnes [quatre BULKS 46835459159](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159) et [qualité 46835459270](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459270) pending sur 38d362df. Comparatif [B00 46835131922](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835131922) encore en cours sur code B00 identique ; aucune preuve v2 terminale. B1 assistance navigateur de la campagne précédente vert, B1 navigation encore active. Restes bloquants : SM01 Replay catalogue/permissions accès dédié, B00 fournisseur natif/rejeu, Storage upsert réel et couverture fonctionnelle non exhaustive des 112 unités. Aucun taux global ou statut vert intégral revendiqué, aucun déploiement et aucune mutation externe effectuée par le CTO.


### 02/12/2026 09:39 WAT — résultats terminaux de la passe prédictive
- [Qualité 46835459270](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459270) SUCCESS 2/2 : 679/679 tests, 0 fail/skip, TypeScript/build/actionlint verts, lint 0 erreur/237 avertissements. [Maître 46835459159](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159) FAILURE, 6/9 jobs verts, 3 rouges, aucun en cours ; ce n'est pas un taux métier.
- B00 natif V2 SUCCESS indépendant deux fois ([143301586930](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835131922/job/143301586930) et [143309113959](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159/job/143309113959)) : compteur v2 confirmé, session supprimée et 0 refresh après rejeu et tentative descendant, famille sœur active. B00 applicatif local vert ; V1 natif rouge attendu au comparatif, B00 Replay hébergé HTTP 200 descendant reste rouge. V2 non activé à distance ; aucune clôture Auth.
- Navigateur commun [143309113573](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159/job/143309113573) : B1 18/18 + reçu/FAQ 2/2, métier 7/8 ; B2 écrans 13/13, B3 écrans 4/4 et Centre 6/6, B4 écran 1/1 et Web Push 3/3. Storage réel 17 PASS / 0 SKIP, remplacement logo et isolation qualifiés. SM01 local SUCCESS ; Replay catalogue Management 403, aucune voie SQL autorisée, 2 RPC PGRST202 sur 5 rôles chacun. Les deux échecs partagés sont SM01 distant et B00 distant.
- B1 assistance Chromium [143314591252](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159/job/143314591252) SUCCESS : 8/8 professionnels, Agent/Client audio TURN/RTP bidirectionnel, partage et reprise, RLS et suspension. Navigation [143319739615](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159/job/143319739615) SUCCESS : Promoteur desktop/mobile, 6 entrées Comptable, Partenaire, Client, favori/recherche/réservation/annulation/stock/historique. Android instrumentation standard SUCCESS ; assistance Android dédiée [143321945047](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46835459159/job/143321945047) FAILURE : test natif transport audio non connecté ; Agent Chromium assertion audio.inbound>0&&audio.outbound>0 fausse. Prise du ticket Agent réussie ; cause ICE/SDP/TURN/RTP exacte à auditer, pas de preuve partage natif. Trois familles de défauts résiduels : schéma SM01 distant, configuration/algorithme Auth Replay, média Android. Couverture 112 unités toujours non exhaustive. Contrôle uniquement, aucune nouvelle recette, correction métier ou mutation distante.


### 02/12/2026 — BULK CTO B2 exclusif : audit ERP et correction de cohérence
- [Registre B2](./recettes/B2_CTO_ERP_20261202.md). Acquis 13/13 écrans, crédit/Marketplace/remboursement/comptabilité et navigation positifs ; 26 unités initiales provisoires. Restes : réceptions/inventaires/valorisation/annulation/décaissements, bordereaux/relances persistants, CNPS et SMS/panier multi-pharmacies. Pas de construction hors CDC ni faux vert.
- Écarts vérifiés : dates journal/rapprochement sans timezone et invalides acceptées, rapport/export limités sans count exact ; divergence des totaux. Helper commun période civile Cameroun, contrôle count exact, refus balance/grand livre partiels, agrégats numériques, états indisponibles et source assureur. Tests de contrat ajoutés ; qualification dédiée B2 utilise les fixtures Replay existantes, export réel CSV/XLSX/PDF avec intégrité SHA, refus Client, période invalide et contrôle des sources ; préservation des suites crédit. Aucune écriture Production ou autre application. Les autres workflows peuvent être déclenchés par filtres préexistants ; pas de relance volontaire hors B2. CI à vérifier ; B2 n'est pas déclaré vert avant preuve métier.

- Qualification complémentaire intégrée : cycle inventaire ciblé sur la pharmacie crédit technique masquée et le produit de recette existants, identité Gestionnaire Stock vérifiée avec JWT ; vérification des refus doublon/clôture incomplète/Client, comptage égal au stock, clôture et ajustement tracé à écart nul, puis annulation sans modification stock. Compensation sur seules références E2E, aucun effacement d'audit ; arrêt des mutations suivantes si stock/fermeture non vérifiés. Ne prouve ni réception fournisseur ni valorisation exhaustive. 14 assertions de logique pure de la période/complétude exécutées (pas preuve distante). Première syntaxe CI 46844046069 verte ; harnais export corrigé a981254d (regex de nombre), master automatique 46844046195 en cours, B2 dédié 46844181587 en attente sur verrou partagé avant nouvelle passe. Le vert global demeure non acquis.

- Contrôle de la passe B2 : révision finale `add34fd1`, syntaxe JavaScript des deux harnais contrôlée PASS, 14 assertions de logique pure PASS, mais pas de preuve d'exécution ERP distante sur cette révision. [CI B2 dédiée 46844509328](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46844509328) PENDING sur verrou Replay ; [qualité 46844509513](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46844509513) PENDING. Syntaxe Actions verte sur les révisions intermédiaires ; anciennes campagnes B2 en attente remplacées automatiquement, non comptabilisées comme des échecs métier. La campagne quatre BULKS 46844046195 a été déclenchée automatiquement par les chemins Comptable/harnas partagé ; elle est en cours, donc le verrou Replay protège contre une exécution mutante concurrente. Ne pas interrompre son nettoyage. Aucune nouvelle relance volontaire hors B2 ; aucun déploiement, aucune modification B1/B3/B4 ni d'autre application. Le périmètre restant (réceptions, valorisation, annulations/décaissements hors crédit, assurance/CNPS et bordereaux/relances, SMS et panier multi-pharmacies) n'est pas certifié et doit rester ouvert. Pas de pourcentage global inventé.

- Contrôle ultérieur B2, 02/12/2026 : [qualité 46844509513](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46844509513) SUCCESS 2/2 sur add34fd1 ; 682/682 tests, 0 échec, 0 ignoré, TypeScript, actionlint et compilation SUCCESS ; 171/171 pages générées ; lint 0 erreur, 237 avertissements. [B2 dédié 46844509328](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46844509328) toujours PENDING sans job démarré, verrou Replay détenu par [maître 46844046195](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46844046195) en cours sur 942113ab. Aucun résultat métier nouveau terminal sur add34fd1 ; exports et inventaire réel non encore qualifiés, B2 jaune. Aucun nouveau lancement ni changement de code dans ce contrôle.

- Résultat terminal B2, 02/12/2026 : [qualification dédiée 46844509328/job 143355594436](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46844509328/job/143355594436) SUCCESS sur add34fd1, fin des assertions à 09:33:46 UTC. B2_SUITE_FAILURES=0 : six suites UI_EXPORTS, INVENTORY_RUNTIME, CREDIT_REFUND, CREDIT_POS, CREDIT_MARKETPLACE, CREDIT_ACCOUNTING vertes ; 15/15 contrôles navigateur B2 (dont exports CSV/XLSX/PDF et refus Client), inventaire comptage/clôture et annulation PASS, ajustement tracé à écart nul, stock inchangé, refus doublon/clôture incomplète/Client et nettoyage PASS. Remboursements espèces/Orange Money/MTN : solde 1000→400 FCFA, trois mouvements uniques, idempotence et refus invalides PASS ; crédit POS approbation Promoteur, débit unique, remboursement et clôture sans écart PASS ; Marketplace demande puis refus sans débit PASS ; comptes/journaux/quatre mappings et période comptable PASS. Qualité 682/682, 2/2 jobs verts. Le périmètre de qualification ciblée B2 est VERT (6/6 suites, 1/1 job B2), pas la totalité du CDC : réceptions et approvisionnement réels, inventaire à écart non nul/valorisation, annulations et décaissements hors crédit, CNPS/bordereaux/relances persistants, rapprochement SMS et panier multi-pharmacies restent non exhaustivement qualifiés. B2 intégral reste ouvert. Campagne maître précédente 46844046195 terminée 6/9, échecs hors qualification B2 dédiée ; aucune nouvelle recette ni modification de code lors de ce contrôle.


### 02/12/2026 10:40 WAT — B2 passe prédictive chaîne ERP complète

## Passe prédictive globale 02/12/2026 — base c8776f99
Verdict antérieur : six suites et 15/15 UI verts ; 682/682 qualité. Restes jaunes = manque de preuve ou écart de construction, non échecs CI. Chaîne commune : poste actif → pharmacie propriétaire → stock/lot → pièce métier → mouvement financier → événement comptable → rapprochement. 
- Cause démontrée (haute confiance) : les deux écrans stock (fournisseurs/inventaires) et leurs quatre points UI/action faisaient union des affectations historiques et my_pharmacies alors que l'espace Stock et les RPC corrigés par 296/298 utilisent le poste sélectionné. Réutilisation du modèle de GestionnaireStockEspace et comptable : helper unique, rôle actif, pharmacie active pour postes professionnels ; admin/promoteur limités au réseau renvoyé, RLS intacte. Pas de droits nouveaux.
- Cause démontrée (haute confiance) : panier lit localStorage à chaque mutation malgré promesse de fallback mémoire ; en cas de refus d'écriture, les retraits suivants peuvent réintroduire des lignes déjà traitées. Les champs propriétaire contradictoires étaient interprétés différemment dans panier, checkout et retrait. Canonicalisation stricte des propriétaires, fallback mémoire et garde synchrone de soumission dans checkout ; aucun remplacement d'une pharmacie ou nouveau canal de paiement. Garde UI ne constitue pas idempotence serveur après perte de réponse.
- Cause très plausible, à vérifier sur Replay (source 234/298) : démarrage/ajout inventaire ne renseigne pas cout_unitaire contrairement au modèle historique 217/230. Le test écart nul ne distingue pas une clôture qui ne change rien et masque la valorisation. Exécution de deux écarts opposés (4→3→4) avec ajustements réellement journalisés, coût d'achat synthétique connu 500 FCFA, valeurs exactes attendues, restauration et arrêt si dérive. Ne pas remplacer la RPC par inventaire_preparer_ligne legacy : elle modifie une ligne existante et possède d'autres gardes. Aucun SQL distant sans voie autorisée.
- Réception fournisseur 192 : verrou commande puis stock, contrôle lot/agrégé et reliquat. Le produit crédit actuel non lotisé (4 unités) ne permet pas une réception positive ; ne pas transformer ce refus voulu en bug. Risque de double réception partielle en cas de requête rejouée : référence non unique et pas de clé idempotente. Ne pas modifier les flux métier avant preuve dédiée sur nouvelle référence lotisée isolée.
- Caisse/annulation/assurance : 060/164 et 20261102110146 prévoient annulation/contrepassation, contrôle du poste et audit ; 20261112192000 et 20261115104000 créent événements assurance idempotents. Les états persistants de bordereaux et relances restent non implémentés ; ne pas confondre la vue de dossiers avec un circuit de validation CNPS ni inventer les formats officiels. 
- SMS : NAXA possède déjà preuves doubles et verrous de référence (20261113224519/20261113224605) ; JOBLY migration 20261106040000 (blob 4172568195635ffbd6a5e930abf33ef90222d1c0) : verrou receipt/payment, référence unique, concordance montant/devise/bénéficiaire, idempotence. ZIPPLE docs/apps/zipple/n1/backend/schema.sql (blob 72a3b4a5770e4d7a4d47febf021de03ea02fb8ea) : reçu atomique digest et on conflict. Inspirations lecture seule ; pas d'import de leur modèle ni de modification autre projet.
- Priorisation qualitative : forte confiance correction rôle/owner/fallback (divergences visibles) ; moyenne à forte pour valorisation (la preuve d'exécution reste requise) ; moyenne pour rejeu réception, risque structurel non observé ; faible pour panne générale RLS/Auth puisque 15/15 et crédits PASS, ne pas élargir RLS ni toucher B00. Réception, caisse hors crédit, assurance persistante, SMS réel restent ouverts.
- B3 : lancement conditionnel au vert métier intégral B2, pas avant. Pas de déploiement, pas d'accès SQL Production, pas de nouvelles fonctionnalités hors CDC. Les tests de code et l'extension du harnais existant ne constituent pas un résultat CI anticipé.


- Révision corrective `a884d7f5c302aad8ada255107b23248cbc76a956` sur main vérifiée ; 16 assertions exécutées sur la logique propriétaire (mêmes propriétaires historiques/canoniques, rejet contradictions, refus inter-pharmacie et Parapharmacie), syntaxe CJS des deux scripts PASS. [Qualification B2 46854007000](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46854007000) IN_PROGRESS (provisionnement Replay) ; [qualité 46854006984](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46854006984) IN_PROGRESS ; [navigation 46854007050](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46854007050) PENDING, déclenchée automatiquement par le panier ; aucune relance manuelle B1/B3/B4. Les modèles 217/230 de valorisation ne sont pas une correction de 234/298 : ces derniers préparent leurs lignes directement ; test 4→3→4 et coût figé 500 doivent trancher. La correction SQL n'est ni appliquée ni attestée (accès SQL Replay non établi, CLI/psql indisponibles dans le runtime), et la réception positive, caisse hors crédit, bordereaux/relances persistants et rapprochement SMS complet ne sont pas encore certifiés. B2 reste jaune et B3 non lancé, conformément au verrou de passage demandé.

### 04/12/2026 — reprise CTO Principal B2 exclusive, autorisation utilisateur
- HEAD de reprise 53994e90 ; révision applicative a884d7f5. Résultats terminaux GitHub : [qualité 46854006984](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46854006984) SUCCESS ; [navigation 46854007050](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46854007050) SUCCESS ; [B2 46854007000](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46854007000/job/143365718009) FAILURE, 5/6 suites PASS, INVENTORY_RUNTIME FAIL (« inventory must freeze source purchase cost »). Ce taux ne mesure pas le CDC.
- Cause source confirmée : migration 234 ouvre les inventaires complets et ajoute les références ciblées sans renseigner cout_unitaire dans quatre chemins (agrégé/lot x complet/ciblé). Valeur par défaut 0 de la migration 047 ; modèle 230 lit stocks_couts, mais sa RPC legacy n'est pas le workflow transactionnel. Les contrôles actifs 298 ne doivent pas être remplacés. Aucun changement du coût des ventes, des historiques clôturés ni des ACL.
- [Correctif SQL candidat b72e8a29](https://github.com/audreymendomo23-netizen/NAXA/commit/b72e8a29ebec926f190d312e62029a2eb90db542), fichier [B2_INVENTORY_COST_PATCH_CANDIDATE.sql](recettes/B2_INVENTORY_COST_PATCH_CANDIDATE.sql), hors chaîne de migration : 8 ancres uniques, 4 chemins d'insertion valorisés, lecture du coût unique par produit et pharmacie, rejet de divergence de définition ; convention 230 (coût absent = 0) maintenue, coût absent restant à qualifier. Contrôles textuels réellement exécutés : 14/14 sur 234, puis 20/20 sur reconstruction 234+298 et conservation des gardes. Ce ne sont pas des tests PostgreSQL ni une preuve Replay.
- Bloqueur externe vérifié : liste des deux comptes Supabase connectés ne contient pas le projet Replay pwfftcsjyeibxxqhwysw ; SELECT lecture seule refusé (permission). CLI Supabase, psql et Docker indisponibles dans ce runtime. Aucun autre projet utilisé, aucun DDL distant, aucune migration canonique générée ni appliquée. Ne pas substituer les projets Production/FAMILLE-NAXA. Ne pas relancer une recette distante identique avant correction de schéma ; la campagne précédente reste rouge.
- Reprise exacte : rétablir un accès SQL autorisé au seul Replay ; contrôler pg_get_functiondef et versions/ACL ; générer migration additive par CLI, appliquer en Replay et vérifier par SQL/recette B2 existante (4→3→4, coût 500, valeurs 2000/1500 et 1500/2000, refus, nettoyage, non-régression). Qualifier aussi inventaire complet avec lots et intégrité historique sur fixture isolée ; pas de faux vert. Réceptions, valorisation exhaustive, caisse hors crédit, bordereaux/relances CNPS, SMS et panier multi-pharmacies restent ouverts. B3 interdit tant que B2 intégral non vert.
- Mandat : CTO Principal — ERP pharmaceutique, PostgreSQL/Supabase et comptabilité transactionnelle, exclusivement B2, sans déploiement ni écriture Production. Aucun changement B1/B3/B4. À la prochaine réponse, auditer le rôle le plus spécialisé nécessaire, sa couverture et demander autorisation si un nouveau rôle/périmètre est requis.

### 04/12/2026 — DBA Principal : preuve PostgreSQL locale acquise
- Mandat complémentaire accordé, B2 exclusivement. Les deux comptes Supabase accessibles ne listent toujours pas Replay pwfftcsjyeibxxqhwysw. Pas de nouvelle tentative de contournement ; pas de CLI/psql/Docker dans le runtime de chat et npm réseau indisponible. Aucun SQL Production.
- [Laboratoire B2](../scripts/e2e/b2-inventory-cost-lab.sql) versionné 9bf31f6d ; intégré au workflow qualité existant sur 12c79f6d. Docker PostgreSQL 17 sans réseau, montage du dépôt en lecture seule, fixtures synthétiques, migration réelle 234 et seules substitutions de rôle pertinentes de 298, puis candidat SQL. Pas de nouvelle recette métier hébergée, pas de secrets ni de migration distante. Ce laboratoire n'est pas le rejeu Supabase complet : les fonctions auth/scope sont des doubles explicites.
- Preuve [47341556854 / job 145070438689](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47341556854/job/145070438689) SUCCESS, PostgreSQL 17.12 : baseline coût 0 reproduit, 7 groupes post-correctif PASS (ACL et propriétaire inchangés, historique inchangé, complet agrégé/lotisé et coût absent, ciblé agrégé/lotisé et doublon refusé, refus Client synthétique, gel coût 500 après changement coût et écart -1, écart +1 avec coût 600 et stock restauré). 8/8 groupes locaux, pas taux B2 intégral.
- Actionlint de la même campagne FAIL SC2034 (compteur de disponibilité non utilisé) ; corrigé sur 244336a7 par journalisation du compteur, sans changement de test. Contrôle post-correction à effectuer. CI qualité principale encore en cours lors du premier relevé. 
- Reprise : faire autoriser le compte/organisation propriétaire de Replay, vérifier les définitions et ACL réellement présentes, générer la migration canonique et l'appliquer uniquement à Replay, relancer B2. Le candidat local validé reste hors chaîne de migrations et non appliqué au distant. Dernière preuve hébergée 5/6 suites PASS ; B2 intégral NON VERT, B3 non lancé. Aucune écriture ou publication Production.

### Demande UI — suppression de l'animation de démarrage Web/PWA NAXA
- Ordre utilisateur : supprimer l'intro pendulaire de démarrage sur la page NAXA, sans étendre le chantier. Commit [39c5ec61](https://github.com/audreymendomo23-netizen/NAXA/commit/39c5ec6115c8e0e1fba99273f4afbb1b52827612) : retrait du montage/import IntroNaxa et du délai de 6 s, initialisation directe au montage ; maintien du contrôle d'âge (cookie mineur/adulte), retourAge, choix et disponibilité des univers, redirection Client et accueil public. Le contenu public attend la résolution du contrôle local. Composant historique conservé sans montage sur l'accueil. Android natif hors périmètre de cette correction Web/PWA.
- Tests ciblés de non-régression [c7ee77ef](https://github.com/audreymendomo23-netizen/NAXA/commit/c7ee77ef23dbfc95ceddae73dfa8f074ae6c24ab) ajoutés à npm test ; CI à contrôler. Pas de preuve navigateur ni de déploiement à cette passe. Aucun changement SQL ni B2. Production automatique désactivée dans vercel.json ; ordre explicite de déploiement requis.

### Demande UI — accueil public pleine largeur responsive Web/PWA
- Portée : route publique / (sélecteur, accueil Pharmacie et déclaration d'âge), pas d'extension aux tableaux de bord ni aux autres routes. 5446b2d9 : structure flex sur hauteur viewport, grille mobile/tablette 1 colonne et desktop 2 colonnes, recherche et raccourcis, footer pleine largeur en bas si contenu court, défilement naturel si nécessaire. a960e93d : en-tête public large, logo adapté aux écrans étroits, taille titre fluide ; mode compact des autres routes conservé. 3006bbe1 : sélecteur pleine largeur, 1/2/3 colonnes mobile/tablette/desktop, six univers et règles de disponibilité inchangés. Aucun changement d'authentification, backend ou Android natif.
- 562fc2be : adaptation du contrôle statique de démarrage et contrat layout. a748619d : recette navigateur existante adaptée à l'absence d'intro, vérifications géométriques 320x568, 390x844, 768x1024, 1440x900 et 1920x1080 (largeur/hauteur, débordement, colonnes, header/footer). Pas de résultat navigateur anticipé.
- CI [qualité 47343960410](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47343960410) et [Replay 47343960340](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47343960340) lancées sur a748619d. Production non déployée, B2 inchangé. Vérifier les résultats terminaux avant déclaration verte.

### Demande UI — simplification ciblée accueil public ERP NAXA
- 24bc8e61 : suppression des liens Police 117, Pompiers 118, SAMU 119, Rejoindre NAXA (WhatsApp), attribution Built with ❤️ by Team M et bandeau Rechercher/Trouver/Comparer/Réserver, uniquement dans src/app/page.tsx (FR/EN). Nettoyage des helpers et imports orphelins. Avertissement existant, recherche réelle, pharmacies de garde, localisation, recherches fréquentes, contrôles d'âge et routage conservés. Aucun changement global des services d'urgence.
- f1272ac9 : contrat de non-régression ciblé ajouté. CI à contrôler. Aucun déploiement de cette version effectué à ce stade.

### Demande UI — retrait des recherches fréquentes du portail public
- c8f134f7 : bloc « Recherches fréquentes » et cinq liens médicamenteux retirés de l'accueil FR/EN, sans suppression des données du catalogue ni changement du moteur de recherche, des pharmacies de garde et de la localisation. Bandeau Rechercher/Trouver/Comparer/Réserver déjà absent. 322be51c : contrat ciblé actualisé pour empêcher réintroduction. CI à contrôler ; Preview uniquement, Production inchangée.

### 04/12/2026 — Proposition Motion Design : fond hexagonal du portail public ERP NAXA
- Demande : proposer un visuel inspiré de la référence fournie par l'utilisateur (mur et sol hexagonaux 3D blanc/gris argenté), avec possibilité de mouvement individuel des hexagones. Il s'agit d'un portail applicatif ERP pharmaceutique, non d'un site vitrine. Rôle préconisé : Principal Motion UI Designer & Frontend Graphics Engineer.
- Direction artistique proposée, non encore validée : tessellation hexagonale en relief, blanc perle/gris argenté, éclairage diffus, quelques accents vert profond NAXA (#064B2A) et jaune canari (#FFE33D) très discrets, zone centrale calme et suffisamment claire pour les commandes. Plein écran responsive, conservation des contenus opérationnels existants. Éviter le bruit visuel, les slogans et les éléments marketing. Aucun usage de la référence comme asset de production sans vérification de ses droits.
- Mouvement envisagé : variations lentes de profondeur par petits groupes de cellules, désynchronisées, sans flash ni déplacement de l'interface. Fond purement décoratif derrière les commandes, pointer-events:none ; pas de splash ni de temporisation à l'ouverture. Mode statique pour prefers-reduced-motion, appareil peu performant ou onglet inactif ; ne pas réactiver les animations globales. Le CSS actuel contient une règle globale de désactivation des animations : prévoir une exception strictement locale et explicitement autorisée, uniquement si le design animé est retenu. Technique finale à arbitrer après validation (Canvas/WebGL ou rendu léger alternatif).
- Critères de vert à la future implémentation : rendu fidèle approuvé, 320/390/768/1440/1920 px sans débordement, lisibilité WCAG AA, focus/clavier et clics non interceptés, contrôles d'âge et accès intacts, fluidité mesurée et repli statique vérifié, pas de réintroduction des blocs supprimés, CI et recette navigateur positives ; Preview vérifiée avant toute production explicitement autorisée.
- État : proposition visuelle et documentation uniquement ; aucune implémentation ni publication de ce fond dans le code applicatif. Ne pas confondre maquette/animation de démonstration avec preuve navigateur. B2 et autres chantiers inchangés. Prochaine décision : validation du visuel et mandat d'intégration limité au portail public.

### 04/12/2026 — HexaMotion implémenté, portail ERP public sans cartes
- Autorisation utilisateur : suppression des cartes et du fond existant, intégration du visuel hexagonal animé et déploiement Preview uniquement. Mandat Principal Motion UI Designer & Frontend Graphics Engineer, limité à la route /.
- 3c1a6e40 + 5a89ca59 : composant HexaMotionBackground, rendu procédural Canvas 2D de reliefs hexagonaux (mur/sol en perspective, blanc/gris, touches NAXA), sans image externe ni GIF lourd. Mouvement indépendant de groupes de tuiles, fréquence maximale 24 images/s et résolution plafonnée à 2,5 M pixels. Pause utilisateur, arrêt onglet caché, repli statique si reduced-motion ou ressources faibles. Pas de modification de la règle CSS globale d'animation. Le rendu est une interprétation procédurale du concept, pas une reproduction pixel à pixel de la maquette.
- 2b423390, 3ef434ff, e9aaab19, 74fa46aa : fond commun à l'accueil, au sélecteur et au contrôle d'âge (statique pendant ce dernier), retrait de l'ancienne photo publique et des cartes de présentation ; six entrées opérationnelles plates, accès verrouillés toujours désactivés, moteur de recherche, boutons, menus, contrôles d'âge, informations de sécurité préservés. Les dialogues fonctionnels et les résultats médicaux conservent leur mise en forme nécessaire. Variante nocturne ciblée. Autres routes et Android natif inchangés.
- c9fb5028 + 5212bc75 : contrats statiques et recette navigateur complétés (absence anciennes images, fond non interactif, reduced-motion statique). CI Replay 47350568395 lancée ; mesures de fluidité, contraste réel, vérification visuelle sur cinq dimensions et résultats terminaux restent à établir. Pas de vert global anticipé.
- Preview Vercel du commit 5212bc758d937ee690f62fd15223b423d0c9b253 : https://naxa-1tjxbslo1-naxa3.vercel.app ; déploiement dpl_71hrsbF33DvrborndGjzD6Bf4Ad7, environnement Preview (target null), INITIALIZING lors de la création. Aucun alias Production ni modification Supabase. B2 inchangé.

### 04/12/2026 — Identité NAXA+ (pharmacie), correction transversale du logo
- Mandat conservé : Principal Motion UI Designer & Frontend Graphics Engineer. Demande : remplacer les références du logo de la plateforme par NAXA+, vert profond et croix verte pharmaceutique animée. Périmètre identité visuelle, pas suppression de modules métier ni modification des identifiants techniques, données ou permissions. Logos personnalisés des pharmacies partenaires conservés.
- 073ff865 : composant SVG NaxaBrandMark réutilisé par Logo, identité dans les en-têtes publics et espaces authentifiés qui l'utilisent, variantes vert profond et menthe pour fonds sombres, croix seule animée une fois sur 4 s, sans réactivation de l'animation de démarrage ; respect reduced-motion et impression statique. Identité PWA et métadonnées titre. df8b71d6 : remplacement des deux PNG historiques, icônes 192/512 et favicon ; fichiers statiques pour impression et autres références directes. db4d8dbd : ressources Android principales et icône compagnon paiement, marque Android Compose et page hors connexion. Pas de changement de package, de comptes ou de nom du compagnon paiement.
- Contrats de tests ajoutés : cohérence du composant, décodage des PNG, ressources PWA/Android, animation locale et absence de modification de routage. Audit intégral des références directes limité par l'index de recherche GitHub qui ne retourne aucun résultat ; remplacement à la source des fichiers communs et contrôle des références identifiées, pas de déclaration exhaustive ni de preuve visuelle avant CI et recette. APK non reconstruit, Preview/production non publiées à cette étape.

### 04/12/2026 — Fusion du portail public Pharmacie et de la connexion NAXA+
- Demande utilisateur : fusionner accueil public et connexion. Implémentation d074585f : route / conservée comme portail canonique, /connexion réexporte la même page ; recherche publique et formulaire réutilisé côte à côte sur desktop, empilés sur mobile. HexaMotion, logo NAXA+, suppression des cartes décoratives et contrôles d'âge préservés. Pharmacie devient l'entrée par défaut si aucun univers mémorisé ; les choix explicites d'univers et les verrous existants ne sont pas supprimés par cette fusion.
- Logique d'authentification extraite de l'ancienne page dans src/components/auth/ConnexionFormulaire.tsx : API login, rôle métier actif, OAuth/PKCE côté serveur, récupération de mot de passe, retour interne et support agent préservés. Les liens de choix d'espace conservent les paramètres de retour ; inscription publique seulement côté non professionnel. Ancienne animation de bulles non montée. Le middleware et les API d'authentification restent inchangés. Aucun changement Supabase, Android ni Production.
- Contrats de démarrage et routage adaptés au nouveau point d'entrée ; recette navigateur complétée pour vérifier la coexistence du formulaire et de la recherche. Qualification CI et rendu réel à contrôler ; aucun déploiement demandé pour cette fusion. Mandat UI actuel conservé, sans extension au backend.

### 04/12/2026 — Harmonisation du portail fusionné NAXA+ avec LOYABLE et BOOTIK
- Mandat : Principal Enterprise UX Architect & Design System Lead. Audit lecture seule FAMILLE-NAXA : LOYABLE release/loyable-web-vp360-20261204 @91bb794a (main.tsx, tenant-workspace.css, owner-login.css, direction-2026.css) et BOOTIK work/bootik-n0-20261126 @d30a504a (main.tsx, bootik.css). Footer commun : trois colonnes, logo produit à gauche, copyright centré, logo institutionnel à droite. Manrope variable 200–800, titres graisse 800, interlettrage -.025em, champs 60px et adaptation mobile LOYABLE. BOOTIK et LOYABLE utilisent exactement le même PNG corporate (SHA 35bcabde901a60c7e92f44e9003fb22a1e722007).
- 349f5aa8 : assets corporate et Manrope repris à l'identique avec licence OFL ; SHA police 75274da58537d6123b14f2cd0c355ad4681fc2b3 vérifié. Footer adapté au fond clair HexaMotion, logo NAXA+ statique à gauche et original corporate à droite, copyright littéral. Avertissement médical conservé séparément au-dessus ; pause HexaMotion placée dans le flux au lieu de recouvrir le footer. Zone fonctionnelle centrée max 1040px, deux colonnes desktop et une mobile, header titre centré, Manrope limité au portail fusionné. Pas de réintroduction de cartes, aucune modification des API/authentification, ni des dépôts/branches LOYABLE/BOOTIK. Contrat de non-régression ajouté ; rendu navigateur et CI à vérifier, pas de production publiée.

- Contrôle de reprise CI précédent : qualité 47353926931 FAIL sur un contrat B1 qui lisait encore l'ancienne page /connexion ; correction du chemin vers le formulaire partagé, assertions safeInternalPath et remontage session SSR maintenues, vérification du réexport et des déclencheurs CI ajoutée. Replay 47353926738 FAIL à l'étape de build ; pas de preuve navigateur. Nouvelle campagne requise, aucune déclaration de vert anticipée.

### 04/12/2026 — Audit absence de cartes avant Preview
- Portail fusionné / et /connexion : aucun conteneur carte décoratif au démarrage. Audit transversal : Recherche comportait encore cartes de résultats, informations médicales et dialogues OCR conditionnels. Variante flat strictement activée sur ce portail : résultats en lignes séparées, informations de sécurité en texte avec repère latéral, scanner et vérification OCR en écrans superposés pleine fenêtre sans carte centrale. Menus publics sans ombre ni arrondi de panneau, avis d'âge/verrou en texte. Boutons, champs, images et états de sécurité conservés, autres consommateurs de Recherche et parcours métier inchangés. Test de contrat ajouté, Preview autorisée uniquement ; qualification visuelle et CI à confirmer.

### 04/12/2026 — Correctif de compilation Preview sans cartes
- Vercel dpl_4W2k8YWpdRxCFf18ziBfsQa5QjM2 ERROR et CI 47356139850 FAIL : même assertion dans scripts/test-public-menu-layering.cjs, ligne 12, qui attendait une classe JSX littérale alors que le menu utilise désormais un template conditionnel publicWide. Correctif du contrat sur la vraie syntaxe, conservation z-20/z-50/z-10 et ajout du contrôle de superposition sur la connexion ainsi que du style public sans carte. Assertions ciblées exécutées contre les fichiers réels (7 réussies). Aucun retrait de test, aucun changement métier. Nouvelle Preview uniquement ; build complet à vérifier.

### 04/12/2026 — Reprise mise en service ERP Pharmacie et Marketplace NAXA+

- Mandat d’exécution CTO et Lead Product Design, base Git `5dcbe133`, projets d’origine Production `eouwtuusnsuxaejsxknf` et Replay `pwfftcsjyeibxxqhwysw`. Le compte Dashboard Projet-Naxa a confirmé les deux références. Le connecteur disponible refuse encore les deux projets. Le projet homonyme et l’ancien Replay suspendu sont hors exécution.
- B2 : migration `20261204174500_naxa_inventory_freeze_purchase_cost.sql` établie à partir du candidat. Les quatre écritures figent le coût pharmacie/produit. La migration conserve les gardes 298, les fonctions et ACL effectives ainsi que l’historique. Application répétable seulement lorsque les quatre ancres finales de chaque fonction sont intactes. Laboratoire exécuté localement avec PGlite/PostgreSQL 19, huit contrôles verts (baseline, rôles et ACL, historique, complet/ciblé, lots, coût figé, restauration du stock). Le workflow qualité existant doit aussi le vérifier sous PostgreSQL 17. État distant à confirmer via la recette B2 sur Replay.
- Design : poste Inventaires structuré par préparation, comptage puis clôture. États, progression, pharmacie et dates locales sont visibles. Actions existantes conservées. Portail public NAXA+ : raccourcis mobiles vers recherche et connexion, compatibles clavier, libellés FR/EN, charte, garde d’âge et parcours fusionné conservés. Il s’agit de la première tranche. Restent à qualifier sur appareils les parcours métier, puis étendre les mêmes conventions à Stock, Caisse, Comptable et aux étapes de réservation/retrait du Marketplace.
- Avant toute écriture distante, vérifier les définitions et l’accès au seul Replay actif. Appliquer cette migration spécifique sur Replay après validation locale/CI, puis exécuter le workflow B2 et relever les six suites de la recette. Poursuivre les recettes B00–B16 retenues dans le canevas, en séparant schéma, droits, fonctions, Web/PWA/Android, conformité et exploitation.
- Le candidat ne corrige pas encore les deux contrats SQL absents du catalogue Production. État public des univers HTTP 503 et création support à requalifier. Réconcilier sur clone représentatif les dépendances et versions des migrations Support en collision et la projection agrégée des univers. Aucun changement de Production avant preuve du clone, Replay, dossier de restauration et décision explicite de lancement.
- Reprise durable : partir du SHA GitHub portant cette entrée et du [canevas de lancement](https://chatgpt.com/library?file_id=libfile_1b5b98e906a0819185994305e330b00b&account_id=personal). Examiner les résultats du SHA dans les campagnes NAXA quality et B2 avant toute relance. Prochain rôle : DBA principal Supabase + QA lead ERP pour qualifier la migration sur Replay. SRE Release et pharmacien référent pour l’acceptation finale. Verdict global NO-GO.

### 05/12/2026 — Correction appliquée sur Replay et relance B2

- Publié le premier lot sur main à `d035fd2`, contenu identique au commit local `ab09650`. [CI qualité 47392128773](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47392128773) réussie, dont PostgreSQL 17. [B2 47392128700](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47392128700) : inventaire sans coût et trois recettes crédit arrêtées au contrôle d’âge. Les exports et le remboursement passent. [Navigation 47392128792](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47392128792) : la quantité fixe n’épuisait pas suffisamment le stock disponible pour le second client. Nettoyage et restitution du stock réussis.
- Replay `pwfftcsjyeibxxqhwysw` : les deux fonctions en place utilisaient des gardes de rôle antérieures à 298. La version de compatibilité épingle les deux définitions existantes par leur empreinte et conserve l’approche 298 pour les schémas déjà alignés. La première tentative s’est arrêtée sans écriture. Le laboratoire passe. Sur Replay, essai avec rollback, puis deux applications dans une seule transaction et contrôle des deux résultats ainsi que des propriétaires et ACL. Validation remontée : `REPLAY_B2_INVENTORY_APPLIED`. Erreurs inconnues bloquées. Application via SQL Editor, preuve de définition et non preuve d’inscription au registre CLI. Ne pas réparer le registre sans comparer les versions et les objets. Aucune écriture Production.
- Les trois scénarios crédit passent désormais par la vraie déclaration de majorité si elle est affichée. Navigation : quantité calculée depuis le stock disponible pour que le premier hold rende effectivement la même quantité indisponible au deuxième client. Aucun stock de fixture modifié pour obtenir la précondition. Relancer B2 et Navigation sur le SHA de correction avant tout verdict de recette.

## 07/12/2026 — Décision fondateur figée : NAXA Identity V2
Mandat transversal toutes les applications, clients, comptes créés par les clients habilités, et STAFF selon habilitations existantes. Identifiant initial = préfixe application + tiret + nom de famille vérifié normalisé ; homonymie suffixe numérique incrémental (LY-MENDOMO, LY-MENDOMO2). Plus de limite à quatre lettres. Préfixe fixe ; personnalisation facultative du suffixe à la première connexion. Unicité insensible à la casse garantie par contrainte base et réservation atomique, ancien alias personnalisé retiré et réservé ; préserver UUID, organisations, droits, abonnements et anciens identifiants historiques pendant transition qualifiée. Préfixes natifs existants conservés (NX/NSEC plutôt que renommer les espaces historiques sans audit ; MN pour My NAXA).
Code provisoire = exactement six chiffres aléatoires, zéros initiaux possibles, usage unique et remise privée ; validité 10 min, invitation 72 h renouvelable, cinq essais maximum avec limite cumulative par compte et protection anti-automatisation. Jamais un mot de passe permanent Auth à six chiffres ; secret d'activation distinct, HMAC serveur avec clé protégée et expiration/consommation atomiques. Première connexion : identifiant + code une seule fois ; échange contre autorisation de configuration courte (5 min), limitée au compte/application/opération, sans droits métier et sans conserver le code en navigateur. Écran suivant contient EXCLUSIVEMENT nouvel identifiant (prérempli, modifiable), nouveau mot de passe, confirmation ; aucun ancien mot de passe/code redemandé, envoyé ou persisté. Autorisation serveur à usage unique avec verrou transactionnel, anti-rejeu et récupération sûre si résultat natif incertain. Nouveau mot de passe 8 caractères minimum, sans catégorie obligatoire, 64 caractères/72 octets maximum pour compatibilité moteurs existants, refus des secrets notoirement compromis, sans réinitialisation des mots de passe historiques. Pas de MFA client obligatoire ; ne pas modifier les politiques STAFF sensibles par extrapolation. Accès métier fermé jusqu'à activation réussie, droits et abonnement conservés.
Remplace les clauses précédentes incompatibles. Réutiliser registre d'alias et flux first-use/récupération natifs ; adapter Web/Android/PWA, API, fournisseur et contraintes, qualifier collisions/concurrence, expiration/rejeu/limitation, trois champs, absence du provisoire au second appel, anciens comptes, isolation et révocation. Candidat commun identity-v2.mjs commit 3632bdbafc7279c5248c7ca1c999ac96030fbc64, tests ca93f4049e365e135ccd251d46fe4893155df825, sur dépôt FAMILLE-NAXA, branche My NAXA. Ces composants ne prouvent pas une intégration native ni une livraison. Implémentation transversale partielle en cours ; pas de migration/déploiement, aucun compte réel modifié. Rôle Principal Enterprise IAM & Cross-Platform Integration Architect.

### 10/12/2026 — Reprise NAXA+ Pharmacies : inventaire validé, correctif Marketplace publié

- [B2 47455673804](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47455673804) : **5/6**. Exports, inventaire réel, remboursement, crédit POS et comptabilité validés sur Replay. L’inventaire vérifie le coût historique exact, l’ajustement de stock dans les deux sens et le nettoyage. Seul le crédit Marketplace échoue par délai de navigation. [Navigation 47455871128](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/47455871128) : succès.
- Le portail écrivait `naxa-home-age-declaration-v1`, alors que `ActionProtegee` lisait uniquement l’ancien marqueur. Correction `8e2ffa19` : lecture des deux historiques, décision la plus récente et refus prioritaire à égalité, synchronisation après déclaration explicite. Vérification d’âge du compte conservée. La recette exige désormais l’ouverture de la commande de la pharmacie sélectionnée et rend visible tout dialogue de blocage.
- Contrôles locaux : les cas de priorité, refus, expiration et compatibilité passent. [NAXA quality 48519070760](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48519070760) : trois jobs réussis, dont PostgreSQL 17. [B2 48519070757](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48519070757) **6/6 réussies sur Replay**, fin à 11 h 09 WAT : exports UI, inventaire (coût d’achat figé et stock restauré), remboursement crédit, crédit caisse, crédit Marketplace et comptabilité. Les journaux indiquent `B2_SUITE_FAILURES=0`.
- Verdict commercial maintenu **NO-GO** jusqu’à la preuve Marketplace et aux autres critères de qualification du canevas. Aucune action Production dans cette passe. Reprise : lire les six résultats du nouveau B2 sur le SHA corrigé. Si Marketplace échoue, utiliser le chemin et le dialogue relevés au clic. Ne pas reboucler sur l’inventaire sans nouvelle régression.
- Le correctif du scénario Univers Client `53a730c` emploie la déclaration d’âge réellement affichée. Quatre tests de contrat réussis. La campagne élargie [48519070759](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48519070759) a également prouvé le parcours crédit Marketplace, avec justificatif et refus Promoteur sans débit, puis échoué séparément sur Univers Client et Auth. Le correctif Univers est postérieur à cette exécution, sa recette distante reste à faire.
- **Reprise** : le B2 ERP et finances ciblé est vert sur `8e2ffa1`. Vérifier Univers Client et la qualification Auth, puis reprendre le canevas Go Live. Ni le pilote ni un lancement Production ne sont attestés.

### 10/12/2026 — Verdict de mise en service globale après qualification B01/B1

**Décision : NO-GO global pour l’ERP Pharmacies et le Marketplace NAXA+.** Aucun déploiement ni écriture sur Supabase Production pendant cette passe. L’accueil, la connexion et `/api/health` répondent HTTP 200 sur `nnaxa.vercel.app` ; `GET /api/universes/status` répond HTTP 503 (`universe_status_unavailable`). Révision du déploiement de production identifié : `20aee9dfd10e3ce09ec94c1a811d0a8ffe318dbc`.

| Périmètre | Preuve et portée |
|---|---|
| B01 Univers Client et B1 reçu/FAQ | [48528207852](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48528207852), candidat `379478a7b08ab76a8e63753f6defeebbe1008a3e`. Chromium sur Replay : `B01_UNIVERSES_CLIENT PASS`, recherche et accordéon FAQ, reçu avec référence et PDF imprimable, nettoyage réussi. La recette reprend la déclaration de majorité affichée et les verrous existants. |
| Qualité du candidat | [48528208010](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48528208010) 3/3 jobs réussis : tests/TypeScript/lint/build Next.js, inventaire sur PostgreSQL 17 jetable et syntaxe Actions. |
| B2 ERP, Marketplace et finances | [48519070757](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48519070757) 6/6 sur Replay à `8e2ffa19` : exports, inventaire valorisé, remboursement, crédit caisse, crédit Marketplace et comptabilité. Les deux révisions suivantes modifient le harnais et le workflow, pas le code métier. |
| Auth transverse | Réserve B00 non levée par la recette B01/B1. [48519070759](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48519070759) demeure la preuve de l’échec Auth de la campagne élargie. |
| Exploitation et acceptation | [Sauvegarde indépendante](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/46413530345) réussie. Restauration et rollback à éprouver. Qualifications sur appareil physique, APK signé installé et mis à jour, parcours PWA/hors ligne et PV du pilote à verser au dossier. |

**Point de reprise, dans l’ordre**
1. DBA/SRE : rétablir l’accès au projet `Projet-Naxa` de Production `eouwtuusnsuxaejsxknf`. Les inventaires des deux connexions Supabase vérifiées ne présentent ni ce projet ni le Replay actif `pwfftcsjyeibxxqhwysw`. Le projet homonyme visible `ykgjfindlgseegmznaog` est distinct. Le Replay de la CI est déjà épinglé à sa propre référence.
2. Sur restauration isolée et représentative, rapprocher le catalogue des migrations et le code du candidat. Le dernier audit de catalogue rapportait l’absence des deux contrats SQL du statut des univers et du support. Revalider `supabase/migrations/20261120092351_universe_public_combined_status.sql`, `src/app/api/universes/status/route.ts` et les dépendances Support en collision. Vérifier l’état de chaque univers configuré, ses verrous, la création d’un ticket, les droits, et le retour arrière. Mesurer la restauration avant de préparer la bascule.
3. En parallèle, QA Auth et métier : fermer B00, puis joindre les résultats B00–B16 et les preuves Web/PWA/Android sur un même candidat. Finaliser les tests physiques et le pilote ERP/Marketplace avec le pharmacien référent. Reprendre les preuves B01/B1 et B2 ci-dessus comme baseline.
4. Release : établir la preuve des migrations et du rollback, puis basculer selon le canevas. Vérifier la révision effectivement déployée et le statut public des univers après bascule. Attacher les preuves d’exploitation et le PV d’acceptation avant la déclaration Go Live globale.

### 10/12/2026 — Refonte Android native et socle responsive Web/PWA

Candidat code [`5e22b650`](https://github.com/audreymendomo23-netizen/NAXA/commit/5e22b6509894660c179db5283756dca7cc96dd95), intégré sur `main`. Ce lot s’appuie sur les trois références vidéo fournies (réservation, tableau santé et suivi de colis). Aucun déploiement ni changement de données de production effectué.

| Périmètre | Réalisation |
|---|---|
| Socle Android | Activité unique Compose, routes typées Nav3 pour les pages transverses, garde du compte et du poste, restauration d’état, retour prédictif, splash Android, palettes jour/nuit, Inter et Plus Jakarta Sans embarquées. Barre flottante sur mobile, rail sur grand écran, tiroir et menu d’actions. |
| Patient | Accueil, scan et recherche réorganisés, catalogue avec fiche en panneau sur téléphone et vue liste-détail sur grand écran, recherche et onglet mémorisés. Numérisation d’ordonnance avec recadrage et OCR local, photo/PDF en secours. |
| ERP | Habillage des postes et de l’administration, scanner DataMatrix/EAN pour le comptoir, stock de l’officine en lecture pour le gestionnaire, avec statut, quantité et détail adaptatif. Certaines opérations restent accessibles depuis l’ERP Web. |
| Livreur | Courses et historique, grandes cibles d’appel et d’itinéraire, arrivée, déclaration d’espèces et confirmation de remise raccordées aux RPC déjà utilisés par le Web. La confirmation de remise est explicite et le serveur conserve la double validation. |
| Web/PWA | Tokens communs, navigation Client flottante, gouttières et zones sûres sur l’authentification, la Caisse et le Pharmacien, gestes de bord préservés. |

**Preuves locales.** Android JDK 17, AGP 8.10.1, Gradle 8.11.1, SDK 36 de compilation et target 35 conservé. `:app:testDebugUnitTest :app:assembleDebug` a réussi sur le contenu candidat, **37 tests sur 9 suites**, APK debug vérifié par `apksigner` v2, SHA256 `f45aeaa18ffbc92bbdee416b2a79823b29af0bc9c746c643bf33b93102d758af`. L’APK local ne porte aucune configuration Supabase. La CI peut produire l’artefact interne lié à Replay. Tailwind compile, les cinq fichiers TSX modifiés sont syntaxiquement valides, contrôles Chromium locaux en clair/sombre sur sept tailles de 320 px à 1 440 px, dont le paysage. Ces contrôles portent sur les composants Web/PWA et ne qualifient pas chaque route ou une installation PWA. Première vérification de la révision GitHub sans exécution CI associée observée.

**Reprise.** Qualifier le candidat sur émulateur puis appareils (rotation, navigation système, TalkBack, scan et retour d’activité caméra, chemin Livreurs et stock Replay). Poursuivre le panier/paiement natif et les opérations d’ordonnance et de caisse, puis la carte de suivi en temps réel. Terminer la chorégraphie avancée (transitions partagées et animations spécifiques), la couverture responsive route par route sur Web et PWA installée et les recettes métier. Le Go Live global reste soumis aux critères et réserves consignés dans la section précédente.

#### Qualification hébergée et rétablissement de l’accès au Support

- Le premier passage a révélé deux assertions de structure périmées, liées aux anciens indicateurs d’écran et aux blocs de déconnexion dupliqués. [`02798d0e`](https://github.com/audreymendomo23-netizen/NAXA/commit/02798d0e7390b64a8616852b7b12dd47af2e554a) exige le branchement de chaque poste à la déconnexion commune, l’arrêt BLE avant la fermeture de session, et l’accès à la destination Support sous la garde du compte actif. Ce commit corrige également la résolution de `sdkmanager` et supprime un second fetch GitHub non authentifié après le checkout déjà intégral.
- [Qualité 48573921534](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48573921534) 3/3, **701/701 tests**, TypeScript, lint et build Next.js/Serwist. [Scan 48573921469](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48573921469) réussi. [Android 48573921614](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48573921614) : tests JVM et APK assemblé par Gradle ; le stockage des artefacts GitHub a atteint son quota. Ce quota bloque la mise à disposition du fichier, indépendamment des résultats de compilation.
- [`b6438ede`](https://github.com/audreymendomo23-netizen/NAXA/commit/b6438ede54a4dd74f27bcdc9c2a7eb2765c31c2b) rétablit l’accès direct « Assistance NAXA » sur l’accueil du Client connecté, et ajoute le shell natif aux déclencheurs de la recette Support. Le point d’entrée avait été déplacé dans le menu lors du premier passage ; le contrat d’accès direct est désormais vérifié en plus de la garde utilisateur. Les campagnes d’émulation précédentes ont été remplacées par la relance sur cette révision.
- Suivre la révision finale dans [Android 48575304099](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48575304099), [Support Replay 48575304059](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48575304059) et [qualité 48575304172](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48575304172). Vérifier chaque étape, notamment compilation, instrumentation et publication de l’artefact. Le résultat d’une étape reste distinct du résultat global du job.

### 10/12/2026 — Reprise Android en priorité et périmètre du vert

- Mandat actif : construire et qualifier les pages natives Android, puis couvrir Web/PWA responsive. Recettes sur émulateur/API/Chromium et exploitation automatisable dans le périmètre. Appareils physiques et validation par un pharmacien exclus à la demande du porteur de projet.
- Production `eouwtuusnsuxaejsxknf` et Replay `pwfftcsjyeibxxqhwysw` accessibles via Bits. Vérification du catalogue PostgreSQL en transaction de lecture seule : `get_universe_public_status` et `open_naxa_support_ticket` absentes en Production, les deux présentes sur Replay. La réconciliation de Production reste distincte des recettes Android et du mandat de préparation.
- Pour `b6438ede` : [Qualité 48575304172](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48575304172) 3/3. [Android 48575304099](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48575304099) : tests JVM, assemblage APK et instrumentation BLE réussis ; publication des artefacts bloquée par le quota GitHub. [Support 48575304059](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48575304059) : l’émulateur n’a pas démarré dans le délai avant d’atteindre la recette Support. Ces deux résultats sont distincts.
- Ordre de cette reprise : partir des contrats métier existants, construire dans le vrai point d’entrée natif et vérifier l’état par profil. Poursuivre le parcours Patient — disponibilité, sélection et panier — puis les opérations de commande. Les autres pages Pharmacie, Livreur et la parité Web/PWA sont à fermer par preuves dédiées.

#### Étape Android 1 — Offres et panier Patient

- [`ed77083c`](https://github.com/audreymendomo23-netizen/NAXA/commit/ed77083cf4f86a3041a270e0d335e3b9a1e5876d) sur `main`. Recherche : projection facultative des offres publiques vérifiées, issue des mêmes filtres pharmacies visibles et de `marketplace_offre_stock_disponible` que l’agrégat Web. L’Android ignore les références non locales et les offres non vérifiées.
- Android : écran Panier Nav3 pour le compte Client vérifié, accessible depuis le catalogue, l’accueil et les achats. Panier séparé par pharmacie et produit, sauvegarde de l’état de navigation par compte, quantités bornées, retrait et sous-total avec prix non confirmé traité explicitement. Trois tests JVM ajoutés. Cette étape ne crée aucune réservation.
- La recette Support précédente manquait d’espace disque au démarrage (4 987,80 Mo disponibles pour 7 372,80 Mo requis). Son AVD passe à 3 072 Mo avec le même profil et les mêmes assertions. Syntaxes TypeScript/YAML vérifiées localement. CI à lire sur ce SHA.
- Contrat de la prochaine tranche vérifié sur Replay en lecture seule : `creer_transactions_client(uuid,jsonb,text,jsonb)`, exécutable par `authenticated` et non par `anon`. Réutiliser ce contrat pour la réservation native, de façon isolée par pharmacie, puis traiter séparément la livraison et le paiement. Aucun déploiement ni écriture Production.

- Projection des offres vérifiée localement avec données synthétiques : stock positif uniquement, quantité bornée à dix, prix absent conservé, champs publics uniquement et résultat fermé en cas d’échec du RPC.
- Verrou de la future commande : la définition de `creer_transactions_client` réellement présente sur Replay refuse le lot mixte réservation/livraison et exige un mode de paiement nul pour une livraison. `src/app/commande/nouvelle/page.tsx` permet actuellement un lot mixte et transmet `a_convenir` pour la livraison. Établir d’abord la correspondance avec les migrations versionnées pour le devis routier. Brancher la réservation distinctement par pharmacie, avec autorisation Client et vérification de majorité côté serveur. Prévoir un identifiant de commande stable et une reprise sûre avant de permettre les nouvelles tentatives. Ne pas présenter la présence d’un panier comme preuve de commande ou d’encaissement.

#### Étape Android 2 — Réservation Patient, qualification du contrat

- Reprise à `253918f`. Le panier de `ed77083c` compile, ses tests JVM passent et l’instrumentation générale Android est passée (quatre tests sur API 35). [Android 48581354999](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48581354999) : quota GitHub atteint à la publication des artefacts. [Qualité 48581354934](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48581354934) : 3/3.
- [Support 48581355198](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48581355198) : même échec de création du disque malgré le réglage de 3 072 Mo. Correction préparée : contrôle préalable du volume, sélection d’un volume suffisant pour l’AVD et récupération ciblée d’espace sur le runner si nécessaire.
- Réservation au comptoir par pharmacie : le serveur vérifie le compte Client actif et majeur, conserve la clé de reprise par compte et délègue au moteur de stock existant. Vérifications PostgreSQL local sur fixtures synthétiques réussies : droits, majorité, isolation, reprise, ordre des articles, conflit de contenu et retour arrière sur refus de stock. DDL compilé sur le vrai schéma Replay dans une transaction annulée, exécution accordée à `authenticated` et refusée à `anon`. Aucune donnée métier modifiée lors de ces contrôles.

- [`25e4389`](https://github.com/audreymendomo23-netizen/NAXA/commit/25e4389992d254f90796da09be12c051743ce26a) sur `main` : confirmation Android par pharmacie depuis le panier existant, référence affichée au succès et seule la pharmacie confirmée retirée du panier. En cas de réponse inconnue, l’écran retient l’identifiant de la demande et les quantités dans l’état sauvegardé du panier. La reprise ne crée pas un second hold pour le même identifiant. Le paiement reste à convenir avec la pharmacie.
- Migration PostgreSQL `20261210210023_naxa_native_patient_reservation_once.sql` appliquée uniquement à Replay `pwfftcsjyeibxxqhwysw` et version du dépôt alignée sur l’historique Replay. Vérification de catalogue après application : empreinte `402e3ccf3aca71cb104c99819a24ce4d`, exécution par `authenticated`, refus `anon`, lecture directe du registre refusée à `authenticated`. Aucun test ne crée de réservation réelle à ce stade.
- À vérifier sur ce SHA : CI, démarrage de l’émulateur Support et recette de réservation avec un compte de test et un stock dédié. Le résultat local couvre le contrat PostgreSQL sur fixtures synthétiques et le DDL sur Replay. La reprise après restauration de la tâche Android utilise l’état sauvegardé ; la reprise après suppression des données de l’application reste à qualifier. Livraison, devis et paiement hors de cette tranche. Aucun déploiement ni écriture Production.

- Qualification métier SQL Replay réussie après migration : profil Patient de test et produit de la pharmacie technique du harnais B2, création via le nouveau RPC, reprise avec le même identifiant, même référence et ligne de reprise unique. Transaction annulée. Post-contrôle en lecture seule : demande technique absente et pharmacie de test de nouveau masquée. Cette preuve couvre le moteur sur Replay, distinctement de l’écran Android rendu sur émulateur.
- Campagnes de ce candidat : [Android 48646492754](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48646492754), [Support API 35 48646492579](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48646492579), [Qualité 48646492587](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48646492587).

- [Qualité 48646492587](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48646492587) sur `25e4389` : 3/3, 701 tests réussis et build Next.js. [Android 48646492754](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48646492754) : tests JVM, assemblage APK et quatre tests d’instrumentation Android API 35 réussis. Les deux publications GitHub d’APK et la publication des rapports restent bloquées par le quota d’artefacts. Ces tests d’instrumentation généraux n’exécutent pas l’écran de réservation Patient.
- [Support 48646492579](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48646492579) : l’AVD démarre sur le volume corrigé. Le premier blocage applicatif est désormais le portail Web qui présente la confirmation de majorité, avant le formulaire Agent. Sur [`e53b58b`](https://github.com/audreymendomo23-netizen/NAXA/commit/e53b58bd6461d8911a9027f5cec242e3ce2250a8), le harnais effectue cette confirmation publique quand elle est affichée, puis garde la connexion réelle et les assertions Support. Syntaxe CJS contrôlée. [Support relancé 48648200432](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48648200432), [qualité 48648200479](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48648200479).

- **Point exact de reprise suivant : livraison et devis Android.** Catalogue PostgreSQL vérifié en lecture seule sur les projets Production et Replay : table `naxa_delivery_quotes` et trigger actif `naxa_apply_server_delivery_quote` tous deux présents. L’absence du champ `delivery_quote_id` dans le corps de `creer_transactions_client` ne signifie donc pas l’absence de consommation du devis : le trigger le choisit côté serveur à partir du client, de la pharmacie et des coordonnées. Les deux schémas imposent une transaction séparée et un moyen de paiement nul à la création d’une demande de livraison. Le point Web à corriger reste `src/app/commande/nouvelle/page.tsx`. Le point Android à construire reste le devis authentifié et la demande de livraison, sans réécrire réservation, panier ni calcul routier.

### 10/12/2026 — Stockage GitHub Actions et reprise Livraison

- Inventaire NAXA : 34 artefacts actifs, 72 014 107 octets au total. Les rapports de qualification, archives de sécurité et sauvegardes indépendantes par date restent conservés. Une archive chiffrée a été repérée comme tentative remplacée : tentative 2 de la sauvegarde `43403755292`, remplacée dans cette même exécution par la tentative 3 réussie avec son manifeste et son artefact. Candidat de nettoyage `14033804354` (2 262 590 octets). Artefact conservé `14034309532`.
- Le quota est signalé par GitHub à l’enregistrement des artefacts, et non à la compilation. L’inventaire du dépôt seul n’indique ni l’espace restant ni les autres dépôts éventuellement imputés au même compte. Vérifier la suppression à l’API et la prochaine publication d’un APK avant de déclarer le quota levé.
- Suite métier : raccordement du devis authentifié Android au moteur Web existant, avec séparation explicite réservation/livraison et paiement différé après acceptation de la pharmacie.

- Nettoyage exécuté [48649766816](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48649766816). Inventaire vérifié après exécution : 33 artefacts, 69 751 517 octets, soit 2 262 590 octets libérés. Tentative 2 absente et tentative 3 toujours présente. Aucune autre archive n’a été supprimée. Le workflow ponctuel a été retiré de `main` après succès.
- Le quota consommé à l’échelle du compte n’est pas mesurable avec cet inventaire. La libération constatée ne prouve pas que le prochain APK pourra être publié.

### 10/12/2026 — Qualification du stockage interne Android indépendant du quota Actions

- Diagnostic réel [48657005535](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657005535) : 33 artefacts actifs, 69 751 517 octets, majorité de sauvegardes chiffrées datées. Même un fichier de quelques octets est refusé par le quota Actions. La suppression antérieure de 2 262 590 octets ne suffit pas. Le quota est lié au compte et au cycle de facturation ; aucune augmentation de budget ni suppression supplémentaire autorisée par cette passe. Toutes les sauvegardes et preuves antérieures sont conservées.
- Alternative de livraison strictement interne des binaires Android : `.github/scripts/naxa-private-build-storage.sh` vérifie dépôt NAXA exact et privé, main, événement push/dispatch, brouillon lié au SHA/run, type de fichier autorisé, taille et SHA-256 distant (relecture binaire si nécessaire). Aucun publish de release, aucune clé de production, aucun export DB ni distribution commerciale. Le test [48657342995](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657342995) est **PASS** : fichier inoffensif de 26 octets, empreinte SHA-256 vérifiée ; le brouillon de test a été supprimé. Ce résultat prouve le chemin de stockage alternatif, pas un quota Actions rétabli.
- Raccordements : [8f8a351b](https://github.com/audreymendomo23-netizen/NAXA/commit/8f8a351b3f3ec54402c43562b5db3ec8db81ce2d) pour APK principal, trois variantes compagnon, rapports d'émulateur ; [c425bae1](https://github.com/audreymendomo23-netizen/NAXA/commit/c425bae19a6b02a0d52779a9790ae3a2ab83f239) pour rapports Support. [d5344b7d](https://github.com/audreymendomo23-netizen/NAXA/commit/d5344b7d467633e017b4e2aedb0400bd131bb2b0) et [465d2286](https://github.com/audreymendomo23-netizen/NAXA/commit/465d22864275bcafc7304db769eac48ef54fe362) : CI PR en lecture seule sans upload, droit contents:write réservé aux campagnes main de livraison interne, checkout sans persistance du jeton. Les archives restent des brouillons privés non publics, identifiés par run/tentative/poste ; ne pas les publier. Prévoir une politique de conservation distincte, sans supprimer de preuves uniques.
- Campagnes : [Android 48657527360](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657527360), [Support 48657579025](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657579025), [qualité 48657579124](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657579124), [scan 48657527368](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657527368). Au contrôle, builds et Support en cours ; syntaxe Actions et PostgreSQL 17 verts. Ne déclarer la livraison des vrais APK verte qu'après marqueurs NAXA_PRIVATE_ASSET_VERIFIED et états terminaux. Le workflow temporaire de diagnostic a été retiré. La CI de sauvegarde et le quota Actions du compte restent distincts : vérifier Billing/Usage du propriétaire et, si nécessaire, définir un budget avec accord explicite ou une destination de sauvegarde indépendante chiffrée qualifiée avant toute modification. Aucun déploiement, aucune mutation Supabase, aucune autre application modifiée.

### Reprise du 11 décembre 2026 — archivage des APK et devis de livraison

- Nettoyage antérieur [48649766816](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48649766816) : 2 262 590 octets libérés grâce à une sauvegarde chiffrée redondante. La copie vérifiée est disponible. Le quota Actions du propriétaire reste à mesurer. Aucune suppression supplémentaire.
- [Android 48657527360](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48657527360) : compilation, tests et assemblage ont passé ; les trois publications ont rencontré un HTTP 403 malgré le succès du test avec un petit fichier. Le script cible désormais la branche par défaut pour la création du brouillon. Le SHA exact du build, le run, la tentative et le SHA-256 des fichiers restent vérifiés. Attendre les marqueurs `NAXA_PRIVATE_ASSET_VERIFIED` et le résultat terminal sur le prochain run avant de confirmer la récupération des APK.
- Android : ajout du devis routier depuis le panier par pharmacie, localisation sur demande, frais émis par le serveur, expiration et affichage des cas d’échec. Réservation native déjà qualifiée conservée. Un devis ne déclenche aucune commande ni aucun paiement.
- Web/PWA : choix unique du mode de réception pour une pharmacie, conformément à `creer_transactions_client`. Pour une livraison, mode de paiement nul à la création et devis renouvelé avant confirmation. La route de devis conserve l’authentification Web et utilise la session Bearer vérifiée pour Android, limitée au compte client actif et vérifié.
- Vérifications locales : syntaxe Bash, analyse syntaxique TypeScript et TSX, six réponses API simulées, dont jeton invalide sans repli cookie, profil non vérifié, coordonnées invalides et compatibilité Web. Compilation Android et publication en CI à confirmer. Aucun appel réel au devis ni aucun déploiement engagé directement.
- Reprise : contrôler compilation et archivage du premier run lié à ce commit. Qualifier le devis en environnement Replay sur émulateur avec une pharmacie et un routage autorisés, puis reprendre la soumission de commande Android avec consommation du devis et contrôle des doublons. Exclure les appareils physiques et la validation pharmacien conformément au mandat.

#### Résultat de la campagne et point d’arrêt reproductible

- Code : [77072d54](https://github.com/audreymendomo23-netizen/NAXA/commit/77072d54e43af44d2edb769a9bf9a33f0abef0a4). Les 17 tests locaux du parcours livraison et tarification passent, ainsi que les six contrôles simulés de la route du devis. Le script d’archivage a aussi passé un test local simulant l’API GitHub : rattachement à main, SHA du build, vérification d’empreinte, interdiction d’un dépôt public, tentative différente et extension non autorisée. La simulation ne vaut pas preuve d’archive réelle.
- [Android 48715182745](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48715182745) : deux tentatives. Les trois jobs échouent avant toute étape visible ; le téléchargement des logs retourne `BlobNotFound`. Les [contrôles généraux 48715182711](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48715182711) échouent également avant de fournir un résultat de test. Aucun verdict Gradle ni nouveau résultat de publication. Cause d’arrêt côté exécution à confirmer dans le compte propriétaire `audreymendomo23-netizen` ; la session web connectée `kenzimayaka-glitch` n’a pas accès à ce run privé. Distinguer minutes/budget/activation Actions et quota Artifact Storage. Ne pas répéter les relances ni effacer de preuves uniques tant que le compte propriétaire n’a pas fourni le motif.
- Supabase Preview : le contrôle est déjà rouge au commit parent `61169c74` et indique toujours la fonction SQL manquante `public.universe_partner_is_public(uuid,text)`. Réconciliation Preview à traiter à part, sans conclure à un défaut nouveau du devis.
- Reprendre par la vérification Billing & Licensing / Usage et des annotations Actions dans le compte propriétaire, ou par un runner Android déjà autorisé et doté du SDK/Gradle compatible. Une fois exécutable, relancer la qualification du candidat `77072d54`, vérifier l’APK et son SHA-256 dans le brouillon privé, puis qualifier le devis Android sur Replay avant de poursuivre la commande native. Aucun nouvel APK archivé, aucune autorisation de dépenses utilisée, aucun déploiement en Production déclenché par l’intervention.

### Reprise Android du 11 décembre — demande de livraison et budget CI

- Le propriétaire a basculé le dépôt en public. L’annotation du [run Android 48715182745](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48715182745), consultée depuis le compte propriétaire, attribue l’arrêt avant démarrage à la facturation ou au plafond de dépenses du compte. Les runners GitHub standard sur dépôt public sont gratuits. Un dépôt public ne convient plus à l’archive de brouillons privés. Les qualifications les plus lourdes sont regroupées et les tests ciblés se font en local en premier, sans lancer de recette alimentée par des secrets Replay dans ce dépôt public.
- Android natif, panier Patient : confirmation du devis par pharmacie, saisie de la ville, du quartier, de l’adresse, du téléphone et du repère facultatif, envoi de la demande, restitution de la référence ou vérification en cas de réponse incertaine. La commande attend la confirmation de l’officine avant le choix du paiement. Une demande en attente protège les lignes de cette pharmacie et peut être vérifiée après restauration du panier. Seuls les identifiants du devis et de la pharmacie sont conservés dans cet état ; ni adresse ni coordonnées GPS.
- Base : migration `20261211050000_naxa_native_patient_delivery_once.sql` versionnée pour Replay. Le RPC réemploie le moteur transactionnel et contrôle l’identité du client, le devis exact et la pharmacie. Les coordonnées viennent du devis serveur. Une reprise retrouve la commande existante ou retire le devis de la circulation avant un nouvel essai. Une modification du devis sélectionné par l’ancien moteur provoque un rollback. La migration n’est pas appliquée sur Production.
- Vérifié en local : 25 tests Web de livraison, tarification et routage, et 13 assertions du RPC dans PostgreSQL embarqué avec un moteur métier simulé. Un test de régression Android couvre la restauration du panier et l’isolation par pharmacie. La compilation complète et le parcours Replay ne sont pas encore validés à ce point de contrôle.
- Reprise exacte : terminer la compilation et les tests unitaires Android avec le SDK 36 et Gradle 8.11.1. Qualifier la migration et le parcours complet sur Replay avant de reprendre l’écran natif de suivi de commande et ses états. Garder les APK internes et les journaux Replay hors des artefacts publics. Appareils physiques et validation pharmacien exclus du mandat.

#### Qualification de la demande et nouvel écran Suivi

- Socle Web/PWA du candidat : TypeScript sans erreur et **701/701** tests du dépôt en local. Les 25 contrôles Livraison sont inclus dans ce total. Aucun runner payant sollicité.
- Replay `naxa-ci-replay-2` vérifié et migration du RPC installée sur ce seul environnement. Recette SQL transactionnelle **PASS** : commande liée au devis exact, même référence au rejeu, un seul hold, impossibilité de soumettre après abandon de la reprise, droits RPC et isolement du suivi entre comptes. Les données de recette ont été annulées par `ROLLBACK`. Recette reproductible dans `supabase/tests/20261211051000_native_patient_delivery_replay.sql`.
- Android natif : nouvel écran « Suivi de commande » avec navigation typée Nav3 depuis le panier après réception de la référence ou depuis « Mes achats et commandes ». Lecture limitée à la commande Client demandée, état de l’officine, état du paiement, chronologie et actualisation manuelle. Les anciennes réservations restent dans l’historique. Le GPS en direct, la confirmation de réception et le choix du paiement dans cet écran restent à raccorder aux parcours existants.
- Pas de livraison publique d’APK ni de déploiement Production. Le test local Gradle utilise le SDK 36 et une configuration de compilation fictive. Séparer le statut de compilation du statut de recette sur émulateur lié à Replay.

#### Clôture des vérifications locales de cette passe

- Candidat [582dad8e](https://github.com/audreymendomo23-netizen/NAXA/commit/582dad8ef99a49c23dc0d2e2d19eee953afc250b). Les fichiers Android compilés et les SQL vérifiés correspondent aux fichiers versionnés. Android **42/42** tests unitaires, dont le test de reprise après restauration. `:app:testDebugUnitTest` et `:app:assembleDebug` terminés en local avec JDK 17, SDK 36 et Gradle 8.11.1. En environnement limité, utiliser un seul worker et le compilateur Kotlin dans le processus Gradle.
- APK debug de compilation, configuration d’exemple : 111 991 536 octets, signature v2 vérifiée, SHA-256 `3f2ac97daa8d76621ed8d3e9a85bad3298ca7087b44af74d187fba4aba176483`. Aucune archive publique. Ce build ne qualifie ni les requêtes Android sur émulateur ni l’accès au prestataire routier.
- Web/PWA : `npm run build` terminé avec 701/701 tests, TypeScript, lint sans erreur avec 237 avertissements, compilation optimisée et service worker généré pour 227 URL. Aucun déploiement.
- Aucun run GitHub Actions déclenché par ce candidat. Prochaine clôture : essai Android sur émulateur raccordé à Replay et à un backend Web local de qualification, puis raccordement du paiement Client après accord officine, du suivi GPS et de la confirmation de réception. L’essai nécessite un environnement d’émulation et une pharmacie de test active pour la livraison sur Replay. La fixture SQL est temporaire et ne laisse pas d’officine active après rollback.

### 11/12/2026 — BULK 02 Patient Android : qualification Replay complémentaire
- Branche `work/naxa-bulk02-patient-20261211`, base main `be64cc21` : préserver les preuves antérieures (701/701 Web, 42/42 Android du candidat antérieur). Les 38 assertions Kotlin ciblées du candidat précédent ne remplacent pas la compilation intégrale.
- Migration `20261211062000_naxa_native_patient_credit_once.sql`, blob `4b8bc2ccd9bf4ec3c7284f2303c40b50ba7abfb5`, appliquée exclusivement à `naxa-ci-replay-2` (succès confirmé). ACL : authentifié exécute RPC, anon refusé, table privée RLS activée et SELECT authentifié refusé. Bucket justificatifs privé, 10 MiB, PDF/JPEG/PNG/WebP.
- [Crédit 9141da62](https://github.com/audreymendomo23-netizen/NAXA/commit/9141da624a0c575eb7e68cb387b99ebdd26888b7) : **9/9 PASS** sur Replay (demande créée, même référence au rejeu/reprise, unicité, stock non débité, contenu modifié refusé, reprise abandonnée, isolation pharmacie et client, ACL). Métadonnée de justificatif simulée en transaction : aucun vrai transfert de fichier Android prouvé.
- [Livraison c9d642ec](https://github.com/audreymendomo23-netizen/NAXA/commit/c9d642ec8b84a84feb3e248339dd0c0cbed5910d) : **11/11 PASS** sur Replay, moteur natif exact devis, refus paiement avant accord, modes MTN/Orange, GPS visible au Client et isolé, réception avant arrivée refusée, rejeu sans doublon, double confirmation, débit stock unique, Caisse espèces rapprochée.
- [Paiement 83a1001d](https://github.com/audreymendomo23-netizen/NAXA/commit/83a1001d3bebc18f2d6d3fb95c3e1659da1f87a5) : **7/7 PASS** sur Replay (intentions Orange/MTN, bénéficiaire et montant figés, rejeu, déclaration manuelle, absence de fausse confirmation, mode verrouillé). Bénéficiaires fictifs et aucun transfert opérateur. Ne pas déclarer l'API HTTP, le rapprochement des deux SMS ni l'UI Android verts sur ces seuls tests SQL.
- Les trois recettes sont versionnées dans `supabase/tests/20261211062500_native_patient_credit_replay.sql`, `20261211063000_native_patient_delivery_completion_replay.sql`, `20261211063500_native_patient_payment_replay.sql`. ROLLBACK vérifié : registre de crédit 0, demande active fixture 0, bénéficiaire synthétique 0, déclaration synthétique récente 0.
- Contre-audit : limite commentaire réception 300 caractères dans le véritable RPC, Android corrigé de 500 à 300 [221cac90](https://github.com/audreymendomo23-netizen/NAXA/commit/221cac90b2dc2e1485bfa040f789f14b6de142ea).
- Compilation isolée [48722634642](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48722634642), candidat `30c548deb942ed1a65df46d0784e5d72e16abb11` : checkout, JDK17, Gradle8.11.1, installation SDK36 réussis ; compilation/test/assemble en cours au contrôle. Aucune clé Replay ni Production, URL example.invalid, permissions read-only, cache désactivé, aucun upload APK. Workflow limité à la branche. Ne pas confondre ce build avec une qualification émulateur connectée à Replay.
- Reste : résultat terminal Gradle ; recette UI réelle sur émulateur avec serveur de qualification sécurisé ; HTTP Bearer et rapprochement SMS/POS complet ; justificatif réellement transféré ; carte intégrée si exigée (actuellement ouverture externe et position actualisée) ; revue puis fusion sans déployer. Appareils physiques et validation pharmacien exclus. Aucun changement Production, aucune dépense payante volontaire, aucun APK public. BULK 02 JAUNE, socle SQL ciblé VERT (27/27 nouveaux contrôles).

#### 11/12/2026 — Résultat terminal compilation BULK 02
- [48722634642 / 149772514193](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48722634642/job/149772514193), SHA `30c548deb942ed1a65df46d0784e5d72e16abb11` : **SUCCESS**, logs `BUILD SUCCESSFUL in 3m 5s`, 44 tâches Gradle exécutées, `:app:testDebugUnitTest` et `:app:assembleDebug` réussis, APK local présent. Aucun upload ni secret, configuration fictive. Le nombre de tests unitaires de ce run n'est pas publié dans les logs ; 44 est le nombre de tâches et non de tests. Les 27 assertions SQL précédentes restent acquises. Ne pas recommencer cette compilation seule sans changement du candidat. Qualification finale : émulateur et contrats HTTP, preuve fichier réelle, rapprochement SMS/POS, carte native et revue/fusion restent distincts.

#### 11/12/2026 — Lancement qualification finale BULK 02
- Candidat laboratoire `7213bea2a38d9e6b6734e48fe243a909b7819cea`, [campagne 48724219705](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48724219705). Deux jobs indépendants : Web (npm ci, tests, TypeScript, lint) et Android (API35, SDK36, tests JVM et classe instrumentée NativePatientBulk02TransportTest).
- Les nouvelles recettes utilisent le vrai transport HTTP Android et un serveur synthétique local au runner, sans accès distant et sans clés Replay/Production. Le fournisseur de jeton injecté uniquement pour la recette conserve le constructeur normal AuthRepository. Le serveur vérifie 21 marqueurs de contrat : Bearer, en-tête anon limité à RPC/Storage, no-store, paiement et déclaration manuelle, suivi GPS, réception avec limite 300 caractères, 401 et accusé faux, envoi des octets du PDF synthétique avec chemin privé et sans upsert, reprise crédit et trois lectures historiques limitées au Client. Code versionné : `0291f96a`, `63b7023d`, `7213bea2`. Aucun résultat vert présumé avant les états terminaux et marqueurs de logs.
- État observé lors de la mise à jour : android-transport=in_progress; web-contracts=in_progress. Aucun artefact publié, aucune donnée ou transaction réelle, aucun secret dans le workflow. Le dépôt étant public, le laboratoire emploie uniquement des valeurs fictives. Cette campagne ne démontre pas les clics UI sur un parcours authentifié Replay, l'upload vers le vrai bucket ni l'exécution HTTP réelle des routes Next avec Supabase, le rapprochement des deux SMS/POS ou une carte native intégrée. Ces réserves et la revue/fusion dans main restent ouvertes. Ne pas déclarer BULK 02 intégralement vert à partir de tests synthétiques.

#### 11/12/2026 — Résultats laboratoire et correction du runner Android
- [Campagne 48724219705](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48724219705) sur `7213bea2` : 1/2 jobs réussis. [Web 149777696384](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48724219705/job/149777696384) : 701/701, 0 échec, 0 ignoré, TypeScript OK, ESLint 0 erreur/237 avertissements. Cette preuve est conservée, sans relancer Web pour une seule modification CI Android.
- [Android 149777695931](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48724219705/job/149777695931) : préparation SDK36, KVM et serveur synthétique réussie ; log `Emulator booted.` ; échec avant instrumentation car l'action lance chaque ligne du script via un shell séparé : `cd android` puis Gradle exécuté à la racine, `Directory ... does not contain a Gradle build.` Aucun des 21 marqueurs HTTP n'a été validé par ce run.
- Correction [b165dba6](https://github.com/audreymendomo23-netizen/NAXA/commit/b165dba67e6b52f0a5b25f064bfd3f75799c7606) : `gradle -p android` et gardes de configuration chaînées dans un seul appel shell, vérification de settings.gradle.kts. Le workflow ne relance que le job android-transport. [Nouvelle campagne 48726291818](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48726291818) effectivement créée et en cours au contrôle. Conserver les 27/27 SQL et la compilation initiale réussie. Aucun secret, aucun upload, aucun déploiement. Attendre la conclusion technique et le marqueur NAXA_BULK02_EMULATOR_WIRE_PASS=21 avant de qualifier le transport synthétique. Les réserves Replay authentifié, fichier vers le vrai bucket, rapprochement des deux SMS/POS, carte intégrée et fusion restent ouvertes.

#### 11/12/2026 — Six réserves résiduelles BULK 02 : passe de clôture
- [48726291818 / 149784472220](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48726291818/job/149784472220) : terminal SUCCESS, 3 tests instrumentés sur API35, BUILD SUCCESSFUL in 4m 21s, marqueur log `NAXA_BULK02_EMULATOR_WIRE_PASS=21`. Le serveur laboratoire est synthétique ; preuve transport et non une recette Android Replay authentifiée. Préserver 701/701 Web, 38/38 Kotlin ciblé et 27/27 SQL précédents.
- [4233bc70](https://github.com/audreymendomo23-netizen/NAXA/commit/4233bc708edc147f276875fb84cc1cddebdd09c6), `supabase/tests/20261211064000_native_patient_dual_sms_replay.sql` : **7/7 PASS** sur Replay, preuves SMS synthétiques normalisées insérées via fixture SQL, attente SMS marchand, concordance, montant 2500, reçu unique et stable au rejeu, POS toujours requis, notifications deux côtés. ROLLBACK vérifié : 0 appareils/bénéficiaires/reçus synthétiques résiduels ; les séquences PostgreSQL peuvent avancer malgré rollback. Aucun SMS opérateur ni paiement réel. Parsing/capture réelle des deux SMS et chaîne HTTP/POS complète restent à qualifier.
- [84c9af9b](https://github.com/audreymendomo23-netizen/NAXA/commit/84c9af9bd64cde02c4979cf1ecc9fd86ddf71349), `supabase/tests/20261211064500_native_patient_credit_storage_rls.sql` : **4/4 PASS** en rôle authenticated, insertion et lecture de sa propre métadonnée, refus insertion/lecture hors compte. Direct DELETE protégé par storage.protect_delete ; aucun contournement, recette corrigée et rollback. Ne pas assimiler ces métadonnées à des fichiers physiques. L'environnement courant ne résout pas l'hôte Replay et ne dispose pas de Gradle/adb ; aucun transfert réel ni login Android Replay exécuté. Ne pas exposer les secrets de Replay dans un workflow public. Il faut un runner de confiance avec accès réseau et sessions de test isolées.
- Partage volontaire SMS payeur [f5ec331c](https://github.com/audreymendomo23-netizen/NAXA/commit/f5ec331c1db87ca08b74d9ef8b5657fd2c5c1a93) via API existante, sans capture silencieuse ni persistance du SMS. Carte intégrée [12a944d7](https://github.com/audreymendomo23-netizen/NAXA/commit/12a944d7ce0a650c1c586c5adcf7c079d7e13f8c) : réutilise l'embed OpenStreetMap Web dans WebView Android avec opt-in explicite, HTTPS, pas de bridge JS natif, accès fichier/contenu désactivés, blocage navigation principale hors embed. Ce n'est pas un moteur de cartographie natif hors ligne. Rendu réel et interaction à qualifier ; tests URL/transport seulement.
- [48730014806](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48730014806), SHA `91b19027d6bca53e607cac5b2765abecfd588e8c`, en cours au contrôle : compilation, tests JVM, instrumentation 4 tests incluant SMS et URL carte, 22 marqueurs HTTP requis. Pas de relance Web redondante car seuls fichiers Android/laboratoire/SQL/tests/docs modifiés. Ne pas présumer résultat terminal.
- Comparaison main vs candidat : ahead 42, behind 0, 22 fichiers à l'instant du contrôle (avant cet ajout docs), main `be64cc21`. Préparation fusion sans mutation main ; aucun PR lancé puisque workflows existants PR peuvent utiliser Replay et le dépôt reste public. Fusion suspendue jusqu'à preuve des réserves intégration et validation du nouveau candidat ; pas de déploiement. Statut BULK02 JAUNE. SQL cumul ciblé 38/38 (27+11), aucun achat de capacité, aucun APK publié.

#### 11/12/2026 — BULK 02 : succès Android et chaîne électronique jusqu'à livraison/Caisse
- [48730014806 / 149796789612](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48730014806/job/149796789612), candidat `91b19027` : terminal SUCCESS, 4/4 tests instrumentés API35, BUILD SUCCESSFUL in 3m 12s, marqueur `NAXA_BULK02_EMULATOR_WIRE_PASS=22`. Transport SMS volontaire et garde URL carte prouvés au laboratoire. Ne pas assimiler à des clics UI authentifiés ni au rendu des tuiles OSM.
- Contre-recette : préparation électronique avant POS rejetée conformément au contrat. Encaissement MTN échouait réellement avec contrainte `reservations_paiement_mode_check` : le trigger de snapshot convertissait le canal POS en `mtn_momo` non autorisé dans reservations. [4627625a](https://github.com/audreymendomo23-netizen/NAXA/commit/4627625a52ccc1ac8b3acf2545b57efcc3bca953), migration `20261211065500_fix_delivery_receipt_payment_mode.sql` appliquée sur Replay seulement : `mtn_momo -> mtn_marchand`, espèces commande -> `especes_livraison`, espèces retrait et autres canaux historiques préservés. Aucune modification de contrainte ni bypass. Aucun changement Production.
- [14e5c62d](https://github.com/audreymendomo23-netizen/NAXA/commit/14e5c62d050842c8e2091daeadf3fa79a177bd4c) MTN **9/9**, [0c677901](https://github.com/audreymendomo23-netizen/NAXA/commit/0c67790195eaac6bef24ac7a78d2be7a8904c496) Orange **9/9** : refus préparation avant POS, vente électronique, lien financier, journal exact, canal préservé, double encaissement refusé, stock unique, livraison payée, écart caisse nul. Recettes exécutées sur Replay avec SMS normalisés synthétiques, rollback. [3c8c49b4](https://github.com/audreymendomo23-netizen/NAXA/commit/3c8c49b498803618834dd238c02c876ba60f366d) non-régression espèces **12/12**, dont mode livraison conservé (11 assertions reprises et une nouvelle). Total historique de contrôles SQL ciblés distincts 57 = 38 précédents +18 électroniques +1 espèces. Ne pas additionner les 11 revalidations aux 57.
- Non-régression transverse du trigger sur Replay : `20261115140000_reservation_receipt_snapshot_split_payments.sql` PASS ; `20261115130000_assurance_marketplace_pos_ticket_reimbursement_runtime.sql` PASS réel, brut 10000, assureur 5500, client 4500, reçu 5000, rendu 500, remboursements 2000+3500, 4 écritures comptables, créance soldée, fixtures rollbackées. Vérification post-recettes électroniques : 0 appareils, 0 bénéficiaires, 0 reçus synthétiques résiduels, 0 session de caisse fixture ouverte. Les séquences peuvent avancer malgré rollback.
- Accès réseau depuis environnement local contrôlé de nouveau : curl hôte Replay échoue DNS, Gradle/adb indisponibles. Connecteur SQL accessible, mais ne fournit pas de client Storage ni de session Android réelle. Conserver le dépôt public sans y introduire de secrets ; aucun identifiant de test ni token réel dans les workflows publics. Reste à prouver : véritable session Android et parcours HTTP Next/Storage Replay, envoi fichier réel, réception/parsing des SMS (les SMS normalisés sont des fixtures), rendu/interaction de carte intégrée, intégration main et migration Production distincte. Aucun achat de capacité volontaire, aucun transfert d'argent réel. BULK 02 JAUNE : backend ciblé et laboratoire VERT, intégration réelle non certifiée. Ne pas rejouer les recettes vertes sans modification pertinente.


#### 11/12/2026 — BULK 02 : industrialisation Replay réelle et cartographie
- [48732324796](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48732324796), workflow `.github/workflows/naxa-bulk02-replay-integration.yml` : réseau **SUCCESS**, [preuve 149804394291](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48732324796/job/149804394291) `REPLAY_DNS_TLS_HTTP_PASS=401`. DNS, TLS et passerelle Auth réellement joignables depuis runner GitHub ; 401 attendu sans clé. Ne pas assimiler à login réussi. Aucun secret utilisé dans ce job.
- Carte : [test 78b753a0](https://github.com/audreymendomo23-netizen/NAXA/commit/78b753a0bdde7f808805c9164586fa3c32ac40da), instrumentation du composant réel, absence WebView avant consentement, clic d'affichage, image de tuile OSM et marqueur chargés sur coordonnées fictives, clic masquer. Job [149804393839](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48732324796/job/149804393839) EN COURS lors du contrôle. Ne pas présumer succès du rendu.
- Storage : réutilisation du harnais existant, [5ba016de](https://github.com/audreymendomo23-netizen/NAXA/commit/5ba016de04e92a1502d3f93feb2b1b7262ec2715) mode CREDIT_ONLY, 9 vérifications binaires et isolation, suppression et nettoyage des comptes. Android : [f759ce5d](https://github.com/audreymendomo23-netizen/NAXA/commit/f759ce5dabd15669a790903c695b9ef4d0fc20c3) authentification réelle, profil Patient, session Keystore/reprise, contrôles HTTP Next session/pay/confirmation/share (rejets de commandes inexistantes et jetons invalides), déconnexion. [5a7d8981](https://github.com/audreymendomo23-netizen/NAXA/commit/5a7d8981a840ab590484ba559a9772b6811cc227) : création du profil de recette par déclencheur normal Auth, pas de modification directe des profils. [b9075187](https://github.com/audreymendomo23-netizen/NAXA/commit/b90751878d191d10a028dda6403c76027cdacb30) : fichier éphémère privé via stdin ADB, pas d'identifiants en argument ou dans les logs. Ces deux derniers correctifs ne sont pas présents dans le run initial 48732324796 et nécessitent qualification au prochain lancement protégé.
- Job replay-protected [149804396048](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48732324796/job/149804396048) **SKIPPED** : opt-in variable dépôt `NAXA_REPLAY_QUALIFICATION_ENABLED=true` absent/non activé. Ne jamais contourner ce garde. Connecteur GitHub actuel sans outils d'écriture des environments/secrets. Propriétaire doit configurer l'environnement `naxa-replay-qualification` avec branche autorisée exclusivement `work/naxa-bulk02-patient-20261211`, approbation/restriction appropriée, secrets environnement `NAXA_REPLAY_ANON_KEY`, `NAXA_REPLAY_ADMIN_KEY` exclusivement Replay (jamais Production), puis variable de dépôt. Ne pas transmettre de clé dans conversation, fichiers publics ou arguments de test. Relancer depuis le dernier SHA, pas le run historique. Le job utilise Next local, runner GitHub et comptes synthétiques temporaires, pas de déploiement.
- SMS : preuves antérieures 57 contrôles SQL ciblés, 22 wire, 4 instrumentés et suite Web 701/701 conservées. Journaux Web incluent tests de gating SMS, parsing MTN marchand et consentement/capture du compagnon. Capture radio/partage réel + preuve de rapprochement HTTP positif de bout en bout restent non certifiés. La nouvelle recette HTTP Replay couvre accès et refus, pas encore scénario positif commande réelle. Fusion main préparée (53 commits d'avance, 0 retard, 30 fichiers lors de la comparaison avant derniers correctifs) mais suspendue jusqu'à clôture des exigences et revue, aucun PR ni mutation main. Aucun secret exposé, aucune donnée de production ni dépense volontaire. BULK02 JAUNE.

#### 11/12/2026 — Mandat propriétaire : exécuter sur le dépôt public avec secrets Replay existants
- Première campagne [48732324796](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48732324796) : réseau PASS (401 attendu), job protégé SKIPPED, [cartographie 149804393839](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48732324796/job/149804393839) FAIL : 1 test exécuté, assertion `OSM real tile and marker not rendered`. Consentement atteint mais rendu tuile/marqueur non prouvé. Cause réseau/DOM/WebView à diagnostiquer, pas de vert présumé.
- Mandat explicite du propriétaire : conserver dépôt public, comptes de test, lancer qualification réelle sans nouvel environnement. [Correctif CI d629b961](https://github.com/audreymendomo23-netizen/NAXA/commit/d629b9612d63ceba057e19f3d14bd5a5bb8a55f2) réutilise exclusivement les références de secrets déjà présentes dans les workflows NAXA historiques (`NAXA_STORAGE_E2E_URL`, `NAXA_STORAGE_E2E_ANON_KEY`, `NAXA_STORAGE_E2E_ADMIN_KEY`). Aucun secret lu, imprimé ni commité. URL Replay contrôlée strictement, sans fallback Production, jobs sur push branche de travail uniquement, permissions contents:read, pas d'artefact publié. Remplacement du job protégé par deux jobs indépendants : Android Auth/Next local avec compte éphémère et Storage binaire credit-only. Cartographie relancée sur même candidat, aucune correction de rendu certifiée. Nouvelle campagne [48734076166](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48734076166). État au contrôle : network=completed (success); replay-storage=completed (success); replay-authenticated=in_progress; map-render=in_progress. Les secrets existants sont référencés, disponibilité effective/validité à prouver par résultat des jobs. Ancien garde d'environnement remplacé sur autorisation explicite, pas de nouvelle configuration manuelle préalable.
- Préserver preuves Web 701/701, SQL ciblé 57/57, Kotlin 38/38 et laboratoire Android 22/22 +4 instrumentés. Reste : résultats terminaux, validation parcours HTTP positif de commande et capture/parsing des deux SMS, revue puis fusion main ; si échec cartographique récurrent, diagnostic ciblé au lieu de répétition aveugle. Aucune modification Production, aucune dépense volontaire. BULK02 JAUNE.

- Résultat terminal Storage [48734076166 / 149810111890](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48734076166/job/149810111890) **SUCCESS**, log `Storage E2E Replay : 9 PASS, 0 SKIP.` : vrai upload PDF propriétaire, téléchargement et comparaison binaire, refus lecture et écriture inter-utilisateurs, refus lecture anonyme, URL signée consommable propriétaire, refus signature inter-utilisateur, rejet MIME, suppression propriétaire. Nettoyage terminal PASS (objet, deux sessions révoquées, deux comptes supprimés). Réserve transfert physique du bucket VERT pour ce harnais HTTP (pas encore parcours UI Android de choix fichier et upload vers Replay). Les secrets historiques sont donc utilisables pour Storage Replay. Aucun besoin d'un nouvel environnement GitHub pour ce job. Ne pas relancer ce périmètre sans changement.

#### 11/12/2026 — BULK correctif après campagne Replay publique
- [48734076166](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48734076166) terminal 2/4 jobs : DNS et Storage 9/9 SUCCESS, [Android 149810111929](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48734076166/job/149810111929) FAIL après authentification réelle, reprise de session et GET vérifiés (ordre des assertions), erreur POST share HTTP401 au lieu de 409 sur commande inexistante. Compilation BUILD SUCCESSFUL, compte éphémère supprimé. [Carte 149810112093](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48734076166/job/149810112093) FAIL récurrent : marqueur et tuile non détectés. Ne pas refaire Storage/DNS.
- [9cbf82bb](https://github.com/audreymendomo23-netizen/NAXA/commit/9cbf82bb01f4955c8577b27697f08ddf09b985ef) POST share : réutilisation authenticateSupabaseBearer (client Auth public vérifié), contrôle rôle actif/majeur et propriété RLS avant usage admin uniquement pour mutation et lecture du résultat. L'ancien supabaseAdmin().auth.getUser(token) est incompatible avec le fetch qui supprime Authorization pour sb_secret_* ; hypothèse de cause cohérente avec GET réussis, confirmation par recette réelle requise. Aucun assouplissement d'autorisation ni fallback cookie. 503 séparé de refus d'accès.
- [215f7308](https://github.com/audreymendomo23-netizen/NAXA/commit/215f7308060a05d12c1dd38c8554624c03d5fb68) carte : viewport, chargement, état erreur et retry, diagnostic HTTP/réseau sans URL/coordonnées. [012e904f](https://github.com/audreymendomo23-netizen/NAXA/commit/012e904f532e57d7ec86f970b1f5ead3548d64f3) instrumentation garde assertion réelle tuile + marqueur et ajoute diagnostic DOM (host, ready, leaflet, conteneur, marqueurs et compte tuiles). Cause initiale non déterminée, pas de preuve de correction du rendu avant résultat.
- [f0b2e05d](https://github.com/audreymendomo23-netizen/NAXA/commit/f0b2e05d2cde20d461c86c9404420f9b1f41cfcc) fixture HTTP : compte Patient jetable, pharmacie non commerciale invisible vérifiée par nom et UUID, absence de bénéficiaire préexistant exigée, commande synthétique sans débit de stock, bénéficiaire synthétique code 000000 (aucun appel opérateur), nettoyage avec IDs exacts des records, intentions, commande, destination et compte. Pas de manipulation des comptes existants ni production. [f001d400](https://github.com/audreymendomo23-netizen/NAXA/commit/f001d400a0fdbf5d49c8a78bd4b9001e309c62e1) test Android réel positif : confirmation initiale, paiement 2500 et intention idempotente, SMS de débit synthétique brut parsé par Next, attente SMS marchand, référence, refus nouveau paiement, déconnexion. Ne prétend pas réception radio ou capture SMS marchand réelle. Contrôle post-campagne requis : zéro résidu de fixture, vérifier nettoyage et éventuels journaux audit conservés.
- [9e21c778](https://github.com/audreymendomo23-netizen/NAXA/commit/9e21c7780ea187bf645e3b651ddb0772b611436d) déclenche [48736748182](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48736748182) avec trois jobs : Web quality (route modifiée), Auth Android/Next positif, rendu carte réel. État au contrôle : replay-authenticated=in_progress; map-render=in_progress; web-contracts=in_progress. Conserver les preuves 9/9 Storage réel, 57/57 SQL, 22/22 wire, 4 tests instrumentés et 701 Web antérieurs. Fusion suspendue à qualification, capture marchand et preuve réelle restant ouvertes. Dépôt public, secrets Replay historiques masqués, pas de publication d'APK ni modification Production. BULK02 JAUNE.

#### 11/12/2026 — Correctif ciblé référence SMS et cartographie native
- Campagne [48736748182](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48736748182) terminal 1/3 : [Web 149818958086](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48736748182/job/149818958086) SUCCESS, 701/701, TypeScript PASS, ESLint 0 erreurs/237 avertissements. [Android 149818957705](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48736748182/job/149818957705) compilation et Auth OK, ancien HTTP401 corrigé, intention et partage SMS atteints, échec ciblé comparaison référence BULK02/bulk02 ; nettoyage commande/destination/Patient confirmé dans logs. Les assertions suivantes (état attente SMS marchand, nouveau paiement refusé et déconnexion) ne sont pas encore prouvées par ce run. [Carte 149818958040](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48736748182/job/149818958040) DOM host www.openstreetmap.org, ready complete, map true, leaflet false, marker/tiles/loaded 0. Cause distante précise non établie, dépendance WebView/Leaflet supprimée plutôt que répéter le même test.
- [f1a69499](https://github.com/audreymendomo23-netizen/NAXA/commit/f1a694994c45bebdcf501661961c4503ff07c542) assertion référence insensible à casse Locale.ROOT, garde chiffres et séparateurs exacts. Aucun changement du moteur financier pour contourner la recette.
- [52c1c495](https://github.com/audreymendomo23-netizen/NAXA/commit/52c1c495a825272e54f6a783144e953ee29ac44b) et [d2fe2cba](https://github.com/audreymendomo23-netizen/NAXA/commit/d2fe2cba91bbec78cbcbbae30dde4106c80c0cf3) remplacement carte WebView par Canvas Compose natif centré sur GPS, projection Web Mercator, tuiles HTTPS visibles uniquement, zoom 14–18, marqueur position centrale, cache HTTP OkHttp 24 Mio, User-Agent NAXA identifié, attribution cliquable, consentement préalable, aucune requête avant consentement, limites taille PNG et contrôle dimensions, retry et état indisponible, pas de clé ni de préchargement. Pas de nouveau SDK. Politique OSM https://operations.osmfoundation.org/policies/tiles/ ; fournisseur public sans SLA, volume production à évaluer. Pas de pan libre dans ce composant centré sur livreur ; bouton carte externe existant conservé. Rendu réseau et conformité en exécution restent à qualifier.
- [b23c5f8f](https://github.com/audreymendomo23-netizen/NAXA/commit/b23c5f8ff2a9bdca27a9d48720d065b0f2cad3eb) recette interactive réelle : consentement, décodage de toutes tuiles visibles, pixel rouge marqueur sur capture locale (non publiée), zoom 16→17, masquage, géométrie et antimeridien. [7764f057](https://github.com/audreymendomo23-netizen/NAXA/commit/7764f0572167f9fb557ac703eb59d3a6119b1155) relance exclusivement les deux jobs Android : [48741891194](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48741891194). État au contrôle : replay-authenticated=in_progress; map-render=in_progress. Web, SQL, Storage, DNS précédents conservés, aucun nouveau test Web car aucun code Web modifié. Reste résultat terminal, SMS marchand/capture réelle, revue fusion et contrôles prod distincts. Aucune modification de production, aucune publication APK, dépôt public conservé. BULK02 JAUNE.

#### 11/12/2026 — Qualification SMS et contre-audit contradictoire avant fusion
- [48741891194](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48741891194) terminal SUCCESS 2/2 : [Android 149835880973](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48741891194/job/149835880973) OK (1 test), BUILD SUCCESSFUL, parcours complet Auth, intention, SMS de débit synthétique transmis et parsé, référence, état attente SMS marchand, nouveau paiement bloqué, déconnexion, commande/destination/Patient supprimés ; [carte 149835881646](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48741891194/job/149835881646) 2/2 tests instrumentés, 0 skip, 0 fail (vraies tuiles, pixel marqueur, zoom, masquage, géométrie). Web 701/701 précédent, Storage 9/9 précédent, transport 22/22 précédent, SQL 57 contrôles distincts acquis.
- Contre-audit effectif sur Replay : réexécution SQL MTN et Orange POS 9/9 chacun, rollback ; ne pas compter comme nouveaux contrôles. Nouveau test [8f741c7f](https://github.com/audreymendomo23-netizen/NAXA/commit/8f741c7f09e4a8a4f1d84c7c6b101bd7333f54c7) exécuté avant commit avec résultat 8/8 : wrong_amount_denied, wrong_channel_denied, wrong_destination_denied, reused_hash_denied, stale_timestamp_denied, arrival_trigger_matched, unique_receipt, pos_still_required. Les 5 négatifs et vérification automatique trigger sont 6 nouvelles preuves distinctes, les 2 derniers revalidations ; 63 distinctes si ajout au registre précédent. Subtransactions et ROLLBACK, séquences susceptibles d'avancer. Aucun SMS radio réel ni débit opérateur, seulement données structurées synthétiques sur moteur réel. Postcheck exact : residual_devices=0, residual_destinations=0, residual_receipts=0, open_fixture_sessions=0, ephemeral_patients=0.
- Découverte : les trois routes professionnelles android-device, sms-consent, android-sms employaient supabaseAdmin().auth.getUser(token), même défaut possible que POST share avec clé sb_secret_* qui retire Authorization. Corrections [3126d717](https://github.com/audreymendomo23-netizen/NAXA/commit/3126d7172a80c4ce62ccf4d6c5cc7e80b8477e10), [1c64f0d3](https://github.com/audreymendomo23-netizen/NAXA/commit/1c64f0d37e776d29eb2ed6be43a1d9a62b101828), [1033a0a2](https://github.com/audreymendomo23-netizen/NAXA/commit/1033a0a21ea38ca9dae29ef8a04d9247cc96b4ce) : authentification partagée côté public, permissions originales conservées, service privilégié après Auth. Test [4ba16457](https://github.com/audreymendomo23-netizen/NAXA/commit/4ba16457f0a7b0940e2a4f0a16e8a986439b0985) ajoute 10 refus HTTP réels : 3 routes x sans token, invalide, Patient non habilité, + expéditeur hors liste. [eec96301](https://github.com/audreymendomo23-netizen/NAXA/commit/eec96301c5e6dca0336fcaaa2dc02386052a7e16) déclenche [48761230925](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48761230925), Android Replay et Web quality. Au contrôle : web-contracts=in_progress; replay-authenticated=in_progress. Ne pas présumer PASS ni requalifier carte/Storage inutilement.
- **P0 bloquant lecture SMS marchande de bout en bout** : SQL lecture seule Replay montre 0 profil role=pharmacie, aucun rôle actif code pharmacie ; comptes Stock/Caisse ont base role client avec rôle actif gestionnaire_stock/caisse. Les trois routes existantes exigent profile.role=pharmacie pour capture pharmacie. Ne pas attribuer de droits supplémentaires aux personnels sans décision métier : prévoir lecteur professionnel explicitement habilité via parcours d'enrôlement normal, compatibilité résolution rôle actif, tester consentement, capture SMS sur terminal, HTTP positif, rapprochement et révocation. Les preuves SQL utilisent fixture normalisée et ne certifient pas ce parcours. Le SMS réellement envoyé par opérateur requiert terminal/numéro opérateur de test et opération autorisée distincte.
- **P0 bloquant fusion/déploiement** : comparaison initiale branche/main 72 commits en avance, 0 retard, 31 fichiers avant correctifs de cette passe. Lecture seule du projet production confirme absence de la RPC naxa_patient_credit_once et absence du correctif mtn_marchand du trigger naxa_reservation_receipt_snapshot ; les migrations 20261211062000 et 20261211065500 doivent être alignées avec historique Replay, qualifiées et ordonnancées avant livraison couplée code/DB. Aucune mutation production réalisée. Ne pas fusionner automatiquement un candidat dont les nouveaux parcours risquent d'être incompatibles avec backend production. Qualification professionnelle positive non prouvée et nouvelle CI non terminée. BULK02 JAUNE, fusion suspendue par contre-audit. Dépôt public maintenu, secrets jamais exposés, pas d'achat ni publication APK.

#### 11/12/2026 — Traitement simultané des trois P0 avant fusion PR 117
- Campagne précédente [48761230925](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48761230925) contrôlée terminale 2/2 SUCCESS (Web 149901392177, Android 149901392788). Ce candidat confirme refus HTTP des routes professionnelles par Patient et parcours débiteur, pas le parcours marchand positif du nouveau candidat.
- **P0 reçu électronique** : sur production eouwtuusnsuxaejsxknf, lecture préalable du déclencheur existant et présence des colonnes ventes/vente_paiements/reservations exigées, aucune vente payée de réservation dans le périmètre de la requête de vérification ; migration canonique du dépôt `20261211065500_fix_delivery_receipt_payment_mode.sql` appliquée via Supabase avec succès sous nom `fix_delivery_receipt_payment_mode_20261211065500`, version réelle **20261211101742** (ne pas réappliquer aveuglément). Post-contrôle SQL : mtn_fixed=true, cash_delivery_fixed=true, split_payment_guard=true, enabled_trigger=1. Structure production VERT ; pas de transaction POS réelle production, preuves SQL MTN/Orange et assurance restent Replay. Le reste des migrations de production n'a pas été touché.
- **P0 lecteur SMS professionnel** : choix d'architecture explicite : permettre au rôle Caisse déjà affecté et sélectionné dans la pharmacie active de s'enrôler comme lecteur, en conservant le compte historique pharmacie ; pas de création d'un rôle global, pas de privilège Caisse donné aux autres rôles. Consentement explicite renouvelé lors de l'enrôlement/rotation du jeton, contrôle du rôle courant via RPC `naxa_business_function`, affectation active/non expirée et pharmacie active/non archivée, comparaison au workspace et jeton propre à l'appareil. Commits [8685558a](https://github.com/audreymendomo23-netizen/NAXA/commit/8685558a1128c9a034ed5a7a943d7f54de9a40d7), [2f33f439](https://github.com/audreymendomo23-netizen/NAXA/commit/2f33f4393c833de57c9b7a29a66d1d2cda18206d), [60fd0064](https://github.com/audreymendomo23-netizen/NAXA/commit/60fd006476b93cb8316a65f55c76eee3b906612c), [c688e826](https://github.com/audreymendomo23-netizen/NAXA/commit/c688e8268ed5eb07ebee0dfadbb71d74c4cd72c4). [3173390d](https://github.com/audreymendomo23-netizen/NAXA/commit/3173390d850b88d8cc4bb92d56b6dec5a1582809) nouveau harnais : uniquement Replay, pharmacie non commerciale invisible vérifiée, compte Caisse éphémère attribué par RPC promoteur de recette existant, puis sélection rôle, enrôlement, refus sans consentement, mauvais jeton et expéditeur, SMS marchand synthétique brut transmis au véritable endpoint, rapprochement avec SMS Patient Android, reçu exact unique, refus doublon, caisse toujours obligatoire, retrait consentement et révocation affectation, nettoyage circonscrit aux UUIDs du test et vérifications propriété. Pas de SMS réseau radio opérateur, ni USSD déclenché. [c8886cb8](https://github.com/audreymendomo23-netizen/NAXA/commit/c8886cb80f775065e285a54762c39a6f22caf777) déclenche [48762671453](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48762671453), 2 jobs actifs au dernier contrôle, Web et Android + lecteur marchand. Dépend de secrets historiques Promoteur Replay valides ; jamais imprimer ni réinitialiser compte existant. Nettoyage obligatoire et vérification des résidus avant qualification.
- **P0 crédit Patient** : correction du nom RPC réel `public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)` (et non naxa_patient_credit_once). L'audit production vs Replay montre 545 vs 768 entrées d'historique avant migration reçu, noms et versions non isomorphes ; ce delta 223 n'est pas le nombre certain de migrations manquantes. La production ne contient pas le moteur sous-jacent client_credit_marketplace_soumettre ni les six colonnes de demandes et lien réservation, bucket, table idempotence, garde approbation, POS et remboursement atomique ; native delivery once aussi absent. Plusieurs fonctions existantes de crédit/stock/rôle sont divergentes, donc ne pas appliquer le fichier historique global de 49 ko qui réécrit droits et fonctions sans rapprochement. Le fichier [05b1bce9](https://github.com/audreymendomo23-netizen/NAXA/commit/05b1bce9bf16b7fb01dc6d7ed24fa0d391a8af76) `supabase/tests/20261211102000_bulk02_release_preflight_readonly.sql` réellement exécuté sur les deux cibles : Replay **20/20**, production **5/20**, 15 manques exacts (6 colonnes client_credit_requests, reservations.credit_request_id, private.native_patient_credit_requests, bucket justificatifs, 6 RPC dont credit soumettre/once, delivery once, approbation, finalisation POS et remboursement idempotent). Le chantier nécessite un bundle de rapprochement des migrations canoniques 20261104140000, 20261115220000/223000/224500/230000, 20261116010200, 20261117 remboursement, 20261211050000/062000 et dépendances ; vérifier définitions existantes, préserver sécurité/rôle, qualifier intégralité avant application production. Ne pas compter ce préflight comme test applicatif ni déclarer vert. PR [117](https://github.com/audreymendomo23-netizen/NAXA/pull/117) reste brouillon non fusionné, base main inchangée, comparaison avant doc 86 commits d'avance, 0 retard, 38 fichiers. Pas de déploiement Web ni APK, pas de dépense volontaire. **BULK02 JAUNE.**

#### 11/12/2026 — Correction des deux verrous résiduels, phase A de rapprochement
- [48762671453](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48762671453) terminal : Web 701/701, TypeScript PASS, ESLint 0 erreurs/237 avertissements ; Android Auth 1/1 PASS, lecteur marchand non exécuté car `Replay synthetic promoter credential unavailable` ; nettoyage Patient/commande/destination PASS. Pas de preuve positive du lecteur sur cette campagne.
- [8d6b1203](https://github.com/audreymendomo23-netizen/NAXA/commit/8d6b1203ffb9459a6147163d7a8adf6c9eeb9b5e) harnais uniquement Replay : vérification du promoteur synthétique par UUID/email/profil/liaison pharmacie non commerciale, sans connexion ni réinitialisation du compte existant. Création via Auth du lecteur éphémère, fixture d'affectation Caisse à durée 1h par service_role existant, contrôles d'identité et de portée, sélection normale du rôle, recette SMS/consentement/révocation, nettoyage ciblé. Le motif marque clairement l'origine CI de la fixture et non un acte du Promoteur. Cette approche ne qualifie pas l'octroi/révocation par interface métier Promoteur ; elle qualifie le lecteur et le contrôle de l'affectation. Aucun élargissement des droits de production. La tentative de simplifier la campagne en HTTP autonome n'a pas abouti (appel bloqué), donc maintien du parcours Android existant. [a40e7642](https://github.com/audreymendomo23-netizen/NAXA/commit/a40e7642691033ea0729a67717016e0f7d6446db) retire le secret Promoteur indisponible et déclenche [48779048576](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48779048576). État au contrôle : web-contracts=completed (success); replay-authenticated=in_progress. Ne pas prétendre SMS opérateur radio réel ni PASS avant résultat et nettoyage.
- **Production crédit, phase A appliquée** : [ab781ba2](https://github.com/audreymendomo23-netizen/NAXA/commit/ab781ba2b331b9fe51898205fc5a3c57dead2370) `supabase/reconciliation/bulk02_credit_phase_a.sql` reprend uniquement DDL additif des migrations 20261104140000 et 20261211062000. Préconditions vérifiées : aucune demande crédit, six réservations existantes, bucket et structures absents, Storage policies existantes limitées à leurs buckets respectifs. Transaction verrou/statement timeout, aucun remplacement du moteur métier, aucun RPC nouveau, aucun effacement de données. Migration Supabase `bulk02_credit_phase_a_additive_reconciliation` appliquée sur eouwtuusnsuxaejsxknf, version réelle **20261211120613**. Postcheck : 0 demande, 6 réservations, RLS table privée true, auth/anon SELECT false, 3 policies Storage scoped. Préflight 20 contrôles rejoué : production **14/20 (6 RPC manquantes)** contre 5/20 avant, Replay 20/20 antérieur. Ce script de rapprochement est hors migration standard ; ne pas réappliquer la création non idempotente de la table dans 20261211062000 sur la cible. Les six RPC résiduelles : client_credit_marketplace_soumettre, naxa_patient_credit_submit_once, naxa_can_approve_client_credit (uuid,integer), vente_credit_finaliser, client_credit_rembourser (signature idempotente 9 args), naxa_patient_delivery_once. Comparaison empreintes : creer_transactions_client identique, mais résolution de rôle, disponibilité stock, décision crédit, finalisation et remboursement divergent. Construire la phase B en respectant ce graphe et les contrats de caisse/comptabilité, pas une copie de la grosse migration historique. L'ouverture du parcours crédit reste suspendue ; présence structurelle ne vaut pas qualification transactionnelle. PR 117 non fusionnée. Pas de publication APK, pas de modification Web de production. BULK02 JAUNE.

#### 11/12/2026 — Mandat de réintégration des corrections Replay et déploiement Production
- Dernier run [48779048576](https://github.com/audreymendomo23-netizen/NAXA/actions/runs/48779048576) : Web SUCCESS ; Android bloqué avant compilation par Maven Central HTTP429 (kotlin-reflect, annotations, kotlin-stdlib), nettoyage Patient/destination/commande PASS ; lecteur marchand non exécuté. Ne pas interpréter comme défaut applicatif ni qualification positive. Le rôle Caisse lecteur reste non publié dans le hotfix.
- Vercel équipe NAXA, projet naxa : dernier déploiement production READY antérieur dpl_9HfRb9aQ6Y9HqZsf7b1wymm9YYji, SHA 20aee9dfd10e3ce09ec94c1a811d0a8ffe318dbc. Main est 174 commits / 192 fichiers en avance sur ce SHA, nombreuses évolutions indépendantes. Décision de livraison limitée au correctif Web éprouvé pour préserver le rendu et le métier de la version hébergée. Branche [release/naxa-replay-web-hotfix-20261211](https://github.com/audreymendomo23-netizen/NAXA/tree/release/naxa-replay-web-hotfix-20261211) basée sur le dernier SHA déployé ; 7 fichiers repris exactement de eec96301 (campagne 48761230925 2/2 SUCCESS), helper Bearer + 6 routes paiement/SMS. Comparaison confirmée 7 commits, 7 fichiers, aucun autre changement. Nouveau déploiement Vercel cible production **dpl_Cm9YhcvBcF5kiANdLXg3V4whEfTy**, SHA **98ea73140e69ad821d2b0b861c5e4a2ea67e1259**, [inspecteur](https://vercel.com/naxa3/naxa/Cm9YhcvBcF5kiANdLXg3V4whEfTy), URL https://naxa-j3l1u3pjk-naxa3.vercel.app, statut observé BUILDING. Les tests Web/Android réussis concernent source eec96301, pas le build backport exact avant déploiement. Vérifier READY et smoke tests publics après build ; précédent déploiement READY conservé pour rollback. Pas de fusion PR117/main ni publication APK.
- Supabase production : moteur creer_transactions_client identique à Replay (empreinte 0db259dee745dfcecf0277070a302f98), colonnes devis identiques, wrapper livraison absent. Migration canonique 20261211050000 appliquée sous version réelle **20261211141209**, postcheck RPC présente, authenticated EXECUTE true, anon false. Migration réservation 20261210210023 appliquée sous version **20261211141238**, ajout RLS sur table privée en défense supplémentaire (Replay table privée sans RLS mais sans grants), RPC présente, authenticated EXECUTE true, anon false, RLS true, authenticated SELECT false. Aucune transaction réelle opérateur/stock déclenchée. Préflight production **15/20**, cinq RPC crédit restent absentes : soumettre, once, approbation, finalisation POS, remboursement idempotent. Leur dépendance aux moteurs de décision/stock/comptabilité divergents empêche une transposition mécanique. N'activer ni le crédit incomplet ni une nouvelle habilitation SMS non qualifiée. Réconciliation schema 20/20 et qualification du lecteur encore nécessaires. BULK02 JAUNE.

#### 11/12/2026 — Correction du périmètre de publication Web : dernière main + Replay
- Le hotfix Vercel précédent `dpl_Cm9YhcvBcF5kiANdLXg3V4whEfTy` (98ea7314) est READY, domaine nnaxa.vercel.app associé, aucun log error/fatal observé dans fenêtre 30 min ; néanmoins retour utilisateur : dernières évolutions visuelles absentes. Contre-audit confirmé : main be64cc2117da3d7b0daa02618eefe0a9b4b44b9a était en avance de 174 commits et 192 fichiers sur la base ancienne 20aee9df. Le hotfix seul n'était donc pas le périmètre souhaité.
- Nouvelle branche [release/naxa-main-replay-consolidated-20261211](https://github.com/audreymendomo23-netizen/NAXA/tree/release/naxa-main-replay-consolidated-20261211) issue exactement du dernier main be64cc21, sans retard. Réintégration des six routes Web de la révision Replay eec96301 qualifiée 2/2 sur campagne 48761230925 ; le helper Bearer était déjà présent à l'identique dans main. Comparaison main → release : 6 commits, 6 fichiers, 0 retard. Toutes les évolutions visuelles et fonctionnelles de main sont ainsi conservées dans le code du candidat. SHA déployé **08e890858850b2d10c66c98b20a1998273412006**.
- Déploiement Vercel production effectivement déclenché : **dpl_27a3HY4wQmcyjmS3zqiMhRnLLwAZ**, [inspecteur](https://vercel.com/naxa3/naxa/27a3HY4wQmcyjmS3zqiMhRnLLwAZ), URL https://naxa-pkn4njqae-naxa3.vercel.app, état initial INITIALIZING. Confirmer READY, alias nnaxa.vercel.app et rendu après compilation ; le hotfix 98ea7314 reste candidat de restauration. Ne pas déclarer le nouveau candidat actif avant preuve d'alias. Aucune modification Supabase supplémentaire lors de cette passe : préflight connu 15/20, cinq RPC crédit toujours manquantes. Pas de fusion PR117 ni publication APK ; lecteur marchand positif et qualification intégrale production toujours réservés. Les tests Replay acquis ne valent pas recette de production.

#### 11/12/2026 — Correction administrative création du dossier Pharmacie (production)
- Déploiement consolidé précédent 08e89085 READY et domaine nnaxa.vercel.app confirmé par logs Vercel POST /admin. Deux échecs à 14:46:14Z et 14:52:10Z, code Auth email_exists, avant insertion pharmacie. Cause : creerPharmacie appelait createUser systématiquement, contrairement à creerDossierUnivers.
- Branche [release/naxa-dossier-identity-fix-20261211](https://github.com/audreymendomo23-netizen/NAXA/tree/release/naxa-dossier-identity-fix-20261211) basée sur 08e89085. [9b271f72](https://github.com/audreymendomo23-netizen/NAXA/commit/9b271f72d60bd31c6175d5f141e2b972babaad8c) : RPC admin_create_pharmacy_dossier_once(uuid,jsonb,jsonb), contrôles administrateur actif, identité exacte, affectations et activité existantes, verrou du profil, transaction atomique pharmacie/profil/documents reçus/geo-audit/convention/abonnement/architecture/lien, état non publié en attente de validation. Replay : recette transactionnelle en rollback sur compte Auth synthétique et administrateur de recette existant, 6/6 patient_denied, mismatch_denied, atomic_dossier, pending_not_public, duplicate_denied, existing_contract_preserved. Aucun compte métier réel supprimé ou réinitialisé. Migration production enregistrée **20261211150355**, RPC présente, authenticated EXECUTE true (contrôle admin dans fonction), anon false. Pas de création de dossier réel effectuée en production pour ce test.
- [73e9f061](https://github.com/audreymendomo23-netizen/NAXA/commit/73e9f061dc5f4997dda33fcf6d4970c113ad6c83) action : vérification d’identité exacte, email_exists explicite, option explicite de réutilisation sans mot de passe, compte client admissible sans affectation ni transactions, conservation d'un compte nouvellement créé si résultat RPC ambigu afin de reprendre sans suppression. Dossier Promoteur déjà existant : lien vers fiche, jamais réinitialisation. [7b335b00](https://github.com/audreymendomo23-netizen/NAXA/commit/7b335b0021ea941693da590160c29c73639b3963) formulaire : maintien des champs en échec, blocage double soumission, affichage des erreurs, lien dossier et option reprise.
- Limite métier explicite : contraintes uniques conventions_promoteur_unique / abonnements_promoteur_unique et validation initiale exigeant profil inactif attaché à pharmacie. La création d'une deuxième pharmacie avec un Promoteur déjà actif n'est pas débloquée par ce correctif ; elle nécessite un parcours multisite distinct qui préserve contrat et activité. Aucun assouplissement de ces règles.
- Déploiement Vercel production lancé : [dpl_8UqZRG7tGyncTAE7QLk6NAf9ihD7](https://vercel.com/naxa3/naxa/8UqZRG7tGyncTAE7QLk6NAf9ihD7), SHA 7b335b0021ea941693da590160c29c73639b3963, URL https://naxa-8cmef63xh-naxa3.vercel.app, état initial INITIALIZING ; confirmer build, domaine et test de formulaire administrateur. Préflight crédit 15/20 et PR 117 restent inchangés.

#### 11/12/2026 — Audit contradictoire de cloisonnement métier Web / Android / Supabase
Mandat : vérifier l'indépendance des espaces et des autorisations, en lecture seule ; les écritures sont limitées à la documentation. Révision Web publiée 08e890858850b2d10c66c98b20a1998273412006 (dpl_27a3HY4wQmcyjmS3zqiMhRnLLwAZ READY). Révision dossier 7b335b00 en ERROR, non publiée ; migration dossier déjà installée. Vercel : test scripts/test-geolocalisation-pharmacies.cjs ligne 263 attend /geo_statut: "a_verifier"/ dans action TS, alors que l'invariant est désormais porté par la RPC SQL. Ne pas supprimer ni neutraliser la vérification : adapter le contrat au nouveau lieu d'exécution, puis relancer build et recette réelle.
- Source Web : src/middleware.ts (session/âge/univers ; API gardées séparément), src/lib/admin/require-admin-active.ts (profil admin actif + poste actif), src/lib/promoteur-access.ts (liens filtrés par identité), src/lib/pharmacie/stock-workflow-scope.ts (poste autorisé et pharmacie active), src/app/pharmacie/comptable/layout.tsx (comptable + scope autorisé), src/app/pharmacie/promoteur/layout.tsx, src/app/pharmacie/page.tsx (redirections métier et privilèges, mais liens ERP mutualisés). Certaines routes et boutons restent à contrôler individuellement ; l'existence d'un layout ne garantit pas toutes les actions serveur.
- Android : NativeRoleRouting.kt distingue patient/admin/livreur/pharmacy/medical_exams/partner ; NativeProfessionalWorkspaceScreen.kt utilise catalogue par rôle et écran partagé. API /api/v1/auth/session résout rôle et scope depuis serveur, gère conflits ; profils pharmaceutiques partagent le conteneur Compose. Autonomie visuelle intégrale et exhaustivité des parcours non certifiées ; vérifier visibilité boutons, navigation directe, deep links, cache offline, changement de rôle et déconnexion.
- Supabase production : 14/14 tables sensibles de l'échantillon RLS actives. Comparaison 33 politiques production / 32 Replay : 8 identiques (nom/table/commande/rôles/empreinte des prédicats), 13 modifiées à nom égal, 12 uniquement production, 11 uniquement Replay. Cela signale une divergence à qualifier, pas 25 fuites. Tables : profiles, naxa_professional_assignments, naxa_profile_active_roles, promoteur_pharmacies, reservations, ventes, caisses_sessions, client_credit_requests, client_credits, pharmacie_privee, abonnements_promoteurs, conventions_promoteurs, stocks, partner_members.
- RPC : compta_scope_autorise identique ; 7 helpers divergents (is_admin, my_pharmacies, naxa_active_role_pharmacy, naxa_business_function, naxa_has_active_professional_assignment, naxa_has_privilege, naxa_select_active_role). Production naxa_business_function(uuid) SECURITY DEFINER accepte p_profile sans égalité avec auth.uid() ; EXECUTE authenticated true, anon false. Replay façade invoker strictement self-scope. Écart P0 confidentialité du rôle d'une autre identité ; preuve statique de l'absence du garde, pas de lecture de données d'autrui exécutée en production. Ne pas remplacer aveuglément : vérifier les appelants internes qui utilisent p_profile.
- Audit dynamique Replay, transaction BEGIN READ ONLY / ROLLBACK sous rôle authenticated, 7 identités synthétiques existantes, sans modification ni création de compte : responsable, caisse, comptable, livreur, pharmacien, gestionnaire_stock, promoteur. 7/7 résolution du rôle, 6/6 établissement actif (non applicable au Promoteur réseau), 7/7 refus de lecture du rôle d'une autre identité, 7/7 refus qualité admin, 1/1 test composite Comptable autorisé officine assignée / refus autre officine. Total 28/28 contrôles booléens, tous vrais ; il ne s'agit ni de logins HTTP réels ni d'une recette exhaustive des écrans/API. Aucun compte professionnel actif retrouvé sur production lors du contrôle précédent ; matrice dynamique de production non exécutée.
- P0 : réconcilier le self-scope RPC et les différences de règles RLS/privileges après inventaire des dépendances ; corriger build dossier (réserve séparée). P1 : matrice rôle × route × action × pharmacie sur comptes synthétiques dédiés, y compris accès direct, écritures interdites, stockage, API, profils multi-affectés et révocation. P1 : qualification graphique native par métier (pas seulement même conteneur avec listes), isolation cache et navigation ; preuves screenshots et recettes E2E. Tests historiques présents dans le dépôt : 295,296,297,298,299,267,315, 20261114075000, etc. Pas de réexécution intégrale de ces tests durant la passe de lecture seule. Statut cloisonnement global JAUNE ; P0 RPC ROUGE ; pas de fusion ni déploiement ni modification d'autorisations.

## 12 décembre 2026 · Android 0.3.0-alpha · point de reprise ouvert

Base Git 8051a36 sur main. Android uniquement. Web, PWA, serveur et base inchangés. Ne pas assimiler cette Alpha à une certification de mise en service.

1. Navigation 3 et Compose. Nouveaux accès depuis l’accueil client, le profil, les tiroirs métiers et le centre d’aide hors ligne de 26 réponses. Les univers configurables passent par get_universe_public_status. Le défaut de statut bloque le catalogue concerné.
2. Marketplace authentifiée. Parapharmacie et Bébé & Maman avec contrôle des produits, du propriétaire, du prix et des quantités avant envoi. Reçu partenaire, choix Orange Money ou MTN MoMo, composeur, déclaration manuelle et vérification du reçu. Examens par centre et créneau. Gardes, adresse par défaut et demande de soins sans géolocalisation via request_home_service. Aucun paiement ni envoi de données patient effectué pendant la compilation.
3. ERP et centres. Ajouts par poste dans ProfessionalRegister et NativeOperations. Plan comptable, service du pharmacien et du comptable, historique du stock, incidents, messages, équipements et maintenance, interventions et registres administratifs. Les listes de consultation ne remplacent pas les commandes de gestion.
4. Preuves locales. Gradle 8.11.1, JDK 17, SDK 36, option -PNAXA_PARALLEL_ALPHA=true, :app:testDebugUnitTest et :app:assembleDebug réussis. 55 tests sur 12 suites dont 10 nouveaux, zéro échec, erreur ou test ignoré. Contrat scripts/test-native-support-android.cjs réussi. Aucune WebView ajoutée. Signature de test v2 vérifiée avec apksigner. APK SHA-256 ff44a2ed55b9db1b87311dcbd862c0feca7545ae4416f2dcc7de42f21ae858e6. Identifiant cm.naxa.app.alpha3, SDK minimal 26. La signature diffère de 16fe9110. Installation séparée et nouvelle connexion nécessaires. Pas de configuration Firebase pour ce nouvel identifiant. Le build habituel conserve l’identifiant et le client Google d’origine.
5. Reprendre dans [la matrice Android](ANDROID_PARITE_20261212.md). Sur les 113 lignes ouvertes, 47 ont maintenant une correspondance partielle documentée et 66 restent à rapprocher. Examiner en priorité les profils et invitations, le support agent, les reçus, les habilitations, les conventions et le suivi professionnel. Compléter aussi les écritures de clôture via un accès serveur compatible avec la session Android, les règlements, l’édition des comptes, les exports, les actions administrateur et les écrans invités. Aucun accès privilégié dans l’application. Conserver les restrictions métier des espaces en attente d’activation.
6. Recette restante sur la révision exacte. Parcours connectés avec comptes de qualification par rôle, refus, doubles envois, concurrence, restauration, paiements de test, GPS et réception, rotation, thème sombre, écrans étroits et tablette. Pas de KVM local ni de preuve de rendu de cette révision. Ne pas reporter la preuve émulateur de 3bdbbc3f. Aucun appareil physique ni validation pharmacien dans ce périmètre.

## 12 décembre 2026 · NAXA+ Android 0.3.1-alpha · parité non certifiée

Reprise de 25ddf6d5. Le candidat de test porte le code version 4, l’identifiant cm.naxa.app.alpha3 et le nom NAXA+ Alpha 3. Android 8 minimum. La signature de test permet la mise à jour de 0.3.0-alpha produite ici. L’installation coexiste avec 0.2.0-alpha et requiert une connexion distincte. Aucun changement au Web, à la PWA, au serveur ou aux bases.

- Accès et profils. Navigation 3 vers le profil du poste, modification des coordonnées administrateur, affectations personnelles et acceptation d’une invitation livreur ou centre par lien collé depuis le tiroir client. La session est relue après acceptation. Centre d’aide enrichi des huit rubriques de sécurité adaptées au scanner Android.
- Patient. Posologies du compte avec horaires distincts, sans prescription générée. Les horaires sont synchronisés et le Push natif de la variante parallèle reste indisponible. Fiche produit, disponibilité d’une offre et reçu de caisse depuis le suivi avec QR et code manuel. Le premier test positif sur un ticket valide a identifié une incompatibilité de lecture des nombres JSON. Conversion décimale corrigée, tests positifs et refus rejoués avec succès.
- Gestion. Consultation des dossiers, événements et conventions d’assurance. Déclaration d’abonnement pour propriétaire et décision administrative après contrôle. Aucun encaissement, accord ou autre opération réelle effectué pendant les tests.
- Verrou confirmé dans le code de référence, src/app/api/v1/auth/session/route.ts lignes 76 à 155 et 190 à 200. La branche des membres renvoie partner_context_unresolved et aucun identifiant partenaire actif. Conserver le refus tant qu’un contrat serveur n’a pas résolu le poste actif. Les écrans partenaires restent inaccessibles dans ce cas. La route de rotation du mot de passe agent et la clôture comptable Web dépendent également d’une session serveur à traiter hors du périmètre Android seul.
- Preuves locales de cette révision. Gradle 8.11.1, JDK 17, SDK 36, -PNAXA_PARALLEL_ALPHA=true, :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest réussis. 61 tests sur 13 suites, aucun échec, aucune erreur ou omission. Contrats Bearer 4 sur 4, capture Android et support Android réussis. Intégrité ZIP, manifeste, présence de la configuration publique et signature v2 vérifiés. SHA-256 dee58fbf5109a107e94139f4dbeda538bc7a935610800d54cd2304e7550cc232. Tests instrumentés compilés seulement. Aucun KVM local. Aucune CI déclenchée, aucune livraison en production.
- Reprise suivante dans [la matrice](ANDROID_PARITE_20261212.md). 15 rapprochements supplémentaires après la première étape. Sur les 169 routes, 56 correspondances héritées à vérifier, 62 partielles documentées et 51 sans rapprochement. Il reste notamment le support agent, le pilotage et les règlements, les habilitations, le suivi professionnel, les conventions et les écrans invités. Conserver la distinction entre preuve de compilation, preuve de parcours à droits réels et validation visuelle. Tester les mouvements, tablettes et interruptions réseau sur la version exacte. Ne pas reprendre les tests physiques exclus du mandat.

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

## 13 décembre 2026 · Refonte Android 0.5.0-alpha

106 tests JVM passent. Rendu local Robolectric distinct des preuves E2E. Voir CONTINUITE_IA_NAXA.md. Maintien du NO-GO, aucune livraison ni modification Web.

Après 83637ee, 6 scénarios Compose réussis en simulation API 35 et 106 tests unitaires réussis sur le build ordinaire. Recette authentifiée et performances non attestées. Voir docs/android-design/README.md.

## 13 décembre 2026 · Contrôles Android après 0fc6e0d

111 tests unitaires et 10 contrôles Compose réussis localement. 169 liens vérifiés vers 44 sources présentes dans les classes DEX debug. Recettes authentifiées et équivalence métier non certifiées. NO-GO maintenu. Voir docs/android-design/README.md et CONTINUITE_IA_NAXA.md.
