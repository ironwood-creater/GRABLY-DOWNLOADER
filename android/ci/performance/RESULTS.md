# Grably performance on the CI emulator

Measured with Macrobenchmark on an Android 35 emulator (sdk_gphone64_x86_64) on a GitHub Actions machine: no graphics card, so the screen is drawn in software and the numbers are slower than on a real phone. Compare the runs with each other, and frame times with the budgets: 8.3 ms per frame for 120 Hz, 16.7 ms for 60 Hz.

## Cold start (time until the first screen shows)

| Run | Median | Fastest | Slowest |
|---|---|---|---|
| startupWithoutProfile | 4206.6 ms | 3959.1 ms | 5282.2 ms |
| startupWithBaselineProfile | 2875.4 ms | 2401.3 ms | 2964.4 ms |

## Scrolling: CPU time per frame

How long the app worked on each frame. Half the frames took less than P50, 90% less than P90 and so on. The last two columns are the share of frames that fit the 120 Hz and 60 Hz budgets.

| Run | Frames | P50 | P90 | P95 | P99 | ≤ 8.3 ms (120 Hz) | ≤ 16.7 ms (60 Hz) |
|---|---|---|---|---|---|---|---|
| scrollHomeWithBaselineProfile | 17.0 | 98.1 ms | 286.0 ms | 401.1 ms | 1099.9 ms | 0.0 % | 1.5 % |

## Scrolling: missed deadlines

frameOverrunMs: by how much a frame missed the emulator screen's deadline (60 Hz). Negative means it was ready early.

| Run | P50 | P90 | P95 | P99 | Frames on time |
|---|---|---|---|---|---|
| scrollHomeWithBaselineProfile | 116.4 ms | 390.1 ms | 562.7 ms | 1210.2 ms | 0.0 % |

## What the Baseline Profile changes

- timeToInitialDisplayMs (median): 4206.6 ms without the profile, 2875.4 ms with it (32% less time)

