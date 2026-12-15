# Vérification ciblée de l’interface après Preview 2266

## Défauts corrigés

- Apparence depuis Accueil : l’ancien bloc avancé restait visible après la migration de la galerie d’icônes, et son corps ne contenait plus aucun contrôle. La ligne « Icône de l’application » mène à la galerie une seule fois. Depuis le terminal, le bloc avancé garde ses trois contrôles utiles et sa description ne promet plus une autre galerie.
- Stockage : sans dossier autorisé, une seule entrée ouvre le sélecteur d’autorisation ; la copie depuis des dossiers autorisés ne se présente que lorsque l’accès est connu, ou quand sa vérification a échoué sans prouver une révocation. Les imports de fichiers et le parcours de stockage partagé restent distincts.
- Espaces de travail : un ancien callback individuel inutilisé est supprimé seulement de l’interface du composant ; la fermeture par lot et la vraie fermeture de session conservent leurs callbacks.
- Panneaux : laissé le contour arrondi à la surface Material qui se déplace réellement ; le contour ajouté à l’enveloppe pouvait traverser la feuille au défilement. Les dialogues et le sélecteur dédié gardent leur apparence.
- Couleurs enregistrées : la bibliothèque reste dans le même sélecteur et conserve le brouillon en revenant. Enregistrer, réutiliser, renommer et supprimer restent disponibles. La réutilisation, l’édition et la suppression sont des actions distinctes, nommées en FR/EN.
- Rotation : réappliquer exactement l’accent affiché ne désactive plus la rotation. Choisir volontairement une couleur différente conserve le comportement annoncé. Le nom de la préférence et son format sont les mêmes depuis la première version ; un scénario rejoue les préférences historiques et leur maintien après chargement de la palette. Cette preuve ne remplace pas une installation réelle sur Pixel.

## Surfaces restantes

Réglages Terminal, Apparence, stockage, confidentialité, diagnostics et mises à jour ; galerie et route Retour, liens, Plugins, Apprendre et workspaces revus au niveau des états/navigation. Conserver les états vides utiles (expliquer et proposer une prochaine action), l’entrée système du stockage, les confirmations irréversibles, les actions secondaires qui ont réellement une destination et les identifiants persistés. Pas de suppression en masse des assets ou des fonctionnalités sous prétexte d’une utilisation conditionnelle.
