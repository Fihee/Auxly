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
    d.sh(f"am force-stop {P}"); d.start(10); d.tap("Library"); time.sleep(2); c = d.wait("Downloaded, chip"); c and not c["sel"] and d.tap("Downloaded, chip"); time.sleep(3)
    for _ in range(4):
        if d.wait(re.escape(title), 8): break
        d.tap("Downloaded, chip")
    d.show("downloads"); d.tap(title, wait=4); m = d.wait_play(30); d.player(); return m


def fixes(d):
    import_songs(d, False); print(play_downloads(d)); d.shot("light-player"); record(6, "sound")
    step("seek from left edge", lambda: (d.drag("Playback position", .005, .6, 300), d.has("Queue"), d.media()))
    step("volume from right edge", lambda: (d.drag("Volume", .99, .3, 300), d.has("Queue"), d.find("Volume")))
    step("back gesture elsewhere still closes", lambda: (d.swipe(.002, .4, .6, .4, 300), d.has("Queue"))); d.player(); d.key("MEDIA_PLAY")
    step("lyrics", lambda: d.tap("Lyrics")); time.sleep(5); d.shot("light-lyrics"); step("karaoke", lambda: d.tap("Karaoke")); time.sleep(8); d.shot("light-karaoke"); d.tap("Karaoke"); d.tap("Lyrics")
    step("queue", lambda: d.tap("Queue")); d.shot("light-queue"); d.key("BACK"); d.player()
    d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(5); d.shot("light-sideways"); d.sh("settings put system user_rotation 0"); time.sleep(5); d.player()
    def timer():
        d.tap("Queue"); d.tap("Sleep timer.*"); d.tap("End of song"); d.shot("timer-chosen"); d.tap("Start"); time.sleep(2); d.shot("timer-running"); d.key("BACK"); d.player(); d.key("MEDIA_PLAY"); d.seek(.93); r = []
        for _ in range(10): r.append(d.media()); time.sleep(4)
        return [(x["state"], x["song"], x["pos"], x.get("now")) for x in r]
    step("f34 stops at the end of the song", timer)
    d.sh("cmd uimode night yes"); time.sleep(4); d.player(); d.shot("dark-player")


def bar(d, y1, y2):
    b = d.find("Vocal level.*")["b"]; x = (b[0] + b[2]) // 2; h = b[3] - b[1]; d.sh(f"input swipe {x} {b[1]+int(h*y1)} {x} {b[1]+int(h*y2)} 800"); time.sleep(1.5)


def voice(d):
    import_songs(d, False); print(play_downloads(d)); d.tap("Lyrics"); time.sleep(4)
    part = lambda name: (d.key("MEDIA_PLAY"), d.seek(.4), record(12, name))
    step("plain", lambda: part("plain")); step("on", lambda: (d.tap("Karaoke"), time.sleep(15), d.shot("on")))
    step("zero", lambda: part("level-0")); step("full", lambda: (bar(d, .95, .03), d.show("full"), part("level-100"))); step("half", lambda: (bar(d, .05, .5), d.show("half"), part("level-50")))
    step("zero past the end", lambda: (bar(d, .5, 2.5), d.show("zero"), part("level-0-again")))
    step("cpu on", lambda: d.sh("top -b -n 2 -d 8 -m 6 | tail -7"))
    step("start of a song with karaoke on", lambda: (d.seek(.0), record(10, "start-0")))
    step("next song", lambda: (d.tap("Next", wait=0), record(10, "next-start"), d.media())); d.tap("Previous"); d.tap("Previous")
    step("off", lambda: (d.tap("Karaoke"), time.sleep(2), part("off"))); step("cpu off", lambda: d.sh("top -b -n 2 -d 8 -m 6 | tail -7"))


def blend(d):
    import_songs(d, False); settings_page(d, "Player and audio"); d.scroll_to("Crossfade"); d.tap("Crossfade"); d.shot("crossfade")
    for name in ["crossfade", "no-crossfade"]:
        def go():
            play_downloads(d); d.key("MEDIA_PLAY"); d.seek(.93); record(25, name); return d.media()
        step(name, go)
        if name == "crossfade": settings_page(d, "Player and audio"); d.scroll_to("Crossfade"); d.tap("Crossfade"); d.show("off")
    step("volume", lambda: (play_downloads(d), d.sh("cmd media_session volume --stream 3 --set 15"), record(5, "volume-15"), d.sh("cmd media_session volume --stream 3 --set 3"), d.seek(0), record(5, "volume-3")))


def offline(d):
    import_songs(d, False); print(play_downloads(d)); d.tap("Lyrics"); time.sleep(50); d.key("MEDIA_PAUSE"); d.shot("online-lyrics"); d.airplane(True)
    print("NET", d.sh("ping -c1 -W2 8.8.8.8 | tail -2")); step("viewed lyrics offline", lambda: play_downloads(d)); d.tap("Lyrics"); time.sleep(6); d.shot("viewed-offline")
    step("f05 karaoke offline", lambda: d.tap("Karaoke")); time.sleep(8); d.seek(.4); record(10, "offline-karaoke"); d.shot("offline-karaoke")
    step("not viewed lyrics offline", lambda: play_downloads(d, "Shape of You")); d.tap("Lyrics"); time.sleep(6); d.shot("unviewed-offline"); d.airplane(False)
    def download():
        d.sh("pm clear " + P); d.setup(apk); d.open(W + RICK); d.wait_play(60); d.player(); d.tap("More options"); d.scroll_to("Download", 6); d.shot("menu"); d.tap("Download"); time.sleep(70); d.shot("after")
    step("f33 download by menu", download); d.airplane(True)
    step("f33 offline", lambda: play_downloads(d)); d.shot("download-offline"); record(6, "download-offline"); d.tap("Lyrics"); time.sleep(6); d.shot("download-lyrics-offline")
    step("karaoke offline", lambda: d.tap("Karaoke")); time.sleep(10); d.seek(.3); record(12, "download-karaoke-offline"); d.shot("download-karaoke-offline")


def real(d):
    d.open(W + RICK); d.wait_play(90); d.player(); time.sleep(8); d.shot("cover1", ui=False); time.sleep(1); d.shot("cover2", ui=False); time.sleep(1); d.shot("cover3")
    step("lyrics", lambda: d.tap("Lyrics")); time.sleep(5); part = lambda name: (d.key("MEDIA_PLAY"), d.seek(.215), record(14, name))
    step("plain", lambda: part("rick-plain")); step("on", lambda: (d.tap("Karaoke"), time.sleep(20))); step("zero", lambda: part("rick-0")); d.shot("rick-karaoke"); step("full", lambda: (bar(d, .95, .03), part("rick-100")))
    settings_page(d, "Appearance"); d.show("appearance"); n = d.scroll_to(".*(canvas|animated|moving).*", 8); d.shot("canvas-setting")


def misc(d):
    step("f32 playlist", lambda: (d.tap("Library"), time.sleep(2), d.tap("New playlist"), d.tap("Create playlist"), d.shot("new-playlist"), d.tap("Playlist name"), d.sh("input text Mytest"), time.sleep(1), d.show("typed"), d.tap("Create playlist", last=True), time.sleep(3))); d.shot("playlist-made")
    def add():
        d.open(W + RICK); d.wait_play(60); d.player(); d.tap("More options"); d.scroll_to("Add to playlist.*", 6); d.tap("Add to playlist.*"); d.shot("choose-playlist"); d.tap("Mytest"); d.tap("Add"); time.sleep(3); d.shot("added"); d.sh(f"am force-stop {P}"); d.start(10); d.tap("Library"); d.tap("Mytest"); time.sleep(3); d.shot("playlist")
    step("f32 add", add)
    step("f38 backup", lambda: (settings_page(d, "Backup & import"), d.tap("Back up"), time.sleep(4), d.tap("Back up", last=True), time.sleep(4))); d.shot("backup-file"); step("save", lambda: d.tap("SAVE")); time.sleep(6); d.shot("backup-done"); print(d.sh("ls -l /sdcard/Download /sdcard/Documents"))
    def restore():
        d.sh(f"pm clear {P}"); d.setup(apk); settings_page(d, "Backup & import"); d.scroll_to("Restore"); d.tap("Restore"); time.sleep(4); d.shot("restore-pick"); d.tap(".*(backup|auxly|metrolist).*", last=True); time.sleep(5); d.shot("restore-ask"); d.tap("Restore|Continue|OK", last=True, t=4); time.sleep(15); d.shot("restored", ui=False); d.start(10); d.tap("Library"); time.sleep(3); d.shot("library-after-restore")
    step("f38 restore", restore)
    def romanize():
        make_songs(); import_songs(d, False); settings_page(d, "Lyrics", "Romanization"); d.tap("Show romanization"); d.show("romanization"); print(play_downloads(d, "アイドル")); d.key("MEDIA_PLAY"); d.tap("Lyrics"); time.sleep(12)
    step("f23 romanization", romanize); d.shot("romanized")


def tablet(d):
    import_songs(d, False); print(play_downloads(d)); d.shot("tablet-player"); step("seek from left edge", lambda: (d.drag("Playback position", .005, .6, 300), d.has("Queue"), d.media()))
    step("queue", lambda: d.tap("Queue")); time.sleep(2); d.shot("tablet-queue"); d.key("BACK"); d.player(); step("lyrics", lambda: d.tap("Lyrics")); time.sleep(5); step("karaoke", lambda: d.tap("Karaoke")); time.sleep(3); d.shot("tablet-karaoke"); record(8, "tablet-karaoke")
    r = d.sh("settings get system user_rotation"); d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation " + ("1" if r == "0" else "0")); time.sleep(6)
    d.shot("turned"); step("lyrics", lambda: d.tap("Lyrics")); time.sleep(3); d.shot("turned2")


def log(d, pat, n=60):
    print(d.sh(f"logcat -d | grep -E '{pat}' | tail -{n} | cut -c1-700"))


def edges(d):
    import_songs(d, False); print(play_downloads(d)); d.shot("player")
    look = lambda: (print("NAV", d.sh("settings get secure navigation_mode; wm size; wm density")), print("WM", d.sh("dumpsys window displays | grep -i -E 'exclusion' | cut -c1-600")), print("WIN", d.sh("dumpsys window windows | grep -i -E 'exclusion|mCurrentFocus' | cut -c1-600")), print("SYSUI", d.sh("dumpsys activity service com.android.systemui/.SystemUIService | grep -i -E 'exclu|mEdgeWidth|mLeftInset|InTouchRegion|mSystemGesture' | head -20 | cut -c1-600")))
    step("before", look)
    for label, a, b, ms in [("Playback position", .03, .6, 400), ("Playback position", .005, .6, 300), ("Playback position", .005, .6, 1200), ("Volume", .97, .3, 400), ("Volume", .995, .3, 1200)]:
        step(f"{label} {a} {ms}", lambda: (d.player(), d.key("MEDIA_PLAY"), d.find(label)["b"], d.media()["pos"], d.drag(label, a, b, ms), d.has("Queue"), d.media(), d.find("Volume")))
    step("after", look); step("back edge above the bars", lambda: (d.player(), d.swipe(.002, .4, .6, .4, 300), d.has("Queue")))


def watch(d, n=9):
    r = []
    for _ in range(n): m = d.media(); r.append((m["state"], (m["song"] or "")[:12], m["pos"], m.get("now"))); time.sleep(2.5)
    return r


def endings(d):
    """A song that ends on its own, without crossfade and without a timer."""
    import_songs(d, False); print(play_downloads(d)); d.sh("logcat -c"); d.seek(.9)
    step("ends", lambda: (watch(d), d.shot("after-end"), record(5, "after-end"))); log(d, "EVT"); d.sh("logcat -c")
    step("second", lambda: (play_downloads(d, "Shape of You"), d.seek(.85), watch(d), d.shot("after-second"))); log(d, "EVT"); d.sh("logcat -c")
    step("ends with the screen off", lambda: (play_downloads(d), d.seek(.9), d.key("SLEEP"), watch(d), d.key("WAKEUP"))); log(d, "EVT")


def timer(d):
    import_songs(d, False)
    def one(name, before, seek):
        play_downloads(d); d.sh("logcat -c"); time.sleep(before); print("ARM AT", d.media()); d.tap("Queue"); d.tap("Sleep timer.*"); d.tap("End of song"); d.tap("Start"); time.sleep(2); d.key("BACK"); d.player()
        if name == "play key": d.key("MEDIA_PLAY")
        if seek: d.seek(seek)
        r = watch(d, 11); d.shot("after"); record(5, "after-timer"); log(d, "EVT", 90); return r
    step("late", lambda: one("late", 55, .88)); step("play key", lambda: one("play key", 55, .88)); step("no seek", lambda: one("no seek", 85, None))


def arm(d, key=True):
    d.player(); d.tap("Queue"); d.tap("Sleep timer.*"); d.tap("End of song"); d.tap("Start"); time.sleep(2); d.key("BACK"); d.player()
    if key: d.key("MEDIA_PLAY")


def ending(d, name, timed, seek=.92):
    print("BEFORE", d.media()); d.sh("logcat -c")
    if timed: arm(d)
    d.seek(seek); r = watch(d, 11); d.shot(name); record(5, name); log(d, "EVT", 90); return r


def repro(d):
    """The steps after which the song got stuck at its end."""
    import_songs(d, False); print(play_downloads(d)); d.tap("Lyrics"); time.sleep(5); d.tap("Karaoke"); time.sleep(8); d.tap("Karaoke"); d.tap("Lyrics"); d.tap("Queue"); d.key("BACK"); d.player()
    d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(5); d.sh("settings put system user_rotation 0"); time.sleep(5)
    step("same steps", lambda: ending(d, "repro", True, .93))


def kend(d):
    import_songs(d, False); print(play_downloads(d)); d.tap("Lyrics"); time.sleep(3); d.tap("Karaoke"); time.sleep(20)
    step("karaoke on, song ends", lambda: ending(d, "k-on", False)); play_downloads(d); d.has("Karaoke") or d.tap("Lyrics"); time.sleep(3); d.tap("Karaoke"); time.sleep(4); d.show("off")
    step("karaoke turned off, song ends", lambda: ending(d, "k-off", False))


def playkey(d):
    import_songs(d, False); print(play_downloads(d)); time.sleep(25); step("timer and play key", lambda: ending(d, "playkey", True))
    d.sh(f"pm clear {P}"); d.setup(apk); import_songs(d, False); print(play_downloads(d)); time.sleep(15)
    d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(5); d.sh("settings put system user_rotation 0"); time.sleep(5)
    step("timer after turning", lambda: ending(d, "turned", True))


def hunt(d, kind=0):
    """Repeats a song's end, with and without the timer, until one gets stuck."""
    for k in range(4):
        d.sh(f"pm clear {P}"); d.setup(apk); import_songs(d, False); print(play_downloads(d)); d.sh("logcat -c")
        timed = k % 2 == 0
        if kind % 2 == 0:
            d.swipe(.002, .4, .6, .4, 300); d.player(); d.key("MEDIA_PLAY"); d.tap("Lyrics"); time.sleep(4); d.tap("Karaoke"); time.sleep(6); d.tap("Karaoke"); d.tap("Lyrics"); d.tap("Queue"); d.key("BACK"); d.player()
            d.sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(5); d.sh("settings put system user_rotation 0"); time.sleep(5); d.player()
        else: time.sleep(20 + 15 * k)
        if timed:
            d.tap("Queue"); d.tap("Sleep timer.*"); d.tap("End of song"); d.tap("Start"); time.sleep(2); n = d.find(".*(timer|stop|end of|current song).*"); print("TIMER", n and n["c"]); d.key("BACK"); d.player()
        d.key("MEDIA_PLAY"); d.seek(.93); r = watch(d, 9); last = r[-1]; n = d.find("Playback position")
        stuck = last[0] == "PLAYING" and last[1].startswith("Never") if last[1] else True
        print("ROUND", k, "timed" if timed else "plain", "STUCK" if stuck else "fine", last, r[3:6])
        if stuck: d.shot(f"stuck{k}"); record(5, f"stuck{k}"); log(d, "EVT", 200); log(d, "FATAL|AndroidRuntime|ExoPlayerImpl", 20)


def hunt1(d): hunt(d, 1)
def hunt2(d): hunt(d, 2)
def hunt3(d): hunt(d, 4)


def again(d, direct=False):
    """After the sleep timer stopped a song, the same song is played to its end once more."""
    import_songs(d, False); print(play_downloads(d)); time.sleep(20); d.sh("logcat -c")
    d.tap("Queue"); d.tap("Sleep timer.*"); d.tap("End of song"); d.tap("Start"); time.sleep(2); d.key("BACK"); d.player()
    d.tap("More options"); d.scroll_to("Sleep timer.*", 6); d.shot("menu-timer"); d.key("BACK"); d.player(); d.seek(.93); step("first end", lambda: watch(d, 7))
    def second():
        if not direct: d.seek(.9)
        d.key("MEDIA_PLAY"); r = watch(d, 14); d.shot("second-end"); record(6, "second-end"); return r
    step("second end", second); log(d, "EVT", 200)


def again2(d):
    """Twice stopped by the timer, then the song ends on its own."""
    import_songs(d, False); print(play_downloads(d)); time.sleep(15); d.sh("logcat -c")
    for k in range(2): arm(d); step(f"timer {k}", lambda: (d.seek(.92), watch(d, 7), d.shot(f"stop{k}")))
    step("plays on", lambda: (d.seek(.9), d.key("MEDIA_PLAY"), watch(d, 12), d.shot("next"), record(5, "next")))
    step("back to it, last song", lambda: (play_downloads(d, "アイドル"), d.seek(.8), watch(d, 8), d.seek(.7), d.key("MEDIA_PLAY"), watch(d, 9), d.shot("last")))


def mic(d, g):
    """Pairs two phones as speaker and microphone."""
    import_songs(d, False); print(play_downloads(d)); d.key("MEDIA_PLAY")
    def window(x): settings_page(x, "Player and audio"); x.scroll_to("Use a phone as the microphone|Phone mic", 14); x.tap("Use a phone as the microphone|Phone mic", last=True); x.shot("mic-window")
    step("speaker", lambda: (window(d), d.tap("Play on this device"), time.sleep(4))); d.shot("speaker-code")
    def pair():
        d.tap("Copy link", wait=1); L = d.d.clipboard or ""; print("LINK", L[:18]); g.sh(f"pm grant {P} android.permission.RECORD_AUDIO"); g.open(L, 5); g.shot("mic-invite"); g.tap("Use this phone as the microphone"); time.sleep(5); g.shot("mic-connecting"); time.sleep(10)
    step("pair", pair); g.shot("mic-connected"); d.shot("speaker-connected"); log(d, "[Vv]oice_?[Ss]tream|PhoneMic|UnsatisfiedLink", 20); log(g, "[Vv]oice_?[Ss]tream|PhoneMic|UnsatisfiedLink", 20)
    step("mute", lambda: g.tap("Mute", t=3)); step("stop", lambda: g.tap("Stop microphone", t=3)); time.sleep(3); d.shot("speaker-after"); g.shot("mic-after")


def switch(d):
    """Karaoke turned on and off several times while one song keeps playing."""
    d.open(W + RICK); d.wait_play(90); d.player(); d.tap("Lyrics"); time.sleep(5); d.key("MEDIA_PLAY"); d.seek(.2)
    for k in range(3):
        step(f"on {k}", lambda: (d.tap("Karaoke"), time.sleep(8), record(6, f"on{k}"), d.media())); d.shot(f"on{k}")
        step(f"off {k}", lambda: (d.tap("Karaoke"), time.sleep(2), record(6, f"off{k}"), d.media()))
    step("quick", lambda: ([d.tap("Karaoke", wait=.3) for _ in range(5)], time.sleep(9), record(6, "quick-on"), d.media())); d.shot("quick")


def romaji(d):
    import_songs(d, False); print(play_downloads(d, "アイドル")); d.tap("Lyrics"); time.sleep(12); d.shot("before"); d.key("MEDIA_PAUSE")
    d.key("HOME"); d.start(3); d.key("BACK"); d.key("BACK"); d.start(3); d.tap("Profile"); d.tap("Settings"); d.scroll_to("Lyrics"); d.tap("Lyrics"); d.scroll_to("Romanization"); d.tap("Romanization", last=True); d.tap("Show romanization"); d.shot("switched")
    for _ in range(3): d.key("BACK")
    d.show("home"); d.player(); d.shot("player"); (d.has("Karaoke") or d.tap("Lyrics")); time.sleep(6); d.shot("same-song"); d.key("MEDIA_PLAY"); time.sleep(5); d.shot("same-song-playing")


def onboarding(d):
    for i in range(10):
        d.shot(f"onboard{i}")
        if not d.tap("Begin setup|Yes|Continue.*|Next|Get started|Start listening|Skip.*|Done|Finish.*|Not now|Allow|While using the app|Maybe later|I agree|Agree.*|Accept.*", t=5, last=True): break
        time.sleep(2)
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


def together(d, g):
    """f35: a Listen Together room over the internet, with made-up names."""
    make_songs(); import_songs(d, False); print(play_downloads(d)); d.sh(f"am force-stop {P}"); d.start(10)
    step("host", lambda: (d.tap("Listen Together"), d.tap("Create a room"), time.sleep(8))); d.shot("room")
    code = next((m[0] for n in d.nodes() for m in [re.findall(r"^[A-Z0-9]{5,10}$", n["t"].replace(" ", "").replace("-", ""))] if m), None); print("CODE", code)
    def join():
        g.tap("Listen Together"); g.tap("Join"); time.sleep(1); g.show("join"); g.d(className="android.widget.EditText").set_text(code or ""); time.sleep(1); g.show("code"); g.tap("Join.*", last=True); time.sleep(8)
    step("join", join); g.shot("join-sent"); d.shot("join-request"); step("approve", lambda: d.tap("Approve|Accept|Allow", last=True)); time.sleep(5); g.shot("joined-room"); d.shot("room-with-guest")
    d.key("BACK"); d.key("BACK"); d.open(W + RICK); print(d.wait_play(60)); time.sleep(10); print("HOST", d.media(), "GUEST", g.media()); g.shot("guest-hears"); log(g, "EVT|ROOM", 80); print("HOSTLOG"); log(d, "ROOM", 50); d.key("MEDIA_PAUSE"); time.sleep(4); print("PAUSED", d.media(), g.media()); d.key("MEDIA_PLAY"); time.sleep(6); print("PLAY", d.media(), g.media())
    def again():
        for x in (g, d): x.sh(f"pm clear {P}"); x.setup(apk)
        d.sh("logcat -c"); d.open(W + RICK); d.wait_play(60); d.key("MEDIA_PAUSE"); d.tap("Listen Together"); d.tap("Create a room"); time.sleep(8); d.show("room2")
        code = next((m[0] for n in d.nodes() for m in [re.findall(r"^[A-Z0-9]{5,10}$", n["t"].replace(" ", "").replace("-", ""))] if m), ""); print("CODE", code)
        g.tap("Listen Together"); g.tap("Join"); time.sleep(1); g.d(className="android.widget.EditText").set_text(code); time.sleep(1); g.tap("Join room", last=True); time.sleep(6); d.tap("Approve|Accept|Allow", last=True); time.sleep(6)
        d.key("MEDIA_PLAY"); time.sleep(12); g.shot("guest2"); print("SECOND", d.media(), g.media()); log(g, "ROOM", 40); log(g, "EVT", 15)
    step("second room", again)


def sideload(d):
    """The new app installed over the one Jamiero has, then checked offline with what the old one saved."""
    import_songs(d, False); print(play_downloads(d))
    files = lambda: d.sh(f"ls /data/data/{P}/databases /data/data/{P}/shared_prefs | head -40; find /data/data/{P}/files /storage/emulated/0/Android/data/{P} -type f | wc -l")
    subprocess.run(["adb", "root"]); time.sleep(6); subprocess.run(["adb", "wait-for-device"]); print("BEFORE", files()); d.sh("logcat -c")
    print("UPDATE", subprocess.run(["adb", "install", "-r", new], capture_output=True, text=True))
    print("VERSION", d.sh(f"dumpsys package {P} | grep -E 'versionName|versionCode|pkgFlags|firstInstall|lastUpdate'")); print("AFTER", files())
    step("play what the old app saved", lambda: play_downloads(d)); d.shot("player"); d.tap("Lyrics"); time.sleep(6); d.tap("Karaoke"); time.sleep(12); record(6, "karaoke"); d.shot("karaoke"); d.tap("Karaoke"); d.tap("Queue"); d.shot("queue"); d.key("BACK")
    step("online song", lambda: (d.open(W + RICK), d.wait_play(60))); d.player(); d.tap("Jam.*"); d.tap("Start a jam", wait=5); d.shot("jam"); d.tap("Close", t=3)
    settings_page(d, "Updates"); time.sleep(5); d.shot("updates")
    d.sh(f"am force-stop {P}"); d.start(10); d.tap("Search"); d.shot("search"); d.tap("Library"); d.shot("library")
    step("start time", lambda: [d.sh(f"am force-stop {P}; sleep 2; am start -W -n $(cmd package resolve-activity --brief {P} | tail -1) | grep TotalTime") for _ in range(4)])


def inapp(d):
    """The old app finds the published release and installs it from its own Updates screen."""
    import_songs(d, False); d.sh(f"appops set {P} REQUEST_INSTALL_PACKAGES allow"); settings_page(d, "Updates"); time.sleep(6); d.shot("found")
    d.tap("Update|Install.*|Download.*", last=True); time.sleep(3); d.shot("downloading")
    for i in range(20):
        if d.has("Update") and not d.has("Updates"): break
        time.sleep(3)
    d.shot("prompt"); d.tap("Update|Install", last=True); time.sleep(25); d.shot("installed")
    print("VERSION", d.sh(f"dumpsys package {P} | grep -E 'versionName|versionCode'")); step("old songs", lambda: play_downloads(d)); d.shot("player")


new = os.path.join(os.path.dirname(apk), "new.apk")
a = Dev(tag="a" if job in ("jam", "together", "mic") else "")
try:
    if job not in ("onboarding", "misc", "together"): make_songs()
    if job in ("jam", "together", "mic"):
        b = Dev("emulator-5556", "b"); a.setup(apk); b.setup(apk); globals()[job](a, b); b.crashes()
    else:
        a.setup(apk, onboard=job != "onboarding"); globals()[job](a)
finally:
    a.crashes()
