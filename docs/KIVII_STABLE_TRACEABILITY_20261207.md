# Kivii — contrôles avant Stable (7 décembre 2026)

Le canal Preview sert `0.4.24-dev.2213.1` (`221332`, `9f032888b5626`). Aucune des validations ci-dessous ne publie de Stable. Un résultat sur émulateur ne vaut pas validation physique sur Pixel.

| Demande | Code / preuve de test | App Updates confirmé |
| --- | --- | --- |
| Plugins depuis Terminal et inventaire / mises à jour APT, npm, pip | `8fcf66c`, `7c64211` ; build signé `47744037996` | Preview 2213.1 |
| Boutons par action, 25 outils CLI, graphique Braille | Branche cumulative `6410179` ; lots fonctionnels précédents ; suite Réglages annulée sur cette révision. | Non |
| Android « Ouvrir avec » (lecture, pas d’exécution) | `7ce32be` puis test corrigé dans `332efa7` ; les trois cas doivent passer dans le même lot. | Non |
| Apprendre : audit de parité manuellement et avec IA, prompt uniquement côté IA | `ed82bbd` ; 10 cas émulateur dans `47892461445`. | Non |
| Liens entiers quelle que soit la taille de police | `5a032` ; tests de rendu et de toucher ; 16 cas navigation verts dans `47895344198` ; un cas clavier échoue par attente de focus dans le lot suivant. | Non |
| Remplacer le lime par `#0007FF`, y compris le logo | `6410179` ; build ARM64, gate rapide et navigation verts ; reste l’ensemble des tests de réglages et la comparaison visuelle. | Non |
| Workspaces : sessions actives séparées, réouverture et transitions | `61bec7a` ; trois scénarios Android spécifiques passent ; 18/19 pour la suite, échec clavier liens ; à revérifier dans le lot suivant. | Non |
| Sélecteur de couleurs reproduit à partir de la capture | Candidat de validation : sélecteurs natifs, opacité, Hex/RGB, pipette locale et grille ; captures clair/sombre et vérification prévues par CI. | Non |
| Suggestions Bash (flèche droite sans exécuter) | Prototype `ffd08d3` séparé, 24 tests précédemment ; réunir et retester en cumulatif, vérifier sur ARM64. | Non vérifié |
| Migration Termux et autorisation générale de stockage | Plan de rapprochement côté paquets, parité de commande travaillée ; parcours réel de copie, permission et validation Pixel à fermer. | Non vérifié |

Publication : comparer commits et liste des demandes au binaire signé exact, contrôler signature, SHA-256, monotonicité et le canal réellement servi ; ne pas promouvoir de Stable sans ses contrôles ni l’approbation du candidat exact.
