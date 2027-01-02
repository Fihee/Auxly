"""Temporary: drives the app on a virtual Android device and prints what is on screen."""
import base64, io, os, re, subprocess, sys, time, traceback
import xml.etree.ElementTree as ET
import uiautomator2 as u2
from PIL import Image

P = "io.github.fihee.auxly.debug"


class Dev:
    def __init__(self, serial="emulator-5554", tag=""):
        self.s, self.tag, self.n = serial, tag, 0
        self.d = u2.connect(serial)
        self.w, self.h = self.d.window_size()

    def sh(self, cmd, t=60):
        try:
            return subprocess.run(["adb", "-s", self.s, "shell", cmd], capture_output=True, text=True, timeout=t).stdout.strip()
        except subprocess.TimeoutExpired:
            return "TIMEOUT"

    def nodes(self):
        for _ in range(3):
            try:
                root = ET.fromstring(self.d.dump_hierarchy(compressed=False))
                break
            except Exception as e:
                err = e; time.sleep(1)
        else:
            print("DUMP FAILED", err); return []
        out = []
        for e in root.iter("node"):
            a = e.attrib
            b = list(map(int, re.findall(r"-?\d+", a.get("bounds", "[0,0][0,0]"))))
            if a.get("package") == "com.android.systemui" and b[1] < 80: continue
            if a.get('resource-id', '').startswith('com.google.android.inputmethod'): continue
            out.append(dict(t=a.get("text", ""), c=a.get("content-desc", ""), b=b, cls=a.get("class", "").split(".")[-1],
                            sel=a.get("selected") == "true", chk=a.get("checked") == "true", en=a.get("enabled") == "true",
                            click=a.get("clickable") == "true", chkable=a.get("checkable") == "true", sc=a.get("scrollable") == "true"))
        return out

    def show(self, name, maxn=70):
        ns = [n for n in self.nodes() if n["t"] or n["c"] or n["chkable"]]
        s = []
        for n in ns[:maxn]:
            x = (n["t"] or "") + (("{" + n["c"] + "}") if n["c"] else "")
            s.append(f"{x[:60]}@{n['b'][0]},{n['b'][1]}-{n['b'][2]},{n['b'][3]}" + ("*" if n["sel"] or n["chk"] else "") + ("" if n["en"] else "!off"))
        print(f"UI {self.tag}{name}: " + " | ".join(s).replace("\n", "/"), flush=True)

    def shot(self, name, ui=True):
        self.n += 1
        name = f"{self.tag}{self.n:02d}-{name}"
        try:
            raw = subprocess.run(["adb", "-s", self.s, "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout
            im = Image.open(io.BytesIO(raw)).convert("RGB")
            k = 900 / max(im.size)
            im = im.resize((round(im.width * k), round(im.height * k)))
            b = io.BytesIO(); im.save(b, "JPEG", quality=72)
            print("PIC", name, base64.b64encode(b.getvalue()).decode(), flush=True)
        except Exception as e:
            print("NOPIC", name, e)
        if ui: self.show(name)

    def find(self, pat, cls=None, last=False):
        r = re.compile(pat, re.I)
        m = [n for n in self.nodes() if (r.fullmatch(n["t"]) or r.fullmatch(n["c"])) and (not cls or n["cls"] == cls)
             and n["b"][2] > n["b"][0] and n["b"][3] > n["b"][1]]
        return (m[-1] if last else m[0]) if m else None

    def has(self, pat): return self.find(pat) is not None

    def wait(self, pat, t=15):
        e = time.time() + t
        while time.time() < e:
            n = self.find(pat)
            if n: return n
            time.sleep(0.7)
        return None

    def at(self, x, y): self.sh(f"input tap {int(x)} {int(y)}")

    def tap(self, pat, t=8, last=False, wait=1.5, **k):
        n = self.wait(pat, t)
        if n and last: n = self.find(pat, last=True) or n
        if not n:
            print(f"MISS {self.tag}{pat}", flush=True); return False
        b = n["b"]; self.at((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(wait); return True

    def hold(self, pat, t=8):
        n = self.wait(pat, t)
        if not n: print("MISS", pat); return False
        b = n["b"]; x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
        self.sh(f"input swipe {x} {y} {x} {y} 900"); time.sleep(1.5); return True

    def swipe(self, x1, y1, x2, y2, ms=350):
        self.sh(f"input swipe {int(x1*self.w)} {int(y1*self.h)} {int(x2*self.w)} {int(y2*self.h)} {ms}"); time.sleep(1.2)

    def scroll_to(self, pat, n=9):
        for _ in range(n):
            f = self.find(pat)
            if f and f["b"][3] < self.h * 0.86: return f
            self.swipe(.5, .72, .5, .38, 500)
        return self.find(pat)

    def key(self, *ks):
        for k in ks: self.sh(f"input keyevent {k}"); time.sleep(1)

    def media(self):
        o = self.sh("dumpsys media_session")
        i = o.find(P)
        blk = o[i:i + 6000] if i >= 0 else ""
        st = re.search(r"state=PlaybackState \{state=(\w+)[^,]*, position=(\d+).*?updated=(\d+)", blk)
        de = re.search(r"description=(.*)", blk)
        up = float(self.sh("cat /proc/uptime").split()[0] or 0) * 1000
        r = dict(state=st.group(1) if st else None, pos=int(st.group(2)) if st else None, song=(de.group(1)[:90] if de else None))
        if st and st.group(1) in ("PLAYING", "3"): r["now"] = int(r["pos"] + up - int(st.group(3)))
        return r

    def playing(self):
        m = self.media(); return m["state"] in ("PLAYING", "3")

    def setup(self, apk, onboard=True):
        print("INSTALL", subprocess.run(["adb", "-s", self.s, "install", "-r", "-g", apk], capture_output=True, text=True).stdout.strip()[-80:])
        self.sh("settings put system screen_off_timeout 1800000; settings put secure immersive_mode_confirmations confirmed")
        self.sh(f"mkdir -p /data/local/tmp; run-as {P} mkdir -p shared_prefs")
        if onboard:
            x = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="completed_v1" value="true" /></map>\n'
            open("/tmp/ob.xml", "w").write(x)
            subprocess.run(["adb", "-s", self.s, "push", "/tmp/ob.xml", "/data/local/tmp/ob.xml"], capture_output=True)
            self.sh(f"cat /data/local/tmp/ob.xml | run-as {P} sh -c 'cat > shared_prefs/metrolist_onboarding.xml'")
        self.sh("logcat -c"); self.sh("logcat -G 8M")
        self.start()

    def start(self, wait=15):
        self.sh(f"monkey -p {P} -c android.intent.category.LAUNCHER 1"); time.sleep(wait)

    def open(self, url, wait=12):
        self.sh(f"am start -a android.intent.action.VIEW -d '{url}' {P}"); time.sleep(wait)

    def wait_play(self, t=60):
        e = time.time() + t
        while time.time() < e:
            m = self.media()
            if m["state"] in ("PLAYING", "3") and (m.get("now") or 0) > 1500: return m
            time.sleep(2)
        print("NOT PLAYING", self.media()); return None

    def player(self):
        """Opens the full player from the mini player."""
        for _ in range(3):
            if self.has("Queue") and self.has("Lyrics"): return True
            n = self.find("Play|Pause", last=True)
            if n: self.at(self.w * .4, (n["b"][1] + n["b"][3]) / 2)
            time.sleep(2.5)
        ok = self.has("Queue") and self.has("Lyrics")
        if not ok: print("PLAYER NOT OPEN")
        return ok

    def seek(self, x):
        """Taps the seek bar at a fraction of its length."""
        n = self.find("Playback position")
        if not n: print("NO SEEK BAR"); return
        b = n["b"]; self.at(b[0] + (b[2] - b[0]) * x, (b[1] + b[3]) / 2); time.sleep(1)

    def drag(self, label, x1, x2, ms=600):
        b = self.find(label)["b"]; y = (b[1] + b[3]) // 2; w = b[2] - b[0]
        self.sh(f"input swipe {b[0]+int(w*x1)} {y} {b[0]+int(w*x2)} {y} {ms}"); time.sleep(1.5)

    def airplane(self, on):
        self.sh("cmd connectivity airplane-mode " + ("enable" if on else "disable")); time.sleep(4 if on else 10)

    def crashes(self):
        o = self.sh("logcat -d -b crash | tail -50"); print("==CRASHES", self.tag, o or "none")
        o = self.sh(f"logcat -d '*:W' | grep -E -i 'ANR in|karaoke|playback|innertube|ExoPlayer|DeviceConnect|FATAL|lyrics|download' | grep -v -i 'strictmode' | grep -v -E '\\sat com|MediaControlGatt|MediaPlayerWrapper|PlaybackActivityMon' | tail -40 | cut -c1-260")
        print("==WARN", self.tag, o)


def step(name, f):
    print(f"\n### {name}", flush=True)
    try:
        r = f()
        if r is not None: print("->", r, flush=True)
    except Exception:
        traceback.print_exc(file=sys.stdout)


def record(sec, path, d=None):
    """Records what the device plays and prints its level overall, per second and by pitch."""
    import numpy as np
    f = f"/tmp/{path}.wav"
    r = subprocess.run(["timeout", str(sec + 25), "/tmp/scrcpy/scrcpy", "-s", d.s if d else "emulator-5554", "--no-video", "--no-window", "--no-playback", "--no-control", "--audio-source=output",
                        "--audio-codec=raw", f"--record={f}", f"--time-limit={sec}"], capture_output=True, text=True, env=dict(os.environ, SDL_VIDEODRIVER="dummy"))
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", f, "-f", "s16le", "-ar", "44100", "-ac", "2", "-"], capture_output=True).stdout
    if len(raw) < 1000: print("AUDIO none", (r.stdout + r.stderr)[-500:]); return None
    a = np.frombuffer(raw, dtype="<i2").reshape(-1, 2).astype(float) / 32768
    db = lambda x: round(20 * np.log10(np.sqrt((x ** 2).mean()) + 1e-6), 1)
    m = a.mean(1); p = np.abs(np.fft.rfft(m * np.hanning(len(m)))) ** 2; fr = np.fft.rfftfreq(len(m), 1 / 44100)
    band = lambda lo, hi: round(10 * np.log10(p[(fr >= lo) & (fr < hi)].sum() / len(m) + 1e-12), 1)
    print(f"AUDIO {path} {len(m)/44100:.1f}s level={db(a)} low={band(30,200)} voice={band(300,3400)} high={band(5000,14000)} each second", [db(a[k:k + 44100]) for k in range(0, len(a) - 4410, 44100)], flush=True)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", f, "-c:a", "libopus", "-b:a", "64k", f"/tmp/{path}.ogg"])
    if os.path.exists(f"/tmp/{path}.ogg"): print("SND", path, base64.b64encode(open(f"/tmp/{path}.ogg", "rb").read()).decode(), flush=True)
    return a
