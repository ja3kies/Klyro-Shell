<!-- coderabbit-ai-generated:v1 -->

# Command Palette: filtering and ranking

The workload types nine inputs including a prefix, exact name, two tokens separated by a nonbreaking space, and an absent term into the production catalog with pinned and recent commands. It measures model CPU-path wall time and JVM thread allocations, not Compose layout, frames, user productivity, Android ART or app-wide latency.

From the repository root, run `taskset -c 3 bash scripts/benchmark-palette.sh <ref>`. A fresh OpenJDK 17.0.21.1 process warms 500 traces and reports the median of nine 150-trace batches with a 128 MiB heap. Each trace digests all returned command IDs in order. Samples on this shared Linux host, in execution order after the Android build:

| Source | Median ms per trace | Bytes allocated per trace | Result digest |
|---|---:|---:|---|
| 2576b117 | 1.573289 | 1,346,544 | 8f4ece9eb2a623c5 |
| cf0e38ac | 0.280231 | 78,424 | 8f4ece9eb2a623c5 |
| cf0e38ac | 0.267391 | 78,424 | 8f4ece9eb2a623c5 |
| 2576b117 | 0.929128 | 1,346,544 | 8f4ece9eb2a623c5 |

The slowest optimized sample took 69.8% less time than the fastest baseline; allocations fell by 94.2%. The range matters: earlier concurrent compilation increased measured wall time substantially. The curated catalog caches normalized search content and the comparator no longer repeatedly scores the same entries. Plugin discovery, shell execution and device startup are separate workloads.