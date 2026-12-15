package com.oryn.terminal.plugins

internal data class KlyroPackageInstallReceipt(val id: String, val name: String, val version: String) {
    val nextStep: KlyroPackageNextStep? get() = KlyroPackageNextStep.forPackage(id)
}

/** Fixed examples for known packages, never commands generated from repository metadata. */
internal data class KlyroPackageNextStep(val command: String, val action: Action) {
    enum class Action { LAUNCH, CHECK, HELP }

    companion object {
        fun forPackage(id: String): KlyroPackageNextStep? = when (id) {
            "python" -> launch("python")
            "nodejs", "nodejs-lts" -> launch("node")
            "nano" -> launch("nano")
            "codex" -> launch("codex")
            "aichat" -> launch("aichat")
            "openjdk-17" -> check("\"\$PREFIX/lib/jvm/java-17-openjdk/bin/java\" -version")
            "gradle" -> check("gradle --version")
            "git" -> check("git --version")
            "ripgrep" -> check("rg --version")
            "jq" -> check("jq --version")
            "tree" -> check("tree --version")
            "file" -> check("file --version")
            "llama-cpp" -> help("llama-cli --help")
            "ollama" -> help("ollama --help")
            else -> KlyroCliTools[id]?.let { check(it.checkCommand) }
        }

        private fun launch(command: String) = KlyroPackageNextStep(command, Action.LAUNCH)
        private fun check(command: String) = KlyroPackageNextStep(command, Action.CHECK)
        private fun help(command: String) = KlyroPackageNextStep(command, Action.HELP)
    }
}
