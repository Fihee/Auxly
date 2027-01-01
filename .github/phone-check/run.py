import sys, time, subprocess
from lib import *
job, apk = sys.argv[1], sys.argv[2]
RICK = "https://music.youtube.com/watch?v=dQw4w9WgXcQ"


def phone(d, tablet=False):
    d.shot("home")
    step("open song", lambda: d.open(RICK)); print(d.wait_play()); d.shot("after-open")
    step("full player", d.player); time.sleep(2); d.shot("player")
    def transport():
        d.tap("Pause"); a = d.media(); d.tap("Play"); time.sleep(2); b = d.media(); return a, b
    step("f09 pause and play", transport)
    step("f09 next", lambda: (d.tap("Next"), d.wait_play(40), d.media())); d.shot("next")
    step("f09 previous", lambda: (d.tap("Previous"), time.sleep(1), d.tap("Previous"), d.wait_play(40), d.media()))
    def seek():
        n = next((x for x in d.nodes() if x["cls"] == "SeekBar"), None)
        if not n: return "no seekbar"
        b = n["b"]; y = (b[1] + b[3]) // 2; d.sh(f"input swipe {b[0]+(b[2]-b[0])//10} {y} {b[0]+(b[2]-b[0])*6//10} {y} 600"); time.sleep(3); return n["b"], d.media()
    step("f09 seek", seek); d.shot("seeked")
    def volume():
        vol = lambda: re.findall(r"volume is (\d+)", d.sh("cmd media_session volume --stream 3 --get"))
        v0 = vol(); n = d.find("Volume")
        if not n: return v0, "no volume bar"
        b = n["b"]; y = (b[1] + b[3]) // 2
        d.sh(f"input swipe {b[0]+(b[2]-b[0])*3//10} {y} {b[2]-4} {y} 500"); time.sleep(1); v1 = vol(); d.shot("volume-high", ui=False)
        d.sh(f"input swipe {b[2]-20} {y} {b[0]+(b[2]-b[0])*4//10} {y} 500"); time.sleep(1); v2 = vol()
        d.key("VOLUME_UP", "VOLUME_UP", "VOLUME_UP"); v3 = vol(); time.sleep(4); d.shot("volume-keys", ui=False); return v0, v1, v2, v3
    step("f10 volume", volume)
    step("f11 output", lambda: d.tap("Play on")); time.sleep(2); d.shot("output"); d.key("BACK"); time.sleep(1); d.player()
    step("menu", lambda: d.tap("More options")); d.shot("menu")
    step("f34 timer", lambda: d.tap("Sleep timer.*")); d.shot("sleep"); d.key("BACK"); time.sleep(1); d.show("after-sleep-back"); d.key("BACK") if not d.has("Queue") else None
    d.player()
    step("f15 eq", lambda: d.tap("Equalizer")); d.shot("equalizer"); d.key("BACK"); time.sleep(1); d.player()
    step("f16 queue", lambda: d.tap("Queue")); d.shot("queue")
    step("shuffle", lambda: d.tap("Shuffle.*")); step("repeat", lambda: d.tap("Repeat.*")); d.shot("queue-shuffle-repeat"); d.key("BACK"); time.sleep(1); d.show("queue-back"); d.player()
    step("f25 people icon", lambda: d.tap("Jam.*")); d.shot("jam-window"); d.key("BACK"); d.player()
    step("lyrics", lambda: d.tap("Lyrics")); time.sleep(5); d.shot("lyrics"); d.key("BACK"); time.sleep(1)
    def rotate():
        d.player(); d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation " + ("1")); time.sleep(5); d.shot("rotated")
        d.tap("Lyrics"); time.sleep(4); d.shot("rotated-lyrics"); d.key("BACK"); time.sleep(1); d.tap("Queue"); time.sleep(2); d.shot("rotated-queue"); d.key("BACK")
        d.sh("settings put system user_rotation 0"); time.sleep(5); d.shot("rotated-back"); return d.media()
    step("f09 rotate", rotate)
    def smooth():
        d.player(); d.sh(f"dumpsys gfxinfo {P} reset")
        for _ in range(5): d.tap("Queue", wait=.8); d.key("BACK"); d.tap("Lyrics", wait=.8); d.key("BACK"); d.player()
        return d.sh(f"dumpsys gfxinfo {P} | grep -E 'Total frames|Janky|percentile' | head -8")
    step("f14 smooth", smooth)
    def notif():
        d.sh("cmd statusbar expand-notifications"); time.sleep(3); d.shot("notification"); a = d.media(); d.tap("Pause"); b = d.media(); d.tap("Next.*"); time.sleep(6); c = d.media()
        d.sh("cmd statusbar collapse"); d.key("SLEEP"); time.sleep(2); d.key("WAKEUP"); time.sleep(2); d.shot("lockscreen"); d.sh("wm dismiss-keyguard"); return a, b, c
    step("f29 notification", notif)


def lyrics(d):
    import numpy as np
    step("open", lambda: d.open(RICK)); print(d.wait_play()); d.player()
    record(4, "sound-first")
    step("lyrics", lambda: d.tap("Lyrics")); time.sleep(8); d.shot("lyrics")
    step("f22 words", lambda: [(time.sleep(.3), d.shot(f"words{i}", ui=False)) for i in range(5)] and None)
    m = d.media(); print(m)
    def karaoke():
        record(6, "before-karaoke"); t = time.time(); ok = d.tap("Karaoke", wait=.5); d.shot("karaoke-on"); record(8, "karaoke-start"); d.shot("karaoke-ready"); return ok, d.media()
    step("f02 f04 karaoke", karaoke); step("zero", lambda: record(10, "karaoke-zero") is not None)
    def drag():
        n = d.find("Vocal level.*")
        if not n: return "no bar"
        b = n["b"]; x = (b[0] + b[2]) // 2
        d.sh(f"input swipe {x} {b[3]-4} {x} {b[1]+2} 900"); time.sleep(2); d.shot("level-100"); record(8, "level-100")
        d.sh(f"input swipe {x} {b[1]+4} {x} {(b[1]+b[3])//2} 700"); time.sleep(1); d.shot("level-50", ui=False)
        d.sh(f"input swipe {x} {(b[1]+b[3])//2} {x} {b[3]+400} 700"); time.sleep(2); d.shot("level-0"); record(8, "level-0"); return d.media()
    step("f03 drag", drag)
    step("karaoke cpu", lambda: d.sh("top -b -n 1 -m 6 | tail -7"))
    step("next with karaoke", lambda: (d.key("MEDIA_NEXT"), d.wait_play(40), d.media())); record(8, "karaoke-next"); d.shot("karaoke-next")
    step("karaoke off", lambda: d.tap("Karaoke")); record(5, "karaoke-off")
    step("tap line seeks", lambda: (d.media(), d.at(d.w * .4, d.h * .6), time.sleep(3), d.media()))
    step("lyrics menu", lambda: d.tap("More options")); d.shot("lyrics-menu"); d.key("BACK"); d.key("BACK"); time.sleep(1); d.show("left")
    def korean():
        d.open("https://music.youtube.com/watch?v=ZRtdQ81jPUQ"); print(d.wait_play()); d.player(); d.tap("Lyrics"); time.sleep(10); d.shot("japanese-lyrics")
        d.tap("More options"); d.shot("japanese-menu")
    step("f23 japanese", korean)


def offline(d):
    step("open", lambda: d.open(RICK)); print(d.wait_play()); d.player()
    step("menu", lambda: d.tap("More options")); d.shot("menu")
    step("f33 download", lambda: d.tap("Download")); time.sleep(3); d.shot("download-started"); time.sleep(60); d.show("after-minute")
    if not d.has("Queue"): d.key("BACK")
    step("second", lambda: (d.open("https://music.youtube.com/watch?v=JGwWNGJdvx8"), d.wait_play(), d.player(), d.tap("More options"), d.tap("Download"), time.sleep(60)))
    step("library", lambda: (d.sh(f"am force-stop {P}"), d.sh("cmd connectivity airplane-mode enable"), time.sleep(3), d.start(), d.tap("Library"), time.sleep(3)) and d.sh("ping -c1 -W2 8.8.8.8 | tail -2")); d.shot("library-offline")
    step("downloaded list", lambda: d.tap("Download.*")); d.shot("downloaded")
    step("play offline", lambda: d.tap("Never Gonna Give You Up.*", last=True)); print(d.wait_play(30)); d.shot("offline-playing"); d.player()
    step("f21 lyrics offline", lambda: d.tap("Lyrics")); time.sleep(5); d.shot("offline-lyrics"); record(6, "offline-sound")
    step("f05 karaoke offline", lambda: d.tap("Karaoke")); time.sleep(6); record(8, "offline-karaoke"); d.shot("offline-karaoke")
    d.sh("cmd connectivity airplane-mode disable")


def settings(d):
    d.shot("home")
    for _ in range(3): d.swipe(.5, .75, .5, .3)
    d.shot("home-down")
    step("search", lambda: d.tap("Search")); d.shot("search")
    def search():
        n = next((x for x in d.nodes() if x["cls"] == "EditText"), None) or d.find("Search.*")
        if n: d.at((n["b"][0] + n["b"][2]) / 2, (n["b"][1] + n["b"][3]) / 2); time.sleep(1)
        d.sh("input text 'ben%sand%sben%spagtingin'"); time.sleep(3); d.shot("suggest"); d.key("ENTER"); time.sleep(8); d.shot("results")
    step("search text", search)
    step("recognize", lambda: (d.key("BACK"), d.key("BACK"), time.sleep(1), d.tap("Recogni.*"))); time.sleep(3); d.shot("recognize"); d.key("BACK")
    step("library", lambda: d.tap("Library")); time.sleep(2); d.shot("library")
    step("new playlist", lambda: d.tap("(Create|New) playlist|Create|Add.*")); d.shot("new-playlist"); d.key("BACK"); d.key("BACK") if not d.has("Library") else None
    step("settings", lambda: (d.tap("Home"), d.tap("Settings|Account.*|Profile.*"))); d.shot("settings"); d.swipe(.5, .75, .5, .3); d.shot("settings2")
    for name in ["Appearance & interface", "Playback", "Lyrics", "Storage & data", "Integrations"]:
        def page(name=name):
            d.sh(f"am force-stop {P}"); d.start(10); d.tap("Settings|Account.*|Profile.*"); d.tap("Settings", t=3) if not d.has("Playback") else None
            d.scroll_to(name); d.tap(name); d.shot(name.split()[0])
            for i in range(2): d.swipe(.5, .75, .5, .25, 600); d.shot(f"{name.split()[0]}{i+2}")
        step(name, page)
    step("listen together", lambda: d.open("metrolist://listen-together", 6)); d.shot("listen-together")


def onboarding(d):
    for i in range(8):
        d.shot(f"onboard{i}")
        if not (d.tap("Continue|Next|Get started|Start listening|Skip.*|Done|Finish|Not now|Allow", t=3)): break
    d.shot("end")


def jam(d, g):
    print("IPS", d.sh("ip -4 -o addr"), "//", g.sh("ip -4 -o addr")); ip = re.search(r"wlan0\s+inet (\S+)/", d.sh("ip -4 -o addr"))
    if ip: print("PING", g.sh(f"ping -c2 -W2 {ip.group(1)}"))
    step("open", lambda: d.open(RICK)); print(d.wait_play()); d.player()
    step("start jam", lambda: (d.tap("Jam.*"), d.tap("Start a jam", wait=5))); d.shot("host")
    step("guest looks", lambda: g.open("metrolist://jam", 5)); g.shot("guest0")
    def near():
        g.open(RICK); g.wait_play(40); g.key("MEDIA_PAUSE"); g.player(); g.tap("Jam.*"); time.sleep(12); g.shot("nearby")
    step("f26 nearby", near)
    step("ask", lambda: [g.at((n["b"][0]+n["b"][2])/2, (n["b"][1]+n["b"][3])/2) for n in g.nodes() if re.search("sdk|emulator|android|pixel", n["t"], re.I)][:1]); time.sleep(5); g.shot("asked"); d.shot("request")
    step("decline", lambda: None)
    step("accept", lambda: d.tap("Accept")); time.sleep(6); d.shot("accepted"); g.shot("joined")
    g.tap("Close", t=4); d.tap("Close", t=4); g.player(); g.shot("guest-player")
    step("guest pause", lambda: (g.tap("Pause"), time.sleep(2), d.media())); step("guest play", lambda: (g.tap("Play"), time.sleep(2), d.media()))
    step("guest adds", lambda: (g.open("https://music.youtube.com/watch?v=JGwWNGJdvx8", 6), g.shot("guest-add"), d.media())); d.tap("Queue"); d.shot("host-queue"); d.key("BACK")
    step("guest next", lambda: (g.player(), g.tap("Next"), time.sleep(6), d.media(), g.shot("guest-next")))
    step("leave", lambda: (g.tap("Jam.*"), g.shot("guest-jam"), g.tap("Leave.*"), time.sleep(3))); g.shot("left")
    def link():
        d.tap("Jam.*"); d.tap("Copy link", wait=1); L = d.d.clipboard; print("LINK", bool(L), (L or "")[:20]); g.open(L, 5); g.shot("invite"); g.tap("Join"); time.sleep(6); g.shot("joined-by-link"); d.shot("host-after-link")
    step("f25 link", link); step("end", lambda: (d.tap("End.*"), time.sleep(4))); g.shot("ended")


a = Dev(tag="a" if job == "jam" else "")
try:
    a.setup(apk, onboard=job != "onboarding")
    if job == "jam":
        b = Dev("emulator-5556", "b"); b.setup(apk); jam(a, b); b.crashes()
    elif job == "tablet": phone(a, True)
    else: dict(phone=phone, lyrics=lyrics, offline=offline, settings=settings, onboarding=onboarding)[job](a)
finally:
    a.crashes()
