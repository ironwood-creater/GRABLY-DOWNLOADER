# Grably performance on the CI emulator

Measured with Macrobenchmark on an Android 35 emulator (sdk_gphone64_x86_64) on a GitHub Actions machine: no graphics card, so the screen is drawn in software and the numbers are slower than on a real phone. Compare the runs with each other, and frame times with the budgets: 8.3 ms per frame for 120 Hz, 16.7 ms for 60 Hz.

## Cold start (time until the first screen shows)

| Run | Median | Fastest | Slowest |
|---|---|---|---|
| startupWithoutProfile | 3374.5 ms | 3072.5 ms | 3998.4 ms |
| startupWithBaselineProfile | 1856.0 ms | 1764.7 ms | 1974.5 ms |

## Scrolling: CPU time per frame

How long the app worked on each frame. Half the frames took less than P50, 90% less than P90 and so on. The last two columns are the share of frames that fit the 120 Hz and 60 Hz budgets.

| Run | Frames | P50 | P90 | P95 | P99 | ≤ 8.3 ms (120 Hz) | ≤ 16.7 ms (60 Hz) |
|---|---|---|---|---|---|---|---|
| scrollHomeWithBaselineProfile | 18.0 | 89.2 ms | 180.8 ms | 234.8 ms | 531.8 ms | 0.0 % | 0.0 % |
| scrollDownloadsWithBaselineProfile | 75.0 | 115.2 ms | 148.1 ms | 164.3 ms | 301.0 ms | 0.0 % | 0.0 % |
| scrollDownloadsWithoutProfile | 73.0 | 111.3 ms | 148.9 ms | 178.4 ms | 344.3 ms | 0.0 % | 0.0 % |

## Scrolling: missed deadlines

frameOverrunMs: by how much a frame missed the emulator screen's deadline (60 Hz). Negative means it was ready early.

| Run | P50 | P90 | P95 | P99 | Frames on time |
|---|---|---|---|---|---|
| scrollHomeWithBaselineProfile | 107.7 ms | 244.5 ms | 329.5 ms | 654.6 ms | 0.0 % |
| scrollDownloadsWithBaselineProfile | 147.9 ms | 193.6 ms | 218.6 ms | 435.6 ms | 0.0 % |
| scrollDownloadsWithoutProfile | 143.2 ms | 193.0 ms | 236.7 ms | 459.1 ms | 0.0 % |

## What the Baseline Profile changes

- timeToInitialDisplayMs (median): 3374.5 ms without the profile, 1856.0 ms with it (45% less time)
- frameDurationCpuMs (P90): 148.9 ms without the profile, 148.1 ms with it (1% less time)

