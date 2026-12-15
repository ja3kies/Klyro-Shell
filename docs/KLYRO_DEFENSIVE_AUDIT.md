# Klyro‑Shell : audit défensif

**Résultat local : 326 vérifications distinctes réussies, 0 échec, 0 ignorée.**
Ce décompte ne correspond ni à 326 vulnérabilités corrigées ni à une certification.
L’audit utilise le [référentiel OWASP MASVS](https://mas.owasp.org/MASVS/) comme
grille de lecture. Il n’est pas une évaluation MASVS exhaustive.

| Famille | Contrats source / outils | Scénarios JVM exécutés |
|---|---:|---:|
| Plateforme Android, permissions et cycle de vie | 60 | 0 |
| Entrées du terminal, presse-papiers, files d’attente et décodeur | 43 | 76 |
| Sessions, opérations différées et workspaces | 26 | 9 |
| Imports et actions des plugins | 23 | 0 |
| Récupération et diagnostics | 4 | 56 |
| Mise à jour, provenance et cache privé | 22 | 7 |
| **Total** | **178** | **148** |

Les contrats source vérifient le câblage et la configuration ; ils ne prouvent pas
le comportement d’Android. La suite JVM exécute les composants sur l’hôte,
pas l’APK sur un téléphone. Voir le [registre des contrats](validation/defensive-audit/source.json)
et le [registre JVM](validation/defensive-audit/jvm.json), une entrée par test.

## Durcissements faits

1. **Surface Android.** L’activité interne principale n’est plus exportée directement.
   Les deux alias du lanceur restent exposés pour le démarrage normal. La configuration
   Android refuse explicitement les échanges HTTP en clair pour les clients qui
   respectent cette politique. Cela ne filtre pas les programmes lancés dans Bash.
   [Documentation des alias Android](https://developer.android.com/guide/topics/manifest/activity-alias-element).
2. **Sauvegarde et transfert.** Exclusions explicites des fichiers, bases, préférences,
   stockage applicatif externe et domaines protégés de l’appareil, pour le cloud
   et le transfert entre appareils. La sauvegarde reste désactivée. Le comportement
   des outils de migration d’un constructeur reste à tester sur appareil.
   [Domaines de sauvegarde Android](https://developer.android.com/identity/data/autobackup).
3. **Remise de l’APK.** Le téléchargement est limité au répertoire privé prévu.
   Le programme d’installation n’accepte qu’un APK régulier dans ce répertoire ;
   dossiers de cache redirigés et fichiers symboliques sont refusés. La remise
   à Android n’est accessible que par le chemin d’installation qui vérifie
   paquet, version, empreinte et certificat. Ceci n’isole pas un processus
   exécuté sous le même UID Android que Klyro.
4. **Régression CI préalable.** Deux écritures de fixtures utilisent une API
   compatible avec le compilateur Android. Aucun contournement du test.

## Angles morts ouverts et prochain seuil

| Priorité | À établir avant une Stable |
|---|---|
| P0 | Sur un APK signé ARM64, tester les deux icônes de lancement, la reprise depuis les notifications et l’accès à l’installation Android : refus de permission, retour des Paramètres, puis installation d’un APK autorisé. |
| P0 | Vérifier les invariants de publication sur un lot réel : provenance du manifeste, certificat, empreinte de l’APK et rejet d’une version plus ancienne. Une signature n’établit pas l’innocuité d’une dépendance ou d’un paquet. |
| P1 | Vérifier l’absence de restauration des historiques, préférences et fichiers sur un transfert Android réel. Le manifeste ne suffit pas à démontrer le comportement d’un outil de migration constructeur. |
| P1 | Revoir la confiance accordée aux commandes et paquets tiers. PRoot organise le système de fichiers mais ne sépare pas les données entre processus de même UID. Ne pas traiter une collection importée comme un environnement isolé. |
| P1 | Auditer les dépendances résolues et bibliothèques natives de l’APK publié, produire un SBOM et établir une veille. Cette passe n’établit pas l’absence de CVE. |
| P1 | Refaire le test de conservation des données après interruption forcée et reprise, sur Pixel ARM64. Les checks hôte et de cycle de vie ne couvrent pas les différences OEM. |

## Reproduire sur l’hôte

```bash
JAVA_HOME=/chemin/jdk \
JUNIT_JAR=/chemin/junit.jar HAMCREST_JAR=/chemin/hamcrest.jar \
ANDROID_TEST_JAR=/chemin/android-host-test.jar \
bash scripts/test-defensive-audit.sh build/defensive-audit
```

Le script ne télécharge rien, ne contacte aucun service et ne teste aucun
appareil ou dépôt externe. Il échoue si le total des cas nommés réussis passe
sous 250, si un cas est en double ou si un contrôle échoue ou est ignoré.
