from lib import *
apk = sys.argv[2]
d = Dev()
def crash(w):
    o = d.sh("logcat -d -b crash | tail -40"); print("CRASH", w, o[-2500:] if P in o else "none", flush=True)
print(subprocess.run(["adb", "install", "-r", "-g", apk], capture_output=True, text=True).stdout)
d.sh("logcat -c; cmd uimode night yes")
print(d.sh(f"am start -W -n $(cmd package resolve-activity --brief {P} | tail -1)")); time.sleep(20)
d.shot("first")
for _ in range(6):
    if d.has("Library"): break
    if not any(d.tap(x, t=1) for x in ("Skip", "Not now", "Continue", "Get started", "Next", "Done", "Close", "Never show this again")): break
d.shot("home"); crash("start")
d.tap("Library", wait=4); d.show("lib")
for x in (r"Edit.*", r"Customi.*", r"More.*"):
    if d.has(x): d.tap(x, wait=3); d.shot("library-edit"); d.key("BACK"); break
for t in ("New", "Jam", "Library", "Search", "Home"):
    d.tap(t, wait=6); d.shot(t); crash(t)
n = d.find("Search"); d.tap("Search"); d.tap(".*songs, artists.*")
d.sh("input text 'never%sgonna%sgive%syou%sup'"); d.key("ENTER"); time.sleep(8); d.shot("results")
d.tap("Never Gonna Give You Up", last=False, wait=12); print("MEDIA", d.media()); d.shot("playing")
d.tap(".*(open|expand|now).*player.*", t=2) or d.tap("Never Gonna Give You Up", last=True); time.sleep(4); d.shot("player")
for t in ("Lyrics", "Queue"):
    d.tap(t, wait=5); d.shot(t); d.tap(t) if t == "Lyrics" else d.key("BACK")
crash("player"); d.sh(f"am force-stop {P}")
print("COLD", [d.sh(f"am start -W -n $(cmd package resolve-activity --brief {P} | tail -1) | grep TotalTime; am force-stop {P}") for _ in range(4)])
d.sh("cmd uimode night no"); d.sh(f"am start -n $(cmd package resolve-activity --brief {P} | tail -1)"); time.sleep(12); d.shot("light"); crash("light")
print("EXITINFO", d.sh(f"dumpsys activity exit-info {P} | grep -E 'reason=' | head"))
# with the Library pins
