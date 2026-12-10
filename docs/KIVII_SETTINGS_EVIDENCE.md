# Vérifier les preuves des Réglages Kivii

Pour le lot complet Réglages, la CI vérifie les comptes des trois suites, la
géométrie du test à texte agrandi, les PNG attendus et les doublons entre
captures censées représenter des états distincts. Aucun APK n'est nécessaire
pour vérifier un ZIP déjà téléchargé depuis la CI :

```sh
python3 tools/verify_kivii_settings_evidence.py settings-experiment-evidence.zip \
  --settings-tests 55 --sha256 <empreinte-du-zip-issue-de-github-actions>
```

Utiliser le nombre prévu par le workflow du build contrôlé, pas un nombre déduit
du ZIP. Omettre l'empreinte uniquement pour un dossier local ou un essai.

Le ZIP original du build 2271 contient une fausse image `settings-blue-edge.png` :
le test des diagnostics ne produit que les états clair et sombre. Le vrai
`reference-picker-blue-edge.png` du sélecteur est conservé. Le vérificateur
rejette l'archive originale à cause de cette entrée texte ; après retrait de
celle-ci, les 57 tests de Réglages et les 14 captures passent le contrôle.
Cette vérification ne remplace ni la relecture visuelle ni une installation
sur un appareil ARM64 ; elle ne vérifie pas une migration sur Pixel.
