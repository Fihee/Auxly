"""Goes through the desktop part of the feature checklist in the packaged app."""
import re
import subprocess
import sys
import time
from pathlib import Path

import seed
from harness import *

PART = sys.argv[1]
work, driver = Path(sys.argv[2]).resolve(), Path(sys.argv[3]).resolve()
command = sys.argv[4:]
SONGS = seed.prepare(work)
FIRST, SECOND, KOREAN = SONGS[0], SONGS[1], SONGS[2]
seed.install(SONGS, work / "profile-main")
app = App("main", command, work, driver, 7801)
print("ready", app.wait_ready())
time.sleep(18)
MINI = "Miniplayer"


def main_window(a=None):
    return next(k for k in (a or app).windows() if k != MINI)


def size(w, h, x=0, y=0, a=None, title=None):
    (a or app).call("resize", title or main_window(a), x, y, w, h)
    time.sleep(1.5)


def search(query, a=None):
    a = a or app
    a.key("CONTROL+K", 1.2)
    a.key("CONTROL+A", 0.3)
    a.call("paste", query)
    time.sleep(1)
    a.key("ENTER", 7)


def playing(a=None):
    return any(n.name.startswith("Pause") or n.desc.startswith("Pause") for n in (a or app).nodes())


def wait_playing(seconds=45):
    started = time.time()
    while time.time() - started < seconds:
        if playing():
            return round(time.time() - started, 1)
        time.sleep(0.5)
    raise AssertionError(f"still not playing after {seconds} seconds")


def position(a=None):
    return (a or app).find("Playback position", exact=False)


def sound(seconds=3):
    d = describe(*record(seconds))
    print("    sound", d)
    return d


def play_download(row, a=None):
    """Plays one row of the downloaded songs; the player in front is closed first."""
    a = a or app
    for _ in range(3):
        if not a.find("Equalizer", pick=lambda n: n.y > 780):
            break
        a.key("T", 2)
    a.click("Library")
    time.sleep(2)
    a.click("Downloaded", exact=False, pick=lambda n: n.y > 100 and n.x < 470)
    time.sleep(2)
    shot(f"downloads-{row}", width=700)
    rows = {n.y: n for n in a.nodes() if n.name == "Downloaded" and n.w > 400}
    rows = [rows[y] for y in sorted(rows)]
    print(rows)
    a.call("click", *rows[row].center)
    time.sleep(4)


size(1600, 900)


@step("f39 play a downloaded song from the library")
def _():
    app.click("Library")
    time.sleep(3)
    shot("library")
    app.dump(limit=70) if PART == "player" else None
    app.click("Downloaded", exact=False, pick=lambda n: n.y > 100)
    time.sleep(3)
    shot("downloads")
    app.dump(limit=70) if PART == "player" else None
    app.click("Downloaded", role="label", pick=lambda n: n.w > 400, last=True)
    t = wait_playing(20)
    time.sleep(4)
    shot("bar")
    app.dump(limit=90) if PART == "player" else None
    d = sound()
    check(d["db"] > -60, f"the app says it plays, but no sound came out: {d}")
    return f"started after {t} s, sound {d['db']} dB"


if PART == "player":
    @step("f39 pause and resume")
    def _():
        app.key("SPACE", 1.5)
        quiet = sound(2)
        app.key("SPACE", 2)
        loud = sound(2)
        check(quiet["silent"] > 0.95 and loud["db"] > -60, f"paused {quiet['db']} dB, playing {loud['db']} dB")
        return f"paused {quiet['db']} dB, playing {loud['db']} dB"

    @step("f43 full player opens")
    def _():
        app.key("T", 4)
        shot("player-wide")
        app.dump(None, 200)
        check(app.find("Equalizer"), "the Lens buttons are not there")

    @step("f39 volume bar")
    def _():
        n = app.find("Volume", exact=False, role="slider") or app.find("Volume", exact=False)
        check(n, "no volume bar")
        full = sound(3)
        app.call("click", n.x + int(n.w * 0.25), n.center[1])
        time.sleep(1)
        low = sound(3)
        shot("volume-low")
        n2 = app.find("Volume", exact=False)
        app.call("drag", n.x + int(n.w * 0.25), n.center[1], n.x + n.w - 2, n.center[1])
        time.sleep(1)
        back = sound(3)
        check(low["db"] < full["db"] - 5 and back["db"] > low["db"] + 5, f"{full['db']} -> {low['db']} -> {back['db']} dB")
        return f"{full['db']} dB, 25% {low['db']} dB, 100% {back['db']} dB ({n2})"

    @step("f39 drag the song position")
    def _():
        n = position()
        check(n, "no seek bar")
        app.call("drag", n.x + int(n.w * 0.1), n.center[1], n.x + int(n.w * 0.6), n.center[1])
        time.sleep(3)
        after = position()
        d = sound(2)
        shot("seek")
        check(d["db"] > -60, f"silent after seeking {d}")
        return f"{n.value} {n.desc} -> {after.value} {after.desc}, sound {d['db']} dB"

    @step("f16 shuffle and repeat buttons")
    def _():
        here = dict(exact=False, pick=lambda n: n.y > 500 and n.x < 1200 and n.w == 48)
        app.click("Shuffle", **here)
        on = app.find("Shuffle", **here)
        app.click("Repeat", **here)
        again = app.find("Repeat", **here)
        print(on, again)
        shot("shuffle-repeat", width=900)
        app.click("Shuffle", **here)
        off = app.find("Shuffle", **here)
        check("selected" in on.states and "selected" not in off.states, f"{on} {off}")
        check("selected" in again.states, str(again))

    @step("f39 next and previous song")
    def _():
        app.click("Next")
        time.sleep(9)
        wait_playing()
        d = sound(3)
        shot("next")
        names = [n.name for n in app.nodes() if n.y > 350][:14]
        app.click("Previous")
        time.sleep(7)
        shot("previous", width=800)
        check(d["db"] > -60, f"silent after next {d}")
        return f"next plays at {d['db']} dB; {names}"

    @step("queue opens in the player")
    def _():
        app.click("Queue")
        time.sleep(2)
        shot("queue")
        app.dump(None, 120)
        app.click("Queue")

    @step("f15 equalizer changes the sound")
    def _():
        def bands():
            import numpy as np
            app.key("3", 2.5)
            data, rate = record(8)
            power = np.abs(np.fft.rfft(data[:, 0])) ** 2
            f = np.fft.rfftfreq(len(data), 1 / rate)
            return [round(10 * float(np.log10(power[(f >= a) & (f < b)].sum() + 1e-9)), 1) for a, b in ((40, 150), (500, 2000), (6000, 14000))]

        plain = bands()
        app.click("Equalizer", pick=lambda n: n.y > 780)
        time.sleep(2)
        shot("equalizer", width=700)
        app.click("MetroEQ")
        time.sleep(3)
        app.click("Equalizer", role="check box", pick=lambda n: n.y < 300)
        app.click("Bass boost")
        time.sleep(2)
        shot("eq-bass")
        bass = bands()
        app.click("Treble boost")
        time.sleep(2)
        treble = bands()
        app.click("Flat")
        app.click("Equalizer", role="check box", pick=lambda n: n.y < 300)
        app.key("ESCAPE", 1)
        app.key("ESCAPE", 1)
        if not app.find("Equalizer", pick=lambda n: n.y > 780):
            app.key("T", 2)
        rel = lambda x: (round(x[0] - x[1], 1), round(x[2] - x[1], 1))
        print("    [low, middle, high]", plain, bass, treble)
        check(rel(bass)[0] > rel(plain)[0] + 2 and rel(treble)[1] > rel(plain)[1] + 2, f"low/high against the middle: {rel(plain)} {rel(bass)} {rel(treble)}")
        return f"low/high against the middle: plain {rel(plain)}, bass {rel(bass)}, treble {rel(treble)}"

    @step("f34 song menu and sleep timer")
    def _():
        app.click("More options", pick=lambda n: n.x < 1100 and n.y > 450)
        time.sleep(1)
        shot("menu")
        app.dump(None, 120)
        app.call("click", 900, 679)  # the rows of this menu have no names for screen readers
        time.sleep(1.5)
        shot("sleep")
        app.dump(None, 300)
        app.click("End of song")
        shot("sleep-set", width=800)
        app.click("Start")
        time.sleep(1)
        app.click("More options", pick=lambda n: n.x < 1100 and n.y > 450)
        time.sleep(1)
        shot("sleep-running")
        app.key("ESCAPE", 1)
        loud = sound(2)
        n = position()
        app.call("drag", n.x + int(n.w * 0.5), n.center[1], n.x + int(n.w * 0.97), n.center[1])
        time.sleep(14)
        quiet = sound(3)
        shot("sleep-over", width=800)
        app.key("SPACE", 3)
        again = sound(2)
        check(loud["db"] > -60 and quiet["silent"] > 0.95, f"{loud} -> {quiet}")
        return f"stops at the end of the song: {loud['db']} dB, then {quiet['db']} dB, and plays again at {again['db']} dB"

    app.key("ESCAPE", 1)
    shot("after-sleep", width=700)
    if PART == "player" and app.find("Queue", role="label"):
        app.key("Q", 1)
    for w, h in ((1900, 1030), (1100, 700), (800, 900), (640, 600)):
        @step(f"f43 player at {w}x{h}")
        def _(w=w, h=h):
            size(w, h)
            if not app.find("Equalizer"):
                app.key("T", 2)
            shot(f"size-{w}x{h}", (0, 0, w, h), 760)
            return str(app.windows()[main_window()])
    size(1600, 900)
    app.key("ESCAPE", 2)
    shot("after-close", width=800)

if PART == "lyrics":
    FRONT = lambda n: n.x < 1480

    def mic():
        """The mic over the lyrics in front, not the one in the closed side panel."""
        n = app.find("Karaoke", pick=lambda n: n.y < 800)
        check(n, "no singer's mic over the lyrics")
        app.call("click", *n.center)
        time.sleep(1)

    @step("f44 lyrics panel in the full player")
    def _():
        app.key("0", 1)
        app.key("T", 3)
        app.click("Lyrics")
        time.sleep(9)
        shot("lyrics")
        app.dump(None, 200)
        check(app.find("Karaoke"), "no singer's mic over the lyrics")

    @step("f44 word by word lyrics")
    def _():
        app.key("3", 4)
        shot("word-1")
        time.sleep(0.6)
        shot("word-2")
        time.sleep(0.6)
        shot("word-3")
        for line in [l for l in app.log_text().splitlines() if "yric" in l][-15:]:
            print("   ", line[:240])

    def at(key, seconds=10):
        app.key(key, 2.5)
        return record(seconds)

    def heard():
        return seed.parts_heard(at("5")[0], FIRST)

    @step("f44 karaoke removes the voice")
    def _():
        before = heard()
        mic()
        time.sleep(1)
        shot("karaoke-on")
        print([n for n in app.nodes() if n.name == "Vocal level"])
        # The bar in front of the lyrics, by its place on the screen at 1600x900.
        x, y0, y1 = 1399, 655, 745
        app.call("drag", x, y0 + 30, x, y1 + 25)
        time.sleep(1)
        shot("bar-%d" % time.time(), (1300, 600, 1500, 820))
        time.sleep(8)
        at("5", 2)
        time.sleep(4)
        removed = heard()
        shot("karaoke-0")
        app.call("drag", x, y1, x, y0 - 10)
        time.sleep(1)
        shot("bar-%d" % time.time(), (1300, 600, 1500, 820))
        full = heard()
        shot("karaoke-100")
        app.call("drag", x, y0 + 4, x, (y0 + y1) // 2)
        time.sleep(1)
        half = heard()
        shot("karaoke-half")
        print("    at half", half)
        app.call("drag", x, (y0 + y1) // 2, x, y1)
        print("    before ", before, "\n    at 0%  ", removed, "\n    at 100%", full)
        for line in [l for l in app.log_text().splitlines() if re.search("araoke|onnx|ocal", l)][-15:]:
            print("   ", line[:300])
        check(full[0] > before[0] - 2, f"the voice does not come back at 100%: {before} -> {full}")
        check(removed[0] < before[0] - 9 and removed[1] > before[1] - 3, f"[voice, music] {before} -> {removed}")
        return f"[voice, music] before {before}, at 0% {removed}, at 100% {full} dB"

    @step("f02 sound keeps going when karaoke turns on")
    def _():
        mic()
        time.sleep(1)
        app.key("4", 2)
        mic()
        d = sound(6)
        check(d["silent"] < 0.05, f"gaps {d}")
        return str(d)

    @step("f08 phone as the karaoke mic")
    def _():
        import numpy as np
        from phone import Phone
        app.click("Phone mic", pick=lambda n: n.x < 1480 and n.y < 900)
        time.sleep(3)
        shot("phone-mic")
        app.dump(None, 400)
        app.click("Copy link")
        time.sleep(1)
        phone = Phone(app.call("clipboard"))
        print("addresses", len(phone.addresses))
        phone.connect()
        time.sleep(2)
        shot("phone-mic-connected")
        named = app.find("Singing from", exact=False, wait=3)
        app.click("Close", last=True, pick=lambda n: n.y > 100)
        time.sleep(1)
        shot("phone-mic-playing")
        with_song = sound(3)
        app.key("SPACE", 2)
        quiet = sound(2)
        phone.tone = True
        time.sleep(1)
        data, rate = record(6)
        phone.tone = False
        time.sleep(1)
        after = sound(2)
        app.key("SPACE", 2)
        x = data[:, 0]
        power = np.abs(np.fft.rfft(x * np.hanning(len(x)))) ** 2
        f = np.fft.rfftfreq(len(x), 1 / rate)
        share = float(power[(f > 950) & (f < 1050)].sum() / power.sum())
        block = rate // 200
        levels = np.sqrt(np.mean(np.square(x[: len(x) // block * block].reshape(-1, block)), axis=1))
        gaps = float(np.mean(levels < np.median(levels) * 0.5))
        phone.leave()
        time.sleep(2)
        shot("phone-mic-left")
        heard = describe(data, rate)
        print("    voice", heard, "share of the tone", round(share, 3), "blocks with gaps", round(gaps, 4))
        check(named, "the window does not name the phone")
        check(quiet["silent"] > 0.95 and heard["db"] > -50 and share > 0.9, f"quiet {quiet['db']}, tone {heard['db']} dB, share {share:.2f}")
        return f"song {with_song['db']} dB, paused {quiet['db']} dB, voice {heard['db']} dB, {share:.0%} clean, gaps {gaps:.2%}, after {after['db']} dB"

    @step("f23 romanization and lyrics of a Korean song")
    def _():
        mic()
        play_download(1)
        app.key("T", 3)
        if not app.find("Karaoke", pick=lambda n: n.y < 800):
            app.key("L", 2)
        time.sleep(10)
        app.key("3", 3)
        shot("korean")
        app.key("CONTROL+COMMA", 2)
        app.click("Search settings", exact=False)
        app.call("paste", "romanization")
        time.sleep(2)
        shot("settings-romanization")
        app.dump(None, 60)
        app.click("Show romanization, Show how", exact=False, pick=lambda n: n.x < 560)
        time.sleep(1.5)
        shot("romanization-page", width=800)
        app.dump(None, 400)
        app.click("Show romanization, Show how", exact=False, last=True, pick=lambda n: n.x > 560 and n.h < 200)
        time.sleep(1)
        shot("romanization-on", width=800)
        app.key("ESCAPE", 1)
        if app.find("Search settings", exact=False) or app.find("Syllable romanization", exact=False):
            app.key("ESCAPE", 1)
        time.sleep(8)
        app.key("3", 3)
        shot("romanized")
        app.key("2", 4)
        shot("romanized-2")
        lines = [n.name for n in app.nodes() if re.search("[\uac00-\ud7a3]", n.name) and n.w > 300]
        print(lines[:20])
        names = [n.name for n in app.nodes() if n.x > 800 and n.w > 100]
        print(names[:40])

    @step("f12 light and dark")
    def _():
        app.key("ESCAPE", 2)
        shot("before-theme", width=700)
        app.key("CONTROL+COMMA", 2)
        if not app.find("Theme mode", exact=False):
            app.click("Appearance", exact=False, last=True)
        for mode in ("Dark", "Light"):
            app.click("Theme mode", exact=False)
            app.click(mode, last=True)
            time.sleep(1.5)
            shot("theme-" + mode)
        app.key("ESCAPE", 1)

    @step("f21 lyrics and music without internet")
    def _():
        global app
        exe = str(Path(command[0]).resolve())
        r = subprocess.run(["powershell", "-NoProfile", "-Command",
                            "Set-NetFirewallProfile -All -Enabled True; New-NetFirewallRule -DisplayName auxly-offline -Direction Outbound "
                            f"-Action Block -Program '{exe}' | Select-Object Enabled, Action"], capture_output=True, text=True)
        print(r.stdout, r.stderr[:600])
        # A fresh start, so nothing can come from memory.
        subprocess.run(["taskkill", "/PID", str(app.process.pid), "/T", "/F"], capture_output=True)
        time.sleep(3)
        app = App("main", command, work, driver, 7803)
        print("ready offline", app.wait_ready())
        time.sleep(12)
        size(1600, 900)
        shot("offline-home", width=800)
        play_download(3)
        d = sound(3)
        app.key("T", 3)
        if not app.find("Karaoke", pick=lambda n: n.y < 800):
            app.key("L", 2)
        time.sleep(4)
        app.key("3", 3)
        shot("offline-lyrics")
        check(d["db"] > -60, f"no sound offline {d}")
        return f"sound {d['db']} dB"

if PART == "jam":
    @step("f44 start a jam from the people button")
    def _():
        app.key("T", 3)
        app.click("Jam")
        time.sleep(1.5)
        shot("jam-menu")
        app.click("Start a jam")
        time.sleep(6)
        shot("jam-host")
        app.dump(None, 60)
        app.click("Copy link")
        time.sleep(1)
        global LINK
        LINK = app.call("clipboard")
        check("jam" in LINK.lower() or "://" in LINK, f"clipboard: {LINK[:40]}")
        return f"link of {len(LINK)} characters"

    guest = App("guest", command, work, driver, 7802)
    print("guest ready", guest.wait_ready())
    time.sleep(18)
    size(900, 760, 980, 60, guest)
    size(960, 900, 0, 0)

    def open_jam():
        guest.click("Together")
        time.sleep(3)
        guest.click("Start or join a jam")
        time.sleep(2)

    @step("f44 f26 second app finds the jam nearby")
    def _():
        open_jam()
        found = guest.find("Ask to join", exact=False, wait=15)
        shot("jam-guest-menu")
        check(found, "the jam was not listed")
        guest.call("click", *found.center)
        time.sleep(5)
        shot("jam-request")
        app.click("Accept")
        time.sleep(6)
        shot("jam-accepted")
        check(guest.find("You control the music", exact=False, wait=10), "the guest did not get in")

    @step("f44 join with the link")
    def _():
        if guest.find("Leave jam"):
            guest.click("Leave jam")
            time.sleep(4)
        field = guest.click("paste a jam link", exact=False)
        guest.call("paste", LINK)
        time.sleep(1)
        guest.click("Join", last=True)
        ok = guest.find("You control the music", exact=False, wait=20)
        shot("jam-joined")
        guest.dump(None, 60)
        check(ok, "the guest did not get in with the link")

    @step("f25 guest pauses, resumes and skips the host's music")
    def _():
        guest.key("ESCAPE", 1)
        if guest.find("You control the music", exact=False):
            guest.key("ESCAPE", 1)
        if app.find("End jam"):
            app.key("ESCAPE", 1)
        shot("jam-both")
        before = sound(2)
        guest.click("Pause", wait=8)
        time.sleep(2)
        paused = sound(2)
        shot("jam-paused")
        guest.click("Play", last=True)
        time.sleep(2.5)
        again = sound(2)
        check(paused["silent"] > 0.95 and again["db"] > -60, f"{before['db']} -> {paused['db']} -> {again['db']}")
        return f"{before['db']} -> {paused['db']} -> {again['db']} dB"

    @step("f25 guest adds a song")
    def _():
        if app.find("End jam"):
            app.click("Close")
        guest.call("click", 1215, 82)
        search("IV of Spades Mundo", guest)
        shot("jam-search")
        guest.click("Play", pick=lambda n: 120 < n.y - 60 < 400)
        time.sleep(6)
        shot("jam-added")
        app.call("click", 300, 12)
        if not app.find("Mundo", exact=False):
            app.click("Queue", role="button")
            time.sleep(2)
        shot("jam-host-queue")
        check(app.find("Mundo", exact=False), "the song is not in the host's queue")

    @step("f25 guest skips the host's music")
    def _():
        if app.find("Queue", role="label"):
            app.key("Q", 1)
        before = main_window()
        guest.click("Next", last=True)
        time.sleep(7)
        shot("jam-skip")
        after = main_window()
        check(before != after, f"still {before}")
        return f"{before} -> {after}"

    print("GUEST LOG")
    print("\n".join(l[:300] for l in guest.log_text().splitlines()[-60:]))

if PART == "mini":
    def mini():
        w = app.windows()
        return w.get(MINI)

    def name():
        return MINI

    @step("f40 mini player opens")
    def _():
        if not app.find("Miniplayer", exact=False):
            app.click("More options", last=True, pick=lambda n: n.y > 780 and n.x > 1200)
            shot("more")
            app.dump(None, 120)
        app.click("Miniplayer", exact=False)
        time.sleep(3)
        print(app.windows())
        shot("mini-open")
        check(mini(), "no second window")
        app.dump(name(), 40)
        m = mini()
        shot("mini-close", (m["x"] - 20, m["y"] - 20, m["x"] + m["w"] + 20, m["y"] + m["h"] + 20))
        return str(m)

    def grip(dx, dy):
        m = mini()
        x, y = m["x"] + m["w"] - 9, m["y"] + m["h"] - 9
        app.call("drag", x, y, x + dx, y + dy)
        time.sleep(1.2)
        n = mini()
        print("   ", m, "->", n)
        return m, n

    @step("f42 resize the mini player")
    def _():
        m = mini()
        size(m["w"], m["h"], 700, 300, title=name())
        a, b = grip(200, 120)
        shot("mini-large", (b["x"] - 10, b["y"] - 10, b["x"] + b["w"] + 10, b["y"] + b["h"] + 10), 700)
        check(b["w"] > a["w"] + 120 and b["h"] > a["h"] + 60, f"{a} -> {b}")
        c, d = grip(-500, -400)
        shot("mini-small", (d["x"] - 10, d["y"] - 10, d["x"] + d["w"] + 10, d["y"] + d["h"] + 10), 500)
        check(d["w"] < c["w"] and d["h"] < c["h"], f"{c} -> {d}")
        grip(190, 60)
        return f"{a['w']}x{a['h']} -> {b['w']}x{b['h']} -> {d['w']}x{d['h']}"

    @step("f41 mini player stays over another window")
    def _():
        p = subprocess.Popen(["notepad.exe"])
        time.sleep(4)
        subprocess.run(["powershell", "-NoProfile", "-Command",
                        "$s=New-Object -ComObject WScript.Shell; $s.AppActivate('Notepad'); Start-Sleep 1; $s.SendKeys('% x')"], timeout=30)
        time.sleep(2)
        shot("mini-over-notepad")
        m = mini()
        return str(m)

    @step("mini player buttons")
    def _():
        app.click("Pause", window=name())
        time.sleep(1)
        quiet = sound(2)
        app.click("Play", window=name())
        time.sleep(2)
        loud = sound(2)
        check(quiet["silent"] > 0.95 and loud["db"] > -60, f"{quiet} {loud}")
        return f"paused {quiet['db']} dB, playing {loud['db']} dB"

    @step("f40 opacity setting fades the mini player")
    def _():
        import numpy as np
        m = mini()
        box = (m["x"] + 2, m["y"] + 2, m["x"] + m["w"] - 2, m["y"] + m["h"] - 2)
        app.call("move", 1850, 900)
        subprocess.run(["taskkill", "/IM", "notepad.exe", "/F"], capture_output=True)
        app.call("click", 20, 700)
        time.sleep(1)
        app.key("CONTROL+COMMA", 2.5)
        shot("settings")
        app.dump(main_window(), 90)
        app.click("Search settings", exact=False)
        app.call("paste", "opacity")
        time.sleep(2)
        shot("settings-search")
        app.dump(main_window(), 60)
        app.click("Opacity", exact=False, window=main_window(), pick=lambda n: n.y > 130)
        time.sleep(1.5)
        shot("settings-mini")
        app.dump(main_window(), 120)
        s = app.find("Opacity", exact=False, role="slider") or app.find("Opacity", exact=False)
        print(s)
        before = np.asarray(ImageGrab.grab(box)).astype(int)
        app.call("drag", s.x + s.w - 12, s.center[1], s.x + 4, s.center[1])
        app.call("move", 1850, 900)
        time.sleep(2)
        after = np.asarray(ImageGrab.grab(box)).astype(int)
        shot("mini-faded")
        diff = float(np.abs(before - after).mean())
        check(diff > 8, f"picture changed only {diff:.1f}")
        return f"picture changed by {diff:.1f}"

    @step("mini player focus mode and close")
    def _():
        m = mini()
        app.call("move", m["x"] + 60, m["y"] + 40)
        time.sleep(1)
        app.click("Enter focus mode", window=name())
        time.sleep(1)
        m = mini()
        app.call("move", m["x"] + 50, m["y"] + 90)
        app.call("move", m["x"] + 60, m["y"] + 100)
        time.sleep(1.5)
        shot("mini-focus")
        app.click("Exit focus mode", window=name())
        time.sleep(1)
        app.click("Close miniplayer", window=name())
        time.sleep(1)
        check(mini() is None, "it stayed open")

print("LOG PROBLEMS")
for l in app.log_text().splitlines():
    if re.search(r"\[(WARN|ERRO|FATA)\]|xception|layback|stream", l) and "SLF4J" not in l:
        print(l[:330])
summary()
app.process.kill()
