# Kivii : audit de code à partir de cinq références

Base examinée : `c934e4b11e05071447cafa7687b4a086d2d60124`, incluant le travail sur les modales. Périmètre cartographié avec Git : application Android, surfaces de réglages et de navigation, terminal natif et bibliothèques embarquées, mises à jour, bootstrap, paquets, fichiers, presse-papiers, rapports, workflows, dépendances et ressources. C'est une revue ciblée par critère sur tout le dépôt, pas une lecture manuelle de chaque ligne, une certitude de sécurité, un jugement juridique ni un test sur Pixel. On distingue « code », « test hôte », « émulateur » et « Pixel ». Les motifs iOS et les opérations backend ne sont pas transposés mécaniquement.

## Priorités et décisions

- **P1 confidentialité** : le texte disait que les fichiers du shell restaient toujours dans l'espace privé alors que l'app propose des dossiers partagés et des exports. Le parcours **Réglages → Confidentialité** explique désormais les limites, le réseau et la différence entre le terminal et les services tiers ; il ouvre les vrais réglages de stockage et de diagnostics. EN/FR. Les rapports partageables masquent désormais les URI privées et en-têtes courants. Cette protection n'est pas un coffre et ne promet pas de détecter tous les secrets.
- **P1 robustesse** : le téléchargement d'amorçage vérifie les redirections HTTPS avant de les suivre en plus du digest déjà épinglé ; mises à jour bornées en temps et taille, sans boucles de lecture sans progrès. Garde des contrôles de signature et version. Une opération réseau déjà en cours reste plafonnée par le timeout de la connexion.
- **P2 accessibilité et retour d'action** : l'état pressé des onglets, des touches et des interrupteurs ne déforme plus leur contenu en mouvement réduit. Le terminal conserve le retour tonal, les boutons gardent leurs cibles. Les chiffres du détail des opérations sont tabulaires lorsqu'ils changent. La distinction dialogue/panneau et les CTA ne reculent pas.
- **Avant un lancement public** : inventaire détaillé des licences et correspondance du code source de chaque binaire distribué, revue des traces/données réelles, scanner de dépendances maintenu, vérification hors historique courant des secrets, contrôle des gestes et TalkBack sur Pixel, mise à niveau installée et parcours fichiers. Pas de certification juridique, d’accessibilité ou de sécurité à partir des slogans.

## UI — 20 critères

| # | Critère traduit | Source et décision |
|---:|---|---|
| 1 | Supprimer les badges de remplissage | L'activité JOB/DONE indique un état observé dans `KlyroTerminalSessionTab`; ce n'est pas décoratif. README et notice du projet doivent privilégier l'état vérifié. |
| 2 | Enlever les libellés redondants | Changements existants `KlyroSettingsSheet`, `KlyroDialog`, `KlyroWorkProgress` : une destination et une zone d'état, un CTA primaire. La page Confidentialité ne duplique plus l'encart disant « privé ». |
| 3 | Supprimer les italiques gratuits | Recherche des styles dans la chrome de l'app : pas de `FontStyle.Italic` dans les écrans audités ; les styles ANSI restent du contenu terminal. |
| 4 | Monospace uniquement utile | `TerminalPane`, `KlyroPinnedCommands`, `KlyroTerminalFonts` : commandes et sortie réelle en monospace, chrome en typographie Material. |
| 5 | Système de design unique | `KlyroDesign`, `KlyroUiComponents`, `KlyroDialog` possèdent les rôles ; le picker conserve sa fenêtre dédiée nécessaire. |
| 6 | Montrer le vrai produit | `TerminalPane` affiche le PTY ; README distingue l'image de présentation des captures. Les aperçus de thèmes restent nommés comme tels. |
| 7 | Donner la place au contenu principal | `TerminalPane` et barre de touches permettent de réduire la chrome ; test appareil fenêtre/IME encore nécessaire. |
| 8 | Grouper par espacement | `KlyroUiMetrics` et groupes Réglages/Plugins ; page Confidentialité sépare stockage, réseau et accès sans nouvelle carte décorative. |
| 9 | Titres précis | `KlyroDialog`, nom de la session/confirmation et sections de politique ; les chaînes existantes ne sont pas toutes localisées. |
| 10 | Faire ressortir le bon CTA | `KlyroModalPrimaryButton`, `KlyroModalQuietButton`, danger en confirmation, vrai lien externe dans `KlyroExternalLink`. |
| 11 | Un accent choisi | `KlyroColors` et `KlyroAccentPalette` ; garde la couleur utilisateur avec états indépendants et erreurs distinctes. |
| 12 | Icônes cohérentes | Vecteurs Hugeicons et provenance dans les assets ; dessins de marque et icônes Android distingués dans DESIGN_RULES. |
| 13 | Éliminer les embellissements gênants | Motifs Home/terminal opt-in ou désactivables ; pas d'animation décorative ajoutée dans une opération sensible. |
| 14 | Rayons imbriqués cohérents | `KlyroUiMetrics` et contours des modales/picker ; l'écart de rayons est à juger pour les cadres imbriqués, pas à appliquer aux cibles et formes différentes. |
| 15 | Contraste | Encres sémantiques de `KlyroColors` ; contrastes des états et thèmes personnalisés à capturer, pas de conformité globale annoncée. |
| 16 | Titres longs lisibles | Dialogues autorisent la retombée, titres de panneaux jusqu'à deux lignes. Vérifier les libellés très longs et le texte à 200 % sur écran étroit. |
| 17 | Alignement optique | Glyphes centrés dans leurs zones de 48 dp, lignes avec colonne pondérée ; le rendu multi-thèmes doit être jugé à l'image, pas seulement au code. |
| 18 | Chiffres tabulaires | Déjà présent pour la taille de police ; centralisé pour les détails de progression d'App Updates et des paquets. |
| 19 | Chargement informatif | `KlyroWorkProgress`, update lookup, catalogue, import ; pourcentage seulement avec un total connu, erreurs/actions distinctes. |
| 20 | Animation de retour utile | État visuel et tonal conservé ; le mouvement réduit n'applique plus de saut d'échelle. |

## Publication, données et accessibilité — 20 critères

Références : [recommandations mobiles de la CNIL](https://www.cnil.fr/fr/recommandations-applications-mobiles-modifiee) et [accessibilité d'Android](https://developer.android.com/guide/topics/ui/accessibility/apps). Ni la capture ni le texte ci-dessous ne fait office d'avis juridique.

| # | Critère traduit | Source et décision |
|---:|---|---|
| 1 | Information confidentialité | Page Réglages localisée corrigée. Une notice de publication complète doit encore préciser l'éditeur et les traitements réellement constatés dans le binaire distribué. |
| 2 | Conditions du service | Pas de service de compte Kivii dans le code examiné. Conditions ou notice de diffusion à déterminer avec l'éditeur avant public, pas de texte contractuel inventé. |
| 3 | Remboursement | Sans objet dans l'app actuelle : ni prix ni paiement intégré. Les outils externes ont leurs propres conditions. |
| 4 | Politique sur les cookies | Pas de WebView ni d'interface de session web dans les surfaces inspectées. Ouverture externe : le navigateur et le site ont leur propre politique. |
| 5 | Consentement cookies | Ne pas mettre de faux bandeau dans une app native qui n'utilise pas ces cookies ; réexaminer si traceurs intégrés ultérieurement. |
| 6 | Consentement dans les formulaires | Fichiers via autorisations Android et actions explicites, pas de formulaire d'inscription. Une autorisation Android n'est pas une preuve de consentement pour tous usages futurs. |
| 7 | Minimisation | `KlyroDiagnostics`, `FreezeReportStore` bornés, pas de texte de session dans les rapports structurés, partage explicite. Prompts Bash opt-in. |
| 8 | SDK tiers | Déclarations Gradle, versionnement et notices étudiés à la source ; inventaire du binaire et des dépendances transitives/veille restent à vérifier. |
| 9 | Éviter les schémas trompeurs | Preview sur opt-in, annulation non destructive, affichage de progrès réel ; wording stockage corrigé. |
| 10 | Frais cachés | Aucun tunnel de paiement Kivii ; ne pas promettre la gratuité des API/CLI installés séparément. |
| 11 | Faux avis | Pas de système d'avis ni témoignages marketing dans les écrans examinés. |
| 12 | Promesses non prouvées | Distinction stockage privé par défaut vs export/réseau ; pas de claim « aucun freeze possible ». |
| 13 | Libellés accessibles | Vecteurs d'action nommés, décorations non lues ; parcours TalkBack complet encore requis. |
| 14 | Contraste réel | Vérifier clair, sombre, personnalisé et accent aux petits corps ; aucun audit visuel exhaustif ne découle des tokens. |
| 15 | Clavier | Focus des liens et menus, Retour et cible visible ; vérifier ces scénarios dans la CI puis sur Pixel. |
| 16 | Coordonnées de l'éditeur | Non inventées. Confirmer l'identité et le canal officiel avant lancement public. |
| 17 | Données d'enfants | Pas de comptes, de profil d'âge ni de parcours ciblant des enfants trouvé. Réexaminer si modèle change. |
| 18 | Désinscription | Pas d'email marketing, liste ou envoi de courrier intégré. |
| 19 | Licences | OFL, Hugeicons, illustrations, Termux et runtime recensés. Les notices/version exacte et obligations de distribution ne sont pas remplacées par une simple attribution écran. |
| 20 | Suppression des données | Rapports supprimables localement ; Android contrôle l'effacement des données privées de l'app. Une copie exportée doit être supprimée là où l'utilisateur l'a enregistrée. |

## Mouvement : 20 critères, base c934e4b11e05071447cafa7687b4a086d2d60124

Revue du code, sans assimiler constantes et rendu sur Pixel. « Optionnel » = le motif exact de la capture n’est pas utile ou n’est pas nécessaire partout. Les chemins ci-dessous sont relatifs à app/src/main/java/com/oryn/terminal/.

| # | Critère | Constat vérifiable et décision |
|---:|---|---|
| 1 | Ease-out d’entrée | Partiel : les boutons et listes utilisent des transitions courtes (entrée 220 ms FastOutSlowIn dans ui/motion/KlyroMotion.kt, retour ease-out de la mascotte dans HomeMascotEscape.kt). Pas de réécriture globale des animations de Material. |
| 2 | Menus à 150–250 ms | Délégué à Material 3 dans ui/KlyroAnchoredMenu.kt (scroll, clavier, IME). Durée effective à confirmer sur émulateur ; ne pas recopier une valeur de la référence dans un second moteur. |
| 3 | Décaler les lignes d’environ 30 ms | Adapté : 24 ms par ligne, plafonné à cinq, décalage 6 dp sans masquer le contenu ; catalogue Plugins dans KlyroPluginsPage.kt. |
| 4 | Rétrécissement à l’appui | Adapté : 97,5 %, immédiat en état pressé, partagé par Home/Plugins/actions ; emplacement et sémantique inchangés (KlyroMotion.kt). |
| 5 | Étirer un curseur déplacé | Adapté : 13 % sur l’axe du déplacement, sans gonfler les deux axes ; le vrai Slider reste propriétaire de sa position et de SetProgress (ui/KlyroUiComponents.kt). |
| 6 | Décaler l’arrivée des détails | Optionnel : entrée modeste des éléments Plugins ; aucun délai ajouté aux données essentielles ou aux actions. |
| 7 | Trajectoire courbe pour les objets | Optionnel : la mascotte a un trajet scénarisé (course latérale et oscillation verticale) dans HomeMascotEscape.kt ; aucune trajectoire d’objet ailleurs à imposer. |
| 8 | Pulse de succès | Adapté : le retour utile est d’abord textuel (reçu vérifié dans ui/KlyroPackageInstalledDialog.kt) ; les points de KlyroWorkProgress indiquent une activité, jamais un succès ni un faux pourcentage. Pas de pulse global. |
| 9 | Ease-in-out de déplacement | Partiel : transitions contenues avec FastOutSlowIn pour le dock dans ui/KlyroTerminalKeyDock.kt ; les déplacements directement manipulés suivent le geste, non un tween. |
| 10 | Fenêtre contextuelle à 95 % à l’entrée | Délégué au composant natif Material, pas de 0,95 imposé. Préserver cible, placement, Retour. |
| 11 | Entrée depuis le déclencheur | Adapté : DropdownMenu ancré dans KlyroAnchoredMenu.kt ; les panneaux de contexte utilisent le bord bas selon convention Android. Interpolation géométrique exacte non mesurée. |
| 12 | Sortie vers le déclencheur | Adapté : placement/sortie Material ; restitution explicite du focus clavier au déclencheur après fermeture (KlyroAnchoredMenu.kt), sans rouvrir l’IME en tactile. |
| 13 | Pas de rebond sur les contrôles ordinaires | En bonne voie : appuis et curseurs génériques utilisent DampingRatioNoBouncy ; KlyroStateMotion.kt comporte encore des ressorts fortement amortis sur certains changements d’état. Contrôle visuel des fins de mouvement à faire. |
| 14 | Pas de tween pendant le maintien | **Corrigé** dans la primitive KlyroAnimatedSwitchRow : l’ancienne branche snap() agrandissait quand même le pouce de 10 % en mouvement réduit. Le maintien fixe désormais l’échelle à 100 % en mode réduit ; en mode normal, l’appui se projette sans tween et le ressort est réservé au relâchement. La position et le callback ne sont pas modifiés. Le slider étire son dessin mais suit nativement la valeur. |
| 15 | Sorties plus courtes | Adapté : dock 240 ms ouverture / 180 ms fermeture ; pas de ratio global de 80 %. Pas de modification des fenêtres système. |
| 16 | Recouvrement de l’ancien et nouvel état | Ciblé : vraie transition Crossfade 130 ms de l’historique des mises à jour (ui/KlyroUpdateCenter.kt) ; ne pas superposer deux titres accessibles pour le progrès, qui n’a qu’une seule live region. |
| 17 | Masques pour révélations/couleur | Ciblé : masque arrondi des gradients et aperçu du sélecteur (ui/KlyroColorPickerDialog.kt) ; couches du logo dans HomeMascotEscape.kt. Pas d’effet ajouté à une information urgente. |
| 18 | Crossfade des icônes avec flou | Non retenu : ui/KlyroStateMotion.kt conserve la silhouette réelle d’une icône de clavier et anime seulement ses encres/surface. Le flou du dock est un choix de texture, pas une transition d’icône ni un défaut à distribuer partout. |
| 19 | Résistance au-delà des limites | Non retenu pour les contrôles authentiques : bornage naturel du curseur et rangement géré par geste ; ui/KlyroWorkspaceSheet.kt restaure l’ordre au drag annulé. Pas d’élasticité ajoutée aux zones sensibles. |
| 20 | Identifiant stable de transition | Équivalent Compose : clé stable d’entrée dans KlyroMotion.kt, key par identifiant de session et mise à jour du même dessin dans la primitive d’état. Aucun shared-element/layoutId ajouté : pas de parcours qui l’exige ici. |

### Preuves du correctif

- Contrat hôte volontairement rouge sur la base (absence de garde motionEnabled dans la cible du grossissement) puis vert : 7/7, plus vérification git diff --check.
- Test Android ajouté : KlyroStateMotionTest#holdingSwitchDoesNotResizeThumbWithReducedMotion, capture du diamètre en pixels pendant un appui réel sans déclencher le changement, puis annulation. Aucun test Android lancé dans ce clone ; ni comportement ni impression visuelle sur Pixel annoncés.
- Les effets infinis examinés dans KlyroHomePixelCover.kt, KlyroAccentSwatch.kt, KlyroTerminalSessionTab.kt, KlyroWorkProgress.kt et KlyroWorkspaceSheet.kt utilisent au moins une condition liée au mouvement système ; le motif Home vérifie aussi le cycle de vie. Une mesure de fluidité ne découle pas de ces gardes.

# Kivii / critères défensifs des deux références « before launching »

Périmètre : source Android de `ja3kies/Klyro-Shell` au candidat `c934e4b11e05071447cafa7687b4a086d2d60124`, code des circuits intégrés et dépôts Maven/CI déclarés ; pas les programmes que l’utilisateur installe et lance dans son propre terminal. Aucun test d’intrusion ; l’audit de source ne prouve ni l’absence de secrets historiques ni l’absence de vulnérabilité. **Corrigé** = patch hôte ; déploiement et émulateur requis séparément.

## Série A (HSTS, CSRF, authentification, stockage)
| Nº | Critère | Résultat et preuve |
|---:|---|---|
| 1 | HSTS | Sans objet côté application native ; elle ne sert pas de pages HTTP. Ne pas confondre avec l’interdiction du clair Android et le filtrage des routes HTTPS intégrées. |
| 2 | Jeton CSRF | Sans objet : pas de backend à cookie, de session web ou de WebView de plugin. `KlyroPluginManager`, Manifest. |
| 3 | Révoquer sessions après changement de mot de passe | Sans objet : pas de compte Kivii. Les processus du terminal ne sont pas des sessions d’authentification web. |
| 4 | Expiration des liens de réinitialisation | Sans objet : aucun parcours de récupération de compte. |
| 5 | Empêcher l’énumération des comptes | Sans objet : aucune surface de compte public. |
| 6 | Types autorisés à l’import | Partiel : réception `content://`, aperçu texte validé et borné par `KlyroOpenTextActivity`; le sélecteur manuel recopie volontairement des fichiers de types généraux, sans les exécuter. Ne pas limiter artificiellement tous les fichiers à une liste d’extensions. |
| 7 | Vérifier les webhooks de paiement | Sans objet : aucune facturation/webhook intégré dans ce périmètre. |
| 8 | Prix validés côté serveur | Sans objet : aucune vente intégrée. |
| 9 | Encadrer l’injection dans une IA | Sans objet pour un agent natif autonome ; catalogue et modèles CLI explicites ne constituent pas une boucle agentique. Préserver la distinction entre documentation, texte saisi à la main et exécution explicitement autorisée. `KlyroDevToolsCatalog`, `KlyroGradlePortal`. |
| 10 | Limiter la consommation IA | Sans objet pour l’app elle-même ; les CLI/services installés séparément gèrent leurs propres budgets. |
| 11 | Taille maximale des requêtes/réponses | **Corrigé/renforcé** : plafonds fichiers et lots dans `KlyroFileSafety`, bootstrap et updater déjà plafonnés en octets ; budgets temporels de 45 s métadonnées et 10 min APK maintenant vérifiés pendant chaque transaction. Le timeout socket persiste : un appel de lecture déjà engagé peut encore prendre sa fenêtre de timeout. |
| 12 | Limiter fréquence des réinitialisations | Sans objet : pas de compte Kivii. |
| 13 | Assainir avant stockage | Partiel par format : noms SAF, isolation des liens, parseurs de manifeste et historique filtré (`KlyroFileSafety`, `CommandSuggestionPolicy`). Le contenu utilisateur n’est pas transformé silencieusement. **Corrigé** : diagnostics partageables masquent URI et en-têtes avant affichage/persistance via l’assainisseur commun. |
| 14 | Restreindre CORS | Sans objet : ne sert pas une API HTTP à des pages web. |
| 15 | Désactiver l’indexation HTTP des dossiers | Sans objet : pas de serveur de fichiers HTTP Kivii. Les éventuels services que l’utilisateur lance en CLI restent hors scope. |
| 16 | Supprimer les routes admin par défaut | Sans objet pour un serveur ; l’activité principale est non exportée, alias Android examinés, outils développeurs intégrés distincts d’une route HTTP. |
| 17 | Verrouillage après échecs de login | Sans objet : pas de connexion à un compte Kivii. |
| 18 | Journaliser les événements sensibles | Partiel : `FreezeRecorder` et `FreezeReportStore` sont locaux, bornés et hors sauvegarde ; diagnostic n’est pas un journal de sécurité exhaustif, ne doit pas capturer des commandes/jetons, et son partage est volontaire. |
| 19 | Attributs Secure/HttpOnly/SameSite | Sans objet : aucun cookie d’authentification propre à Kivii. |
| 20 | Droits base de données | Pas de SGBD backend ni de DB client distante ; stockage app-privé, exclusions de cloud et transfert via Manifest et `klyro_data_extraction_rules.xml`. Pour les fichiers du terminal interactif, le sandbox Android reste la limite du produit. |

## Série B (secrets, contrôle d’accès, dépendances)
| Nº | Critère | Résultat et preuve |
|---:|---|---|
| 1 | Clés d’API cachées | Aucun secret embarqué identifié dans les trois clients réseau intégrés examinés (updater, bootstrap, Gradle Portal). CI lit ses secrets de signature via le magasin GitHub Actions. Pas de conclusion sur tout l’historique Git. |
| 2 | Purge des secrets Git | Non vérifié : checkout peu profond ; aucun secret confirmé, aucune réécriture destructrice. Audit d’historique complet à préparer si autorisé, révoquer tout secret confirmé avant de considérer une purge. |
| 3 | Clé publique seulement côté client DB | Sans objet : pas de service de base de données client. |
| 4 | RLS | Sans objet : pas de base distante multitenante. |
| 5 | Chiffrer données sensibles | Partiel : stockage privé, sauvegardes désactivées et filtre d’historique ; ne pas annoncer un chiffrement applicatif en plus de celui d’Android pour les fichiers arbitraires du terminal. |
| 6 | Authentification appliquée côté serveur | Sans objet pour Kivii ; aucune authentification serveur propre au produit. |
| 7 | Isoler l’accès aux enregistrements | Partiel par conception ; état local privé, contrôles de chemins de `KlyroWorkspaceCatalog` et SAF ; les workspaces ne sont pas des locataires ou utilisateurs mutuellement isolés. |
| 8 | Empêcher des champs falsifiés | Contrôles présents : ID/version/digest/référentiel de l’APK et vérification de signature à la remise à Android ; trust APT distinct ; `KlyroUpdatePolicy`, `UpdateRoutePolicy`, `KlyroUpdateInstaller`, `KlyroPackageIndexPolicy`. |
| 9 | Cookies sécurisés | Sans objet ; doublon A19. |
| 10 | Hacher les mots de passe | Sans objet : pas de compte/mot de passe Kivii stocké. |
| 11 | Limiter le nombre de connexions | Sans objet : pas de login Kivii. |
| 12 | Protection anti-bots | Sans objet : pas de surface publique ownée par le client pour un login ou une API. |
| 13 | Paramétrer les requêtes SQL | Sans objet : pas de couche SQL du produit ; le CLI sqlite3 optionnel est un outil utilisateur. |
| 14 | Valider chaque entrée | Partiel par surface : noms/chemins SAF, parseurs d’identifiants/manifestes/liens, limites de taille ; l’app ne doit pas chercher à filtrer toute commande volontaire du terminal. **Corrigé** : route bootstrap vérifiée à chaque saut. |
| 15 | Échapper les contenus | L’UI native affiche le texte, sans rendu HTML ou injection JS de plugin ; `KlyroGradlePortal` extrait uniquement des identifiants connus. Les séquences d’un terminal appartiennent au contrat de l’émulateur : ne pas les traiter comme du HTML. |
| 16 | Restreindre les uploads | Sans objet côté serveur ; import/export explicites et limités par SAF et FileProvider privé. Une copie de fichier n’est pas une exécution. |
| 17 | Réduire les réponses API | Pas d’API serveur Kivii ; client GitHub bound la taille et la sélection, Gradle Portal ne garde que 10 IDs, réponses bornées en temps et en taille. |
| 18 | En-têtes de sécurité serveur | Sans objet hors services tiers ; configuration Android et politique HTTPS analysées au point suivant. |
| 19 | Forcer HTTPS | **Corrigé** : Manifest interdit le clair pour les API Android compatibles ; bootstrap par défaut auparavant suivait les redirections automatiquement, désormais rejette les sauts qui sortent des CDN GitHub HTTPS autorisés. L’updater et bootstrap partagent le même contrôle. Shell et sources configurées par l’utilisateur restent indépendants. |
| 20 | Scanner les dépendances | Partiel : rapport de graphe et SBOM CycloneDX CI, digests PRoot/Termux et licences d’actifs ; aucun job de scan CVE vivant et exhaustif constaté. Le SBOM ne vaut pas scan de vulnérabilités ; recommandation séparée pour contrôle récurrent et triage des avis. |
