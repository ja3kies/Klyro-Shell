package com.oryn.terminal.plugins

import com.oryn.terminal.ui.KlyroCommandSearch
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.Locale

/** How a developer command is delivered to the real terminal. */
enum class KlyroDevToolExecution(val label: String) {
    /** Preserve Klyro's original insert-without-Enter behavior. */
    INSERT_ONLY("Insert"),

    /** Queue a complete command for execution in the current Bash session. */
    RUN("Run"),

    /** Queue in the current terminal so fzf/AI/other full-screen tools own stdin. */
    INTERACTIVE("Open interactive"),

    /** Require an explicit Klyro confirmation before queueing. */
    CONFIRM_RUN("Confirm & run")
}

/** Argument selection offered by the palette before a command is queued. */
enum class KlyroDevToolArgumentKind {
    NONE,
    TEXT,
    CHOICE,
    TASK
}

enum class KlyroDevToolOrigin {
    BUILTIN,
    DISCOVERED,
    IMPORTED
}

/**
 * Categorized developer command.
 *
 * [template] is a literal executable/function name plus an optional fixed safe
 * argument list. It is never evaluated by Klyro. User arguments are separate,
 * validated, shell-quoted and appended by [buildCommand]. Commands are queued
 * only after the palette's safety checks; state-changing commands additionally
 * require explicit confirmation.
 */
data class KlyroDevToolEntry(
    val id: String,
    val label: String,
    val template: String,
    val description: String,
    val category: String,
    val requiresArgument: Boolean = false,
    val argumentHint: String = "",
    val stateChanging: Boolean = false,
    val icon: String = "terminal",
    val localizedDescriptions: Map<String, String> = emptyMap(),
    val execution: KlyroDevToolExecution = KlyroDevToolExecution.INSERT_ONLY,
    val argumentKind: KlyroDevToolArgumentKind = KlyroDevToolArgumentKind.NONE,
    val argumentChoices: List<String> = emptyList(),
    val origin: KlyroDevToolOrigin = KlyroDevToolOrigin.BUILTIN
) {
    /** Compatibility API. Invalid input never produces a partially completed command. */
    fun buildInsertion(argument: String? = null): String = buildCommand(argument) ?: template

    /** Strict command construction for actual delivery. Null means do not execute. */
    fun buildCommand(argument: String? = null): String? {
        if (!KlyroDevToolsCatalog.isSafeTemplate(template)) return null
        if (!hasArgumentPicker) return template.trim()
        if (!requiresArgument && argument.isNullOrBlank()) return template.trim()
        val value = argument?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (!validArgument(value)) return null
        // Single-quote the argument. It cannot become an operator, substitution,
        // redirection, another command, or an unquoted whitespace split.
        return template.trim() + " " + shellQuote(value)
    }

    val hasArgumentPicker: Boolean
        get() = argumentKind != KlyroDevToolArgumentKind.NONE || requiresArgument || argumentChoices.isNotEmpty()

    val needsConfirmation: Boolean
        get() = stateChanging || execution == KlyroDevToolExecution.CONFIRM_RUN

    fun descriptionFor(locale: Locale?): String {
        if (locale == null) return description
        val tag = locale.toLanguageTag().lowercase(Locale.ROOT)
        val language = locale.language.lowercase(Locale.ROOT)
        return localizedDescriptions[tag]
            ?: localizedDescriptions[language]
            ?: localizedDescriptions[language.substringBefore('-')]
            ?: description
    }

    private fun validArgument(value: String): Boolean {
        if (value.length > KlyroDevToolsCatalog.MAX_ARGUMENT_LENGTH) return false
        if (value.any { it.isISOControl() }) return false
        if (value.any { it.code == 0x2028 || it.code == 0x2029 }) return false
        if (!Charsets.UTF_8.newEncoder().canEncode(value)) return false
        if (argumentKind == KlyroDevToolArgumentKind.CHOICE && argumentChoices.isNotEmpty() && value !in argumentChoices) return false
        if (argumentKind == KlyroDevToolArgumentKind.TASK &&
            !KlyroDevToolsCatalog.GRADLE_TASK.matches(value)) return false
        return true
    }

    companion object {
        fun shellQuote(value: String): String =
            "'" + value.replace("'", "'\\''") + "'"
    }
}

/**
 * Curated built-in developer commands. Custom imported/discovered commands are
 * stored separately and are never silently merged over a built-in identifier.
 */
object KlyroDevToolsCatalog {

    const val CATEGORY_MAINTENANCE = "Maintenance"
    const val CATEGORY_PROJECTS = "Projects"
    const val CATEGORY_SEARCH = "Search"
    const val CATEGORY_SYNC = "Sync"
    const val CATEGORY_SYSTEM = "System"
    const val CATEGORY_ALIASES = "Aliases"
    const val CATEGORY_AI = "AI"
    const val CATEGORY_CUSTOM = "Custom"
    const val MAX_ARGUMENT_LENGTH = 512

    val GRADLE_TASK = Regex("[A-Za-z0-9_.:-]{1,160}")
    private val COMMAND = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
    private val FIXED_ARG = Regex("[-A-Za-z0-9][-A-Za-z0-9._:@%+=/]{0,127}")

    private val entries: List<KlyroDevToolEntry> = listOf(
        KlyroDevToolEntry(
            "dev-maintain", "Maintain environment", "dev-maintain",
            "Run maintenance tasks on the development environment",
            CATEGORY_MAINTENANCE, stateChanging = true, icon = "wrench",
            localizedDescriptions = mapOf("fr" to "Exécuter la maintenance de l'environnement de développement"),
            execution = KlyroDevToolExecution.CONFIRM_RUN
        ),
        KlyroDevToolEntry(
            "dev-update", "Update tools", "dev-update",
            "Update installed developer tools and packages",
            CATEGORY_MAINTENANCE, stateChanging = true, icon = "refresh",
            localizedDescriptions = mapOf("fr" to "Mettre à jour les outils et paquets de développement installés"),
            execution = KlyroDevToolExecution.CONFIRM_RUN
        ),
        KlyroDevToolEntry(
            "dev-doctor", "Diagnostics", "dev-doctor",
            "Check development environment health and report issues",
            CATEGORY_MAINTENANCE, icon = "stethoscope",
            localizedDescriptions = mapOf("fr" to "Vérifier l'état de l'environnement de développement"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "dev-backup", "Backup workspace", "dev-backup",
            "Create a validated backup of the current workspace",
            CATEGORY_MAINTENANCE, stateChanging = true, icon = "archive",
            localizedDescriptions = mapOf("fr" to "Créer une sauvegarde validée de l'espace de travail"),
            execution = KlyroDevToolExecution.CONFIRM_RUN
        ),
        KlyroDevToolEntry(
            "dev-space", "Disk usage", "dev-space",
            "Show disk usage for development directories",
            CATEGORY_SYSTEM, icon = "storage",
            localizedDescriptions = mapOf("fr" to "Afficher l'espace disque des dossiers de développement"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "dev-sync", "Sync repositories", "dev-sync",
            "Fetch remotes and fast-forward clean repositories; skips local changes",
            CATEGORY_SYNC, stateChanging = true, icon = "cloud_upload",
            localizedDescriptions = mapOf("fr" to "Récupérer les dépôts distants et avancer les dépôts propres; ignore les changements locaux"),
            execution = KlyroDevToolExecution.CONFIRM_RUN
        ),
        KlyroDevToolEntry(
            "dev-projects", "List projects", "dev-projects",
            "List recent git projects, branches and names",
            CATEGORY_PROJECTS, icon = "folder",
            localizedDescriptions = mapOf("fr" to "Lister les projets git récents, branches et noms"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "dev-status", "Project status", "dev-status",
            "Show git status across all active projects",
            CATEGORY_PROJECTS, icon = "git_branch",
            localizedDescriptions = mapOf("fr" to "Afficher l'état git de tous les projets actifs"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "dev-find", "Find files", "dev-find",
            "Search files interactively with fzf",
            CATEGORY_SEARCH, icon = "search",
            localizedDescriptions = mapOf("fr" to "Rechercher des fichiers interactivement avec fzf"),
            execution = KlyroDevToolExecution.INTERACTIVE
        ),
        KlyroDevToolEntry(
            "pj", "Jump to project", "pj",
            "Choose a project with fzf and change directory",
            CATEGORY_PROJECTS, stateChanging = true, icon = "folder_open",
            localizedDescriptions = mapOf("fr" to "Choisir un projet avec fzf et changer de dossier"),
            execution = KlyroDevToolExecution.INTERACTIVE
        ),
        KlyroDevToolEntry(
            "dev", "Dev dashboard", "dev",
            "Run diagnostics and project status",
            CATEGORY_ALIASES, icon = "terminal",
            localizedDescriptions = mapOf("fr" to "Lancer les diagnostics et l'état des projets"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "dev-ai", "AI assistant", "dev-ai",
            "Choose a project and AI agent interactively",
            CATEGORY_AI, icon = "cpu",
            localizedDescriptions = mapOf("fr" to "Choisir un projet et un agent IA interactivement"),
            execution = KlyroDevToolExecution.INTERACTIVE
        ),
        KlyroDevToolEntry(
            "oc-project", "OpenCode project", "oc-project",
            "Choose a project with fzf and launch OpenCode",
            CATEGORY_PROJECTS, stateChanging = true, icon = "cloud",
            localizedDescriptions = mapOf("fr" to "Choisir un projet avec fzf et lancer OpenCode"),
            execution = KlyroDevToolExecution.INTERACTIVE
        ),
        KlyroDevToolEntry(
            "oc", "OpenCode", "oc",
            "Launch OpenCode interactively in the current terminal",
            CATEGORY_AI, icon = "cloud",
            localizedDescriptions = mapOf("fr" to "Lancer OpenCode interactivement dans le terminal actuel"),
            execution = KlyroDevToolExecution.INTERACTIVE,
            argumentKind = KlyroDevToolArgumentKind.TEXT,
            argumentHint = "optional OpenCode arguments"
        ),
        KlyroDevToolEntry(
            "klyro", "Klyro shell", "klyro",
            "Change directory to the Klyro workspace",
            CATEGORY_PROJECTS, stateChanging = true, icon = "terminal",
            localizedDescriptions = mapOf("fr" to "Aller dans l'espace de travail Klyro"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "noma", "Noma", "noma",
            "Change directory to the Noma project",
            CATEGORY_PROJECTS, stateChanging = true, icon = "tool",
            localizedDescriptions = mapOf("fr" to "Aller dans le projet Noma"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "oryn", "Oryn", "oryn",
            "Change directory to the Oryn project",
            CATEGORY_PROJECTS, stateChanging = true, icon = "terminal",
            localizedDescriptions = mapOf("fr" to "Aller dans le projet Oryn"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "jdk", "Switch JDK", "jdk",
            "Select Java 17 or Java 21 and update JAVA_HOME/PATH",
            CATEGORY_SYSTEM, stateChanging = true, icon = "coffee",
            requiresArgument = true, argumentHint = "Java version",
            argumentKind = KlyroDevToolArgumentKind.CHOICE,
            argumentChoices = listOf("17", "21"),
            localizedDescriptions = mapOf("fr" to "Choisir Java 17 ou Java 21 et mettre à jour JAVA_HOME/PATH"),
            execution = KlyroDevToolExecution.CONFIRM_RUN
        ),
        KlyroDevToolEntry(
            "gw", "Gradle wrapper", "gw",
            "Run the project Gradle wrapper, optionally with a task",
            CATEGORY_ALIASES, stateChanging = true, icon = "build",
            argumentHint = "optional Gradle task",
            argumentKind = KlyroDevToolArgumentKind.TASK,
            argumentChoices = listOf("assembleDebug", "testDebugUnitTest", "lint", "clean"),
            localizedDescriptions = mapOf("fr" to "Lancer le wrapper Gradle du projet, éventuellement avec une tâche"),
            execution = KlyroDevToolExecution.CONFIRM_RUN
        ),
        KlyroDevToolEntry(
            "gs", "Git status shortcut", "gs",
            "Show concise Git status with branch information",
            CATEGORY_ALIASES, icon = "git_branch",
            localizedDescriptions = mapOf("fr" to "Afficher l'état git concis avec la branche"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "gd", "Git diff shortcut", "gd",
            "Show unstaged Git changes",
            CATEGORY_ALIASES, icon = "git_diff",
            localizedDescriptions = mapOf("fr" to "Afficher les changements git non indexés"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "gl", "Git log shortcut", "gl",
            "Show recent Git history",
            CATEGORY_ALIASES, icon = "git_log",
            localizedDescriptions = mapOf("fr" to "Afficher l'historique git récent"),
            execution = KlyroDevToolExecution.RUN
        ),
        KlyroDevToolEntry(
            "dev-help", "Dev help", "dev-help",
            "Show help for all developer tool commands",
            CATEGORY_SYSTEM, icon = "help",
            localizedDescriptions = mapOf("fr" to "Afficher l'aide de toutes les commandes de développement"),
            execution = KlyroDevToolExecution.RUN
        )
    )

    fun all(): List<KlyroDevToolEntry> = entries

    fun search(query: String): List<KlyroDevToolEntry> = searchIn(entries, query)

    fun searchIn(entries: List<KlyroDevToolEntry>, query: String): List<KlyroDevToolEntry> {
        if (query.isBlank()) return entries
        if (query.codePointCount(0, query.length) > KlyroCommandSearch.MAX_QUERY_LENGTH) return emptyList()
        return entries.filter { entry ->
            KlyroCommandSearch.matches(query, entry.label + " " + entry.template + " " + entry.id,
                entry.description + " " + entry.localizedDescriptions.values.joinToString(" ") +
                    " " + entry.category + " " + entry.argumentHint + " " + entry.origin.name)
        }
    }

    fun byCategory(entries: List<KlyroDevToolEntry> = this.entries): Map<String, List<KlyroDevToolEntry>> =
        entries.groupBy { it.category }

    /**
     * Availability is checked only inside explicitly supplied Klyro-owned roots.
     * A present file is not a promise of successful execution; shell output and
     * exit status remain authoritative. Nothing here reads another app's private storage.
     */
    fun isAvailable(entry: KlyroDevToolEntry, prefixes: List<File>): Boolean {
        val binaryName = executableName(entry.template) ?: return false
        return prefixes.any { prefix ->
            val canonicalRoot = canonical(prefix) ?: return@any false
            val candidates = listOf(
                File(File(prefix, "bin"), binaryName),
                File(prefix, binaryName),
                File(File(prefix, "home/bin"), binaryName)
            )
            candidates.any { candidate -> isExecutableInside(candidate, canonicalRoot) }
        }
    }

    fun isAvailable(entry: KlyroDevToolEntry, prefixes: List<File>, availableCommandNames: Set<String>): Boolean =
        executableName(entry.template) in availableCommandNames || isAvailable(entry, prefixes)

    private fun executableName(template: String): String? {
        val first = template.trim().split(Regex("\\s+"), 2).firstOrNull().orEmpty()
        return first.takeIf { COMMAND.matches(it) }
    }

    private fun canonical(file: File): File? = try {
        file.canonicalFile
    } catch (_: Exception) {
        null
    }

    private fun isExecutableInside(candidate: File, canonicalRoot: File): Boolean {
        val canonical = canonical(candidate) ?: return false
        val rootPath = canonicalRoot.toPath()
        if (!canonical.toPath().startsWith(rootPath)) return false
        if (!Files.isRegularFile(canonical.toPath(), LinkOption.NOFOLLOW_LINKS)) return false
        return canonical.canExecute()
    }

    /**
     * Conservative literal-command validation. No shell metacharacters, quotes,
     * substitutions, pipelines, redirections, comments, globs or multiline text.
     * The template itself is trusted catalog/imported data but still validated.
     */
    fun isSafeTemplate(template: String): Boolean {
        if (template.isBlank() || template.length > 512 || !Charsets.UTF_8.newEncoder().canEncode(template)) return false
        if (template.any { it.isISOControl() || it.code == 0x2028 || it.code == 0x2029 }) return false
        if (template.any { it in ";|&<>$`(){}[]*?~#!\"'\\" }) return false
        val tokens = template.trim().split(Regex("\\s+"))
        if (tokens.isEmpty() || !COMMAND.matches(tokens[0])) return false
        return tokens.drop(1).all { FIXED_ARG.matches(it) }
    }

    fun toPluginCommand(entry: KlyroDevToolEntry, argument: String? = null): KlyroPluginCommand =
        KlyroPluginCommand(
            label = entry.label,
            insert = entry.buildCommand(argument) ?: entry.template,
            description = entry.description
        )
}
