# Automatic diagnostics

Settings → Diagnostics adds **Automatic diagnostics** (`klyro_diagnostics.automatic_checks`, default `true`).

While Diagnostics is open and automatic checks are enabled:

1. run an available environment check on entry;
2. recheck every **15 minutes** while the section remains open;
3. skip checks when checking, setup/inspection, missing runtime, or an in-progress runtime mutation prevents rechecking;
4. retain the existing explicit **Recheck**, Freeze reports, diagnostic snapshot, Copy, Share, Export, incident deletion, and recovery controls.

Periodic scheduling stops when leaving Diagnostics or disabling the preference. Explicit checks remain available. Failed checks are shown through the existing diagnostic state; no raw error text, terminal output, paths, secrets, commands, or user content is added. Klyro's sanitized health snapshot remains local until the user explicitly copies, shares, or exports appropriate diagnostic data.

**No auto-action:** automatic diagnostics does not auto-share, auto-export, auto-delete, auto-install, auto-repair, restart sessions, inspect private terminal transcripts, request Root, or request Android permissions. It does not turn diagnostic **heuristics** into confirmed root causes. `KlyroHealthReport` explicitly excludes network access testing and running-command validation. Existing `FreezeRecorder` independently preserves local freeze/ANR incident detection, sanitized snapshots, notifications, recovery observations, and bounded retained reports; no user reports are removed.

Tests `KlyroDiagnosticAutomationPolicyTest` cover section/toggle/canRecheck gating, interval bounds, and preference keys. Physical device diagnostic accuracy, ANR attribution, native root cause, and runtime recovery remain separate acceptance checks.
