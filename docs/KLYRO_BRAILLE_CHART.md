# Tracer des données dans Klyro

[rsille](https://github.com/nidhoggfgg/rsille) illustre deux approches différentes :
un canevas en caractères Unicode, et de vrais pixels via Kitty ou Sixel.
[Sa référence Canvas](https://docs.rs/rsille-canvas/latest/rsille_canvas/enum.Encoding.html)
décrit notamment le Braille à 2 × 4 points par cellule. Seule cette idée de rendu
texte est adaptée ici. Aucun code rsille, installateur, crate Rust, protocole
graphique ou superposition interactive n’est intégré.

`klyro-chart` est une commande locale, hors du catalogue Plugins. Elle utilise
les utilitaires déjà disponibles dans le préfixe privé (`head` et `awk`) et
n’ouvre ni réseau, ni fichier ou processus demandé par ses données d’entrée.
La palette propose une démo sans exécution automatique.

```bash
printf '%s\n' 120 115 131 140 129 136 | klyro-chart
klyro-chart --demo
printf '%s\n' 1 4 2 7 3 | klyro-chart --ascii --width 12
```

Le graphe est un nuage de points sur cinq lignes. Les grands jeux peuvent
partager une même colonne, mais le total et les valeurs min/max utilisent
toutes les données acceptées. Limites : 256 décimaux, 8 KiB, valeurs entre
−10¹² et +10¹², largeur plafonnée à 60 colonnes. Si la police rend mal les points
Braille, `--ascii` garde un graphique lisible. Aucun changement de police ou
de shell imposé. L’installateur n’écrase pas une commande créée par l’utilisateur.

Compter comme validés séparément : le script généré et son installation privée
(JVM + Bash hôte), la compilation APK, puis le rendu dans une session
ARM64 sur un Pixel (à vérifier). Une CI x86 seule ne valide pas ce dernier point.
