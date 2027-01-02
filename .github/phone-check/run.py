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
d.tap("Library", wait=4); d.show("lib")
for x in (r"Edit.*", r"Customi.*", r"More.*"):
    if d.has(x): d.tap(x, wait=3); d.shot("library-edit"); d.key("BACK"); break
d.tap("New", wait=7); d.shot("New"); d.swipe(.5, .75, .5, .3); d.shot("New2"); crash("New")
d.tap("Search", last=True, wait=4); d.shot("Search"); d.tap(".*songs, artists.*")
d.sh("input text 'rick%sastley%snever%sgonna%sgive%syou%sup'"); d.key("ENTER"); time.sleep(8); d.shot("results"); crash("search")
n = [x for x in d.nodes() if x["t"] == "Never Gonna Give You Up"]
if n:
    b = n[0]["b"]; d.at((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(15)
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
