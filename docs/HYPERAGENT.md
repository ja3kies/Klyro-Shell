# Hyperagent — workflow distillé et auto-amélioration bornée

Executable : `tools/hyperagent.py` (Python stdlib uniquement, aucun appel LLM).

## Procédure distillée du workflow de session

1. **Observer** : lire le cahier des requêtes, l’état git/CI, scanner le code
   (tailles de police, symboles morts, icônes, déclencheurs CI).
2. **Distiller** : principes ci-dessous, extraits des échecs/corrections réels.
3. **Proposer** : candidats d’amélioration pondérés (poids dans
   `tools/hyperagent_rules.json`).
4. **Valider indépendamment** : chaque candidat est re-vérifié par un rescan
   séparé du code ; hygiène (`py_compile`, `git diff --check`) systématique.
5. **Appliquer** (mode explicite uniquement) : journal d’expérience +
   ajustement borné des poids. Aucun code source modifié par l’agent.
6. **Enregistrer / réfléchir** : résultats consignés dans
   `docs/HYPERAGENT_LOG.md` ; les poids évoluent de ±0,05 par résultat,
   bornés à [0,05 ; 0,95].

## Principes distillés

- Variables d’état avant textes d’orientation (branches sur l’état réel).
- Un composant canonique par action (danger = destructif, modale = bloquant/
  destructif, info = inline).
- Pas de coupure de mot (Simple/None, ruptures aux séparateurs).
- Planchers texte : UI 11sp (descriptif 12sp), terminal 10sp.
- Icônes : une action = une icône (expand = chevron rotatif animé).
- CI verte → installation Shizuku (étape appareil hors autorité de l’agent).
- Une ligne de cahier par requête, statut tenu à jour.
- Boucle compile→erreur exacte→cause racine→correctif→CI.
- Anti-doublon : avant toute intégration, vérifier qu’aucun composant, état,
  label ou store équivalent n’existe déjà (déclarations, labels de lignes,
  littéraux dupliquant une ressource string utilisée ailleurs).
- Étudier les implémentations Termux upstream avant de réécrire une
  fonctionnalité terminal/root (réutiliser les mécanismes éprouvés).

## Frontières d’autorité (fixes, non modifiables par l’agent)

- Défaut = **dry-run** (aucune écriture).
- `--apply-safe-docs` : append à `docs/HYPERAGENT_LOG.md` + poids dans
  `tools/hyperagent_rules.json` uniquement. Jamais : code source, manifestes,
  workflows, matériel de signature, historique git, appareil, réseau
  (sauf lecture CI explicite `--ci-readonly`).
- Ressources bornées : 20 candidats, 30 s par contrôle, pas d’appels LLM.

## Usage

```bash
python3 tools/hyperagent.py                 # dry-run, rapport JSON stdout
python3 tools/hyperagent.py --ci-readonly   # + statut CI en lecture seule
python3 tools/hyperagent.py --apply-safe-docs  # journal + poids bornés
```
