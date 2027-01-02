"""A stand-in for the phone: sends a tone over the app's phone microphone protocol, sealed as the app expects."""
import base64
import math
import os
import socket
import struct
import threading
import time

from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.hkdf import HKDF

RATE, FRAMES = 48000, 240
HELLO, VOICE, BYE, STATUS = 0, 1, 2, 3


class Phone:
    def __init__(self, link, name="Test phone"):
        text = link.strip()[len("metrolist://mic/"):]
        data = base64.urlsafe_b64decode(text + "=" * (-len(text) % 4))
        self.port = data[1] << 8 | data[2]
        count = data[3]
        self.addresses = [".".join(map(str, data[4 + i * 4:8 + i * 4])) for i in range(count)]
        self.salt = os.urandom(8)
        self.key = AESGCM(HKDF(hashes.SHA256(), 32, self.salt, b"auxly-phone-mic").derive(data[4 + count * 4:]))
        self.name, self.speaker, self.speaker_name = name.encode(), None, None
        self.socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.socket.settimeout(0.5)
        self.hello = self.voice = 0
        self.tone = False
        self.running = False

    def seal(self, kind, counter, content):
        header = bytes([kind]) + self.salt + struct.pack(">Q", counter)
        return header + self.key.encrypt(bytes([kind, 0, 0, 0]) + header[9:], content, header)

    def greet(self):
        for address in [self.speaker] if self.speaker else self.addresses:
            self.socket.sendto(self.seal(HELLO, self.hello, self.name), (address, self.port))
        self.hello += 1

    def connect(self, seconds=8):
        end = time.time() + seconds
        while time.time() < end:
            self.greet()
            try:
                data, source = self.socket.recvfrom(2048)
            except OSError:
                continue
            content = self.key.decrypt(bytes([data[0], 0, 0, 0]) + data[9:17], data[17:], data[:17])
            if data[0] == STATUS:
                self.speaker, self.speaker_name = source[0], content.decode()
                self.running = True
                threading.Thread(target=self.stream, daemon=True).start()
                return self.speaker_name
        raise AssertionError(f"no answer from {self.addresses}:{self.port}")

    def stream(self):
        """5 ms packets at a steady pace; a 1 kHz tone while [tone] is on."""
        started, sent = time.perf_counter(), 0
        while self.running:
            while time.perf_counter() < started + sent * FRAMES / RATE:
                time.sleep(0.0005)
            values = [int(9000 * math.sin(2 * math.pi * 1000 * (sent * FRAMES + i) / RATE)) if self.tone else 0 for i in range(FRAMES)]
            if sent % 100 == 0:
                self.greet()
            self.socket.sendto(self.seal(VOICE, self.voice, struct.pack(f"<{FRAMES}h", *values)), (self.speaker, self.port))
            self.voice += 1
            sent += 1

    def leave(self):
        self.running = False
        time.sleep(0.1)
        self.socket.sendto(self.seal(BYE, 0, b""), (self.speaker, self.port))
