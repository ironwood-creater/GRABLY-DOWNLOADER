"""Where the frame time goes: reads the Perfetto traces Macrobenchmark recorded for the scroll benchmarks
and prints a Markdown breakdown, appended to android/ci/performance/RESULTS.md by the Performance workflow.

Usage: python3 ci/trace_breakdown.py <folder with *.perfetto-trace files>
Needs the perfetto package (pip install perfetto), which downloads Perfetto's trace processor.
"""

import contextlib
import os
import re
import sys
from collections import defaultdict

from perfetto.trace_processor import TraceProcessor

PACKAGE = "com.grabbly.downloader"


def traces(folder):
    found = defaultdict(list)
    for root, _, files in os.walk(folder):
        for name in sorted(files):
            match = re.match(r".*?(scroll\w+?)_iter(\d+).*\.perfetto-trace$", name)
            if match:
                found[match.group(1)].append(os.path.join(root, name))
    # One trace per benchmark: the second run if there is one (the first can include one-off work)
    return {test: paths[1] if len(paths) > 1 else paths[0] for test, paths in sorted(found.items())}


def rows(tp, sql):
    return list(tp.query(sql))


def short(name):
    """Choreographer#doFrame 1234 -> Choreographer#doFrame, so the same work adds up."""
    return re.sub(r"[\s_#]*\d[\d\s,]*$", "", name or "?").strip() or name


def thread_slices(tp, utid, depth):
    totals = defaultdict(lambda: [0.0, 0])
    for row in rows(tp, f"""
        SELECT s.name AS name, s.dur AS dur FROM slice s JOIN thread_track tt ON s.track_id = tt.id
        WHERE tt.utid = {utid} AND s.depth <= {depth} AND s.dur > 0"""):
        entry = totals[short(row.name)]
        entry[0] += row.dur / 1e6
        entry[1] += 1
    return sorted(totals.items(), key=lambda item: -item[1][0])


def thread_states(tp, utid):
    states = {}
    for row in rows(tp, f"SELECT state, SUM(dur) AS dur FROM thread_state WHERE utid = {utid} GROUP BY state"):
        states[row.state] = row.dur / 1e6
    return states


def describe(test, path):
    out = [f"### {test}\n"]
    # The first start downloads Perfetto's trace processor and says so on stdout: keep that out of the report
    with contextlib.redirect_stdout(sys.stderr):
        tp = TraceProcessor(trace=path)
    try:
        process = rows(tp, f"SELECT upid, pid FROM process WHERE name = '{PACKAGE}' ORDER BY upid DESC LIMIT 1")
        if not process:
            return out + ["App process not found in the trace.\n"]
        upid, pid = process[0].upid, process[0].pid
        threads = {
            "Main thread": rows(tp, f"SELECT utid FROM thread WHERE upid = {upid} AND tid = {pid}"),
            "RenderThread": rows(tp, f"SELECT utid FROM thread WHERE upid = {upid} AND name = 'RenderThread'"),
        }

        # Which of the app's threads used the CPU, WebView (ad banner) threads included
        out.append("CPU time per thread of the app during the run:\n")
        out.append("| Thread | CPU time |")
        out.append("|---|---|")
        for row in rows(tp, f"""
            SELECT t.name AS name, SUM(s.dur) AS dur FROM sched s JOIN thread t USING (utid)
            WHERE t.upid = {upid} GROUP BY t.name ORDER BY dur DESC LIMIT 8"""):
            out.append(f"| {row.name} | {row.dur / 1e6:.0f} ms |")
        out.append("")

        for label, found in threads.items():
            if not found:
                continue
            utid = found[0].utid
            states = thread_states(tp, utid)
            total = sum(states.values()) or 1
            running = states.get("Running", 0) + states.get("R", 0) + states.get("R+", 0)
            out.append(
                f"**{label}**: running {100 * running / total:.0f}% of the time, waiting to run "
                f"{100 * (states.get('R', 0) + states.get('R+', 0)) / total:.0f}%, blocked "
                f"{100 * (states.get('D', 0) + states.get('S', 0)) / total:.0f}%. Largest work:\n"
            )
            out.append("| Work | Total | Times |")
            out.append("|---|---|---|")
            for name, (ms, count) in thread_slices(tp, utid, depth=3)[:10]:
                out.append(f"| {name[:70]} | {ms:.0f} ms | {count} |")
            out.append("")
    finally:
        tp.close()
    return out


def main(folder):
    found = traces(folder)
    print("## Where the frame time goes\n")
    if not found:
        print("No scroll traces found.\n")
        return
    print(
        "From the Perfetto trace of one run of each scroll benchmark. \"Running\" is time on a CPU; "
        "\"blocked\" includes waiting for the emulator's software graphics to finish a frame.\n"
    )
    for test, path in found.items():
        try:
            print("\n".join(describe(test, path)))
        except Exception as error:  # keep the rest of the report
            print(f"### {test}\n\nCouldn't read the trace: {error}\n")


if __name__ == "__main__":
    main(sys.argv[1])
