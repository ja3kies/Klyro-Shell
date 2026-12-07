package com.oryn.terminal.learning

private val parityPrompt = t(
    """
    Tu es responsable QA et produit. Audite la parité fonctionnelle entre [APP DE RÉFÉRENCE] et [MON APP]. Mon objectif est [OBJECTIF RÉEL], pour [PUBLIC ET APPAREIL]. Mon dépôt est [URL]. Contexte disponible : [OS, VERSIONS, CANAUX, ÉTAT DE DÉPART]. Ne modifie pas le code pendant l’audit.

    1. Identifie les deux versions/numéros de build et leurs canaux. Note l’OS, l’appareil ou l’émulateur, le profil, les permissions et les données de départ. Relie chaque APK testé à sa source et à son commit si c’est vérifiable. Ne remplace pas une inconnue par une supposition.
    2. Liste les parcours fréquents avec leur vrai point d’entrée : launcher, autre app, réglages, écran principal. Pour chacun, décris préconditions, gestes, résultat visible et état conservé. Ajoute au moins le refus d’autorisation, l’annulation ou une erreur pertinente, puis la reprise.
    3. Observe le même parcours dans les deux apps. Indique les preuves et leurs limites : code ou documentation officielle, test JVM, émulateur, appareil physique, disponibilité dans le canal. Distingue Absent, Partiel, Implémenté, Testé et Livré. Un build vert n’est pas une mise à jour disponible. Si les preuves se contredisent, sépare les builds et explique ce que chacune prouve. Si tu n’as pas accès au matériel, note « non vérifié sur appareil ».
    4. Donne un tableau : parcours, preuve côté référence, preuve côté mon app, écart et niveau, impact utilisateur, test d’acceptation, prochaine action. Classe les priorités selon fréquence, blocage ou risque de perte de données, existence d’un détour et effort. Ne confonds pas parité de résultat et ressemblance visuelle.
    5. Pour chaque écart prioritaire, propose le plus petit correctif utile et un test « Étant donné / Quand / Alors » depuis le vrai point d’entrée. Vérifie aussi que l’annulation et une mise à jour conservent les données. N’intègre aucun code tiers sans vérifier que sa licence est compatible ; préfère une réimplémentation indépendante du comportement sur les API officielles. N’installe rien, ne publie rien et ne manipule pas mes données sans accord explicite.

    Termine avec les 3 écarts à traiter en premier, les preuves manquantes et l’action de validation suivante. Pas de feu vert sans preuve sur le canal qui m’intéresse.
    """.trimIndent(),
    """
    Act as the QA and product owner. Audit functional parity between [REFERENCE APP] and [MY APP]. My goal is [REAL OUTCOME], for [AUDIENCE AND DEVICE]. My repository is [URL]. Known context: [OS, VERSIONS, CHANNELS, STARTING STATE]. Do not modify code during the audit.

    1. Identify both build/version numbers and their channels. Record the OS, physical device or emulator, profile, permissions, and starting data. Connect each tested APK to its source and commit where verifiable. Mark unknowns instead of guessing.
    2. List frequent user journeys from their real entry points: launcher, another app, Settings, main screen. For each, record preconditions, gestures, visible outcome and retained state. Include a relevant denied permission, cancellation or failure, then recovery.
    3. Observe the same journey in both apps. Cite evidence with its limits: official code or documentation, JVM tests, emulator, physical device, and distribution channel. Distinguish Missing, Partial, Implemented, Tested and Shipped. A green build does not mean an update is available. If evidence conflicts, separate the builds and explain what each proves. With no physical device, say “not verified on device”.
    4. Provide a table: journey, reference evidence, my app's evidence, gap and maturity, user impact, acceptance test, next action. Prioritize by frequency, blockage or risk of data loss, workaround and effort. Do not equate visual similarity with comparable outcomes.
    5. For each priority gap, propose the smallest useful fix and a Given / When / Then acceptance test starting at the actual entry point. Check that cancellation and an update also preserve data. Do not import third-party code before verifying license compatibility; prefer independently reproducing the behavior with official APIs. Do not install, publish or alter my data without explicit consent.

    Close with the first 3 gaps to address, missing evidence and the next validation action. No go-ahead without evidence from the channel I care about.
    """.trimIndent()
)

internal fun LearningTrack.withFunctionalParity(includePrompt: Boolean): LearningTrack =
    copy(lessons = lessons + functionalParityLessons.map { lesson ->
        lesson.copy(
            id = "$id-${lesson.id}",
            exercises = lesson.exercises.map { it.withId("$id-${it.id}") },
            copyablePrompt = if (includePrompt) lesson.copyablePrompt else null
        )
    })

private val functionalParityLessons = listOf(
    LearningLesson(
        "parity-baseline", t("Audit de parité : versions et périmètre", "Parity audit: builds and scope"), LearningLevel.INTERMEDIATE,
        t("La parité fonctionnelle compare le résultat d’un même parcours, pas le design des boutons. Identifie les versions, canaux et appareils des deux apps. Note aussi le profil Android, les permissions et l’état initial. Si une version manque, laisse la preuve ouverte.",
            "Functional parity compares the outcome of the same journey, not the button designs. Identify both apps' builds, channels and devices. Also record the Android profile, permissions and starting state. Leave a claim open when a build is unknown."),
        t("Exemple historique : Termux (référence à identifier) et Kivii Preview 2213.1. Une branche plus récente et la Preview installée ne sont pas la même version.",
            "Historical example: Termux (identify the reference build) and Kivii Preview 2213.1. A newer branch and the installed Preview are not the same build."),
        listOf(
            choice("parity-baseline-record",
                t("Un testeur dit « ça marche chez moi ». Que relèves-tu avant de comparer ?", "A tester says “it works for me”. What do you record before comparing?"),
                "versions", t("Il faut pouvoir reproduire le même contexte dans les deux apps.", "You need a matching context that you can reproduce in both apps."),
                "design" to t("Le thème et rien d’autre", "The theme and nothing else"),
                "versions" to t("Les deux builds et canaux, l’OS, l’appareil et l’état de départ", "Both builds and channels, OS, device and starting state"),
                "latest" to t("Le dernier commit du dépôt, même si ce n’est pas le build installé", "The latest repository commit even if it is not the installed build")),
            typed("parity-baseline-preview",
                t("Quel identifiant de Preview dois-tu garder pour Kivii dans cet exemple ?", "Which Preview identifier should you keep for Kivii in this example?"),
                AnswerKind.OUTPUT, t("2213.1 identifie ici le build comparé, pas un candidat d’une autre branche.", "2213.1 identifies the compared build, not a candidate from another branch."),
                "2213.1", "0.4.24-dev.2213.1")
        )
    ),
    LearningLesson(
        "parity-journeys", t("Audit de parité : les parcours d’usage", "Parity audit: user journeys"), LearningLevel.INTERMEDIATE,
        t("Pars de l’objectif utilisateur. Un parcours se décrit avec un point d’entrée, des préconditions, des actions et un résultat observable. Teste le succès et les cas qui changent l’issue : Refuser, Annuler, erreur puis reprise. Ne confonds pas raccourci différent et résultat manquant.",
            "Start from the user goal. Describe each journey with an entry point, preconditions, actions and an observable outcome. Cover success and cases that change the outcome: denied permission, cancel, or failure and recovery. A different shortcut is not a missing result."),
        t("Fichiers Android → Ouvrir avec → lire Demo.kt sans changer l’original. Importer une copie depuis les réglages règle un autre besoin, même si le fichier est identique.",
            "Android Files → Open with → read Demo.kt without changing the original. Importing a copy from Settings solves a different need, even with the same file."),
        listOf(
            choice("parity-journey-entry", t("Quel point de départ prouve « Ouvrir avec » ?", "Which starting point proves “Open with”?"), "files",
                t("Le test doit commencer dans Fichiers et observer le sélecteur d’app Android.", "Start in Files and observe the Android app chooser."),
                "settings" to t("Réglages → Importer un fichier", "Settings → Import a file"),
                "terminal" to t("Une commande dans le terminal", "A command in the terminal"),
                "files" to t("Un fichier texte sélectionné dans Fichiers Android", "A text file selected in Android Files")),
            choice("parity-journey-recovery", t("Tu annules la sélection, puis réessaies. Quel résultat dois-tu vérifier ?", "You cancel the chooser then retry. Which result should you verify?"), "unchanged",
                t("L’annulation ne doit rien modifier. Le nouvel essai peut reprendre depuis le même point d’entrée.", "Cancellation must change nothing. You can retry from the same entry point."),
                "unchanged" to t("Original inchangé, retour sans erreur et nouvel essai possible", "Original unchanged, clean return and retry available"),
                "copied" to t("Une copie est créée quand même", "A copy is made anyway"),
                "skip" to t("Seul le nombre de boutons compte", "Only the number of buttons matters"))
        )
    ),
    LearningLesson(
        "parity-evidence", t("Audit de parité : arbitrer les preuves", "Parity audit: assess evidence"), LearningLevel.INTERMEDIATE,
        t("Absent : le parcours manque dans le build vérifié. Partiel : seule une partie du résultat est disponible. Implémenté : code présent. Testé : donne le niveau exact et la version (JVM, émulateur ou appareil). Livré : l’APK correspondant est vérifié dans le canal attendu. Ces dimensions se cumulent ; elles ne s’équivalent pas.",
            "Missing: the journey is absent in the checked build. Partial: only some of the outcome is available. Implemented: code is present. Tested: name the exact level and build (JVM, emulator or device). Shipped: verify the matching APK in the expected channel. These dimensions can coexist; they are not equivalent."),
        t("A : une CI verte et un émulateur ouvrent Demo.kt sur la candidate. B : App Updates propose encore 2213.1, dont le manifeste n’a pas le point d’entrée. C : une capture de l’app sans numéro de version.",
            "A: green CI and an emulator open Demo.kt on the candidate. B: App Updates still offers 2213.1, whose manifest lacks the entry point. C: an app screenshot with no build number."),
        listOf(
            choice("parity-evidence-conflict", t("Les preuves A, B et C se contredisent-elles ?", "Do pieces of evidence A, B and C contradict each other?"), "different",
                t("Non : la candidate est testée sur émulateur, le parcours n’est pas dans la Preview 2213.1. La capture sans version ne départage pas ces builds.",
                    "No: the candidate is tested on emulator, but Preview 2213.1 lacks the journey. An unversioned screenshot cannot distinguish the builds."),
                "different" to t("Candidate testée sur émulateur, non livrée sur le canal comparé", "Candidate tested on emulator, not shipped to the compared channel"),
                "shipped" to t("La CI verte prouve que le correctif est livré", "Green CI proves the fix shipped"),
                "pixel" to t("La capture prouve le fonctionnement sur le Pixel", "The screenshot proves it works on Pixel")),
            typed("parity-evidence-status", t("Pour la Preview 2213.1 de l’exemple, saisis le statut du parcours : Absent ou Livré.", "For Preview 2213.1 in the example, type the journey status: Missing or Shipped."),
                AnswerKind.OUTPUT, t("Absent dans ce build précis, même si une autre version l’implémente.", "Missing from this exact build, even if another version implements it."),
                "Absent", "absent", "Missing", "missing")
        )
    ),
    LearningLesson(
        "parity-action-plan", t("Audit de parité : prioriser les écarts", "Parity audit: prioritize the gaps"), LearningLevel.INTERMEDIATE,
        t("Priorise selon fréquence, blocage, risque sur les données et possibilité de contournement. Pour chaque écart important, définis la plus petite correction utile et un test d’acceptation « Étant donné / Quand / Alors » depuis le vrai point d’entrée. Vérifie la licence avant tout emprunt de code et ne déduis pas un résultat sur appareil d’un test en émulateur.",
            "Prioritize by frequency, blockage, data risk and workarounds. For each important gap, define the smallest useful fix and a Given / When / Then acceptance test starting from the real entry point. Verify the license before using any source code, and do not infer a physical-device outcome from an emulator."),
        t("Étant donné un fichier Kotlin de test dans Téléchargements, quand j’ouvre le document depuis Fichiers avec l’app, alors je lis son texte et le fichier original reste inchangé.",
            "Given a Kotlin test file in Downloads, when I open it from Files with the app, then I can read it and the original file is unchanged."),
        listOf(
            choice("parity-priority", t("Par quoi commences-tu si les autres conditions sont identiques ?", "Where do you start if all other conditions are equal?"), "data",
                t("Un parcours fréquent et bloquant, surtout s’il met les données en jeu, passe avant une différence cosmétique.", "A frequent blocking journey, especially one risking data, precedes cosmetic differences."),
                "color" to t("L’écart de couleur du bouton", "The button color difference"),
                "data" to t("Le risque de perdre un fichier en annulant une action quotidienne", "The risk of losing a file when cancelling a daily action"),
                "count" to t("Le changement qui produit le plus de lignes de code", "The change that produces the most lines of code")),
            choice("parity-license", t("L’app de référence est open source, mais sa licence est incompatible avec ton projet. Qu’empruntes-tu ?", "The reference app is open source, but its license is incompatible with your project. What may you reuse?"), "behavior",
                t("Tu peux observer le parcours et réimplémenter son résultat avec les API officielles, sans reprendre le code incompatible.", "Observe the journey and independently reproduce its outcome through official APIs, without importing incompatible code."),
                "rename" to t("Le code en changeant les noms", "The code with renamed symbols"),
                "credit" to t("Le code complet avec un simple crédit", "All the code with attribution alone"),
                "behavior" to t("Le comportement observé, réimplémenté indépendamment", "The observed behavior, independently reimplemented"))
        ),
        copyablePrompt = parityPrompt
    )
)
