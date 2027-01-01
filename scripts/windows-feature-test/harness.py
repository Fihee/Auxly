"""Drives the packaged Auxly app with real mouse and keyboard input and prints evidence to the log."""

import base64
import io
import os
import socket
import subprocess
import sys
import time
from pathlib import Path

from PIL import Image, ImageGrab

WINDOWS = sys.platform == "win32"


class Node:
    def __init__(self, line):
        f = (line.split("\t") + [""] * 10)[:10]
        self.window, self.name, self.role = f[0], f[1], f[2]
        self.x, self.y, self.w, self.h = map(int, f[3:7])
        self.states, self.desc, self.value = f[7], f[8], f[9]

    @property
    def center(self):
        return self.x + self.w // 2, self.y + self.h // 2

    def __repr__(self):
        extra = f" desc={self.desc}" if self.desc and self.desc != self.name else ""
        states = [s for s in self.states.split(",") if s in ("selected", "checked", "focused", "expanded")]
        return f"[{self.window}] {self.name!r} {self.role} {self.x},{self.y} {self.w}x{self.h} {states or ''} {self.value}{extra}"


class App:
    """One copy of the app with its own profile."""

    def __init__(self, name, command, work, driver, port, settings=""):
        self.name, self.port = name, port
        self.profile = work / f"profile-{name}"
        env = os.environ.copy()
        for kind in ("CONFIG", "DATA", "STATE", "CACHE"):
            d = self.profile / kind.lower()
            d.mkdir(parents=True, exist_ok=True)
            env[f"XDG_{kind}_HOME"] = str(d)
        (self.profile / "config/metrolist").mkdir(exist_ok=True)
        self.settings = self.profile / "config/metrolist/settings.properties"
        if not self.settings.exists():
            self.settings.write_text(
                "desktopOnboardingComplete=true\ndesktopOnboardingInitialized=true\nsentryEnabled=false\nenableLogging=true\n" + settings,
                encoding="utf-8",
            )
        logs = self.profile / "state/metrolist/logs"
        logs.mkdir(parents=True, exist_ok=True)
        self.log = logs / "app.log"
        env["_JAVA_OPTIONS"] = (
            f'"-Duser.home={self.profile}" "-XX:ErrorFile={logs}/hs_err_pid%p.log" "-Xbootclasspath/a:{driver}" '
            f"-Djavax.accessibility.assistive_technologies=Driver -Dauxly.driver.port={port}"
        )
        self.out = open(work / f"{name}-stdout.log", "ab")
        self.process = subprocess.Popen(command, env=env, cwd=work, stdout=self.out, stderr=subprocess.STDOUT)

    def call(self, *args, timeout=25):
        with socket.create_connection(("127.0.0.1", self.port), timeout=timeout) as s:
            s.sendall(("\t".join(map(str, args)) + "\n").encode())
            data = b""
            while chunk := s.recv(65536):
                data += chunk
        text = data.decode("utf-8", "replace")
        if text.startswith("ERROR"):
            raise RuntimeError(text)
        return text

    def wait_ready(self, seconds=90):
        end = time.time() + seconds
        while time.time() < end:
            try:
                if self.call("windows").strip():
                    return True
            except OSError:
                pass
            if self.process.poll() is not None:
                return False
            time.sleep(1)
        return False

    def nodes(self):
        return [Node(l) for l in self.call("tree").splitlines() if l.count("\t") >= 9]

    def windows(self):
        rows = [l.split("\t") for l in self.call("windows").splitlines() if l]
        return {r[0]: dict(x=int(r[1]), y=int(r[2]), w=int(r[3]), h=int(r[4]), top=r[5], focused=r[6]) for r in rows}

    def find(self, name, exact=True, role=None, window=None, wait=0, last=False, pick=None):
        end = time.time() + wait
        while True:
            hits = [
                n for n in self.nodes()
                if ((name in (n.name, n.desc)) if exact else (name.lower() in (n.name + " " + n.desc).lower()))
                and (role is None or role in n.role) and (window is None or window in n.window)
                and (pick is None or pick(n))
            ]
            if hits:
                return hits[-1 if last else 0]
            if time.time() >= end:
                return None
            time.sleep(0.7)

    def click(self, name, kind="click", **kw):
        kw.setdefault("wait", 6)
        n = self.find(name, **kw)
        if n is None:
            raise LookupError(f"'{name}' is not on the screen")
        self.call(kind, *n.center)
        time.sleep(0.7)
        return n

    def key(self, keys, pause=0.6):
        self.call("key", keys)
        time.sleep(pause)

    def dump(self, window=None, limit=140):
        for n in self.nodes()[:limit]:
            if window is None or window in n.window:
                print("   ", n)

    def log_text(self):
        return self.log.read_text(encoding="utf-8", errors="replace") if self.log.exists() else ""


def shot(name, box=None, width=1100):
    image = ImageGrab.grab(bbox=box).convert("RGB")
    if image.width > width:
        image = image.resize((width, round(image.height * width / image.width)), Image.LANCZOS)
    b = io.BytesIO()
    image.save(b, "JPEG", quality=62)
    print(f"--- BEGIN SHOT {name}")
    print(base64.encodebytes(b.getvalue()).decode(), end="")
    print("--- END SHOT")
    sys.stdout.flush()
    return image


RESULTS = []


def step(title):
    """Runs one check. A failure is recorded and never stops the others or the job."""
    def wrap(fn):
        print(f"\n=== {title}")
        sys.stdout.flush()
        try:
            detail, ok = fn() or "", True
        except Exception as e:
            detail, ok = f"{type(e).__name__}: {e}", False
        RESULTS.append((ok, title, detail))
        print(f"=== {'PASS' if ok else 'FAIL'} {title}: {detail}")
        sys.stdout.flush()
        return fn
    return wrap


def check(condition, message):
    if not condition:
        raise AssertionError(message)


# Sound: the runner gets a virtual sound card, so the test hears what the app really plays.
def record(seconds):
    import numpy as np
    import sounddevice as sd
    device = next(i for i, d in enumerate(sd.query_devices()) if "CABLE Output" in d["name"] and d["max_input_channels"] >= 2
                  and "WASAPI" in sd.query_hostapis(d["hostapi"])["name"])
    rate = int(sd.query_devices(device)["default_samplerate"])
    data = sd.rec(int(seconds * rate), samplerate=rate, channels=2, device=device, dtype="float32")
    sd.wait()
    return np.asarray(data), rate


def db(x):
    import numpy as np
    return round(20 * float(np.log10(max(1e-7, float(np.sqrt(np.mean(np.square(x))))))), 1)


def describe(data, rate):
    """Loudness, share of silence and the strength of the centre, where the singer usually is."""
    import numpy as np
    mid, side = (data[:, 0] + data[:, 1]) / 2, (data[:, 0] - data[:, 1]) / 2
    block = rate // 50
    levels = np.sqrt(np.mean(np.square(mid[: len(mid) // block * block].reshape(-1, block)), axis=1))
    return {"db": db(data), "mid": db(mid), "side": db(side), "silent": round(float(np.mean(levels < 1e-4)), 3)}


def summary():
    print("\n##### SUMMARY")
    for ok, title, detail in RESULTS:
        print(f"{'PASS' if ok else 'FAIL'} | {title} | {detail}")
