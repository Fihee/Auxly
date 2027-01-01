import glob
from lib import *
job, apk = sys.argv[1], sys.argv[2]
W = "https://music.youtube.com/watch?v="
RICK, SHAPE, IDOL = "dQw4w9WgXcQ", "JGwWNGJdvx8", "ZRtdQ81jPUQ"


def make_songs():
    base = "https://librosa.org/data/audio/"
    src = {"Karissa_Hobbs_-_Let's_Go_Fishin'.ogg": (RICK, "Never Gonna Give You Up", "Rick Astley"),
           "Kevin_MacLeod_-_Vibe_Ace.ogg": (SHAPE, "Shape of You", "Ed Sheeran"),
           "147793__setuniman__sweet-waltz-0i-22mi.hq.ogg": (IDOL, "アイドル", "YOASOBI")}
    os.makedirs("/tmp/songs", exist_ok=True)
    for i, (f, (v, t, a)) in enumerate(src.items()):
        subprocess.run(["curl", "-fsSLo", f"/tmp/s{i}.ogg", base + f])
        o = W + v
        r = subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", f"/tmp/s{i}.ogg", "-vn", "-map_metadata", "-1", "-ac", "2", "-ar", "48000", "-c:a", "libopus", "-b:a", "128k",
                            "-metadata", f"TITLE={t}", "-metadata", f"ARTIST={a}", "-metadata", f"PURL={o}", "-metadata", f"COMMENT={o}", f"/tmp/songs/song{i}.opus"], capture_output=True, text=True)
        print("SONG", i, r.stderr[-200:], os.path.getsize(f"/tmp/songs/song{i}.opus") if os.path.exists(f"/tmp/songs/song{i}.opus") else "missing")


def settings_page(d, *names):
    d.sh(f"am force-stop {P}"); d.start(10); d.tap("Profile"); d.tap("Settings"); time.sleep(1)
    for n in names:
        d.scroll_to(n); d.tap(n, wait=2.5)


def import_songs(d, shots=True):
    for f in sorted(glob.glob("/tmp/songs/*.opus")): subprocess.run(["adb", "-s", d.s, "push", f, "/sdcard/Download/"], capture_output=True)
    d.sh("content call --uri content://media --method scan_volume --arg external_primary")
    settings_page(d, "Storage", "Import Opus downloads"); time.sleep(3)
    if shots: d.shot("picker")
    if not d.has("song0.opus"): d.tap("Show roots"); d.tap("Downloads?", last=True); time.sleep(2)
    if d.has("song0.opus"):
        d.hold("song0.opus"); d.tap("song1.opus"); d.tap("song2.opus")
        if shots: d.shot("picked")
        d.tap("Select|Open"); time.sleep(6)
    d.shot("imported")


def play_downloads(d, title="Never Gonna Give You Up"):
    d.sh(f"am force-stop {P}"); d.start(10); d.tap("Library"); time.sleep(2); d.tap("Downloaded, chip"); time.sleep(2); d.show("downloads")
    d.tap(title, wait=4); m = d.wait_play(30); d.player(); return m


def stream(d, ids):
    for i in ids:
        step("stream " + i, lambda: (d.open(W + i, 6), d.wait_play(45), d.media()))
        print(d.sh("logcat -d | grep -E 'StreamResol|PoToken|potoken|PlaybackClient|playability|outcome' | grep -v ' at com' | tail -25 | cut -c1-330")); d.sh("logcat -c")


def probe(d):
    print("SINKS", subprocess.run("pactl list short sinks; pactl list short sink-inputs; pactl info | grep -i default; grep -i -E 'audio|pulse' /tmp/a.log | head; emulator -help-audio | head -20", shell=True, capture_output=True, text=True).stdout)


def phone(d):
    import_songs(d, False)
    print(play_downloads(d)); probe(d); record(6, "sound"); d.shot("player")
    step("f09 next", lambda: (d.tap("Next"), d.wait_play(15), d.media())); step("f09 previous", lambda: (d.tap("Previous"), d.wait_play(15), d.media()))
    d.shot("previous")
    def drag(label, x1, x2, ms=600):
        n = d.find(label, cls=None); b = n["b"]; y = (b[1] + b[3]) // 2; w = b[2] - b[0]
        d.sh(f"input swipe {b[0]+int(w*x1)} {y} {b[0]+int(w*x2)} {y} {ms}"); time.sleep(1.5)
    vol = lambda: re.findall(r"volume is (\d+)", d.sh("cmd media_session volume --stream 3 --get"))
    step("f09 seek", lambda: (drag("Playback position", .1, .5), d.media())); step("seek to left edge", lambda: (drag("Playback position", .5, 0), d.has("Queue"), d.media()))
    step("seek from left edge", lambda: (drag("Playback position", .005, .6, 300), d.has("Queue"), d.media())); d.player()
    step("f10 volume up", lambda: (vol(), drag("Volume", .3, .98), vol(), d.has("Queue"))); step("f10 from right edge", lambda: (drag("Volume", .99, .3, 300), vol(), d.has("Queue"))); d.player()
    step("f10 keys", lambda: (d.key("VOLUME_UP", "VOLUME_UP"), vol(), time.sleep(4), d.find("Volume")))
    step("f11 output", lambda: d.tap("Play on")); time.sleep(3); d.shot("output"); d.key("BACK"); time.sleep(1); d.player()
    step("menu", lambda: d.tap("More options")); d.shot("menu"); d.swipe(.5, .85, .5, .35); d.shot("menu2"); d.swipe(.5, .85, .5, .35); d.shot("menu3")
    step("f34 timer", lambda: d.tap("Sleep timer.*")); d.shot("sleep"); d.key("BACK"); d.key("BACK") if not d.has("Queue") else None; d.player()
    step("f15 eq", lambda: (d.tap("Equalizer"), d.tap("MetroEQ", wait=3))); d.shot("metroeq"); d.key("BACK"); time.sleep(1); d.show("eq-back"); d.key("BACK"); d.player()
    step("f16 queue", lambda: d.tap("Queue")); d.show("queue"); step("shuffle", lambda: d.tap("Shuffle.*")); d.shot("shuffled"); step("repeat", lambda: d.tap("Repeat.*")); d.shot("repeat")
    step("f34 queue timer", lambda: d.tap("Sleep timer.*")); d.shot("queue-sleep"); d.key("BACK"); d.key("BACK"); d.player()
    def rotate():
        d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(5); d.shot("rotated")
        d.tap("Lyrics"); time.sleep(4); d.shot("rotated-lyrics"); d.tap("Lyrics"); d.tap("Queue"); time.sleep(3); d.shot("rotated-queue"); d.key("BACK")
        d.sh("settings put system user_rotation 0"); time.sleep(5); d.shot("rotated-back", ui=False); return d.media()
    step("f09 rotate", rotate); d.player()
    def notif():
        d.key("MEDIA_PLAY"); d.sh("cmd statusbar expand-notifications"); time.sleep(4); d.shot("notification"); a = d.media(); d.tap("Pause"); b = d.media(); d.tap("Play"); d.tap("Next.*"); time.sleep(4); c = d.media()
        d.sh("cmd statusbar collapse; locksettings set-disabled false"); d.key("SLEEP"); time.sleep(3); d.key("WAKEUP"); time.sleep(3); d.shot("lockscreen"); d.sh("wm dismiss-keyguard"); return a, b, c
    step("f29 notification", notif)


def streams(d):
    stream(d, [SHAPE, RICK, IDOL, "9bZkp7q19f0", "kJQP7kiw5Fk", RICK])


def lyrics(d):
    import_songs(d, False); print(play_downloads(d)); probe(d)
    step("lyrics", lambda: d.tap("Lyrics")); time.sleep(6); d.shot("lyrics"); print(d.media()); record(8, "plain")
    step("f02 on", lambda: d.tap("Karaoke", wait=.2)); record(12, "karaoke-start"); d.shot("karaoke"); record(12, "karaoke-zero"); print(d.media())
    def bar(y1, y2):
        n = d.find("Vocal level.*"); b = n["b"]; x = (b[0] + b[2]) // 2; h = b[3] - b[1]; d.sh(f"input swipe {x} {b[1]+int(h*y1)} {x} {b[1]+int(h*y2)} 800"); time.sleep(1.5)
    step("f03 100", lambda: bar(.95, .03)); d.show("100"); record(10, "level-100"); step("f03 50", lambda: bar(.05, .5)); d.show("50"); step("f03 0 past the end", lambda: bar(.5, 2.5)); d.shot("zero-again"); record(10, "level-0")
    step("cpu", lambda: d.sh("top -b -n 2 -d 5 -m 6 | tail -7"))
    step("next", lambda: (d.tap("Next"), d.wait_play(15), d.media())); record(10, "next-start"); d.shot("next"); step("previous", lambda: (d.tap("Previous"), d.media()))
    step("off", lambda: d.tap("Karaoke")); record(8, "off"); print(d.media())
    step("tap line seeks", lambda: (d.media(), d.at(d.w * .4, d.h * .42), time.sleep(3), d.media()))
    step("expand", lambda: d.tap("Expand")); d.shot("expanded"); d.key("BACK"); step("lyrics menu", lambda: d.tap("More lyrics options")); d.shot("lyrics-menu"); d.swipe(.5, .85, .5, .35); d.shot("lyrics-menu2"); d.key("BACK")
    settings_page(d, "Lyrics", "Romanization"); d.shot("romanization"); step("show romanization", lambda: d.tap("Show romanization")); d.shot("romanization-on")
    step("f23 japanese", lambda: (play_downloads(d, "アイドル"), d.tap("Lyrics"), time.sleep(10))); d.shot("japanese")


def offline(d):
    import_songs(d, False); d.sh("cmd connectivity airplane-mode enable"); time.sleep(3)
    print("NET", d.sh("ping -c1 -W2 8.8.8.8 | tail -2")); print(play_downloads(d)); d.shot("offline-player"); record(6, "offline")
    step("f21 lyrics offline", lambda: d.tap("Lyrics")); time.sleep(6); d.shot("offline-lyrics"); step("f05 karaoke offline", lambda: d.tap("Karaoke")); time.sleep(6); record(10, "offline-karaoke"); d.shot("offline-karaoke")
    d.sh("cmd connectivity airplane-mode disable"); time.sleep(8)
    step("f33 download by menu", lambda: (d.sh("pm clear " + P), d.setup(apk), d.open(W + RICK), d.wait_play(60), d.player(), d.tap("More options"), d.swipe(.5, .85, .5, .35), d.swipe(.5, .85, .5, .35), d.shot("menu-download"), d.tap("Download"), time.sleep(50), d.shot("after-download")))
    d.key("BACK"); d.sh("cmd connectivity airplane-mode enable"); time.sleep(3); step("f33 f21 offline", lambda: (play_downloads(d), d.tap("Lyrics"), time.sleep(6))); d.shot("downloaded-lyrics-offline"); record(6, "downloaded-offline")


def appearance(d):
    settings_page(d, "Appearance"); d.shot("appearance"); 
    for i in range(5): d.swipe(.5, .8, .5, .25, 600); d.shot(f"appearance{i+2}")
    for mode in ["Dark", "Light"]:
        def go(mode=mode):
            settings_page(d, "Appearance", "Theme"); d.show("theme"); d.scroll_to("Theme mode"); d.tap("Theme mode"); d.shot("mode-" + mode); d.tap(mode + ".*"); d.key("BACK"); d.key("BACK"); d.key("BACK"); d.key("BACK"); d.start(3); d.shot("home-" + mode, ui=False)
            d.tap("Library"); time.sleep(2); d.shot("library-" + mode, ui=False); d.tap("Search"); d.shot("search-" + mode, ui=False)
        step("f12 " + mode, go)
    step("f13 canvas", lambda: (d.open(W + RICK), d.wait_play(60), d.player(), time.sleep(8))); d.shot("canvas1", ui=False); time.sleep(2); d.shot("canvas2", ui=False)


def playback(d):
    import_songs(d)
    settings_page(d, "Player and audio"); d.shot("playback")
    for i in range(7): d.swipe(.5, .8, .5, .25, 600); d.shot(f"playback{i+2}")
    step("f16 crossfade", lambda: (settings_page(d, "Player and audio"), d.scroll_to("Crossfade"), d.tap("Crossfade"))); d.shot("crossfade")
    def blend():
        play_downloads(d); n = d.find("Playback position"); b = n["b"]; y = (b[1] + b[3]) // 2; d.sh(f"input swipe {b[0]+50} {y} {b[0]+int((b[2]-b[0])*.97)} {y} 500"); r = []
        for _ in range(12): r.append(d.media()); time.sleep(1.5)
        return [(x["song"], x["pos"], x.get("now")) for x in r]
    step("f16 blend", blend)
    def timer():
        d.tap("Queue"); d.tap("Sleep timer.*"); d.shot("timer"); return d.has("Start.*|Set.*|OK|Done")
    step("f34 timer", timer)


def settings(d):
    def search():
        d.tap("Search"); time.sleep(1); n = next((x for x in d.nodes() if x["cls"] == "EditText"), None); print(n)
        d.tap("Search songs, artists, podcasts"); d.d(focused=True).set_text("ben and ben"); time.sleep(4); d.shot("suggest"); d.key("ENTER"); time.sleep(8); d.shot("results"); d.tap("Artists, chip"); time.sleep(4); d.shot("artists"); d.tap("Ben&Ben", last=True); time.sleep(6); d.shot("artist")
    step("search", search)
    settings_page(d); d.key("BACK"); d.key("BACK"); d.key("BACK")
    step("f32 playlist", lambda: (d.start(3), d.tap("Library"), time.sleep(2), d.tap("New playlist"), d.shot("new-playlist"), d.d(focused=True).set_text("My test"), d.tap("Create.*|Save|OK|Done"), time.sleep(3))); d.shot("playlist-made")
    step("f38 backup", lambda: settings_page(d, "Backup & import")); d.shot("backup"); d.swipe(.5, .8, .5, .3); d.shot("backup2")
    step("f38 create backup", lambda: (d.swipe(.5, .3, .5, .8), d.tap("Backup|Create backup|Export.*"))); d.shot("backup-dialog"); step("continue", lambda: d.tap("Continue|Create|Backup|OK", last=True)); time.sleep(3); d.shot("backup-file"); step("save", lambda: d.tap("SAVE")); time.sleep(5); d.shot("backup-done")
    step("f36 f35 profile", lambda: (d.sh(f"am force-stop {P}"), d.start(10), d.tap("Listen Together"))); time.sleep(2); d.shot("together"); step("host", lambda: d.tap("Host a room|Host|Create.*")); time.sleep(4); d.shot("together-host")
    step("login", lambda: (d.sh(f"am force-stop {P}"), d.start(10), d.tap("Profile"), d.tap("Sign in"), time.sleep(12))); d.shot("signin")
    step("f37", lambda: (d.sh(f"am force-stop {P}"), d.start(10), d.tap("Recognize music"), time.sleep(3))); d.shot("recognize"); time.sleep(15); d.shot("recognize2")
    step("f18 leftovers", lambda: settings_page(d, "About Auxly")); d.shot("about")
    d.key("HOME"); d.swipe(.5, .8, .5, .2); time.sleep(2); d.shot("launcher")


def tablet(d):
    import_songs(d, False); print(play_downloads(d)); d.shot("tablet-player")
    step("queue", lambda: d.tap("Queue")); time.sleep(2); d.shot("tablet-queue"); d.key("BACK"); d.player(); step("lyrics", lambda: d.tap("Lyrics")); time.sleep(5); d.shot("tablet-lyrics"); step("karaoke", lambda: d.tap("Karaoke")); time.sleep(3); d.shot("tablet-karaoke")
    step("menu", lambda: d.tap("More options")); d.shot("tablet-menu"); d.key("BACK"); d.player()
    r = d.sh("settings get system user_rotation"); d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation " + ("1" if r == "0" else "0")); time.sleep(6)
    d.shot("turned"); step("lyrics", lambda: d.tap("Lyrics")); time.sleep(3); d.shot("turned2"); step("queue", lambda: d.tap("Queue")); time.sleep(2); d.shot("turned-queue"); d.key("BACK")
    step("jam", lambda: d.tap("Jam.*")); d.shot("tablet-jam"); d.key("BACK"); d.key("BACK"); d.key("BACK"); d.start(4)
    for t in ["Home", "Search", "Library"]: d.tap(t); time.sleep(3); d.shot("tablet-" + t, ui=False)


def onboarding(d):
    for i in range(9):
        d.shot(f"onboard{i}")
        if not d.tap("Continue.*|Next|Get started|Start.*|Skip.*|Done|Finish|Not now|Allow|Let.s go|Maybe later", t=3): break
    d.shot("end")


def jam(d, g):
    ip = re.search(r"wlan0\s+inet (\S+)/", d.sh("ip -4 -o addr")); print("PING", ip and g.sh(f"ping -c2 -W2 {ip.group(1)} | tail -2"))
    import_songs(d, False); print(play_downloads(d))
    step("start jam", lambda: (d.tap("Jam.*"), d.tap("Start a jam", wait=5))); d.shot("host")
    step("f26 nearby", lambda: (g.tap("Listen Together"), time.sleep(2), g.show("lt"), g.tap(".*jam.*"), time.sleep(12))); g.shot("nearby")
    def ask():
        known = "Jam|Start a jam|Scan code|Close|Or paste a jam link|One device.*|Jams on this.*|System.*|Join.*"
        c = [n for n in g.nodes() if n["t"] and not re.fullmatch(known, n["t"], re.I)]; print([n["t"] for n in c][:12])
        h = [n for n in c if re.search("sdk|emu|android|phone", n["t"], re.I)]
        if h: b = h[0]["b"]; g.at((b[0]+b[2])/2, (b[1]+b[3])/2)
    step("ask", ask); time.sleep(6); g.shot("asked"); d.shot("request")
    step("accept", lambda: d.tap("Accept")); time.sleep(8); d.shot("accepted"); g.shot("joined")
    g.tap("Close", t=4); d.tap("Close", t=4); time.sleep(2); g.player(); g.shot("guest-player")
    step("guest pause", lambda: (g.tap("Pause"), time.sleep(2), d.media())); step("guest play", lambda: (g.tap("Play"), time.sleep(2), d.media()))
    step("guest next", lambda: (g.tap("Next"), time.sleep(4), d.media())); g.shot("guest-next")
    step("guest adds", lambda: (g.open(W + IDOL, 6), d.media())); g.shot("guest-added"); d.tap("Queue"); d.shot("host-queue"); d.key("BACK")
    step("leave", lambda: (g.player(), g.tap("Jam.*"), g.shot("guest-jam"), g.tap("Leave.*"), time.sleep(3))); g.shot("left"); g.tap("Close", t=3)
    def link():
        d.player(); d.tap("Jam.*"); d.tap("Copy link", wait=1); L = d.d.clipboard or ""; print("LINK", L[:16]); g.open(L, 5); g.shot("invite"); g.tap("Join.*", last=True); time.sleep(8); g.shot("joined-by-link"); d.shot("host-after-link")
    step("f25 link", link); step("end", lambda: (d.tap("End.*"), time.sleep(5))); g.shot("ended")


a = Dev(tag="a" if job == "jam" else "")
try:
    if job not in ("streams", "appearance", "settings", "onboarding"): make_songs()
    if job == "jam":
        b = Dev("emulator-5556", "b"); a.setup(apk); b.setup(apk); jam(a, b); b.crashes()
    else:
        a.setup(apk, onboard=job != "onboarding"); globals()[job](a)
finally:
    a.crashes()
