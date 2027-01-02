import sys
from lib import *
import statistics as st
d = Dev(); HZ = 16.7
LISTS = ["PL4fGSI1pDJn6puJdseH2Rt9sMvt9E2M4i", "PLMC9KNkIncKtPzgY-5rmhvj7fax8fdxoj", "PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI", "PLDIoUOhQQPlXr63I_vwF9GD8sAKh77dWU", "PLx0sYbCqOb8TBPRdmBHs5Iftvv9TPboYG", "PLgzTt0k8mXzEk586ze4BjvDXR7c-TUSnx"]
def fs(reset=False):
    o = d.sh(f"dumpsys gfxinfo {P} framestats"); d.sh(f"dumpsys gfxinfo {P} reset")
    rows = []
    for blk in o.split("---PROFILEDATA---")[1::2]:
        ls = [l for l in blk.strip().splitlines() if l]
        if not ls: continue
        h = ls[0].rstrip(",").split(",")
        for l in ls[1:]:
            r = dict(zip(h, map(int, l.rstrip(",").split(","))))
            if r.get("Flags") == 0: rows.append(r)
    return rows
def rep(name, rows):
    if not rows: print("STAT", name, "none"); return
    ui = sorted((r["SyncQueued"] - r["HandleInputStart"]) / 1e6 for r in rows)
    late = sorted((r["HandleInputStart"] - r["IntendedVsync"]) / 1e6 for r in rows)
    an = sum(r["PerformTraversalsStart"] - r["AnimationStart"] for r in rows) / 1e6 / len(rows)
    lay = sum(r["DrawStart"] - r["PerformTraversalsStart"] for r in rows) / 1e6 / len(rows)
    dr = sum(r["SyncQueued"] - r["DrawStart"] for r in rows) / 1e6 / len(rows)
    gpu = sorted((r["FrameCompleted"] - r["SyncStart"]) / 1e6 for r in rows)
    q = lambda a, f: a[int((len(a) - 1) * f)]
    print(f"STAT {name}: frames={len(rows)} UI med={q(ui,.5):.1f} p90={q(ui,.9):.1f} p99={q(ui,.99):.1f} max={ui[-1]:.0f} over16={100*sum(x>HZ for x in ui)/len(ui):.0f}% over50={sum(x>50 for x in ui)} | late p90={q(late,.9):.1f} max={late[-1]:.0f} | anim={an:.1f} layout={lay:.1f} draw={dr:.1f} | render med={q(gpu,.5):.1f} p90={q(gpu,.9):.1f}", flush=True)
def fling(n, down=True, gap=.55):
    rows = []
    for i in range(n):
        a, b = (.8, .25) if down else (.25, .8)
        d.sh(f"input swipe {int(d.w*.45)} {int(d.h*a)} {int(d.w*.45)} {int(d.h*b)} 70"); time.sleep(gap)
        rows += fs()
    return rows
def first(): return [n["t"] for n in d.nodes() if n["t"]][:40]
def openlist(pl, wait=12):
    d.sh(f"am force-stop {P}"); d.start(8); d.open(f"https://music.youtube.com/playlist?list={pl}", wait)
best = None
def session(kind, apk, prof):
    global best
    d.sh(f"pm uninstall {P}"); d.setup(apk); time.sleep(5); d.tap("Never show this again|Not now|Skip", t=2)
    if best is None:
        found = []
        for pl in LISTS:
            openlist(pl); t = first(); c = [int(m.group(1).replace(",", "")) for x in t for m in [re.search(r"([\d,]+) (?:songs|tracks)", x)] if m]
            print("LIST", pl, c, t[:14], flush=True); found.append((max(c or [0]), pl))
        best = max(found)[1]; print("BEST", best); d.shot("list")
        d.sh(f"run-as {P} rm -rf cache")
    openlist(best); fs(); d.shot(kind + "-top", False)
    rep(kind + " first swipes (1st page, new covers)", fling(3)); rep(kind + " next swipes (loading pages)", fling(14))
    d.shot(kind + "-deep"); print("TEXT", first()[:8])
    rep(kind + " back up (covers known)", fling(14, False)); rep(kind + " down again", fling(14))
    openlist(best, 8); fs(); rep(kind + " reopened", fling(14))
    if prof:
        for cached in (0, 1):
            d.sh(f"am force-stop {P}")
            if not cached: d.sh(f"run-as {P} rm -rf cache")
            openlist(best, 9); pid = d.sh(f"pidof {P}")
            pr = subprocess.Popen(["adb", "shell", f"cd /data/local/tmp; simpleperf record -e cpu-clock -f 1000 -g -t {pid} --duration 11 -o /data/local/tmp/p.data"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
            time.sleep(1); fling(12, gap=.3); print("PERF", pr.communicate()[0][-400:])
            for a in ("--children", ""):
                o = d.sh(f"cd /data/local/tmp; simpleperf report -i p.data {a} --sort symbol --percent-limit 0.4 2>&1", 300)
                ls = [l for l in o.splitlines() if "%" in l]
                print(f"PROFILE cached={cached} {a}", len(ls))
                for l in ls[:420 if a else 60]: print("PF", l.strip()[:230])
d.sh("cmd uimode night yes"); subprocess.run(["adb", "root"]); time.sleep(5)
ap = os.environ["GITHUB_WORKSPACE"] + "/apk/"
session("debug", ap + "debug.apk", True)
session("release", ap + "release.apk", False)
print("COMPILE", d.sh(f"cmd package compile -m speed-profile -f {P}", 200)); openlist(best, 8); fs(); rep("release after Android optimised it", fling(14))
o = d.sh("logcat -d -b crash | tail -40"); print("CRASH", o[-1500:] if P in o else "none")
