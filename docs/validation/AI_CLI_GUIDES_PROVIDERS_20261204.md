# Outils et fournisseurs IA dans Packages

- **Paquets APT** : Codex CLI, AIChat, llama.cpp et Ollama. L’index APT
  authentifié et les contrôles d’installation existants restent la seule
  voie d’installation depuis le catalogue. Le catalogue ne lance aucun
  agent, n’ajoute aucun dépôt et ne télécharge aucun modèle.
- **Fournisseurs** : DeepSeek et OpenRouter ouvrent un guide officiel ou
  la fiche AIChat. La compatibilité de configuration est documentée
  par [AIChat](https://github.com/sigoden/aichat/blob/main/config.example.yaml).
  Aucun compte, clé ou donnée de projet n’est demandé dans le catalogue.
- **Guides seuls** : [Antigravity CLI](https://antigravity.google/docs/cli/getting-started?app=antigravity),
  [Claude Code](https://code.claude.com/docs/en/setup),
  [OpenCode](https://opencode.ai/docs) et
  [OpenRouter Ori](https://learn.openrouter.ai/courses/get-started-with-ori/connect-your-agent).
  Ce sont des fiches de découverte, pas des entrées à installer. Google
  [fournit des binaires Android pour Termux depuis v1.2.15](https://antigravity.google/docs/changelog?tab=cli) ;
  la compatibilité dans l’environnement de Klyro reste à confirmer.

Les archives ARM64 `llama-cpp 1.1.0` et `ollama 0.40.21` ont été comparées
aux empreintes de l’index Termux signé. Le paquet contient respectivement
`llama-cli` et `ollama`. Le catalogue n’épingle pas ces versions. Le paquet
APT `goose` a été écarté : c’est l’outil de migration SQL de Pressly, pas
l’agent de programmation Block Goose.

## Vérification Android encore nécessaire

Dans KlyroTest, rafraîchir l’index, installer volontairement les paquets
si l’espace est suffisant, vérifier `llama-cli --version` et
`ollama --version`. Tester séparément l’inférence avec un petit modèle
compatible et le compte fournisseur dans AIChat, sans partager les clés.
Dans la liste Installés, aucune fiche guide ou fournisseur ne doit
apparaître. Sans index signé, aucune fiche guide ne doit créer de
commande d’installation, et les paquets APT ne sont pas installables.
