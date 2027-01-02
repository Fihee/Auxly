from lib import *
apk = sys.argv[2]
d = Dev()
def crash(w):
    o = d.sh("logcat -d -b crash | tail -40"); print("CRASH", w, o[-2500:] if P in o else "none", flush=True)
d.sh("cmd uimode night yes")
d.setup(apk); time.sleep(8)
d.shot("first")
d.tap("Never show this again|Not now|Skip", t=2)
d.shot("home"); crash("start")
def scrolls(name):
    a = {(n["t"], n["b"][1]) for n in d.nodes() if n["t"]}
    d.swipe(.5, .7, .5, .3, 500); time.sleep(1)
    b = {(n["t"], n["b"][1]) for n in d.nodes() if n["t"]}
    print("SCROLL", name, "moved" if len(a & b) < len(a) * .7 else "STUCK", len(a), len(a & b), flush=True)
scrolls("Home"); d.shot("home2", False)
for t in ("New", "Search", "Jam"):
    d.tap(t, last=True, wait=7); scrolls(t)
    if t == "New": d.shot("New2")
d.tap("New", wait=4); d.tap("Charts", t=2, wait=7) or (d.swipe(.5, .3, .5, .8), d.tap("Charts", wait=7)); scrolls("Charts"); d.shot("charts"); d.key("BACK")
d.tap("Search", last=True, wait=4); d.tap("Search", last=True, wait=4); d.tap(".*songs, artists.*")
d.sh("input text 'rick%sastley%snever%sgonna%sgive%syou%sup'"); d.key("ENTER"); time.sleep(8); d.shot("results"); crash("search")
n = [x for x in d.nodes() if x["t"] == "Never Gonna Give You Up"]
if n:
    b = n[0]["b"]; d.at((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(15)
scrolls("results")
print("MEDIA", d.media()); d.shot("playing")
d.sh(f"am force-stop {P}") if False else None
if not d.has("Queue"): d.at(d.w * .35, d.h * .865); time.sleep(4)
d.shot("player")
for t in ("Lyrics", "Queue"):
    d.tap(t, wait=6); d.shot(t); d.tap(t, wait=3) if t == "Lyrics" else None
crash("player"); d.sh(f"am force-stop {P}")
print("COLD", [d.sh(f"am start -W -n $(cmd package resolve-activity --brief {P} | tail -1) | grep TotalTime; am force-stop {P}") for _ in range(4)])
d.sh("cmd uimode night no"); d.sh(f"am start -n $(cmd package resolve-activity --brief {P} | tail -1)"); time.sleep(12); d.shot("light"); crash("light")
print("EXITINFO", d.sh(f"dumpsys activity exit-info {P} | grep -E 'reason=' | head"))
# with the Library pins
