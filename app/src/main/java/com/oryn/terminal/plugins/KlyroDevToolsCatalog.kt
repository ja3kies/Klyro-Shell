package com.oryn.terminal.plugins

import com.oryn.terminal.ui.KlyroCommandSearch
import java.io.File

/**
 * Categorized developer tool commands discovered from Termux environments.
 * Each entry declares its template, category, whether it requires arguments,
 * and whether it changes system state (requiring confirmation before insertion).
 *
 * Commands are never executed automatically. They are inserted as literal text
 * into the terminal for the user to review and run explicitly.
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
    val icon: String = "terminal"
) {
    fun buildInsertion(argument: String? = null): String {
        if (!requiresArgument || argument.isNullOrBlank()) return template
        val trimmed = argument.trim()
        if (trimmed.any { it.isISOControl() }) return template
        return "$template $trimmed"
    }
}

object KlyroDevToolsCatalog {

    const val CATEGORY_MAINTENANCE = "Maintenance"
    const val CATEGORY_PROJECTS = "Projects"
    const val CATEGORY_SEARCH = "Search"
    const val CATEGORY_SYNC = "Sync"
    const val CATEGORY_SYSTEM = "System"
    const val CATEGORY_ALIASES = "Aliases"
    const val CATEGORY_AI = "AI"

    private val entries: List<KlyroDevToolEntry> = listOf(
        KlyroDevToolEntry("dev-maintain", "Maintain environment", "dev-maintain",
            "Run maintenance tasks on the development environment",
            CATEGORY_MAINTENANCE, stateChanging = true, icon = "wrench"),
        KlyroDevToolEntry("dev-update", "Update tools", "dev-update",
            "Update installed developer tools and packages",
            CATEGORY_MAINTENANCE, stateChanging = true, icon = "refresh"),
        KlyroDevToolEntry("dev-doctor", "Diagnostics", "dev-doctor",
            "Check development environment health and report issues",
            CATEGORY_MAINTENANCE, icon = "stethoscope"),
        KlyroDevToolEntry("dev-backup", "Backup workspace", "dev-backup",
            "Create a backup of the current workspace",
            CATEGORY_MAINTENANCE, stateChanging = true, icon = "archive"),
        KlyroDevToolEntry("dev-space", "Disk usage", "dev-space",
            "Show disk usage summary for development directories",
            CATEGORY_SYSTEM, icon = "storage"),
        KlyroDevToolEntry("dev-sync", "Sync repositories", "dev-sync",
            "Synchronize local repositories with remotes",
            CATEGORY_SYNC, stateChanging = true, icon = "cloud_upload"),
        KlyroDevToolEntry("dev-projects", "List projects", "dev-projects",
            "Display all known development projects",
            CATEGORY_PROJECTS, icon = "folder"),
        KlyroDevToolEntry("dev-status", "Project status", "dev-status",
            "Show git status across all active projects",
            CATEGORY_PROJECTS, icon = "git_branch"),
        KlyroDevToolEntry("dev-find", "Find files", "dev-find",
            "Search for files across development directories",
            CATEGORY_SEARCH, requiresArgument = true, argumentHint = "pattern", icon = "search"),
        KlyroDevToolEntry("pj", "Jump to project", "pj",
            "Quickly navigate to a project directory",
            CATEGORY_PROJECTS, requiresArgument = true, argumentHint = "project-name", icon = "folder_open"),
        KlyroDevToolEntry("dev", "Dev shell", "dev",
            "Enter the development shell environment",
            CATEGORY_ALIASES, icon = "terminal"),
        KlyroDevToolEntry("dev-ai", "AI assistant", "dev-ai",
            "Launch the AI coding assistant in interactive mode",
            CATEGORY_AI, icon = "cpu"),
        KlyroDevToolEntry("oc-project", "OpenShift project", "oc-project",
            "Switch or display the active OpenShift project",
            CATEGORY_PROJECTS, requiresArgument = true, argumentHint = "project-name", icon = "cloud"),
        KlyroDevToolEntry("oc", "OpenShift CLI", "oc",
            "Run an OpenShift CLI command",
            CATEGORY_ALIASES, requiresArgument = true, argumentHint = "subcommand", icon = "cloud"),
        KlyroDevToolEntry("klyro", "Klyro shell", "klyro",
            "Launch or manage the Klyro terminal environment",
            CATEGORY_ALIASES, icon = "terminal"),
        KlyroDevToolEntry("noma", "Noma tool", "noma",
            "Run the noma utility",
            CATEGORY_ALIASES, icon = "tool"),
        KlyroDevToolEntry("oryn", "Oryn CLI", "oryn",
            "Run Oryn command-line tools",
            CATEGORY_ALIASES, icon = "terminal"),
        KlyroDevToolEntry("jdk", "Switch JDK", "jdk",
            "Display or switch the active Java Development Kit",
            CATEGORY_SYSTEM, requiresArgument = true, argumentHint = "version", icon = "coffee"),
        KlyroDevToolEntry("gw", "Gradle wrapper", "gw",
            "Run Gradle via the project wrapper",
            CATEGORY_ALIASES, requiresArgument = true, argumentHint = "task", icon = "build"),
        KlyroDevToolEntry("gs", "Git status shortcut", "gs",
            "Shorthand for git status",
            CATEGORY_ALIASES, icon = "git_branch"),
        KlyroDevToolEntry("gd", "Git diff shortcut", "gd",
            "Shorthand for git diff",
            CATEGORY_ALIASES, icon = "git_diff"),
        KlyroDevToolEntry("gl", "Git log shortcut", "gl",
            "Shorthand for git log",
            CATEGORY_ALIASES, icon = "git_log"),
        KlyroDevToolEntry("dev-help", "Dev help", "dev-help",
            "Show help for all developer tool commands",
            CATEGORY_SYSTEM, icon = "help")
    )

    fun all(): List<KlyroDevToolEntry> = entries

    fun search(query: String): List<KlyroDevToolEntry> {
        if (query.isBlank()) return entries
        val normalizedQuery = query.trim().lowercase()
        if (normalizedQuery.length > KlyroCommandSearch.MAX_QUERY_LENGTH) return emptyList()
        return entries.filter { entry ->
            KlyroCommandSearch.matches(normalizedQuery, entry.label,
                "${entry.description} ${entry.category} ${entry.template}")
        }
    }

    fun byCategory(): Map<String, List<KlyroDevToolEntry>> = entries.groupBy { it.category }

    /**
     * Check whether a dev tool binary exists in the given prefix directories.
     * The prefix list typically contains the Termux usr/bin path exposed through
     * Klyro's runtime bridge, not arbitrary filesystem paths.
     */
    fun isAvailable(entry: KlyroDevToolEntry, prefixes: List<File>): Boolean {
        val binaryName = entry.template.split(" ").first()
        if (!binaryName.matches(Regex("[A-Za-z0-9_-]+"))) return false
        return prefixes.any { prefix ->
            val bin = File(File(prefix, "bin"), binaryName)
            bin.isFile && bin.canExecute()
        }
    }

    /**
     * Validate that a command template passes the plugin safety policy.
     * Dev tools may include state-changing commands, so they are insert-only
     * and require explicit user confirmation when stateChanging is true.
     */
    fun isSafeTemplate(template: String): Boolean {
        if (template.isBlank() || template.length > 160) return false
        if (template.any { it.isISOControl() }) return false
        if (template.contains('\n') || template.contains('\r')) return false
        val baseCommand = template.split(" ").first()
        return baseCommand.matches(Regex("[A-Za-z0-9_-]+"))
    }

    /**
     * Convert a dev tool entry into a KlyroPluginCommand for palette integration.
     */
    fun toPluginCommand(entry: KlyroDevToolEntry, argument: String? = null): KlyroPluginCommand {
        val insertion = entry.buildInsertion(argument)
        return KlyroPluginCommand(
            label = entry.label,
            insert = insertion,
            description = entry.description
        )
    }
}
