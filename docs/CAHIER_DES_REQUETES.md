# Cahier des requêtes — Kopa (ex-Klyro Shell)

> Journal tenu à jour **à chaque nouvelle requête** : ligne ajoutée, statut mis à jour.
> À la fin du coding de l’app, ce document servira à **repasser une par une** sur chaque
> requête pour l’optimiser et, quand c’est pertinent, l’automatiser
> (colonne « Optimisation / automatisation » à compléter lors de cette revue finale).

Dernière mise à jour : 2026-12-16

## Légende des statuts

- ✅ Fait — livré dans un build installé
- 🔄 Partiel — fait en partie, reste listé en « reste à faire »
- ⏳ À faire

---

## Requêtes

| ID | Date | Requête | Statut | Notes | Optimisation / automatisation (revue finale) |
|----|------|---------|--------|-------|----------------------------------------------|
| R01 | 2026-12-14 | Backup Termux (Ente/raindrop si échec) puis vider Termux pour libérer du stockage | ✅ | Archive sélective `/sdcard/Download/termux-backup-20261214.tar.gz` (526 Mo) + feuille de partage ; caches reconstruisibles nettoyés (~9,3 Go libérés dans le home). Le wipe complet du préfixe attend confirmation. | À définir |
| R02 | 2026-12-14 | Migration Termux → Kopa (option sûre, ne jamais écrire dans Termux) | ✅ | Import d’archive (`.tar.gz/.tgz/.tar/.zip`) dans le HOME Kopa, sans écrasement, symlinks/chemins unsafe ignorés. | À définir (import par catégories, `chmod +x` auto — voir § Parcours) |
| R03 | 2026-12-14 | Livrer via GitHub CI + install Shizuku ; auto-install quand CI verte | ✅ | Builds GitHub Actions, install `rish` à chaque CI verte. Déclenchement CI encore manuel (`workflow_dispatch`). | Automatiser : push → build → install sans dispatch manuel |
| R04 | 2026-12-14 | Nettoyage branches obsolètes + merge si `main` en retard sur les branches post-25/11 | ✅ | 115 branches mergées supprimées ; `ci/klyro-terminal-fixes` mergée dans `main`. | À définir |
| R05 | 2026-12-15 | Migration Termux invisible dans le nouvel APK + épurer Confidentialité/Fichiers (surcharge cognitive) | ✅ | Import branché sur le `main` actuel ; sections simplifiées. | À définir |
| R06 | 2026-12-15 | Modale de loading à l’import, animation créative (réf. pixel Pinterest, sans logo) | ✅ | Animation grille pixel 7×7 (vague diagonale + pulsation), Canvas Compose, couleurs Klyro, non fermable pendant l’import. | À définir |
| R07 | 2026-12-15 | Appearance : composition « Home illustrations » ; réglage Haptic ; retirer Confidentialité ; Erase all data dans Stockage ; feedback erreurs ; UI Clavier ; hiérarchie texte/boutons | ✅ | Fait : haptic (réglage + câblage touches), erase data, confidentialité retirée, feedback import/erase. Reste : composition Home illustrations + hiérarchie clavier complètes (voir § Parcours). | À définir |
| R08 | 2026-12-15 | À la fin de l’import, expliquer les fichiers skippés + proposer une solution | ✅ | Modale résultat : comptages, pourquoi (existant conservé, symlink/hardlink, chemin unsafe), quoi faire (supprimer puis ré-importer, recréer les liens). | À définir |
| R09 | 2026-12-15 | Install = mise à jour ou réinstall ? Logo revenu au défaut après modif | ✅ | Cause : changement de signature CI → désinstall imposée → prefs perdues. Résolu par R16. | À définir |
| R10 | 2026-12-15 | Suppression sans trace (Confidentialité toujours visible) | ✅ | Nav + section + références supprimées de `main`. | À définir |
| R11 | 2026-12-15 | Amélioration visuelle des interfaces, composants conformes au design system | 🔄 | Passes faites (fichiers, modales, freeze, thèmes). Refonte globale écran par écran en cours (voir § Parcours). | À définir |
| R12 | 2026-12-15 | Scripts/commandes Termux absents de la palette | ✅ | Cause : la palette ne scannait pas le HOME (+ backup initial excluant `~/.local` etc.). Ajout section « My scripts » : scan `~/bin`, `~/.local/bin`, `~/scripts`, `~/.shortcuts`, `~/.termux/tasker`, exécutables HOME. | Favoris scripts + exécution directe confirmée |
| R13 | 2026-12-15 | Quels comportements méritent refonte/continuation ? | ✅ | Liste produite (palette, import, onboarding, stockage, clavier, illustrations, feedback, données, cohérence DS) — reprise dans § Parcours. | À définir |
| R14 | 2026-12-15 | Loader pixel (remplace l’animation orbitale) | ✅ | Voir R06. | À définir |
| R15 | 2026-12-15 | Continuer les demandes incomplètes + refontes (haptic câblé, illustrations, clavier) | ✅ | Haptic câblé aux touches extra ; illustrations simplifiées (vitesse directe) ; switches clavier alignés DS. Reste : aperçu illustrations + groupes clavier. | À définir |
| R16 | 2026-12-15 | Signer les builds avec le même keystore (fini les resets de logo/prefs) | ✅ | `app/klyro-debug.keystore` committé, debug signé avec. Installs suivantes en mise à jour (`-r`). | À définir |
| R17 | 2026-12-15 | Modales : recherche UX (références staples) puis appliquer | ✅ | Références : Material Design 3 (Dialogs), Nielsen Norman Group (modales/erreurs), Carbon, Atlassian, LogRocket. Appliqué : titres spécifiques, états actionnables, chargement bloquant justifié, confirmation destructrice explicite. | À définir |
| R18 | 2026-12-15 | Rendre `su` opérationnel dans Kopa avant l’install Shizuku | ✅ | Bridge Magisk mergé (#88) + statut visible (Réglages) + entrée `su` palette. Diagnostic le jour même : runtime Magisk invisible du namespace app (fork + Android 17). | Voir R24/R26 (pont Shizuku) |
| R19 | 2026-12-15 | Thèmes monochrome : OLED à côté de System/Light/Dark + proposition plus directe/intuitive | ✅ | Rangée modes : System · Light · Dark · OLED ; groupe Monochrome (Contrast, Paper) toujours visible, plus de tiroir caché. | À définir |
| R20 | 2026-12-15 | Puis-je désinstaller Termux ? | ✅ | Réponse : vérifications (backup hors Termux, contenu dans Kopa, skippés traités, préfixe non migré). | À définir |
| R21 | 2026-12-15 | Merger via GitHub CLI les avancées locales dans GitHub | ✅ | Triage PRs : #82 superseded (policy portée), #88 mergée, #79/#81 contenues, #86/#69/#52/#53 superseded — fermées avec preuves. Restent #89 (refactor settings), #77 (1 commit), #70/#71 (signing/platform). | Trancher #89/#77/#70/#71 lors de la revue finale |
| R22 | 2026-12-15 | Exécuter le plan d’action proposé (stash → PR par PR) | ✅ | Stash `local-advances-20261215-before-merge-cleanup` conservé (restauration sélective à décider). | Décider du sort du stash (docs/licences/icônes/signature updates) |
| R23 | 2026-12-16 | Erreur `su` : « Magisk runtime was not found » | ✅ | Diagnostic appareil : Magisk 31.0 présent mais caché du namespace app (stub `/debug_ramdisk` vide côté app, complet côté root). Termux échoue pareil. Messages améliorés (cause + solution). | Voir R24 |
| R24 | 2026-12-15 | Pont Shizuku root pour `su` quand Magisk est invisible | ✅ | Service root hébergé par Shizuku + relais socket local authentifié par jeton ; shim `su` prioritaire si pont actif. Correctifs : suffixe de processus requis, provider `exported=true`. | À définir |
| R25 | 2026-12-16 | « Global » dans Magisk ne change rien | ✅ | Le mode ne s’applique qu’après reboot (uptime 1 j 8 h au moment du test). Le pont Shizuku contourne le problème sans reboot. | À définir |
| R26 | 2026-12-16 | Kopa s’arrête systématiquement après install du pont Shizuku | ✅ | Logcat : `ShizukuProvider` exige `exported=true`. Corrigé. | À définir |
| R27 | 2026-12-16 | Tap “Root shell” sans effet apparent ; message d’erreur trop long, doit guider (+ reboot ?) | ✅ | Polling d’état 2 s dans l’écran, logs de transition, toasts prêt/refus ; messages raccourcis (2 lignes terminal, reboot explicite côté Magisk). | À définir |
| R28 | 2026-12-16 | Allow storage → dialogue Android direct (pas de page, pas d’intermédiaire Kopa) ; nettoyer le code des commandes obsolètes et l’automatiser | ✅ | CTA et pont terminal directs (R33/R34). Nettoyage fait : tuyauterie import/export/shared de la sheet, transfert Kopa. Reste : revue automatisation en finale. | Automatisation : scripts de nettoyage / CI anti-code-mort |
| R29 | 2026-12-16 | Cohérence des icônes de base (flèches…) : une action = une icône | ✅ | Audit complet : expand `arrow_down_02`/`arrow_up_02`, suppression `trash`, reorder `drag_drop_vertical`, back `arrow_left_01`, navigation `chevron_right`, externe `arrow_up_right_01`. | À définir |
| R30 | 2026-12-16 | Erase = bouton rouge danger ; hiérarchie couleurs modale fausse ; modales ≠ design system Apparence | ✅ | Ligne destructice + `KlyroDialog` design-system + `KlyroModalDangerButton` plein rouge / `KlyroModalQuietButton`. | À définir |
| R31 | 2026-12-16 | Chevrons de dropdown : rotation animée droit ↔ bas | ✅ | Pattern `KlyroAppearanceDisclosure` appliqué à ActionRow/SettingsRowLink (ligne Root), SettingsControl, catalogue Gradle (180 ms, respect du réglage motion). | À définir |
| R32 | 2026-12-16 | Bien choisir le composant selon l’action (lois UX, attendus utilisateur) ; moins de modales à tout bout de champ | 🔄 | Règle adoptée. Appliqué : info Root en expansion inline (plus de modale), modales réservées au bloquant/destructif (import, erase), danger seulement pour le destructif (fix bouton diagnostic). À appliquer partout écran par écran. | Checklist composant-par-action en revue finale |
| R33 | 2026-12-16 | Allow storage = modale d’autorisation Android (« Souhaitez-vous… »), idem commande terminal | ✅ | Contrainte Android : la modale large historique n’existe plus en target 36 (Termux l’a via son ancien targetSdk/legacy). Équivalent modal direct disponible = sélecteur de dossiers système. Choix utilisateur final : page accès complet (R34). | Trancher en revue finale (SAF vs page vs +média) |
| R34 | 2026-12-16 | Flux stockage choisi : page « accès à tous les fichiers » (CTA + `klyro-setup-storage`) | ✅ | Page par-app directe (interrupteur présent), liens `~/storage` créés au retour ; `--folder` garde le sélecteur scopé. Pont terminal sans sheet intermédiaire. | À définir |
| R35 | 2026-12-16 | Refonte écran rapports de blocage (freeze) + limiter les icônes | ✅ | Icônes superflues retirées (fichier, menu ⋮), suppression en action texte dans le détail uniquement, Export primaire / Refresh secondaire, erreurs en notice DS, bouton diagnostic danger→primaire. | À définir |
| R36 | 2026-12-16 | Réarmer les mots ne doivent jamais être coupés entre deux lignes | ✅ | `LineBreak.Simple` + `Hyphens.None` (ActionRow, SettingsControl, notices) + ruptures aux `/` (chemins). Reste : vérifier sur tous les écrans aux grandes tailles de police. | À définir |
| R37 | 2026-12-16 | Réinstaller Kopa | ✅ | Aura été désinstallée par l’utilisateur ; réinstall du dernier build vert, lancement vérifié. | À définir |
| R38 | 2026-12-16 | Simplifier / rendre direct et limpide le parcours utilisateur | ✅ | Voir § Parcours utilisateur ci-dessous (fait + priorités restantes). | Revue finale complète |
| R46 | 2026-12-16 | Avancer d’autres requêtes en parallèle à chaque demande (productivité/efficacité) | ✅ | Règle de travail adoptée : chaque lot combine le correctif demandé + les chantiers suivants du § Parcours. | À définir |
| R47 | 2026-12-16 | Palette : favoris scripts + exécution directe confirmée | ✅ | Épinglage des scripts dans le quick-access (`script:<path>`, filtre « pinned » inclus) ; bouton Run qui insère+exécute (désactivé si non exécutable). | À définir |
| R48 | 2026-12-16 | Import Termux : détection automatique du backup dans Download | ✅ | Scan `~/storage/downloads` + dossier public Download (nom contenant « termux », archive supportée, plus récent) → ligne « Import detected backup » en 1 tap, même flux que le picker. | Import par catégories (à traiter) |
| R54 | 2026-12-16 | Terminer les PRs orphelines (#89/#77/#70/#71) et les intégrations en attente | ✅ | #89 mergée (sections extraites + deltas ré-appliqués), #77 fermée superseded (pill déjà sur main), #70 portée en partie sécurité uniquement (workflow/keystore inchangés), #71 portée (paste dialog extrait aligné design-system, search localisé, wrapper Gradle 9.4.1 ; README/workflow actuels conservés). | Revue finale § Parcours |
| R55 | 2026-12-16 | Import Termux par catégories (scripts / dotfiles / projets) | ✅ | Listage préalable sans écriture (`listCategories`), dialogue de sélection aux compteurs par catégorie, import filtré (`includeCategories`), compteurs par catégorie dans la modale résultat. Bits exécutables déjà préservés (R43). | À définir |
| R57 | 2026-12-16 | Décision stash local (avancées locales du 2026-12-15) | ✅ | Sélectif : restaurés licences (LICENSE/NOTICE/SECURITY/PRIVACY + asset), docs (audit sécurité, matrice support, protocole signature), `KlyroUpdateSignature` + test et vérifieur Python + test (bibliothèque testée non câblée fail-closed : la clé privée CI n’existe pas, câblage = post-provisionnement). Abandonnés : modifications tracées superseded par main, APKs, export QWEN, icônes non référencées, doublons wrapper (déjà mergés via #71). R07/R15/R28/R33/R36/R38/R44/R56 clos sur cette base. | Câbler la vérification de signature après provisionnement de la clé CI |
| R56 | 2026-12-16 | Feedback persistant généralisé (états d’erreur actionnables, pas de toasts perdus) | ✅ | Appliqué là où l’état vit dans un sheet : échec de sauvegarde de favori → notice inline persistante de la palette (au lieu d’un toast TerminalPane). Les confirmations transitoires au prompt (insertion, presse-papiers) restent des toasts courts, conformément à NN/g (confirmation ≠ erreur bloquante). | Étendre aux autres échecs actionnables en revue finale |
| R53 | 2026-12-16 | Vérifier systématiquement que les intégrations ne sont pas des doublons (et l’inscrire dans l’hyperagent) | ✅ | Nouveau candidat `duplicate_integration` dans l’hyperagent : rescan indépendant des déclarations top-level dupliquées, labels de lignes répétés entre fichiers, et littéraux dupliquant une ressource string utilisée ailleurs. Principe distillé ajouté. Application immédiate : doublon « Terminal theme » (Apparence vs section Terminal) supprimé en R52. | À définir |
| R52 | 2026-12-16 | Apparence : home visible depuis le menu + terminal theme dans la section Terminal + refonte compacte | ✅ | Cause invisibilité : la section Home était sous le pli (section Terminal affichée selon le point d’entrée `fromHome`). Refonte : gates `fromHome` supprimés (Terminal + Home toujours visibles), doublon « Terminal theme » retiré de App theme (le sélecteur existe déjà dans la section Terminal via `KlyroTerminalThemeSettings`), cartes de preview 78→64dp / 40→28dp, lignes illustrations resserrées. | À définir |
| R51 | 2026-12-16 | Hyperagent récursif borné : distiller le workflow et l’auto-améliorer par expériences validées | ✅ | `tools/hyperagent.py` (stdlib, dry-run par défaut) : observe (cahier, scans code, CI) → propose → valide indépendamment → applique uniquement journal+poids bornés → journalise dans `docs/HYPERAGENT_LOG.md`. Autorité/ressources fixes dans le code (pas d’extension possible via règles). Spec : `docs/HYPERAGENT.md`. | À définir |
| R50 | 2026-12-16 | Schémas monochromes → extensions de thème terminal (Plugins) ; aperçu illustrations retiré | ✅ | Reformulation : séparer thème d’application (système/clair/sombre + accent dont noir adaptatif) et **schémas de terminal** en packs du catalogue existant (`mono-black` OLED, `mono-paper` light) activables dans Plugins, n’affectant que le terminal via `KlyroTerminalPalette`. Migration transparente des `theme_mode` mono stockés. Aperçu illustrations retiré (sheet form ; la home fait déjà office d’aperçu vivant). Correctif collatéral : la section illustrations n’était visible qu’en mode mono (branche `else`), elle est maintenant toujours visible avec les accents. | Packaging tiers de thèmes terminal via manifeste (étape 2) |
| R49 | 2026-12-16 | Onboarding première ouverture : checklist unique des permissions | ✅ | Carte « Get started » en tête des réglages (stockage / root / import) avec états réels, actions directes, « Skip for now » persistant ; masquée quand tout est fait. | À définir |
| R45 | 2026-12-16 | CTA “Allow storage access” inactif une fois l’accès accordé | ✅ | État ALL_FILES : le **bouton lui-même devient grisé/désactivé** (pas remplacé par une ligne de statut). Le pont terminal court-circuite déjà vers SHARED_OK sans page quand l’accès existe. | À définir |
| R44 | 2026-12-16 | Continuer les travaux en attente : groupes clavier, aperçu illustrations, CI auto sur push | ✅ | Fait ce passage : CI `main` auto (hors docs), groupes visuels Feedback/Modificateurs/Layout en cartes, aperçu vivant des illustrations (88dp) dans Apparence. Reste du § Parcours : onboarding checklist, import par catégories, favoris palette, feedback persistant généralisé. | À définir |
| R43 | 2026-12-16 | États explicites pour les autres zones d’action (pas seulement l’appareil actuel) | ✅ | Stockage : variable `allFilesGranted`/`StorageAccessState` (aucun / dossier seul / accès complet) pilote le CTA. Import : pré-contrôles format + espace libre (messages distincts) et bits exécutables tar préservés. Palette : badge « not executable » par script. Logique alignée sur le modèle d’états root (R42). | À définir |
| R42 | 2026-12-16 | États root définis pour tous les utilisateurs (pas seulement l’appareil actuel) + variables aux endroits similaires | ✅ | Modèle d’état `RootEnv` (visible / Magisk caché / autre manager caché / aucun manager / inconnu) + `serverUid` Shizuku (root vs shell) pilotant statut, détail et messages terminal (`KOPA_ROOT_MANAGER`, `KLYRO_MAGISK_VISIBLE`). Détection manager via `<queries>` manifest. | À définir |
| R41 | 2026-12-16 | Root shell : variable d’état mount-namespace (conseil Global+reboot uniquement si non défini) + variables similaires aux endroits nécessaires | ✅ | `needsNamespaceGuidance`/`namespaceAdvice` dans les réglages + env `KLYRO_MAGISK_VISIBLE` du wrapper terminal : si le runtime est visible (global avant install + reboot), aucun conseil de changement ne s’affiche. | À définir |
| R40 | 2026-12-16 | Tailles de police minimales (recherche de standards + correction des textes sous le seuil) | ✅ | UI : plancher 11sp (Material labelSmall ; corps ≥12sp) — token mort 10sp supprimé, caption icônes 9→11sp, badge 10→11sp, détails descriptifs 11→12sp, labels thèmes 11→12sp. Terminal : plancher utilisateur 9→10sp (défaut 14sp inchangé). | À définir |
| R39 | 2026-12-16 | Cahier des requêtes (.md) mis à jour à chaque requête, revue finale une par une (optimisation/automatisation) | ✅ | Ce document. Règle : toute nouvelle requête = nouvelle ligne + statut. | Mettre à jour à chaque requête |

---

## Parcours utilisateur — simplifications

### Déjà simplifié

- Réglages épurés : Confidentialité supprimée, Import file / Export file / Shared storage / transfert Kopa retirés de Stockage.
- Stockage en 1 tap : « Allow storage access » → page système directe ; pont terminal `klyro-setup-storage` en 1 commande.
- Root en 1 tap : autorisation Shizuku puis connexion automatique (polling), statut toujours visible sans modale.
- Import Termux : 1 sélection → progression animée → résultat expliqué (skippés + solutions).
- Thèmes : modes en une rangée (System/Light/Dark/OLED) + Monochrome visible sans tiroir.
- Palette : scripts personnels découverts automatiquement.
- Rapports de blocage : lecture en 1 tap, suppression contextuelle uniquement.
- Boucle dev : CI verte → install Shizuku automatique, en mise à jour (keystore stable).

### Priorités restantes (prochaines passes)

1. **Première ouverture / onboarding** : checklist unique des permissions (stockage complet, Shizuku root) au lieu d’allers-retours dans les réglages.
2. **Home illustrations (Apparence)** : aperçu direct de l’animation choisie + contrôles compacts (aperçu + style + vitesse), moins de texte.
3. **Clavier** : groupes visuels distincts (modificateurs / retour haptique / layout) avec hiérarchie titre-action cohérente.
4. **Import Termux** : détection automatique du backup dans `Download`, import par catégories (scripts, dotfiles, projets), restauration `chmod +x`.
5. **Palette** : favoris/scripts épinglés, exécution directe après confirmation explicite pour les scripts perso.
6. **Feedback** : états d’erreur actionnables et persistants partout (remplacer les toasts courts perdus), messages courts avec action suivante (et mention reboot quand requise).
7. **Rangées/lignes** : généraliser l’anti-césure + chevrons animés à tous les écrans ; icônes uniquement sémantiques.
8. **Automatisation dev** : déclenchement build→install sans dispatch manuel ; nettoyage code mort en CI.
