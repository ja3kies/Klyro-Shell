# Vérifier les menus courts sur Android

- **Terminal > …** : tester le portrait, l’en-tête compact, le clavier logiciel
  affiché et la police à 200 %. Le premier appui Retour ou à l’extérieur ferme
  seulement le menu. Le dernier item défile jusqu’à être visible. Les quatre
  destinations gardent leurs routes et n’exécutent rien dans le shell.
- **Raccourcis épinglés** : appui long, puis Retour ou toucher à l’extérieur.
  Avec un clavier physique, le focus revient au raccourci sans rouvrir l’IME.
  Modifier/Réorganiser ouvrent la bonne vue. Supprimer ouvre sa confirmation :
  annuler doit conserver le raccourci et son emplacement. Rien n’est exécuté.
- **Apparence > Fond du terminal** : le nom courant reste sur le bouton et
  seul l’item sélectionné a une coche ainsi qu’un état accessible Sélectionné.
  En mode clavier, fermer sans choisir et choisir une option doivent rendre
  le focus au bouton. Revenir au terminal ne doit pas ouvrir le clavier.
- **Menus hors périmètre** : le menu natif de sélection, les éditeurs et les
  feuilles longues sont inchangés. Pour le tiroir de sessions, isoler la
  question du focus : ouvrir un shell neuf vide au prompt, ouvrir le tiroir,
  envoyer une unique lettre via le clavier matériel sans Entrée, fermer le
  tiroir et vérifier si la lettre a atteint l’invite. Répéter à la tangente
  de la fermeture via Retour et via le scrim. Ce contrôle nécessite un
  émulateur ou un appareil ; aucune fuite de frappe n’est annoncée sur la
  seule base de l’audit statique.
