# Cumulative Preview

Use `integration/senior-release-20261121` for the Preview shown in
**Settings → App updates → Receive Preview builds**. Stable is the default.
Enable this option to see the Preview channel. Turning the option off returns
to Stable without downgrading an installed app. Combine compatible, validated changes
there instead of handing out competing APKs. Keep experiment-specific builds
for isolated investigation, not as the default. A larger run number on a
different branch does not establish ancestry.

The global Preview requires the signed ARM64 build plus the settings,
updates/workspaces and learning UI suites on Android x86_64 from that same
commit. The experiment branch remains isolated and cannot publish to the
global channel. Stable stays separate.
