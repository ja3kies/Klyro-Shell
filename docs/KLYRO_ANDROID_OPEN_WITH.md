# Android : ouvrir un fichier dans Klyro

Termux déclare une [activité Android de réception de fichiers](https://github.com/termux/termux-app/blob/master/app/src/main/AndroidManifest.xml)
et sépare `ACTION_VIEW` (« Ouvrir avec ») de `ACTION_SEND` (« Partager »).
Klyro reprend le contrat Android `ACTION_VIEW`, avec une implémentation propre
et plus étroite. Aucune source du récepteur Termux n’est copiée.

**Parcours** : gestionnaire Android → fichier → **Ouvrir avec → Klyro Shell**.
Le texte s’ouvre en lecture seule et reste sélectionnable. **Fermer** rend la main
au gestionnaire. Cela fonctionne indépendamment du bootstrap du terminal.
Le fichier n’est ni copié dans `~/imports/`, ni modifié, ni interprété comme
une commande. L’import explicite existant reste disponible.

- URI `content://` et autorisation temporaire de lecture explicite.
  [Contrat Android de partage de fichiers](https://developer.android.com/training/secure-file-sharing/share-file).
- Texte et code UTF-8 : Kotlin, Gradle et autres fichiers source usuels.
  Certaines apps indiquent `application/octet-stream` pour Kotlin : liste
  positive des extensions texte, plafond de 64 Kio et décodage strict. Klyro
  peut donc apparaître dans le menu pour d’autres fichiers sans MIME précis ;
  il les refuse en lecture plutôt que de les exécuter ou de les importer.
- Aucune association pour PDF, image, audio, vidéo ou URI web. Les liens web
  détectés dans la sortie du terminal continuent à s’ouvrir dans le navigateur.
- Trois niveaux de preuve : politique de format au JVM ; résolution Android
  et ouverture réelle d’un fichier fourni par MediaStore sur émulateur ;
  puis le geste depuis le gestionnaire choisi par l’utilisateur sur son Pixel.
  Les deux premiers ne prouvent pas le dernier.
