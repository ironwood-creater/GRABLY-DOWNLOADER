"""Turns Macrobenchmark's JSON results into a short Markdown report (android/ci/performance/RESULTS.md).

Usage: python3 ci/benchmark_summary.py <folder or benchmarkData.json> [...] > RESULTS.md
A folder is searched for *benchmarkData.json files (their paths can have spaces, such as "test(AVD) - 15").
"""

import json
import os
import sys

# Frame budgets: a frame has to be ready in this time to keep up with the screen
BUDGET_120HZ = 1000 / 120
BUDGET_60HZ = 1000 / 60


def result_files(args):
    for arg in args:
        if os.path.isdir(arg):
            for folder, _, files in sorted(os.walk(arg)):
                for name in sorted(files):
                    if name.endswith("benchmarkData.json"):
                        yield os.path.join(folder, name)
        else:
            yield arg


def load(paths):
    benchmarks = []
    device = {}
    for path in result_files(paths):
        with open(path) as f:
            data = json.load(f)
        benchmarks += data.get("benchmarks", [])
        device = data.get("context", {}).get("build", device)
    return benchmarks, device


def share_under(runs, limit):
    frames = [value for run in runs for value in run]
    if not frames:
        return None
    return 100 * sum(1 for value in frames if value <= limit) / len(frames)


def fmt(value, unit=" ms"):
    return "–" if value is None else f"{value:.1f}{unit}"


def main(paths):
    benchmarks, device = load(paths)
    by_name = {b["name"]: b for b in benchmarks}
    out = []
    out.append("# Grably performance on the CI emulator\n")
    model = device.get("model") or device.get("device") or "emulator"
    out.append(
        f"Measured with Macrobenchmark on an Android {device.get('version', {}).get('sdk', '')} emulator ({model}) "
        "on a GitHub Actions machine: no graphics card, so the screen is drawn in software and the numbers are "
        "slower than on a real phone. Compare the runs with each other, and frame times with the budgets: "
        f"{BUDGET_120HZ:.1f} ms per frame for 120 Hz, {BUDGET_60HZ:.1f} ms for 60 Hz.\n"
    )

    startup = [b for b in benchmarks if "timeToInitialDisplayMs" in b.get("metrics", {})]
    if startup:
        out.append("## Cold start (time until the first screen shows)\n")
        out.append("| Run | Median | Fastest | Slowest |")
        out.append("|---|---|---|---|")
        for b in startup:
            m = b["metrics"]["timeToInitialDisplayMs"]
            out.append(f"| {b['name']} | {fmt(m.get('median'))} | {fmt(m.get('minimum'))} | {fmt(m.get('maximum'))} |")
        out.append("")

    frames = [b for b in benchmarks if "frameDurationCpuMs" in b.get("sampledMetrics", {})]
    if frames:
        out.append("## Scrolling: CPU time per frame\n")
        out.append(
            "How long the app worked on each frame. Half the frames took less than P50, 90% less than P90 "
            "and so on. The last two columns are the share of frames that fit the 120 Hz and 60 Hz budgets.\n"
        )
        out.append("| Run | Frames | P50 | P90 | P95 | P99 | ≤ 8.3 ms (120 Hz) | ≤ 16.7 ms (60 Hz) |")
        out.append("|---|---|---|---|---|---|---|---|")
        for b in frames:
            cpu = b["sampledMetrics"]["frameDurationCpuMs"]
            count = b.get("metrics", {}).get("frameCount", {}).get("median")
            runs = cpu.get("runs", [])
            out.append(
                f"| {b['name']} | {fmt(count, '')} | {fmt(cpu.get('P50'))} | {fmt(cpu.get('P90'))} | "
                f"{fmt(cpu.get('P95'))} | {fmt(cpu.get('P99'))} | {fmt(share_under(runs, BUDGET_120HZ), ' %')} | "
                f"{fmt(share_under(runs, BUDGET_60HZ), ' %')} |"
            )
        out.append("")
        out.append("## Scrolling: missed deadlines\n")
        out.append(
            "frameOverrunMs: by how much a frame missed the emulator screen's deadline (60 Hz). "
            "Negative means it was ready early.\n"
        )
        out.append("| Run | P50 | P90 | P95 | P99 | Frames on time |")
        out.append("|---|---|---|---|---|---|")
        for b in frames:
            over = b["sampledMetrics"].get("frameOverrunMs", {})
            runs = over.get("runs", [])
            out.append(
                f"| {b['name']} | {fmt(over.get('P50'))} | {fmt(over.get('P90'))} | {fmt(over.get('P95'))} | "
                f"{fmt(over.get('P99'))} | {fmt(share_under(runs, 0), ' %')} |"
            )
        out.append("")

    pairs = [("startupWithoutProfile", "startupWithBaselineProfile", "metrics", "timeToInitialDisplayMs", "median"),
             ("scrollDownloadsWithoutProfile", "scrollDownloadsWithBaselineProfile", "sampledMetrics", "frameDurationCpuMs", "P90")]
    lines = []
    for before, after, group, metric, stat in pairs:
        try:
            a = by_name[before][group][metric][stat]
            b = by_name[after][group][metric][stat]
        except KeyError:
            continue
        if a:
            change = 100 * (a - b) / a
            direction = f"{change:.0f}% less time" if change >= 0 else f"{-change:.0f}% more time"
            lines.append(f"- {metric} ({stat}): {a:.1f} ms without the profile, {b:.1f} ms with it ({direction})")
    if lines:
        out.append("## What the Baseline Profile changes\n")
        out += lines
        out.append("")

    if not benchmarks:
        out.append("No results: the benchmarks didn't run. See the workflow log.\n")
    print("\n".join(out))


if __name__ == "__main__":
    main(sys.argv[1:])
