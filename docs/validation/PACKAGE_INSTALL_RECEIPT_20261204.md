# Package installation receipt

Packages now show a receipt with the exact installed package version, only
after the Private Termux runtime verifies it. For tools with a known command,
the receipt distinguishes launching the tool, checking the installed version,
and reading usage options. The command comes from fixed app data, not a
repository description. The copy button never invokes a shell, installs
anything else, or starts an AI model or service.

OpenJDK 17 checks its own executable under `$PREFIX`, not whichever
`java` is first on PATH. The ARM64 Termux archive was checked for this
executable and for the binary names of Codex CLI, AIChat, llama.cpp and
Ollama. Gradle uses its documented version flag. Packages without a known
command get only the version and Close. Extensions, guide-only entries,
index refresh and the existing failure dialog keep their previous behavior.

The last successful receipt survives an Activity recreation while the app
process is alive. Dismissing it clears it; there is no persisted history.
Android instrumentation tests are included for the modal and copy affordance.

The command has its own neutral rounded code block, with a Shell header and
an accessible copy icon at the end of the header. Commands can wrap visually
without changing what is copied. The footer has just the Close action.
