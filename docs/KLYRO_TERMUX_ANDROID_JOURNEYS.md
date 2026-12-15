# Audit des parcours Android : Termux et Klyro

Périmètre du relevé : code de Termux et Preview Klyro 2213.1
([9f032888](https://github.com/ja3kies/Klyro-Shell/tree/9f032888b5626424fad43f01dba1091c1717e210)).
Ce tableau est un audit de parité du code, pas un essai du geste sur Pixel.

| Parcours courant | Vocabulaire | Écart constaté sur cette Preview |
| --- | --- | --- |
| Gestionnaire → Ouvrir avec Klyro | Intent entrant, `ACTION_VIEW` | L’import interne existe mais ne remplace pas l’ouverture. Correctif codé sur la branche de cet audit pour le texte et les fichiers source, sans écriture sur l’original. |
| Navigateur ou Fichiers → Partager vers Klyro | Cible de partage, `ACTION_SEND` | Le partage sortant existe pour les rapports ; la réception d’un fichier ou texte partagé manque. Prévisualiser ou confirmer l’import, jamais exécuter. |
| Depuis un fichier du terminal → ouvrir dans une autre app | Intent sortant, autorisation URI temporaire | Liens HTTP(S) et export TXT existent ; passerelle générique vers un visualiseur à ajouter sans élargir le fournisseur d’APK. |
| Appui long sur l’icône → nouveau terminal ou réglages | Raccourcis Android du lanceur | Pas de raccourcis d’icône trouvés dans la Preview. |
| Voir les projets Klyro comme emplacement dans Fichiers | Fournisseur de documents SAF | Klyro consomme déjà les sélecteurs Android, mais ne publie pas d’emplacement. N’exposer que des projets choisis, jamais le dossier privé complet. |
| Fonction système : suivant/précédent via clavier physique | Raccourcis applicatifs | Les touches sont transmises au shell ; il manque le parcours de navigation des sessions au clavier. Tester les collisions avec Bash et les applications plein écran. |
| Afficher le tiroir de sessions par glissement | Geste de bord / tiroir de navigation | Le bouton du tiroir existe déjà. Il manque le geste d’ouverture ; réserver la zone à une poignée plutôt que voler le Retour Android ou les gestes du terminal. |
| Garder l’écran allumé en suivant un build | Maintien écran allumé au premier plan | Réglage absent. Ne pas le confondre avec l’exécution en arrière-plan ou un wakelock permanent. |

Ordre proposé : **ouvrir → recevoir un partage → ouvrir ailleurs**, puis
raccourcis et accessibilité ; emplacement de projets seulement avec un périmètre
autorisé et test de non-exposition.

Sources :
[manifeste Termux](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/AndroidManifest.xml),
[récepteur de fichier](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/java/com/termux/app/api/file/FileReceiverActivity.java#L162-L197),
[raccourcis du lanceur](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/res/xml/shortcuts.xml),
[exposition des documents](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/java/com/termux/filepicker/TermuxDocumentsProvider.java#L25-L87),
[raccourcis clavier](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/java/com/termux/app/terminal/TermuxTerminalViewClient.java#L241-L280),
[maintien de l’écran](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/java/com/termux/app/TermuxActivity.java#L751-L758),
[feuille de compatibilité Klyro existante](TERMUX_COMPATIBILITY_ROADMAP.md).
L’application Termux est [GPLv3](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/LICENSE.md) :
on documente ses usages et on les adapte avec les API Android sans copier
l’implémentation applicative.
