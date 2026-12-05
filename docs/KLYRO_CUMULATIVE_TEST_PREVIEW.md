# Cumulative test Preview

Use `experiment/cumulative-preview-20261205` as the single Klyro APK handoff
while reviewing the December settings, updater, workspace, catalogue and
learning changes. Combine compatible, validated work there before handing out
a build. Keep branch-specific APKs for isolated investigation, not as the
default user handoff. A larger run number alone does not establish ancestry.

The signed ARM64 build is separate from the Android x86_64 UI test builds.
Publishing this test APK requires the settings, updates/workspaces and
learning UI suites to pass on the same commit, in addition to the signed
build. This test branch cannot advance the global Preview or Stable.
