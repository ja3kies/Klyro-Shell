# Stable Klyro‑Shell : décision et preuves

**NO-GO** tant que les preuves physiques et la revue des dépendances restent incomplètes.
La Preview publique `0.4.24-dev.2145.1` (CI `47568459251`) est la base
d’intégration retenue, pas une Stable. Sa variante release signée n’est
pas débogable, utilise le certificat Klyro et passe le contrôle ELF 16 Kio
(7 bibliothèques sur 7). Son SBOM compte 90 composants. Elle porte le même
code Android que la Preview et un nom de préversion : elle ne doit pas être
publiée ni présentée comme une mise à niveau depuis cette Preview.
Le candidat à qualifier aura un code supérieur à la dernière Preview
distribuée. Nom envisagé pour le premier tag Stable : `v0.4.24`, à confirmer
seulement une fois le contenu gelé et les critères de publication satisfaits.

## Canal et publication

- Stable dans l’application n’accepte que la dernière release non brouillon,
  non préliminaire, dont le tag final correspond exactement à la version de l’APK.
  L’ancien alias `stable-latest` pouvait servir une variante debug et n’est plus utilisé.
- La CI n’alimente plus cet alias. Un tag final seul ne suffit plus : le job
  exige la pointe de `main`, la révision approuvée (`KLYRO_STABLE_APPROVED_SHA`)
  et l’empreinte approuvée de l’APK signé (`KLYRO_STABLE_APPROVED_APK_SHA256`).
  Sans ces deux valeurs, le job ne publie rien. Les valeurs sont à renseigner
  uniquement après validation du candidat exact et à retirer après la publication.
  Conserver l’artefact exact : relancer le job de publication, pas le build signé.
- Le SBOM de la variante release combine les modules Maven résolus par Gradle et
  les fichiers natifs vérifiés dans le ZIP signé. Il est lié par SHA-256 à l’APK
  signé. Au moment de publier, la CI vérifie aussi que le SBOM désigne
  l’application, la version et l’empreinte approuvées. Les marqueurs
  `.version` seuls sont un inventaire partiel. Le SBOM n’est
  ni un scan de vulnérabilités ni un inventaire des paquets installés par l’utilisateur.

## Conditions du GO

| Preuve nécessaire | Critère |
|---|---|
| Chaîne CI | Build, tests et lint réussis ; identité, empreinte et signature du candidat exact vérifiées. |
| Dépendances | SBOM du vrai candidat ; examen des avis Maven et natifs ; licences et provenance traitées ; aucun blocage sécurité non résolu. |
| Pixel ARM64 de test | Installer sans perdre les données fictives ; lancer chaque alias, ouvrir une notification, reprendre une session, tester la mise à jour et ses refus. |
| Confidentialité | Exercer réellement le transfert/restauration entre appareils de test avec sentinelles fictives ; aucune donnée Klyro transférée. |
| Publication | Déploiement d’abord limité, contrôle des incidents et des versions ; correctif signé avec code croissant plutôt qu’un downgrade. |

Exécuter le robot sur un profil dédié sans session personnelle en cours. Un
test hôte ou émulateur ne lève pas les exigences Pixel et transfert OEM.
Effacer ou réinitialiser un appareil personnel n’est pas requis.

## Notices du runtime ARM64

L’APK doit inclure les textes d’origine de PRoot, libtalloc et libandroid-shmem.
Les sources et les empreintes des archives sont consignées dans
[`SOURCE-PROVENANCE.txt`](../third_party/termux-runtime/SOURCE-PROVENANCE.txt).
La génération du SBOM refuse une notice manquante ou modifiée. Les recettes
consultées sont épinglées à une révision, mais cela ne démontre pas qu’elles
correspondent exactement au build Termux distribué. Le paquet signé libtalloc pointe vers le texte GPL-3.0 fourni par
Termux ; le texte LGPL de la source est différent. Les deux notices sont
conservées, sans conclure que cela suffit à établir la licence applicable
ou que toutes les obligations de distribution sont remplies.
