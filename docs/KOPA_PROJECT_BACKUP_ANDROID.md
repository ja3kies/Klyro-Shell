# Parcours Android : sauvegardes de projets

Réglages → Fichiers → Sauvegardes de projets. Le transfert séparé des noms
d’espaces, du thème et de l’accent reste dans **Transfert vers Kopa**.

- Sauvegarde : choisir un vrai dossier privé de `HOME/projects`, laisser la
  préparation construire une archive temporaire, examiner fichiers/volume/entrées
  écartées. Le sélecteur d’enregistrement n’est ouvert qu’après
  **Enregistrer cette sauvegarde**. Ce fichier n’est pas chiffré. Choisir
  Téléchargements pour conserver le document sur l’appareil.
- Restauration : ouvrir un document local via le sélecteur Android. L’aperçu
  vérifie tout le fichier avant toute écriture. Après saisie d’un nom et
  confirmation séparée, relire et revalider l’archive, sans écraser un dossier
  existant. Le dossier restauré reste sous `noBackupFilesDir/kopa-project-restores`.
  Il n’est pas un workspace actif et n’est pas dans HOME.
- Annuler l’aperçu supprime le brouillon de sauvegarde ou oublie le document
  sélectionné. Quitter les réglages annule leur tâche ; un retour tardif du
  sélecteur sans aperçu présent ne restaure rien. Le fichier éventuellement
  créé par le sélecteur lors d’un export interrompu peut rester vide ou incomplet ;
  il ne passera pas la validation d’import.
- La promotion d’un dossier privé dans un nouveau workspace est indépendante et
  reste à implémenter. Ne pas diriger l’extraction vers HOME pour la simuler.
  Sur Pixel, vérifier le support du fournisseur NIO pour les lectures sécurisées,
  les sélecteurs et les annulations avant toute publication.
