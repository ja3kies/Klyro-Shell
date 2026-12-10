# Reconnaissance des liens après un changement de taille du terminal

Ce lot ne force pas la fusion de deux lignes du shell. Il joint uniquement les
lignes que le terminal a réellement ramenées à la ligne automatiquement. Un
saut de ligne écrit par un programme sépare les fragments. Les liens ne sont
reconnus qu’à partir des caractères HTTP(S) visibles, jamais d’une cible
cachée OSC 8, d’une séquence masquée ni d’un autre schéma.

## Reproduction et causes vérifiées

- Relecture dans le véritable émulateur Java d’une URL synthétique de 194
  caractères : à 21, 32, 48, 60 et 84 colonnes, l’ancienne détection
  reconnaissait déjà correctement le retour à la ligne automatique normal,
  y compris sur cinq rangées. L’exemple n’est pas une vraie URL de connexion.
- Reproduction d’un défaut différent : si le curseur se trouve dans le texte
  et que la taille change, l’ancien reflow normal s’arrête au curseur et
  peut supprimer la fin de l’URL. Avant le correctif, le scénario reproduit
  194 cellules atteignant l’adresse entière avant le zoom, puis 183 cellules
  atteignant une adresse tronquée après, aucune n’ouvrant l’adresse entière.
- Le rendu utilisait le texte brut là où le toucher et la liste de liens
  analysaient le texte assaini. Désormais les trois prennent la même source,
  et le toucher n’accepte que les cellules peintes, pas les marges. La
  sélection, les événements souris et la logique de défilement restent
  indépendants ; le reflow de l’écran alternatif n’a pas été modifié.
- Un changement métrique sans différence du nombre de colonnes/rangées
  invalide désormais le rendu explicitement.

## Validation

Tests JVM de relecture, redimensionnement avec curseur dans le lien,
décoration et cibles autorisées, rupture explicite et OSC invisible. Deux
tests Android vérifient les opérations du Canvas et la grille de toucher à
9, 14, 18 et 24 px, et l’absence de décoration pour du texte masqué, l’écran
alternatif et la souris active. Aucun navigateur, réseau, URL de connexion
réelle ou appareil personnel n’est utilisé par ces tests. La capture reçue
n’établit pas à elle seule si le cas réel est un retour de ligne explicite,
une perte au redimensionnement ou un comportement propre à son émulation.
