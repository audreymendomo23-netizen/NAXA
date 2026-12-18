"""Registre hors ligne, à générer depuis la racine du dépôt."""
import csv,json,re,sys,base64
from pathlib import Path
src=Path('docs/android-design')
out=Path(sys.argv[1])
out.mkdir(exist_ok=True,parents=True)
lines=[l for l in Path('docs/ANDROID_PARITE_20261212.md').read_text().splitlines() if l.startswith('| [`')]
titles="""Me connecter|Créer mon compte|Retrouver mon compte|Nouveau mot de passe|Achats à crédit|Suivre mon crédit|Activer mon accès
Abonnements partenaires|Alertes réseau|Configuration|Centres d’examens|Gardes|Localisation|Journal d’activité|Livraisons|Messagerie|Réseau NAXA|Pharmaciens|Fiche de l’officine|Activité réseau|Rapports|Comptes de règlement|Règlements promoteurs|Réservations|Validité des accès|Conventions|Demandes de soins|Prestations|Catalogue produits|Mon profil|Promoteurs|Dossier partenaire|Rappels de lots|Suivi professionnel|Agents d’assistance|Univers
Centre d’aide|Assistance|Bébé et maman|Agenda|Comptabilité|Équipements|Synthèse des rendez-vous|Messages|Centre d’examens|Personnel|Résultats|Sécurité
Mes examens|Historique|Mes messages|Mes ordonnances|Votre pharmacie|Mes prises|Préférences|Mes adresses|Apparence|Mes favoris|Langue|Mon compte|Moyen de paiement|Commande bébé et maman|Nouvelle commande|Mon profil Google|Conditions d’utilisation|Code de vérification|Dossier d’assistance|File d’assistance|Examens|Questions fréquentes|Pharmacies de garde|Invitation livreur|Invitation du centre|Cumuls de fonctions|Notifications|Offre de l’officine|Bienvenue|Mon panier|Parapharmacie
Mon abonnement|Affectations|Catalogue|Centres et rendez-vous|Comptes marchands|Convention|Soins à domicile|Rappels|Réservations
Mes affectations|Aide officine|Assistance en officine|Assurances|Activité de caisse|Vue de caisse|Comptoir|Parcours de caisse|Mes caisses|Habilitations|Commandes|Plan comptable|Clôtures|Créances et bordereaux|Pièces comptables|Journal d’audit|Journal des ventes|Comptabilité|Profil comptable|Rapports et exports|Rapprochements|Référentiels|Rejets et relances|Service comptable
Commandes de stock|Fournisseurs et réceptions|Historique et rapports|Inventaires|Lots et péremptions|Stock|Profil logistique|Réservations|Service du stock|Logistique|Mes courses|Profil livreur|Messagerie officine|Mon officine|Paiements|Poste pharmacien|Dispensation|Service de garde|Suivi des patients|Pilotage|Rapports d’activité|Aide promoteur|Droits comptables|Comptabilité du réseau|Convention|Crédits|Livraisons|Mes pharmacies|Règlements|Paramètres|Profil promoteur|Mon réseau|Sécurité|Services|Rappels de lots|Crédits clients|Pharmacie suspendue|Ordonnances à valider
Confidentialité|Protection des données|Suivre ma demande|Soins à domicile|Fiche produit|Reçu d’abonnement|Régler mon abonnement|Trouver un médicament|Suivre ma commande|Reçu de commande|Résultats|Scanner une ordonnance|Mon suivi|Demander un accès|Disponibilités|Suivi professionnel|Patients|Réservation|Conditions générales d’utilisation|Rapport de service""".replace('\n','|').split('|')
assert len(lines)==len(titles)==170,len(titles)
groups=[
('Accès','formulaire','Continuer','Coordonnées|Vérification|Accès',[1,2,3,4,7,64,66,72,73,77,169]),
('Officine','choix','Rechercher','Recherche|Officines|Disponibilités',[39,53,69,71,79,154,158,161]),
('Santé','agenda','Consulter le calendrier','Date|Horaires|Détails',[12,40,49,54,87,165]),
('Logistique','suivi','Actualiser le suivi','Dernière mise à jour|Historique|Contact',[6,15,99,113,120,123,139,153,159,168]),
('Dossier','document','Consulter le document','Référence|Document|Historique',[26,47,52,65,85,103,137,150,151,152,156,160,170]),
('Paiement','transaction','Vérifier les détails','Référence|Montant en FCFA|État',[5,8,22,23,61,62,63,78,80,84,102,109,127,138,141,148,157]),
('Communication','messages','Ouvrir la conversation','Réception|Dossier|Échanges',[16,38,44,51,67,68,125]),
('Analyse','bilan','Choisir la période','Période|Répartition|Historique',[17,20,21,41,43,45,94,106,108,115,118,126,132,133,136,140]),
('Compte','préférences','Choisir une option','Préférences|Coordonnées|Sécurité',[10,30,55,56,57,59,60,107,119,124,142,143]),
('Comptoir','scan','Scanner','Saisie|Vérification|Détail',[95,116,162]),
('Contrôle','dossier','Ouvrir le dossier','Informations|Justificatifs|Activité',[19,32,74,76,92,129,131,144,149,155,164,166,167]),
('Aide','lecture','Rechercher une réponse','Questions fréquentes|Mon compte|Assistance',[37,70,90,134])]
briefs={}
for spec in (src/'parcours.txt').read_text().splitlines():
 route,action,*facets=spec.split('|')
 assert route not in briefs and len(facets)==3
 briefs[route]=(action,'|'.join(facets))
assert set(briefs)=={l.split('`')[1] for l in lines}
media={1:'accueil-client',2:'profil-client',4:'profil-client',53:'recherche',54:'posologie',58:'favoris',60:'profil-client',64:'profil-client',71:'pharmacies-garde',75:'notifications',77:'accueil-client',78:'panier-reservations',158:'recherche',163:'dispositifs-medicaux'}
rows=[]
def add(i,title,sub=''):
 line=lines[i-1]; route=line.split('`')[1]; source=line.split('.kt)')[0].split('/')[-1]+'.kt'
 role=next((v for l,r,v in [(1,4,'Visiteur'),(7,7,'Agent'),(8,36,'Administration'),(40,48,'Centre d’examens'),(67,68,'Assistance'),(80,88,'Partenaire'),(93,98,'Caisse'),(100,112,'Comptabilité'),(113,122,'Stock'),(123,124,'Livreur'),(128,131,'Pharmacien'),(134,146,'Promoteur'),(148,148,'Responsable'),(150,150,'Pharmacien'),(89,150,'Officine'),(156,157,'Promoteur'),(164,167,'Professionnel'),(169,169,'Visiteur')] if l<=i<=r),'Patient')
 cat,layout,primary,opts,_=next((g for g in groups if i in g[-1]),('Registre','index','Filtrer les résultats','Recherche|Filtres|Détail',[]))
 primary,opts=briefs[route]
 photo=media.get(i,'')
 if i in (66,94,96): role='Laboratoire Android'
 if i in (75,170): role='Compte connecté'
 key=str(i).zfill(3)+sub
 if sub:
  opts={'55':'Préférences','93':'Caisse','128':'Poste pharmacien'}[str(i)]+'|'+title+'|Retour'
  primary='Consulter · '+title
  layout='dossier'
 rows.append(dict(id=key,profil=role,parcours=cat,titre=title,intention=primary+' · '+title,composition=layout,image=photo,hero=('20 %' if i in (2,4) else '32 %') if photo else '0 %',action=primary,secondaire=opts,palette='Blanc, vert, canari · '+('turquoise' if layout=='suivi' else 'bleu' if cat=='Santé' else 'ardoise'),chargement='Squelette sans valeur',erreur='Motif et reprise sans renvoi automatique',mouvement='Panneau glissant' if layout in ['transaction','dossier'] else 'Apparition décalée',interaction='Pression et retour tactile',entree='Fondu axial',sortie='Retour inverse',geste='Retour prédictif, défilement',source=source,reference=route,acceptation='Droits du poste, conservation du contexte, retour, agrandissement des textes et action unique',preuve='Maquette de principe · qualification ouverte'))
 spec=rows[-1]
 transition,proof={
  'transaction':('Panneau du montant puis état du serveur','Aucune confirmation au retour du composeur. Contrôler le montant, le bénéficiaire et le refus.'),
  'agenda':('Glissement entre dates','Préserver le jour et le fuseau horaire. Distinguer créneaux indisponibles et erreur réseau.'),
  'suivi':('Frise et surbrillance du dernier état','Horodatage de la source. Aucune position estimée sans source. Arrêt de la progression en cas de refus.'),
  'bilan':('Tracé progressif à la sélection','Comparer les valeurs aux écritures autorisées. Vérifier une période vide et les unités.'),
  'scan':('Révélation du cadre','Vérifier refus caméra, annulation et double lecture.'),
  'document':('Aperçu vers lecture pleine page','Vérifier le compte, le document absent, les pages et la sortie du lecteur.'),
  'formulaire':('Transition entre étapes','Conserver la saisie non sensible sur retour. Bloquer les doubles envois.'),
  'messages':('Expansion du fil','Vérifier le destinataire et la reprise sur perte du réseau.'),
  'choix':('Photo vers détail','Aucune photo fictive pour un produit ou une officine. Revenir au filtre initial.')
 }.get(layout,('Ouverture du détail puis retour à la sélection','Conserver le filtre et contrôler les droits avant chaque action.'))
 spec.update(entree=transition,sortie='Retour au contexte de '+title,
  donnees=opts.replace('|',' · '),acceptation=primary+' · '+proof,
  etat_vide='Absence à distinguer d’un accès refusé et d’un échec de lecture',
  restriction='Habilitation du compte actif avant lecture ou modification',
  mouvement=transition,preuve='Étude de conception · recette à vérifier séparément')
for i,t in enumerate(titles,1):add(i,t)
for i,subs in {55:'Aide|Confidentialité|Contact|Factures|Donner un avis|Notifications|Suppression du compte',93:'Clients|Assurances|Historique|Annulations|Rapports|Profil|Notifications|Service',128:'Consultation|Prescription|Ordonnances|Préparations|Historique|Rapports|Profil'}.items():
 for n,t in enumerate(subs.split('|')):add(i,t,'-'+str(n+1))
assert len(rows)==192 and len({row['id'] for row in rows})==192
assert len({row['reference'] for row in rows})==170
with (out/'registre.csv').open('w',encoding='utf-8-sig') as f:
 w=csv.DictWriter(f,fieldnames=rows[0].keys());w.writeheader();w.writerows(rows)
if '--registry-only' in sys.argv:
 print(f"{len(lines)} routes et {len(rows)-len(lines)} sous-vues, {len(rows)} intentions distinctes")
 sys.exit(0)
def b64(p):return base64.b64encode(Path(p).read_bytes()).decode()
photos={s:'data:image/webp;base64,'+b64('public/couvertures/'+s+'.webp') for s in set(media.values())}
(out/'index.html').write_text((src/'atlas.html').read_text().replace('__FONT__',b64('public/fonts/loyable-manrope.ttf')).replace('__DATA__',json.dumps(rows,ensure_ascii=False)).replace('__PHOTOS__',json.dumps(photos)))
