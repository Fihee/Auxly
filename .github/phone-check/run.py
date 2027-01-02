import sys
from lib import *
import statistics as st
d = Dev(); HZ = 16.7
LISTS = ["PLMC9KNkIncKtPzgY-5rmhvj7fax8fdxoj", "PLirAqAtl_h2r5g8xGajEwdXd3x1sZh8hC", "PL3-sRm8xAzY9gpXTMGVHJWy_FMD67NBed", "PLO7-VO1D0_6NYoMAN0XncJu2tvibirSmN", "PLH6pfBXQXHEC2uDmDy5oi3tHW6X8kZ2Jo"]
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
        d.sh(f"input swipe {int(d.w*.45)} {int(d.h*a)} {int(d.w*.45)} {int(d.h*b)} 110"); time.sleep(gap)
        rows += fs()
    return rows
def first(): return [n["t"] for n in d.nodes() if n["t"]][:40]
def openlist(pl, wait=12):
    d.sh(f"am force-stop {P}"); d.start(8); d.open(f"https://music.youtube.com/playlist?list={pl}", wait)
best = None
def session(kind, apk, prof):
    global best
    d.sh(f"pm uninstall {P}"); print("INSTALL", kind, subprocess.run(["adb", "install", "-g", apk], capture_output=True, text=True).stdout.strip()[-60:])
    x = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="completed_v1" value="true" /></map>\n'
    open("/tmp/ob.xml", "w").write(x); D = f"/data/data/{P}"
    subprocess.run(["adb", "push", "/tmp/ob.xml", "/data/local/tmp/ob.xml"], capture_output=True)
    print(d.sh(f"mkdir -p {D}/shared_prefs; cp /data/local/tmp/ob.xml {D}/shared_prefs/metrolist_onboarding.xml; chown -R $(stat -c %u:%g {D}) {D}/shared_prefs; chmod 771 {D}/shared_prefs; chmod 660 {D}/shared_prefs/*; restorecon -R {D}"))
    d.start(12); d.tap("Never show this again|Not now|Skip", t=2)
    if best is None:
        found = []
        for pl in LISTS:
            openlist(pl); t = first(); c = [int(m.group(1).replace(",", "")) for x in t for m in [re.search(r"([\d,]+) (?:songs|tracks) •", x)] if m]
            print("LIST", pl, c, [x[:60] for x in t[:4]], flush=True); found.append((max(c or [0]), pl))
        best = max(found)[1]; print("BEST", best)
    for k in (1, 2):
        d.sh(f"am force-stop {P}; rm -rf {D}/cache/*"); openlist(best, 14); fs()
        if k == 1: d.shot(kind + "-top")
        rep(f"{kind} #{k} down, new covers", fling(16)); print("TEXT", first()[:3], d.media()["state"])
        rep(f"{kind} #{k} up, known covers", fling(16, False)); rep(f"{kind} #{k} down again", fling(16))
    if prof:
        d.sh(f"am force-stop {P}; rm -rf {D}/cache/*"); openlist(best, 14); pid = d.sh(f"pidof {P}")
        pr = subprocess.Popen(["adb", "shell", f"cd /data/local/tmp; simpleperf record -e cpu-clock -f 1000 -g -t {pid} --duration 11 -o p.data"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        time.sleep(1); fling(12, gap=.3); print("PERF", pr.communicate()[0][-200:])
        o = d.sh("cd /data/local/tmp; simpleperf report -i p.data --children --sort symbol --percent-limit 0.3 2>&1", 300)
        ls = [l for l in o.splitlines() if "%" in l]; print("PROFILE", len(ls))
        for l in ls:
            if not re.search("art::|lambda|Synthetic|_JNI", l): print("PF", l.strip()[:200])
d.sh("cmd uimode night yes"); subprocess.run(["adb", "root"]); time.sleep(5)
ap = os.environ["GITHUB_WORKSPACE"] + "/apk/"
session("old release", ap + "base/release.apk", False)
session("new release", ap + "release.apk", False)
session("old debug", ap + "base/debug.apk", False)
session("new debug", ap + "debug.apk", True)
for n, a in (("old", "base/"), ("new", "")):
    session(n + " release again", ap + a + "release.apk", False)
    print("COMPILE", d.sh(f"cmd package compile -m speed-profile -f {P}", 200)); openlist(best, 10); fs(); rep(n + " release, optimised by Android", fling(16)); rep(n + " release, optimised, up", fling(16, False))
o = d.sh("logcat -d -b crash | tail -40"); print("CRASH", o[-1500:] if P in o else "none")
