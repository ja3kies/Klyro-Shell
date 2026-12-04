# Feedback for long waits

Packages, App Updates, home setup and transcript export already share
`KlyroWorkProgress`. After one second of visible work, it displays a small
three-dot pulse beside the current phase. The dot footprint is reserved so
that showing it cannot move the surrounding controls. A phase change does not
restart the timer. Closing the feedback removes the animation.

Reduced motion shows fixed dots. The dots are decorative and never count as a
percentage. Known progress still has its own bar. Unknown progress remains
indeterminate to accessibility services, with a polite announcement for the
actual phase. Existing cancellation and install behavior is unchanged.

Host verification: 785 Python checks and targeted Compose compilation of the
component and two Android tests. The Android tests cover delayed display,
changing and static frames, and measured versus unknown accessibility
progress. Physical/device execution is separate from build validation.
