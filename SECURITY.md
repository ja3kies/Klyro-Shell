# Security policy

Klyro Shell is an Android terminal. Treat shell history, workspace files, SSH keys, tokens, plugin preferences, and terminal output as sensitive.

## Reporting a vulnerability

Do not open a public issue for a security problem. Use GitHub's private vulnerability reporting for this repository:

https://github.com/ja3kies/Klyro-Shell/security/advisories/new

Include:

- affected version and Android version,
- a minimal reproduction,
- whether the issue requires a malicious app, adb access, a crafted update, or physical access,
- any relevant logs with secrets removed.

Do not include real credentials, private keys, or full terminal transcripts. Redact paths and tokens.

## Supported versions

Security fixes target the latest stable release and the current cumulative Preview. Older sideloaded builds may not receive patches.

## In scope

- The Android app sandbox, manifest, exported components, providers, and services.
- The in-app updater: metadata verification, APK digest and signer checks, and install handoff.
- Bootstrap and proot runtime installation, extraction, and path mapping.
- SAF import/export boundaries and the storage command bridge.
- Plugin and DevTools command execution boundaries.
- Diagnostic report creation and export.
- Release pipeline trust: signing, publication, and update metadata.

## Out of scope

- Vulnerabilities in third-party packages installed by the user inside the proot environment.
- A rooted or compromised device where the attacker already controls the app's UID or the operating system.
- Social engineering that tricks a user into running a destructive command in their own shell.
- Denial of service caused by intentionally running resource-exhausting commands.

## Release expectations

- Published production APKs must be signed, non-debuggable release builds.
- Update metadata must carry a valid detached signature.
- APK updates must match the installed signing certificate.
- Bootstrap and runtime archives must match pinned hashes.
- No release should ship unsigned metadata or a debug variant as the production artifact.
