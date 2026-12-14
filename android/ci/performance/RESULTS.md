# Grably performance on the CI emulator

Measured with Macrobenchmark on an Android 35 emulator (sdk_gphone64_x86_64) on a GitHub Actions machine: no graphics card, so the screen is drawn in software and the numbers are slower than on a real phone. Compare the runs with each other, and frame times with the budgets: 8.3 ms per frame for 120 Hz, 16.7 ms for 60 Hz.

## Cold start (time until the first screen shows)

| Run | Median | Fastest | Slowest |
|---|---|---|---|
| startupWithoutProfile | 3409.2 ms | 3123.7 ms | 3517.2 ms |
| startupWithBaselineProfile | 1931.7 ms | 1719.0 ms | 2088.2 ms |

## Scrolling: CPU time per frame

How long the app worked on each frame. Half the frames took less than P50, 90% less than P90 and so on. The last two columns are the share of frames that fit the 120 Hz and 60 Hz budgets.

| Run | Frames | P50 | P90 | P95 | P99 | ≤ 8.3 ms (120 Hz) | ≤ 16.7 ms (60 Hz) |
|---|---|---|---|---|---|---|---|
| scrollHomeWithBaselineProfile | 16.0 | 84.4 ms | 260.2 ms | 468.7 ms | 675.5 ms | 0.0 % | 0.0 % |
| scrollDownloadsWithBaselineProfile | 71.0 | 127.2 ms | 171.4 ms | 192.0 ms | 354.0 ms | 0.0 % | 0.0 % |
| scrollDownloadsWithoutProfile | 72.0 | 121.1 ms | 159.4 ms | 197.7 ms | 590.0 ms | 0.0 % | 0.0 % |

## Scrolling: missed deadlines

frameOverrunMs: by how much a frame missed the emulator screen's deadline (60 Hz). Negative means it was ready early.

| Run | P50 | P90 | P95 | P99 | Frames on time |
|---|---|---|---|---|---|
| scrollHomeWithBaselineProfile | 101.8 ms | 427.1 ms | 682.3 ms | 805.1 ms | 0.0 % |
| scrollDownloadsWithBaselineProfile | 163.8 ms | 221.0 ms | 290.9 ms | 571.6 ms | 0.0 % |
| scrollDownloadsWithoutProfile | 155.9 ms | 212.6 ms | 289.3 ms | 659.9 ms | 0.0 % |

## What the Baseline Profile changes

- timeToInitialDisplayMs (median): 3409.2 ms without the profile, 1931.7 ms with it (43% less time)
- frameDurationCpuMs (P90): 159.4 ms without the profile, 171.4 ms with it (-8% less time)

## Where the frame time goes

From the Perfetto trace of one run of each scroll benchmark. "Running" is time on a CPU; "blocked" includes waiting for the emulator's software graphics to finish a frame.

Downloading https://commondatastorage.googleapis.com/perfetto-luci-artifacts/v59.1/linux-amd64/trace_processor_shell
### scrollDownloadsWithBaselineProfile

CPU time per thread of the app during the run:

| Thread | CPU time |
|---|---|
| RenderThread | 5025 ms |
| Chrome_InProcGp | 483 ms |
| bbly.downloader | 354 ms |
| VizWebView | 39 ms |
| Chrome_IOThread | 30 ms |
| binder:16402_5 | 29 ms |
| binder:16402_6 | 24 ms |
| ThreadPoolForegroundWorker | 13 ms |

**Main thread**: running 3% of the time, waiting to run 1%, blocked 97%. Largest work:

| Work | Total | Times |
|---|---|---|
| Choreographer#doFrame | 5175 ms | 102 |
| traversal | 4905 ms | 70 |
| draw-VRI[MainActivity] | 4903 ms | 70 |
| Choreographer#doFrame - resynced to 240722 in 27.6ms | 633 ms | 1 |
| postAndWait | 431 ms | 14 |
| Choreographer#doFrame - resynced to 240891 in 26.4ms | 337 ms | 1 |
| animation | 257 ms | 100 |
| Recomposer:animation | 155 ms | 19 |
| Choreographer#doFrame - resynced to 240904 in 33.7ms | 144 ms | 1 |
| binder transaction | 122 ms | 188 |

**RenderThread**: running 32% of the time, waiting to run 2%, blocked 68%. Largest work:

| Work | Total | Times |
|---|---|---|
| DrawFrames | 5429 ms | 70 |
| Drawing  0.00  0.00 1080.00 2400. | 5395 ms | 70 |
| glBufferDataSyncAEMU encode | 3167 ms | 413 |
| WebViewFunctor::drawGl | 2947 ms | 70 |
| flush layers | 571 ms | 30 |
| auto skgpu::ganesh::OpsTask::onExecute(GrOpFlushState *)::(anonymous c | 526 ms | 170 |
| rcCreateSyncKHR encode | 479 ms | 85 |
| glGenTextures encode | 427 ms | 209 |
| eglSwapBuffersWithDamageKHR | 399 ms | 70 |
| flush commands | 295 ms | 70 |

### scrollDownloadsWithoutProfile

CPU time per thread of the app during the run:

| Thread | CPU time |
|---|---|
| RenderThread | 5168 ms |
| Chrome_InProcGp | 722 ms |
| bbly.downloader | 405 ms |
| Jit thread pool | 100 ms |
| HeapTaskDaemon | 76 ms |
| VizWebView | 57 ms |
| Chrome_IOThread | 52 ms |
| binder:17923_2 | 44 ms |

**Main thread**: running 3% of the time, waiting to run 1%, blocked 97%. Largest work:

| Work | Total | Times |
|---|---|---|
| Choreographer#doFrame | 5293 ms | 100 |
| traversal | 4977 ms | 78 |
| draw-VRI[MainActivity] | 4969 ms | 78 |
| Choreographer#doFrame - resynced to 263958 in 27.5ms | 538 ms | 1 |
| Choreographer#doFrame - resynced to 264064 in 19.6ms | 508 ms | 1 |
| postAndWait | 412 ms | 14 |
| animation | 286 ms | 97 |
| Recomposer:animation | 158 ms | 27 |
| Choreographer#doFrame - resynced to 264087 in 19.3ms | 133 ms | 1 |
| binder transaction | 125 ms | 201 |

**RenderThread**: running 33% of the time, waiting to run 1%, blocked 67%. Largest work:

| Work | Total | Times |
|---|---|---|
| DrawFrames | 5651 ms | 78 |
| Drawing  0.00  0.00 1080.00 2400. | 5621 ms | 78 |
| WebViewFunctor::drawGl | 3269 ms | 78 |
| glBufferDataSyncAEMU encode | 3225 ms | 451 |
| rcCreateSyncKHR encode | 647 ms | 93 |
| flush layers | 516 ms | 29 |
| auto skgpu::ganesh::OpsTask::onExecute(GrOpFlushState *)::(anonymous c | 491 ms | 185 |
| eglSwapBuffersWithDamageKHR | 450 ms | 78 |
| glGenTextures encode | 354 ms | 201 |
| flush commands | 276 ms | 78 |

### scrollHomeWithBaselineProfile

CPU time per thread of the app during the run:

| Thread | CPU time |
|---|---|
| Chrome_InProcGp | 879 ms |
| RenderThread | 704 ms |
| bbly.downloader | 130 ms |
| Jit thread pool | 18 ms |
| Chrome_IOThread | 16 ms |
| GMA(BG) 3 | 15 ms |
| pool-10-thread- | 11 ms |
| VizWebView | 10 ms |

**Main thread**: running 1% of the time, waiting to run 1%, blocked 99%. Largest work:

| Work | Total | Times |
|---|---|---|
| Choreographer#doFrame | 1354 ms | 90 |
| traversal | 1213 ms | 16 |
| draw-VRI[MainActivity] | 1212 ms | 16 |
| Choreographer#doFrame - resynced to 204302 in 27.7ms | 630 ms | 1 |
| postAndWait | 215 ms | 8 |
| animation | 129 ms | 87 |
| Choreographer#doFrame - resynced to 204329 in 27.7ms | 109 ms | 1 |
| Choreographer#doFrame - resynced to 204316 in 30.0ms | 99 ms | 1 |
| Choreographer#doFrame - resynced to 203866 in 24.0ms | 57 ms | 1 |
| binder transaction | 53 ms | 200 |

**RenderThread**: running 5% of the time, waiting to run 0%, blocked 95%. Largest work:

| Work | Total | Times |
|---|---|---|
| DrawFrames | 1463 ms | 16 |
| Drawing  0.00  0.00 1080.00 2400. | 1461 ms | 16 |
| WebViewFunctor::drawGl | 1111 ms | 16 |
| glBufferDataSyncAEMU encode | 464 ms | 80 |
| flush commands | 171 ms | 16 |
| rcCreateSyncKHR encode | 134 ms | 25 |
| eglSwapBuffersWithDamageKHR | 84 ms | 16 |
| glGenTextures encode | 46 ms | 10 |
| auto skgpu::ganesh::OpsTask::onExecute(GrOpFlushState *)::(anonymous c | 13 ms | 32 |
| glBufferSubData encode | 12 ms | 80 |

