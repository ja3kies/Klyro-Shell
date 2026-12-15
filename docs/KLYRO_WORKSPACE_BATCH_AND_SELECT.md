# Actions groupées de Workspace et sélection du terminal

- Les actions de session sont dans l’en-tête **Sessions** du workspace, pas
  dupliquées sur chaque ligne. **Edit** prépare un nouvel ordre, enregistré en
  une fois. **Close sessions** propose de sélectionner plusieurs sessions ou
  toutes celles de l’espace, puis affiche une seule confirmation.
- Une sélection approuvée ne peut pas s’étendre si une nouvelle session
  apparaît. Un changement d’espace ou une disparition rend l’opération caduque.
  Une session d’un autre espace, ses fichiers et ses préférences ne sont pas
  affectés. La fermeture arrête les shells ciblés et retire leur historique.
- Le jiggle original des cartes de session a été retrouvé dans la
  [PR #82](https://github.com/ja3kies/Klyro-Shell/pull/82) et le
  [commit de décalage d’origine](https://github.com/ja3kies/Klyro-Shell/commit/1b4cca2ca52015339a5bdd84b74d4c663ef84048).
  Les mêmes formules et phases sont actives en édition, sauf si le mouvement
  est réduit.
- Select affiche le tampon instantané par blocs de 16 384 unités UTF-16 ;
  les boutons Older/Newer préservent l’accès au contenu du tampon instantané
  (2 Mio d’unités au plus). Le texte est rendu en lecture seule et l’ouverture
  n’impose ni focus ni sélection complète. La barre de défilement est conservée.
  Les régressions du moteur vérifient les limites et la reconstruction exacte
  sur 11 500 lignes et les frontières Unicode. La cause exacte du crash
  rapporté demande un retest Pixel ou une trace Android.
