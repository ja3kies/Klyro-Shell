# 25 intégrations CLI dans Kivii

Parcours : **Plugins → Packages → Outils CLI**. Les cinq catégories ne chargent
leurs fiches qu’à l’ouverture et une seule catégorie reste dépliée. La recherche
peut trouver le nom APT, le nom courant, l’exécutable ou son usage en français
et en anglais. La liste Installés reste un inventaire et ne revendique pas un
paquet absent.

Le [flux r/CLI](https://www.reddit.com/r/CLI/) et son
[classement du mois](https://www.reddit.com/r/CLI/top/?t=month) ont servi à
identifier des usages, pas à sélectionner des scripts d’installation externes :

- **A** : [Petites habitudes et navigation](https://www.reddit.com/r/CLI/comments/1xnt4px/whats_one_tiny_commandline_habit_that_saves_you_a/).
- **B** : [Markdown en terminal](https://www.reddit.com/r/CLI/comments/1xyjvva/mddog_view_markdowns_in_the_terminal_as_if_youre/)
  et [bases locales dans un TUI](https://www.reddit.com/r/CLI/comments/1x7m7wu/sqlmux_a_tmuxstyle_database_client_for_the/).
- **C** : [Révision Git au clavier](https://www.reddit.com/r/CLI/comments/1x7anqf/i_missed_gitkrakens_graph_and_conflict_screen_so/).
- **D** : [Validation CLI locale](https://www.reddit.com/r/CLI/) et tests rapides
  reproductibles, plutôt que des assistants qui exécutent du code.
- **E** : [Aperçu de synchronisation](https://www.reddit.com/r/CLI/comments/1xg2yc2/lazyrsync_v040_a_tui_for_rsync/)
  et gestion de sessions, fichiers, processus et stockage au clavier.

Dans chaque ligne, la fiche native reprend le véritable paquet APT, propose
l’installation seulement si Kivii confirme le candidat avec son index actif,
puis offre une commande de vérification **à copier**, jamais à exécuter
automatiquement. Les liens mènent à la documentation amont. Les versions
ci-dessous enregistrent une preuve ponctuelle, pas des versions figées dans
l’interface.

| # | Inspiration | Paquet / amont | Usage distinct | Candidat aarch64 | Copie après installation |
|---|---|---|---|---|---|
| 1 | A | [fzf](https://junegunn.github.io/fzf/) · `fzf` | Chercher approximativement dans une liste de fichiers ou de lignes. | `0.75.0` | `fzf --version` |
| 2 | A | [fd](https://github.com/sharkdp/fd) · `fd` | Rechercher des fichiers par nom en respectant les exclusions Git. | `10.5.2` | `fd --version` |
| 3 | A | [zoxide](https://github.com/ajeetdsouza/zoxide) · `zoxide` | Retrouver les dossiers fréquents après une configuration facultative du shell. | `0.11.0` | `zoxide --version` |
| 4 | A | [eza](https://github.com/eza-community/eza) · `eza` | Lister les fichiers avec leur état Git en option. | `0.23.5` | `eza --version` |
| 5 | A | [bat](https://github.com/sharkdp/bat) · `bat` | Lire du code avec coloration syntaxique et numéros de ligne. | `0.27.0` | `bat --version` |
| 6 | B | [Glow](https://github.com/charmbracelet/glow) · `glow` | Lire la documentation Markdown dans le terminal. | `3.1.0` | `glow --version` |
| 7 | B | [hexyl](https://github.com/sharkdp/hexyl) · `hexyl` | Examiner en hexadécimal les octets d’un fichier local. | `0.17.0` | `hexyl --version` |
| 8 | B | [yq](https://mikefarah.gitbook.io/yq/) · `yq` | Interroger et transformer des données de configuration YAML. | `4.54.3` | `yq --version` |
| 9 | B | [Miller](https://miller.readthedocs.io/) · `miller` | Filtrer, grouper et remodeler des tableaux CSV ou TSV. | `6.24.0` | `mlr --version` |
| 10 | B | [SQLite](https://www.sqlite.org) · `sqlite` | Ouvrir et interroger une base SQLite locale. | `3.54.1-2` | `sqlite3 --version` |
| 11 | C | [Lazygit](https://github.com/jesseduffield/lazygit) · `lazygit` | Parcourir les branches, commits, changements indexés et diffs dans une interface Git au clavier. | `0.67.0` | `lazygit --version` |
| 12 | C | [Delta](https://dandavison.github.io/delta/) · `git-delta` | Lire les changements Git côte à côte avec coloration syntaxique. | `0.23.0` | `delta --version` |
| 13 | C | [Difftastic](https://github.com/Wilfred/difftastic) · `difftastic` | Comparer deux fichiers source selon leur structure syntaxique plutôt que ligne par ligne. | `0.72.0` | `difft --version` |
| 14 | C | [GitHub CLI](https://cli.github.com/) · `gh` | Consulter les tickets et pull requests GitHub après connexion. | `2.106.1` | `gh --version` |
| 15 | C | [Git LFS](https://git-lfs.github.com/) · `git-lfs` | Suivre les gros fichiers binaires dans les projets Git compatibles LFS. | `3.8.1` | `git-lfs version` |
| 16 | D | [just](https://just.systems) · `just` | Retrouver et lancer une recette de projet après lecture du justfile. | `1.59.0` | `just --version` |
| 17 | D | [ShellCheck](https://www.shellcheck.net/) · `shellcheck` | Détecter les erreurs de scripts Shell sans les exécuter. | `0.12.0` | `shellcheck --version` |
| 18 | D | [shfmt](https://github.com/mvdan/sh) · `shfmt` | Prévisualiser la mise en forme de scripts Shell. | `3.15.0` | `shfmt --version` |
| 19 | D | [Hyperfine](https://github.com/sharkdp/hyperfine) · `hyperfine` | Comparer les temps d’exécution des commandes que vous choisissez de mesurer. | `2.0.0` | `hyperfine --version` |
| 20 | D | [Tokei](https://github.com/XAMPPRocky/tokei) · `tokei` | Compter les lignes de code, de commentaires et les lignes vides par langage. | `15.0.0` | `tokei --version` |
| 21 | E | [tmux](https://tmux.github.io/) · `tmux` | Diviser un terminal et détacher ses sessions tant que le runtime reste actif. | `3.8` | `tmux -V` |
| 22 | E | [htop](https://htop.dev/) · `htop` | Examiner les processus et l’utilisation des ressources visibles depuis Android. | `3.5.3` | `htop --version` |
| 23 | E | [dust](https://github.com/bootandy/dust) · `dust` | Repérer les dossiers qui occupent le plus de stockage. | `1.2.8` | `dust --version` |
| 24 | E | [rsync](https://rsync.samba.org/) · `rsync` | Prévisualiser ou synchroniser les arborescences que vous choisissez. | `3.5.2` | `rsync --version` |
| 25 | E | [Zstandard](https://github.com/facebook/zstd) · `zstd` | Compresser ou décompresser des fichiers locaux avec Zstandard. | `1.6.0` | `zstd --version` |

## Vérifications et limites

- Le ZIP ARM64 du bootstrap est celui épinglé par Kivii, SHA-256
  `964e0473a9fa881600927c0151b99896089fb595b81afdcd74b1a6743b8b5889`.
  La source active et la clé sont lues de ce ZIP, pas d'une source ajoutée à
  l’application. La source est le
  [miroir Cloudflare de Termux Main](https://packages-cf.termux.dev/apt/termux-main/).
- Le [InRelease](https://packages-cf.termux.dev/apt/termux-main/dists/stable/InRelease)
  du 7 décembre 2026 à 14:45:16 UTC a été vérifié avec la clé du bootstrap,
  empreinte `CC72CF8BA7DBFA0182877D045A897D96E57CF20C`. Les empreintes signées
  de `Packages.gz` et de `Contents-aarch64.gz` concordent (respectivement
  `0ec4e20104bdf9b54ae413c7a609acf4de10c30d3f08a9d183fe2ba1ac77bde3` et
  `0fa77973f001c933ca90073542c5fa3c18a38332d8d130c27c549168a91f890d`).
  Les 25 exécutables correspondent aux bons paquets dans le contenu signé.
- APT hôte, configuré en aarch64 avec l’index vérifié et le statut dpkg sorti
  du bootstrap : 25/25 candidats exacts acceptés par le parseur Java utilisé
  en production, et 25/25 simulations de résolution réussies sans retrait.
  Une simulation ne télécharge ni n’installe un paquet. Cette preuve ne
  valide pas le lancement dans PRoot Android ou sur le Pixel.
- Pas de script Reddit, de nouveau dépôt APT, d’alias ajouté au shell, de
  paramètre Git changé, de compte connecté, de modèle téléchargé, ou de
  binaire embarqué. zoxide nécessite son propre parcours de configuration
  facultatif ; GitHub CLI nécessite une connexion pour les opérations distantes ;
  les vérifications de version fournies n’ont pas besoin de ces opérations.
- Les deux tests Android ciblés vérifient la fiche hors ligne qui ne ment pas
  sur l’installation et la fiche obtenue par recherche avec un candidat contrôlé.
  Ils ne sollicitent aucun réseau ni installation réelle.
