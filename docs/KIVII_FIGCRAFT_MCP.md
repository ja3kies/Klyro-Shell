# FigCraft MCP dans Kivii

Dans **Plugins → Paquets → Serveurs MCP**, ou via la recherche `mcp figcraft`.
La fiche est accessible sans index APT et n'apparaît pas dans les paquets
installés. Elle copie la commande Codex, fournit le guide officiel et
n'installe, n'exécute ni n'authentifie rien.

La [distribution ARM64 Linux officielle v0.20.0](https://github.com/storytold/figcraft/releases/tag/v0.20.0)
contient `figcraft-cli`, mais l'ELF vérifié exige
`/lib/ld-linux-aarch64.so.1` (GNU/Linux, pas Android/Termux natif). Aucune
compatibilité proot ou Pixel n'est revendiquée. Le
[guide d'ArtCraft](https://craft.wiki/apps/connect-ai/codex-chatgpt/) explique
les prérequis du poste hôte et les modes du serveur. Le convertisseur
de plugins est un projet séparé.
