# Kopa : cœur de sauvegarde et restauration de projet

Ce lot ne change aucun écran, identifiant, package, ni protocole d’App Updates.
Il complète, sans le remplacer, le format séparé de transfert des métadonnées.

## Formats v1 et v2

Une sauvegarde contient un sous-arbre **expressément choisi** sous
`HOME/projects/`, et seulement les fichiers réguliers en UTF-8 dont le type
figure dans une liste positive (code source et documentation texte). Les
dossiers vides, fichiers cachés, liens, clés usuelles, répertoires de build,
archives et configurations brutes, binaires et données de la session sont hors
périmètre. Rien n'est exécuté ou restauré avec les permissions d'origine.

La v2 conserve en plus les `AndroidManifest.xml` des ensembles de sources,
les ressources Android XML et `gradle/libs.versions.toml`. Ces fichiers restent
des octets UTF-8 : aucun parseur XML ni Gradle n'est lancé à l'import. Un export
sans ces entrées reste en v1 ; les nouveaux lecteurs acceptent les deux versions.
La v2 ne contient ni wrapper ou scripts exécutables, ni fichiers d'identifiants,
ni médias binaires. Une archive peut être importable sans être compilable :
contrôler l'aperçu et les entrées écartées avant de changer d'identifiant.

Aucun filtre ne peut certifier l’absence de secrets dans un fichier de code ou un
README. L’intégrateur doit afficher cette limite avant l’export, laisser
l’utilisateur vérifier le périmètre, et préférer un document local choisi dans
Android. Ce format n’est ni chiffré ni signé : SHA-256 détecte les altérations,
pas l’identité d’un émetteur.

## Flux côté Android (à brancher)

1. Proposer un sélecteur interne, limité aux dossiers de projet (sans raccourci
   vers HOME ni « Tout sélectionner »). Pendant l’export, utiliser le HOME réel
   déjà obtenu depuis les chemins de l’application et un cache privé ; aucune
   racine ne doit provenir d’un champ libre ou d’un document importé.
2. Préparer l’archive en tâche de fond, puis montrer nombre de fichiers, octets
   et entrées écartées. Ne lancer `CreateDocument` qu'après la décision
   explicite d'enregistrer l'archive. Expliquer qu'une entrée écartée peut être un
   dossier entier. Fermer flux et effacer le temporaire en fin de parcours.
3. `OpenDocument` ouvre un fichier local. Appeler `preview` en tâche de fond :
   il ne réserve ni chemin ni espace de travail. Afficher noms, octets et
   avertissement concernant le contenu. Aucun bouton implicite sur retour.
4. Après **Restaurer dans un nouveau dossier**, ouvrir un second flux et passer
   l’aperçu immuable à `restore`. Le moteur vérifie à nouveau les données et le
   manifeste, charge en staging privé et réserve un nom neuf sans remplacement.
   Fournir une racine d’aperçu/restauration dans le stockage app contrôlé, hors
   montage du shell ; ne pas passer la racine HOME ni un chemin externe. En cas
   de conflit, demander un autre nom, jamais une autorisation d’écraser.
5. Pour rendre le dossier actif en terminal, ajouter séparément une action
   explicite de promotion dans un **nouveau** workspace, testée sur Android.
   Ne pas traiter la présence d’un dossier de staging comme une restauration
   terminée. Ne restaurer aucun fichier sur `onCancel` ou après rotation sans
   confirmation valable ; ne reprendre aucun transfert automatiquement.

Vérifications : seuils de 500 fichiers, 32 Mio par fichier et 128 Mio en tout,
comme la politique de transfert SAF existante ; profondeur, entrées parcourues,
noms et collisions sous quotas. Le format n'est pas compressé, et l’import ne
peut pas suivre un lien encodé. Les lectures export ouvrent chaque sous-dossier
par des poignées de répertoire avec NOFOLLOW_LINKS. La plateforme expose
[SecureDirectoryStream dès l’API 26](https://developer.android.com/reference/java/nio/file/SecureDirectoryStream),
mais son support dépend du fournisseur : en son absence, l’export refuse
d’avancer sans repli moins sûr. Il reste à démontrer ce support sur Pixel ainsi
que la sortie effective du dossier restauré vers un workspace.

Restent hors garantie : exhaustivité du contenu binaire/dotfiles, secrets
encodés dans du texte, cohérence d’un projet modifié pendant sa lecture,
interruption brutale du processus avant nettoyage, et un adversaire ayant déjà
un accès arbitraire au même UID Android. Recommander de fermer les tâches
d’écriture avant l’export. Orchestrer le nettoyage contrôlé des temporaires de
l’app au démarrage avant tout déploiement.
