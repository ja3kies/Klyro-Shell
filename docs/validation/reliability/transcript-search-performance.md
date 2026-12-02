<!-- coderabbit-ai-generated:v1 -->

# Scrollback Find performance

**Scope:** one production operation, measured on a Linux host JVM. Android frame time, startup, battery consumption, total app speed and heap retention were not measured. Allocations below are bytes created during a scan, not live heap. The optimized search still runs on the UI thread because the mutable PTY buffer is owned there.

| 12,000-line fixture | Page from newest | Baseline | Optimized | Time saved | Allocations per scan | Total matches |
|---|---:|---:|---:|---:|---:|---:|
| Dense | 0 | 12.96 ms | 6.30 ms | 51.4% | 14.20 → 2.87 MiB (79.8% less) | 132,000 |
| Dense | 2 | 27.81 ms | 6.89 ms | 75.2% | 18.43 → 2.87 MiB (84.4% less) | 132,000 |
| Sparse | 0 | 10.75 ms | 5.07 ms | 52.9% | 4.29 → 2.89 MiB (32.6% less) | 480 |
| Sparse | 1 | 22.39 ms | 6.53 ms | 70.8% | 8.53 → 2.87 MiB (66.3% less) | 480 |

The count, first ordinal and ordered result digest matched in all four scenarios. JVM regression tests independently cover overlapping matches across wrapped lines, page clamping, navigation, unchanged terminal contents and Unicode case folding. In ordinary paging, the new traversal scans each line once and creates at most 300 previews. An out-of-range page may require a second scan after output shrinks the available history.

## Reproduce

Compare baseline `dd97728b136e6ef9184b118eb4ea296343ecafc3` with the search change in `7aa38881`. On the test host (Ubuntu 26.04.1 x86_64, OpenJDK 17.0.2), commands were pinned to logical CPU 2 and run sequentially:

```sh
JAVA_HOME="$(mise where java@17)" taskset -c 2 bash scripts/benchmark-transcript-search.sh dd97728b
JAVA_HOME="$(mise where java@17)" taskset -c 2 bash scripts/benchmark-transcript-search.sh
```

The benchmark uses the same TerminalBuffer sources, 128 MiB JVM heap, 100 warmup calls per scenario, and the median of nine 30-scan batches. Sparse output contains a warning every 25 lines; dense output contains mixed-case matches on every line. The script can also run without CPU affinity on a different host.

## Validation and distribution

The combined local tree passed 526 app JVM tests (0 skipped), 707 Python checks, lint (0 errors, 64 warnings), and built app and instrumented debug APKs. The unchanged terminal-emulator JVM suite and native host JNI checks had already passed in this checkout. Neither host timing nor debug builds prove physical-device performance.

Signed run [46886588687](https://github.com/ja3kies/Klyro-Shell/actions/runs/46886588687) predates this optimization. It opened the palette and produced a Rainline screenshot. The live terminal check failed prior to tapping Clear ([transcript](46886588687-clear-blocked.txt)); its PTY child exited with signal 11 on the Android 11 x86_64 image running translated ARM64 code. The canonical [Preview manifest](https://github.com/ja3kies/Klyro-Shell/releases/download/preview-latest/klyro-update.json) still reported `69ebbbe0` and version code `188232` at verification.
