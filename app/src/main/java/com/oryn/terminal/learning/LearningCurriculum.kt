package com.oryn.terminal.learning

data class LearningText(val fr: String, val en: String) {
    fun inFrench(french: Boolean): String = if (french) fr else en
}

enum class LearningLevel(val label: LearningText) {
    BEGINNER(LearningText("Débutant", "Beginner")),
    INTERMEDIATE(LearningText("Intermédiaire", "Intermediate"))
}

data class LearningChoice(val id: String, val label: LearningText)

class LearningExercise internal constructor(
    val id: String,
    val prompt: LearningText,
    val choices: List<LearningChoice>,
    val feedback: LearningText,
    private val answerKind: AnswerKind,
    private val acceptedAnswers: Set<String>
) {
    /** Evaluates text only. Answers are never executed, persisted or sent anywhere by the curriculum. */
    fun check(answer: String): Boolean {
        if (answer.length > 512) return false
        val normalized = answerKind.normalize(answer) ?: return false
        return acceptedAnswers.any { answerKind.normalize(it) == normalized }
    }

    internal fun withId(newId: String): LearningExercise =
        LearningExercise(newId, prompt, choices, feedback, answerKind, acceptedAnswers)
}

internal enum class AnswerKind {
    CHOICE, COMMAND, OUTPUT;

    fun normalize(input: String): String? = when (this) {
        CHOICE -> input.trim()
        OUTPUT -> input.replace("\r\n", "\n").trim()
        COMMAND -> {
            val command = input.trim()
            // The exercises only expect simple commands without quoting, escapes or shell operators.
            // Neither expansion nor punctuation stripping is appropriate for a literal command.
            if (command.any { it == '\n' || it == '\r' || it == '\'' || it == '"' || it == '\\' }) null
            else command.replace(horizontalWhitespace, " ")
        }
    }

    private companion object {
        val horizontalWhitespace = Regex("[ \\t]+")
    }
}

data class LearningLesson(
    val id: String,
    val title: LearningText,
    val level: LearningLevel,
    val explanation: LearningText,
    val example: LearningText,
    val exercises: List<LearningExercise>,
    val copyablePrompt: LearningText? = null
)

data class LearningTrack(
    val id: String,
    val title: LearningText,
    val description: LearningText,
    val lessons: List<LearningLesson>,
    val attribution: LearningText? = null
)

internal fun t(fr: String, en: String) = LearningText(fr, en)

internal fun choice(
    id: String,
    prompt: LearningText,
    correct: String,
    feedback: LearningText,
    vararg options: Pair<String, LearningText>
): LearningExercise = LearningExercise(
    id, prompt, options.map { (key, label) -> LearningChoice(key, label) }, feedback,
    AnswerKind.CHOICE, setOf(correct)
)

internal fun typed(
    id: String,
    prompt: LearningText,
    kind: AnswerKind,
    feedback: LearningText,
    vararg answers: String
): LearningExercise = LearningExercise(id, prompt, emptyList(), feedback, kind, answers.toSet())

private fun code(lines: String) = t(lines.trimIndent(), lines.trimIndent())

/** IDs are storage keys, not display text. Do not rename or reuse a shipped ID. */
object LearningCurriculum {
    val tracks: List<LearningTrack> = listOf(
        manualTrack().withFunctionalParity(includePrompt = false),
        assistedTrack().withFunctionalParity(includePrompt = true),
        harnessTrack()
    )
}

private fun manualTrack() = LearningTrack(
    id = "manual",
    title = t("Coder à la main", "Code by hand"),
    description = t("Navigue dans le terminal, écris du Python et vérifie ton travail avec Git.",
        "Navigate the terminal, write Python and check your work with Git."),
    lessons = listOf(
        LearningLesson(
            "manual-paths", t("Se repérer dans le terminal", "Find your way in the terminal"), LearningLevel.BEGINNER,
            t("Le shell travaille dans un dossier courant. pwd indique où tu es, ls liste ce qu’il contient et cd change de dossier. Deux points désignent le dossier parent. Ici, les lignes sont des exemples : aucun bouton ne les exécute.",
                "The shell works in a current directory. pwd shows where you are, ls lists its contents, and cd changes directory. Two dots mean the parent directory. The lines here are examples: no button executes them."),
            code("""
                pwd
                /home/lea/projects
                cd oryn
                pwd
                /home/lea/projects/oryn
            """),
            listOf(
                choice("manual-paths-list", t("Quelle commande liste le contenu du dossier courant?", "Which command lists the contents of the current directory?"),
                    "ls", t("ls liste le contenu. pwd affiche le chemin ; cd change le dossier courant.", "ls lists the contents. pwd prints the path; cd changes the current directory."),
                    "pwd" to t("pwd","pwd"), "ls" to t("ls","ls"), "cd" to t("cd","cd")),
                typed("manual-paths-parent", t("Tu es dans /home/lea/projects/oryn. Saisis la commande pour remonter d’un dossier.", "You are in /home/lea/projects/oryn. Type the command to go up one directory."),
                    AnswerKind.COMMAND, t("cd .. remonte d’un seul niveau. cd sans argument revient à ton dossier personnel.", "cd .. goes up one level. cd with no argument returns to your home directory."), "cd ..", "cd ../")
            )
        ),
        LearningLesson(
            "manual-values", t("Variables et valeurs", "Variables and values"), LearningLevel.BEGINNER,
            t("Une variable est un nom donné à une valeur. 3 est un entier, tandis que \"3\" est du texte. Deux valeurs numériques s’additionnent ; deux chaînes se collent. print affiche la valeur calculée.",
                "A variable is a name for a value. 3 is an integer, while \"3\" is text. Two numbers add; two strings concatenate. print displays the resulting value."),
            code("""
                pages = 3
                print(pages + 2)
                print("3" + "2")
            """),
            listOf(
                typed("manual-values-output", t("Saisis la première ligne affichée par l’exemple.", "Type the first line printed by the example."),
                    AnswerKind.OUTPUT, t("3 et 2 sont des entiers, donc 3 + 2 donne 5.", "3 and 2 are integers, so 3 + 2 is 5."), "5"),
                choice("manual-values-text", t("Que vaut la seconde ligne?", "What is the second line?"),
                    "concat", t("Entre guillemets, 3 et 2 sont des caractères. Python les colle pour former 32.", "In quotes, 3 and 2 are characters. Python joins them into 32."),
                    "sum" to t("5","5"), "error" to t("Une erreur","An error"), "concat" to t("32","32"))
            )
        ),
        LearningLesson(
            "manual-conditions", t("Conditions et limites", "Conditions and boundaries"), LearningLevel.BEGINNER,
            t("Une condition choisit le bloc exécuté. L’indentation fait partie de Python. La valeur limite mérite son propre test : >= inclut la limite, > l’exclut.",
                "A condition chooses which block runs. Indentation is part of Python. The boundary value deserves its own test: >= includes it, while > excludes it."),
            code("""
                pages = 10
                if pages >= 10:
                    print("long")
                else:
                    print("short")
            """),
            listOf(
                choice("manual-conditions-boundary", t("Quelle valeur vérifie que la limite 10 est bien incluse?", "Which value checks that 10 itself is included?"),
                    "equal", t("À 10 exactement, >= est vrai et > serait faux. C’est le cas qui révèle la différence.", "At precisely 10, >= is true and > would be false. That's the case that exposes the difference."),
                    "under" to t("9","9"), "equal" to t("10","10"), "over" to t("11","11")),
                typed("manual-conditions-output", t("Si pages vaut 9, quel mot s’affiche?", "If pages is 9, what word is printed?"),
                    AnswerKind.OUTPUT, t("9 est inférieur à 10. C’est le bloc else qui affiche short.", "9 is below 10. The else block prints short."), "short")
            )
        ),
        LearningLesson(
            "manual-functions", t("Fonctions et tests", "Functions and tests"), LearningLevel.INTERMEDIATE,
            t("Une fonction isole un comportement. return remet un résultat à l’appelant et ne l’affiche pas. Un test simple appelle la fonction avec une valeur connue et compare le résultat attendu ; vérifie aussi zéro et un cas limite. Ici assert sert à apprendre, pas à valider des entrées en production.",
                "A function isolates behavior. return hands a result back without printing it. A simple test calls the function with a known input and compares the expected result; also check zero and a boundary. Here assert is a learning tool, not production input validation."),
            code("""
                def total(pages, bonus=0):
                    return pages + bonus

                assert total(3, 2) == 5
                assert total(0) == 0
                print(total(4))
            """),
            listOf(
                choice("manual-functions-return", t("Sans la dernière ligne print, qu’affiche l’exemple si les assertions passent?", "Without the last print line, what is displayed when both assertions pass?"),
                    "nothing", t("Ni return ni une assertion réussie n’affiche de valeur. Seul print produit une sortie ici.", "Neither return nor a passing assertion prints a value. Only print produces output here."),
                    "zero" to t("0","0"), "five" to t("5","5"), "nothing" to t("Rien","Nothing")),
                typed("manual-functions-default", t("Saisis la sortie de print(total(4)).", "Type the output of print(total(4))."),
                    AnswerKind.OUTPUT, t("Sans second argument, bonus vaut 0. La fonction renvoie 4.", "Without a second argument, bonus defaults to 0. The function returns 4."), "4")
            )
        ),
        LearningLesson(
            "manual-git", t("Lire les changements Git", "Read Git changes"), LearningLevel.INTERMEDIATE,
            t("Git distingue les fichiers de travail, la sélection pour le prochain commit et l’historique. git status indique quoi examiner. git diff montre les changements non préparés des fichiers suivis ; git diff --staged montre ce qui sera enregistré.",
                "Git distinguishes working files, the staged selection for the next commit, and history. git status tells you what to inspect. git diff shows unstaged changes to tracked files; git diff --staged shows what will be recorded."),
            code("""
                git status --short
                 M reader.py
                git diff -- reader.py
                git diff --staged
            """),
            listOf(
                typed("manual-git-staged", t("Saisis la commande pour relire tout ce qui est préparé pour le prochain commit.", "Type the command to review all changes staged for the next commit."),
                    AnswerKind.COMMAND, t("git diff --staged compare la sélection avec le dernier commit. --cached est un synonyme.", "git diff --staged compares the selection with the last commit. --cached is a synonym."), "git diff --staged", "git diff --cached"),
                choice("manual-git-untracked", t("Un fichier neuf apparaît avec ?? dans git status --short. Qu’est-ce que cela signifie?", "A new file shows ?? in git status --short. What does it mean?"),
                    "untracked", t("?? signifie non suivi : le fichier existe, mais il n’est pas préparé et n’apparaît pas dans git diff par défaut.", "?? means untracked: the file exists, but it is not staged and does not appear in the default git diff."),
                    "committed" to t("Il est déjà enregistré.","It is already committed."), "untracked" to t("Git ne suit pas encore ce fichier.","Git does not track it yet."), "deleted" to t("Le fichier a été supprimé.","The file was deleted."))
            )
        ),
        LearningLesson(
            "manual-project", t("Mini-projet : un plan de lecture", "Mini project: a reading plan"), LearningLevel.INTERMEDIATE,
            t("But : combien de jours faut-il pour finir un livre ? Découpe le problème : une fonction calcule, un test vérifie les cas limites, puis le terminal affiche pour le lecteur. Le contrat ci-dessous prend des nombres entiers : pages ≥ 0, rythme > 0.",
                "Goal: how many days will it take to finish a book? Split the problem: a function calculates, tests check boundaries, then the terminal displays the result. The contract below takes integer inputs: pages ≥ 0, pace > 0."),
            code("""
                def reading_days(pages, pace):
                    if pages < 0 or pace <= 0:
                        raise ValueError("invalid input")
                    return (pages + pace - 1) // pace

                assert reading_days(0, 20) == 0
                assert reading_days(20, 20) == 1
                assert reading_days(21, 20) == 2
                print(reading_days(95, 20))
            """),
            listOf(
                typed("manual-project-ceiling", t("Saisis le nombre affiché pour 95 pages à 20 pages par jour.", "Type the number printed for 95 pages at 20 pages per day."),
                    AnswerKind.OUTPUT, t("Quatre jours couvrent 80 pages. Les 15 restantes demandent un cinquième jour.", "Four days cover 80 pages. The remaining 15 need a fifth day."), "5"),
                choice("manual-project-invalid", t("Quel test vérifie que le rythme zéro est refusé?", "Which test checks that a zero pace is rejected?"),
                    "raises", t("Un rythme de zéro est une erreur du contrat. Vérifie que reading_days(20, 0) déclenche ValueError, au lieu de choisir un résultat arbitraire.", "A zero pace violates the contract. Check that reading_days(20, 0) raises ValueError instead of accepting an arbitrary result."),
                    "tracking" to t("Vérifier que reading_days(0, 20) vaut 0.","Check that reading_days(0, 20) is 0."), "raises" to t("Vérifier que reading_days(20, 0) lève ValueError.","Check that reading_days(20, 0) raises ValueError."), "ignore" to t("Ignorer l’entrée et afficher 20.","Ignore the input and print 20."))
            )
        )
    )
)

private fun assistedTrack() = LearningTrack(
    id = "assisted",
    title = t("Coder avec l’IA", "Code with AI"),
    description = t("Donne une tâche précise à un assistant, lis ses changements et vérifie le résultat avant de l’accepter.",
        "Give an assistant a precise task, read its changes, and verify the result before accepting it."),
    lessons = listOf(
        LearningLesson(
            "assisted-roles", t("CLI, modèle et MCP", "CLI, model, and MCP"), LearningLevel.BEGINNER,
            t("Une CLI est l’interface avec laquelle tu échanges en ligne de commande. Un LLM est le modèle qui génère une réponse ou propose du code. MCP est un protocole que certains clients utilisent pour accéder à des outils ou à des données : ni un modèle, ni une permission générale.",
                "A CLI is the interface you interact with on the command line. An LLM is the model that generates a reply or proposes code. MCP is a protocol some clients use to access tools or data: neither a model nor a blanket permission."),
            t("Tu saisis une demande dans la CLI. Le modèle propose une correction. Si le client a un outil de documentation autorisé via MCP, il peut consulter cette documentation ; il peut aussi travailler sans MCP.",
                "You type a request into the CLI. The model proposes a fix. If the client has a permitted documentation tool via MCP, it can look up those docs; it can also work without MCP."),
            listOf(
                choice("assisted-roles-model", t("Qu’est-ce qui génère la proposition de code?", "What generates the code proposal?"),
                    "model", t("Le LLM génère la proposition. La CLI l’affiche et MCP peut fournir un accès à des outils, si le client le permet.", "The LLM generates the proposal. The CLI displays it, and MCP can provide tool access if the client allows it."),
                    "cli" to t("L’interface CLI","The CLI interface"), "mcp" to t("Le protocole MCP","The MCP protocol"), "model" to t("Le modèle de langage","The language model")),
                choice("assisted-roles-permission", t("Que permet à lui seul l’ajout d’un outil MCP?", "What does adding an MCP tool, by itself, allow?"),
                    "bounded", t("Les possibilités dépendent de l’outil et des autorisations du client. Vérifie leur portée avant d’activer ou d’autoriser une action.", "The possibilities depend on the tool and the client's permissions. Check their scope before enabling or authorizing an action."),
                    "admin" to t("Lire et modifier tous les fichiers.","Read and edit every file."),
                    "bounded" to t("Exposer les capacités de cet outil, selon les permissions.","Expose that tool's capabilities, subject to permissions."),
                    "truth" to t("Garantir que la réponse du modèle est vraie.","Guarantee the model's answer is correct."))
            )
        ),
        LearningLesson(
            "assisted-prompts", t("Décrire une petite tâche", "Describe a small task"), LearningLevel.BEGINNER,
            t("Une demande utile contient le problème, la portée, un résultat vérifiable et les contraintes. Commence par une modification réversible. Ne donne pas de secret et ne demande pas à l’assistant de tout refaire pour corriger un seul comportement.",
                "A useful request contains the problem, the scope, a verifiable result, and constraints. Start with a reversible change. Don't include secrets or ask the assistant to rewrite everything for a single fix."),
            t("Dans reader.py, reading_days(21, 20) vaut 1 au lieu de 2. Propose un diff limité à cette fonction et à ses tests. Préserve le nom de la fonction et n’ajoute aucune dépendance. Prévois les vérifications (0, 20) → 0 et (21, 20) → 2.",
                "In reader.py, reading_days(21, 20) returns 1 instead of 2. Propose a diff limited to this function and its tests. Keep the function name and add no dependencies. Include checks for (0, 20) → 0 and (21, 20) → 2."),
            listOf(
                choice("assisted-prompts-scope", t("Quelle demande est la plus facile à vérifier?", "Which request is easiest to verify?"),
                    "specific", t("Une entrée, une sortie attendue et une portée étroite permettent de vérifier le résultat sans deviner ce que « mieux » veut dire.", "An input, expected output and narrow scope let you verify the result without guessing what “better” means."),
                    "specific" to t("Corrige le résultat de (21, 20) et ajoute un test.","Fix the result for (21, 20) and add a test."),
                    "performance" to t("Optimise tout le dépôt.","Optimize the entire repository."),
                    "magic" to t("Fais marcher le code sans explication.","Make the code work without explanation.")),
                typed("assisted-prompts-expected", t("Dans la demande d’exemple, quel résultat attends-tu pour (21, 20)?", "In the sample request, what result do you expect for (21, 20)?"),
                    AnswerKind.OUTPUT, t("Le résultat attendu est 2 : la 21e page doit tenir dans un deuxième jour.", "The expected result is 2: the 21st page requires a second day."), "2")
            )
        ),
        LearningLesson(
            "assisted-test-output", t("Lire le vrai résultat des tests", "Read the actual test result"), LearningLevel.BEGINNER,
            t("« Les tests passent » n’est qu’une affirmation. Consulte la sortie réelle : vérifie que les tests attendus ont été exécutés et lis le premier échec. Réussir un test ciblé ne prouve pas que le reste du projet fonctionne.",
                "“Tests pass” is only a claim. Read the actual output: check that the intended tests ran and inspect the first failure. Passing a targeted test does not prove that the rest of the project works."),
            code("""
                F
                FAIL: test_rounds_up
                AssertionError: 1 != 2
                Ran 1 test
                FAILED (failures=1)
            """),
            listOf(
                choice("assisted-tests-verdict", t("Quel état le rapport montre-t-il vraiment?", "What state does this report actually show?"),
                    "failed", t("Un test a été exécuté et il a échoué. Le modèle peut se tromper ; cette sortie contredit toute affirmation de réussite.", "One test ran and failed. The model can be wrong; this output contradicts any claim of success."),
                    "skipped" to t("Aucun test n’a été exécuté.","No tests ran."), "passed" to t("Le projet est validé.","The project is validated."), "failed" to t("Un test a échoué.","One test failed.")),
                typed("assisted-tests-count", t("Combien de tests ont réellement été exécutés?", "How many tests actually ran?"),
                    AnswerKind.OUTPUT, t("Ran 1 test indique la quantité exécutée. Le résultat distinct est FAILED.", "Ran 1 test tells you how many ran. The separate result is FAILED."), "1")
            )
        ),
        LearningLesson(
            "assisted-diff", t("Relire le diff avant d’accepter", "Review the diff before accepting"), LearningLevel.INTERMEDIATE,
            t("Dans un diff Git, − indique une ligne retirée et + une ligne ajoutée. Compare d’abord la portée avec ta demande. Un changement inattendu mérite une explication ou un diff plus petit, même si la fonction principale paraît corrigée.",
                "In a Git diff, − marks a removed line and + an added line. First compare the scope to your request. An unexpected change needs an explanation or smaller patch, even if the primary function looks fixed."),
            code("""
                git diff -- reader.py
                -    return pages // pace
                +    return (pages + pace - 1) // pace
            """),
            listOf(
                typed("assisted-diff-command", t("Saisis la commande pour limiter la lecture du diff non préparé à reader.py.", "Type the command to review only the unstaged diff for reader.py."),
                    AnswerKind.COMMAND, t("git diff -- reader.py affiche le diff du seul fichier. -- sépare les options du chemin.", "git diff -- reader.py shows the diff for just that file. -- separates options from the path."), "git diff -- reader.py", "git diff reader.py"),
                choice("assisted-diff-scope", t("Le diff modifie aussi les paramètres de connexion, sans rapport avec le bug. Que fais-tu?", "The diff also changes connection settings unrelated to the bug. What do you do?"),
                    "narrow", t("Ne valide pas ces réglages par association. Demande une correction limitée, lis le nouveau diff et relance les tests.", "Don't approve those settings by association. Ask for a scoped change, review the new diff, and run tests again."),
                    "accept" to t("J’accepte tout si la ligne corrigée semble juste.","Accept everything if the fixed line looks right."),
                    "narrow" to t("J’isole la correction et demande un diff sans le changement hors sujet.","Isolate the fix and ask for a diff without the unrelated change."),
                    "hide" to t("Je ne regarde que la ligne + de la fonction.","Only look at the function's + line."))
            )
        ),
        LearningLesson(
            "assisted-data", t("Limiter les données et permissions", "Limit data and permissions"), LearningLevel.INTERMEDIATE,
            t("Un fichier .env ou un journal peut contenir des clés, des cookies ou des données privées. Partage un exemple minimal où ces valeurs sont remplacées, et limite les accès du client aux fichiers nécessaires. Un outil en lecture seule peut quand même exposer le contenu lu.",
                "An .env file or log can contain keys, cookies, or private data. Share a minimal example with those values replaced and limit the client's access to the necessary files. A read-only tool can still expose what it reads."),
            code("""
                Authorization: Bearer [REDACTED]
                HTTP 401 Unauthorized
            """),
            listOf(
                choice("assisted-data-minimal", t("Que peux-tu fournir pour discuter de ce 401 sans exposer de clé?", "What can you provide to discuss this 401 without exposing the key?"),
                    "redacted", t("L’état HTTP et un exemple expurgé suffisent pour commencer. Garde la vraie valeur locale et ne mets pas de clé dans un prompt ou un diff.", "The HTTP status and a redacted example are enough to start. Keep the actual value local and out of prompts and diffs."),
                    "raw" to t("La ligne Authorization avec la vraie clé.","The Authorization line with the real key."),
                    "env" to t("Le fichier .env complet.","The full .env file."),
                    "redacted" to t("L’état 401 et les en-têtes sans secrets.","The 401 status and headers with secrets removed.")),
                choice("assisted-data-approval", t("Une proposition indique que l’assistant doit lire tous tes dossiers. Quelle réponse convient?", "A proposal says the assistant needs to read all your folders. Which response fits?"),
                    "scope", t("Demande pourquoi un accès est requis et borne-le au dossier ou à l’extrait nécessaire. Pas d’accès large par défaut.", "Ask why access is needed and narrow it to the required folder or excerpt. Do not grant broad access by default."),
                    "scope" to t("Je demande le fichier précis et je garde le reste inaccessible.","Ask for the specific file and keep the rest inaccessible."),
                    "all" to t("J’autorise tout pour gagner du temps.","Allow everything to save time."),
                    "readonly" to t("J’autorise tout du moment que l’accès est en lecture seule.","Allow everything as long as it is read-only."))
            )
        ),
        LearningLesson(
            "assisted-project", t("Mini-projet : valider une correction", "Mini project: validate a fix"), LearningLevel.INTERMEDIATE,
            t("Le but est de corriger un cas précis sans laisser l’assistant élargir la tâche. Dans cette simulation, tu définis le contrat, inspectes les lignes modifiées, puis compares le rapport de test au contrat. Rien n’est exécuté ni envoyé à un assistant.",
                "The goal is to fix a specific case without letting the assistant expand the task. In this simulation, define the contract, inspect the changed lines, then compare the test report to the contract. Nothing is executed or sent to an assistant."),
            t("""
                Contrat : 0 page → 0 jour ; 21 pages à 20/jour → 2 jours.
                Diff proposé :
                - return pages // pace
                + return (pages + pace - 1) // pace
                Tests exécutés : test_zero, test_exact, test_rounds_up.
                Résultat : Ran 3 tests — OK
            """.trimIndent(),
            """
                Contract: 0 pages → 0 days; 21 pages at 20/day → 2 days.
                Proposed diff:
                - return pages // pace
                + return (pages + pace - 1) // pace
                Tests run: test_zero, test_exact, test_rounds_up.
                Result: Ran 3 tests — OK
            """.trimIndent()),
            listOf(
                typed("assisted-project-count", t("Combien de tests ciblés valident le changement proposé?", "How many targeted tests validate the proposed change?"),
                    AnswerKind.OUTPUT, t("Trois tests ciblés ont réussi. C’est une preuve pour ces cas, pas pour tout le produit.", "Three targeted tests passed. That is evidence for these cases, not the whole product."), "3"),
                choice("assisted-project-next", t("Avant une livraison réelle, quel contrôle te manque?", "Before an actual release, what check is still missing?"),
                    "broader", t("Lis le diff complet et exécute les vérifications pertinentes du projet. Les trois tests ne couvrent que le contrat affiché.", "Review the full diff and run relevant project checks. The three tests only cover the contract shown."),
                    "publish" to t("Aucun : il faut publier dès que l’IA est d’accord.","None: publish whenever the AI agrees."),
                    "broader" to t("Le diff complet et les autres tests pertinents du projet.","The full diff and the project's other relevant tests."),
                    "secrets" to t("Donner les identifiants de publication au modèle.","Give the model the publishing credentials."))
            )
        )
    )
)
