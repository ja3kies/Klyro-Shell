# Menu ⋯ du terminal

Ce menu sert à agir sur la session ou à naviguer sans quitter immédiatement
le terminal. La référence de conception est le terminal Klyro Soft Mint / Dark,
pas un deuxième système de composants.

- Au-dessus des actions, le nom de la vraie session et son espace de travail
  donnent du contexte, y compris si la session est terminée.
- La palette est en première position. Un seul séparateur marque le passage
  vers Espaces, Paramètres et Accueil. Coller reste dans les touches du terminal,
  et un appui long sur un onglet ouvre la gestion de cette session.
- Le bouton indique textuellement son état aux lecteurs d’écran. Le menu
  reste un DropdownMenu Material natif : défilement interne, fermeture au
  retour ou hors du menu, place bornée par le panneau. Le contenu de la
  session n’est pas recouvert par une feuille plein écran.
- Aucun changement des touches, de la palette ou de l’en-tête. Le menu
  ne duplique pas les actions de collage et de gestion de session.

Vérification attendue : routes palette et gestion de la bonne session, absence des doublons et accès à la dernière ligne à grande taille de texte. Les tests Android
sont compilés en CI ; la capture sur Pixel avec clavier, en clair et sombre,
reste séparée. Aucun rendu Android réel n’est simulé par une maquette web.
