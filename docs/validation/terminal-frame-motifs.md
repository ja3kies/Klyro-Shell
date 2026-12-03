# Vérifier les motifs du fond du terminal sur Android

1. Installer le même APK sur le Pixel ou l'émulateur et entrer dans un terminal
   avec un prompt propre. Avant la capture, sélectionner le thème clair avec un
   accent rose. Sans clavier système et sans changer de session, capturer le
   réglage **Apparence → Terminal controls → Fond du terminal : Uni**.
2. Choisir successivement **Cercles**, **Neige**, **Zigzags** et **Labyrinthe**.
   Fermer Apparence puis capturer chaque motif à deux instants séparés d'une
   seconde. Les comparaisons doivent rendre le motif reconnaissable dans le
   fond exposé de l'en-tête (et dans les marges, selon la position du tracé).
   Le panneau noir doit garder la même forme, les mêmes insets et les mêmes
   couleurs. Pour une comparaison pixel à pixel, exclure le rectangle du
   curseur qui clignote, la rainline et les horloges système. Comparer les
   couleurs des remplissages des commandes, hors contours translucides.
3. Refaire le contrôle avec le thème sombre et la barre vitrée activée puis
   désactivée. Avec verre activé, le motif doit continuer derrière le dock
   et être adouci sous le film ; les touches restent nettes et gardent les
   mêmes dimensions. Sans verre, le dock est opaque. Sur Android 8 à 11,
   vérifier le repli : le motif traverse toujours le film, sans flou.
   Le panneau de la console reste opaque, sans aucun changement de mise en page.
4. Filmer dix secondes pendant une saisie et un défilement dans un shell
   jetable (p. ex. produire du texte avec `seq 1 200`). Le motif reste animé
   sans régression de la frappe ou du défilement. Refaire deux captures
   espacées en mode **Supprimer les animations** : pour le même motif, le
   fond doit être fixe. Passer à l'accueil puis revenir, mettre l'app en arrière
   plan, et revérifier la préférence après relance.
5. Pour une régression graphique, enregistrer des images sans traitement via
   `adb exec-out screencap -p` et exporter la courte vidéo. Identifier la
   version, la densité, les réglages de thème et de mouvement et les zones
   comparées. Un build réussi ou un test du picker n'est pas une preuve de
   rendu, de fluidité ou de tenue de la cadence sur le Pixel.
