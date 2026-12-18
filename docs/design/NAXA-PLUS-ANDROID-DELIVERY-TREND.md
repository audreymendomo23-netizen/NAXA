# NAXA+ Android : rayon de livraison et choix d’une mesure

- **Livraison à domicile** : la barre conserve son interaction Material, ses 50 valeurs entières et son bouton explicite d’enregistrement. La bulle est purement visuelle. Les calculs intermédiaires de Material sont ramenés au cran entier le plus proche plutôt que tronqués.
- **Suivi de santé** : le sélecteur du graphique de mesures bénéficie de la même bulle cinétique. Il conserve les mêmes points, la sélection, le tracé déjà animé et son équivalent textuel pour la lecture d’écran. Aucune interprétation ni modification de donnée médicale.
- **Non modifié** : glissement de confirmation de remise pour les livreurs, autres animations déjà présentes, droits, API et persistance.

Qualification séparée : la géométrie accessible de Material n’est pas le bord de la piste tactile. Les tests différencient action d’accessibilité, appui à l’extrémité réelle, déplacement dans chaque sens et valeur Float fournie par un curseur de diagnostic. Ils n’ouvrent pas de session de production.
