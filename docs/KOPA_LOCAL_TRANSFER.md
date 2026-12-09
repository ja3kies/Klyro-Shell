# Kopa : transfert local avant un changement d’identifiant Android

Android isole l’espace privé de chaque identifiant de package. Changer le nom de
l’application ne change pas son identifiant ; changer l’identifiant crée une
autre installation. Ce chantier ne change ni l’identifiant ni la version déjà
installée.

## Parcours prévu

1. Dans l’application d’origine, ouvrir **Réglages → Fichiers → Transfert vers
   Kopa** et choisir **Créer un fichier de transfert** avec le sélecteur Android.
   Choisir un dossier local (par exemple Téléchargements) pour un transfert hors
   ligne. Le fichier n’est pas chiffré : il contient des noms lisibles, ne pas
   le partager si les noms révèlent des détails privés.
2. Dans la future installation qui implémente le même format, ouvrir le même
   écran, choisir le fichier et vérifier l’aperçu. **Ajouter les données
   manquantes** est une action séparée. Choisir le fichier ne modifie rien.
3. Vérifier les espaces et les réglages sur la nouvelle installation. Ne pas
   désinstaller l’ancienne. Pour transférer des fichiers de projet, utiliser
   séparément les transferts de fichiers autorisés ; recréer les autorisations
   Android de dossiers nécessaires.

## Contrats v1 et v2

Seuls les noms des espaces (hors Général), le thème et l’accent transitent.
L’import ajoute les noms inédits dans la limite de la capacité ; il conserve les
identifiants, les noms et l’espace actif déjà présents. Le thème et l’accent
sont ajoutés uniquement si la préférence n’existe pas côté destination.
En v2, les couleurs enregistrées manquantes sont ajoutées sans éviction, en conservant la valeur ARGB et le libellé. Une cadence n’est écrite que si la destination n’a aucun état de rotation et qu’il existe au moins deux couleurs après l’import (sauf pour Désactivée). Un OFF explicite est conservé. Aucune échéance, file de rotation ou utilisation récente ne transite. Les exports sans ces informations restent lisibles en v1.

Le format ne transporte pas de préférences brutes, de répertoire privé, de
fichier projet, d’historique, de commande, de clé/token, de shell ou binaire,
d’état PTY ni d’autorisation SAF. Un nom `projects/…` reste seulement un nom :
il ne crée ou n’importe pas de dossier.

Le document est limité à 8 Kio, validé strictement et lu via Android SAF.
Il n’accepte ni chemin de navigation Android ni permission persistante. L’export
n’efface ni ne déplace l’original. Si l’enregistrement des préférences échoue
après l’ajout d’espaces, l’interface indique ce résultat partiel et un nouvel
essai reste sans duplication.

## Feu vert avant un vrai changement de package

- Vérifier les deux versions côte à côte sur le Pixel, avec un fichier choisi
  par Android. Tester annulation à l’aperçu, retour système, fichier invalide,
  relance, espace en double et espace actif conservé.
- Vérifier qu’aucune préférence existante n’est remplacée, que l’origine reste
  installée et qu’un projet sans dossier reste explicitement indisponible.
- Tester l’upgrade normal sous l’identifiant actuel indépendamment du transfert.
  Un futur nouvel identifiant nécessitera aussi de décider quels fichiers de
  projet pourront être déplacés, sans recopier la racine HOME ni ses secrets.
