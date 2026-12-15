package com.oryn.terminal.plugins

import androidx.annotation.StringRes
import com.oryn.terminal.R
import java.text.Normalizer
import java.util.Locale

internal enum class KlyroCliSection(@StringRes val title: Int) {
    NAVIGATE(R.string.plugin_cli_navigate),
    READ(R.string.plugin_cli_read),
    GIT(R.string.plugin_cli_git),
    BUILD(R.string.plugin_cli_build),
    SYSTEM(R.string.plugin_cli_system),
}

internal data class KlyroCliTool(
    val id: String,
    val name: String,
    val section: KlyroCliSection,
    @StringRes val summary: Int,
    val checkCommand: String,
    val keywords: String
) {
    fun matches(query: String, description: String): Boolean {
        if (query.isBlank()) return true
        val terms = fold(query).trim().split(spaces)
        val haystack = fold("$id $name $checkCommand $keywords $description")
        return terms.all { it in haystack }
    }

    private companion object {
        val marks = Regex("\\p{M}+")
        val spaces = Regex("\\s+")
        fun fold(value: String) = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(marks, "")
    }
}

/** Curated discovery metadata, not proof of installation or candidate availability. */
internal object KlyroCliTools {
    val entries = listOf(
        KlyroCliTool("fzf", "fzf", KlyroCliSection.NAVIGATE, R.string.plugin_cli_fzf, "fzf --version", "interactive fuzzy filter"),
        KlyroCliTool("fd", "fd", KlyroCliSection.NAVIGATE, R.string.plugin_cli_fd, "fd --version", "find finder find file"),
        KlyroCliTool("zoxide", "zoxide", KlyroCliSection.NAVIGATE, R.string.plugin_cli_zoxide, "zoxide --version", "jump cd"),
        KlyroCliTool("eza", "eza", KlyroCliSection.NAVIGATE, R.string.plugin_cli_eza, "eza --version", "ls directory listing"),
        KlyroCliTool("bat", "bat", KlyroCliSection.NAVIGATE, R.string.plugin_cli_bat, "bat --version", "cat pager"),
        KlyroCliTool("glow", "Glow", KlyroCliSection.READ, R.string.plugin_cli_glow, "glow --version", "md markdown readme"),
        KlyroCliTool("hexyl", "hexyl", KlyroCliSection.READ, R.string.plugin_cli_hexyl, "hexyl --version", "hex binary file"),
        KlyroCliTool("yq", "yq", KlyroCliSection.READ, R.string.plugin_cli_yq, "yq --version", "yaml"),
        KlyroCliTool("miller", "Miller", KlyroCliSection.READ, R.string.plugin_cli_miller, "mlr --version", "mlr csv tsv"),
        KlyroCliTool("sqlite", "SQLite", KlyroCliSection.READ, R.string.plugin_cli_sqlite, "sqlite3 --version", "sqlite3 sql database"),
        KlyroCliTool("lazygit", "Lazygit", KlyroCliSection.GIT, R.string.plugin_cli_lazygit, "lazygit --version", "staging tui branches"),
        KlyroCliTool("git-delta", "Delta", KlyroCliSection.GIT, R.string.plugin_cli_git_delta, "delta --version", "delta patch pager"),
        KlyroCliTool("difftastic", "Difftastic", KlyroCliSection.GIT, R.string.plugin_cli_difftastic, "difft --version", "difft semantic diff ast"),
        KlyroCliTool("gh", "GitHub CLI", KlyroCliSection.GIT, R.string.plugin_cli_gh, "gh --version", "github issues pull request"),
        KlyroCliTool("git-lfs", "Git LFS", KlyroCliSection.GIT, R.string.plugin_cli_git_lfs, "git-lfs version", "lfs git large binary"),
        KlyroCliTool("just", "just", KlyroCliSection.BUILD, R.string.plugin_cli_just, "just --version", "task recipes justfile"),
        KlyroCliTool("shellcheck", "ShellCheck", KlyroCliSection.BUILD, R.string.plugin_cli_shellcheck, "shellcheck --version", "lint bash posix"),
        KlyroCliTool("shfmt", "shfmt", KlyroCliSection.BUILD, R.string.plugin_cli_shfmt, "shfmt --version", "format bash sh"),
        KlyroCliTool("hyperfine", "Hyperfine", KlyroCliSection.BUILD, R.string.plugin_cli_hyperfine, "hyperfine --version", "benchmark performance speed"),
        KlyroCliTool("tokei", "Tokei", KlyroCliSection.BUILD, R.string.plugin_cli_tokei, "tokei --version", "lines languages stats"),
        KlyroCliTool("tmux", "tmux", KlyroCliSection.SYSTEM, R.string.plugin_cli_tmux, "tmux -V", "multiplexer pane attach"),
        KlyroCliTool("htop", "htop", KlyroCliSection.SYSTEM, R.string.plugin_cli_htop, "htop --version", "process cpu memory"),
        KlyroCliTool("dust", "dust", KlyroCliSection.SYSTEM, R.string.plugin_cli_dust, "dust --version", "du disk space usage"),
        KlyroCliTool("rsync", "rsync", KlyroCliSection.SYSTEM, R.string.plugin_cli_rsync, "rsync --version", "copy backup dry run sync"),
        KlyroCliTool("zstd", "Zstandard", KlyroCliSection.SYSTEM, R.string.plugin_cli_zstd, "zstd --version", "zst compression archive"),
    )
    private val byId = entries.associateBy(KlyroCliTool::id)
    operator fun get(id: String): KlyroCliTool? = byId[id]
}
