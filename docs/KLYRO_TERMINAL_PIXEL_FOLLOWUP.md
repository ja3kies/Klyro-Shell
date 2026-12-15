# Retours du test terminal sur Pixel

- Le composant Termux remettait sa position en bas après un redimensionnement de la grille,
  et un rafraîchissement PTY sautait aussi au direct pendant la lecture. La position
  est restaurée à partir des rangées du tampon, même si les lignes sont repliées
  différemment après un changement de taille. Le direct reste le comportement à la fin.
- Maintenir Home/End (ou PgUp/PgDn) atteint le début/fin de l’historique conservé, sans
  envoyer de touche au shell. Les nouvelles sessions conservent jusqu’à 24 000 rangées
  physiques, au lieu de 5 000. Le test complet (1 500 puis 10 000 lignes) garde sa première
  ligne après repliement sur une grille plus étroite ; les lignes déjà évincées par une
  ancienne session ne sont pas récupérables.
- Select affiche une barre verticale dans son aperçu natif en lecture seule.
- Clear ne transmet plus Ctrl+L. Avec le shell au premier plan, il efface l’ancien
  affichage et l’historique, conserve la ligne logique visible du curseur et ne touche
  pas à la saisie stockée dans Bash. Avec un autre programme au premier plan, il n’efface
  que l’historique ; les applications plein écran sont protégées.
- Le vert ANSI normal/vif de Klyro est vérifié sur le fond par défaut. Les palettes
  monochromes restent monochromes. La couleur n’est pas un verdict : les tests affichent
  PASS/FAIL en texte ; les couleurs forcées par une commande (truecolor/OSC) restent à
  la main du programme.

## Vérification physique encore nécessaire

1. Dans une session de test, remonter jusqu’à une ligne repère ; ouvrir et fermer Settings
   avec clavier ouvert, puis changer la taille de police. Vérifier la même ligne si elle
   est encore retenue ; appui long sur Home puis End.
2. Ouvrir Select sur un historique long : vérifier la barre et une sélection au milieu.
3. Écrire un début de commande sans Entrée puis Clear ; l’Échap et la validation de la
   saisie fonctionnent encore. Vérifier aussi un programme en plein écran.
4. Comparer les verts ANSI (32 et 92) en clair, sombre et monochrome. Ne pas s’appuyer
   sur la couleur seule pour lire le résultat.
