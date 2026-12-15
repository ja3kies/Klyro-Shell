# Retours Pixel : terminal et catalogue

Cette passe ne change pas la barre du terminal principal : la barre à
manipuler est celle du panneau ouvert par **Select**. Refaire les gestes sur
le même APK signé, dans une nouvelle session de test, avant le feu vert
Stable. Les tests hôte et la compilation UI ne valent pas un test sur Pixel.

| Parcours | Manipulation de contrôle | Résultat requis |
| --- | --- | --- |
| Barre Select | Produire 300 lignes, ouvrir Select, glisser la poignée vers les deux extrémités, puis sélectionner un fragment dans le texte. | La page suit la poignée ; les gestes dans le texte restent disponibles. La barre du terminal principal est inchangée. |
| Copier la session | Dans Select, ouvrir une page plus ancienne puis toucher l’unique bouton Copier. Coller dans un brouillon non envoyé et chercher deux marqueurs connus, ancien et récent. | Le texte encore conservé est copié, pas uniquement la page sélectionnée. Quand le presse-papiers ne peut pas contenir la session, pas de copie tronquée silencieuse ; un appui long sur le texte conserve la copie d’un passage via le menu natif Android. |
| Clear | Produire quelques lignes, puis appuyer sur Clear dans une session Bash interactive. | Écran effacé et prompt en première ligne, sans substitution par Ctrl+L. La commande suivante et les autres sessions restent utilisables. |
| Ctrl+C | Lancer `cat`, appuyer sur Ctrl puis C, puis taper des lettres ordinaires. | Le prompt revient, les touches consommées retrouvent leur état normal et les lettres suivantes ne sont pas interprétées comme des raccourcis. |
| Carrousel | Plugins → Extensions → Thèmes : faire glisser le carrousel dans les deux sens et ouvrir un thème. Répéter avec texte agrandi. | Deux cartes compactes côte à côte sur téléphone à taille de texte normale, mini-terminal lisible avant clic, une carte plus large si nécessaire. Défilement horizontal uniquement dans cette section. L'installation ne modifie pas le thème actif ; le réglage de sélection reste dans Apparence. |

Pour Select, le texte du test doit être fictif : la copie transfère la sortie
complète conservée dans le presse-papiers Android.
