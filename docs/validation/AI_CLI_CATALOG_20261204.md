# CLI IA dans Plugins

Dans **Plugins → Packages → CLI IA**, Codex CLI et AIChat sont des outils
du terminal, pas des extensions Klyro. Le catalogue ne connecte aucun
compte, ne démarre aucun agent et ne télécharge aucun modèle. Le bouton
Installer réutilise la vérification des versions et du dépôt APT existante ;
un candidat absent de l’index authentifié ne peut pas être installé par ce
bouton. Aucun npm, installateur shell ou dépôt tiers ajouté.

## Preuves et limites

L’index ARM64 du dépôt Termux principal a été vérifié avec la clé Termux
épinglée et le SHA‑256 de Packages.gz dans son InRelease signé. Dans ce
snapshot, `codex 0.173.0` et `aichat 0.30.0-1` ont un paquet ARM64 : archives
téléchargées, SHA‑256 comparé aux entrées authentifiées, fichiers
`bin/codex` et `bin/aichat` vérifiés dans la liste des fichiers des paquets.
Ces versions ne sont pas forcées par Klyro : l’index actif fait foi.

Sources amont : [Codex CLI](https://github.com/openai/codex) et
[AIChat](https://github.com/sigoden/aichat), dont la documentation décrit
l’installation Termux. La disponibilité du paquet ne prouve pas le
démarrage, la connexion au fournisseur, ni le fonctionnement dans l’espace
Private Termux de Klyro. OpenCode et Claude Code ne sont pas ajoutés comme
installations automatiques dans cette passe.

## À tester sur Pixel

1. Sur un profil de test, ouvrir Plugins → Packages et rafraîchir l’index.
2. Ouvrir les deux fiches, vérifier le dépôt, la version affichée et l’état.
   Installer d’abord AIChat puis Codex, si l’espace disponible le permet.
3. Vérifier l’état Installé, puis lancer `aichat --version` et
   `codex --version` dans le terminal Klyro. Ne pas saisir de clé dans le
   chat ni dans le catalogue. Le test fournisseur est séparé et volontaire.
4. Filtrer la liste et vérifier que chaque CLI apparaît une seule fois.
   En l’absence d’index authentifié, aucune installation ne doit être proposée.
