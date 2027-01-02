# Phone microphone

One phone can be the karaoke microphone of another device that runs the app: a TV, a tablet, a computer or another phone. The speaker device plays the song and the voice. Both must be on the same Wi-Fi or hotspot. There is no server, and Device Connect and the jam are not involved.

Shared code is in `shared/src/commonMain/kotlin/com/metrolist/shared/karaoke/mic/`. `PhoneMic` holds the state, `PhoneMicWindow.open()` shows the window, and `PhoneMicDialogHost` is mounted once at the root of each app. Android and iOS can be either end. Desktop and TV only play.

## Pairing

The speaker shows a QR code, `metrolist://mic/<base64url>`, with a version, a UDP port, up to four LAN IPv4 addresses and a random 16-byte secret. The phone refuses addresses outside the local network. The secret exists only in memory and ends with the speaker's session. Connecting turns karaoke on.

## Packets

Each datagram is a type, an 8-byte salt, an 8-byte counter and AES-GCM content. The key comes from the secret and the salt through HKDF, and the phone picks a new salt for every connection. The header is part of the nonce, and each type counts for itself.

The phone sends `HELLO` with its name every 500 ms until the speaker answers with `STATUS`, and keeps sending it as a sign of life. Voice goes nowhere before that answer. `VOICE` holds 5 ms of 48 kHz mono PCM16. It is not compressed, because a codec would add its frame and lookahead to the delay. `BYE` and `HOST_BYE` end the connection. One phone sings at a time, and others get `REFUSED`. The speaker ignores old counters and salts that it has seen, so recorded packets do nothing.

## Delay

Singers notice the time between their voice and the speaker, so nothing waits that does not have to:

- Android records and plays through AAudio's low-latency streams in `voice_stream.c`. It needs Android 8.1 and an ARM device. iOS uses `AVAudioSinkNode` and `AVAudioSourceNode` with a 5 ms session buffer.
- The speaker starts with a 10 ms cushion. When gaps repeat within 10 seconds, the cushion grows by 5 ms, up to 60 ms. It shrinks by 5 ms after a minute without gaps. Both `VoiceBuffer` and `voice_stream.c` drop what piles up beyond it, because the clocks of two devices drift apart.
- Android holds a low-latency Wi-Fi lock on both ends. The screen must stay on.
- Desktop plays through the app's normal output with a short buffer. A late packet only becomes silence when that buffer is down to half, so the cushion grows less often. It is slower than AAudio.

Bluetooth microphones are refused, because they answer too late to sing with. A TV's own sound processing and wireless speakers add delay that the app cannot remove. A TV's game mode helps.

`DelayMeter` measures the real delay after every connection and from the singer's window. The phone sends a 20 ms tone three times in place of the voice and looks for it in its own recording, so one clock times the microphone, the network, the cushion, the output and the TV. The voice is silent for those two seconds. The window shows the result, and above 80 ms it suggests the TV's game mode. Without a clear tone it asks the singer to come closer.

On a simulated network between two sessions on one computer, the time from the microphone's packet to the output was 14 ms with up to 4 ms of jitter, and 40 to 65 ms when the network stopped for 40 to 80 ms every two seconds. The 5 ms packet and the devices' own audio input and output come on top. No real phone or TV has been measured yet.

## Voice controls

`VoiceEffects` runs on the phone before sending: microphone volume, echo, reverb, bass and treble. It works sample by sample, so the direct voice is not delayed. The controls are in the singer's window and in the playback settings.
