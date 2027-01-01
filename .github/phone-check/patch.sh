#!/usr/bin/env bash
# Temporary: prints the app's own playback and room logs to logcat in the test build only.
python3 - <<'P'
def sub(f, o, n):
    s = open(f).read(); assert s.count(o) >= 1, f; open(f, "w").write(s.replace(o, n, 1))
b = "shared/src/commonMain/kotlin/com/metrolist/shared/"
f = b + "youtube/playback/PlaybackEventLog.kt"
s = open(f).read(); i = s.index("fun record("); j = s.index("        events.append { id ->", i)
open(f, "w").write(s[:j] + '        println("EVT $message $videoId $details ${error ?: ""}")\n' + s[j:])
f = b + "listentogether/ListenTogetherManager.kt"
s = open(f).read(); i = s.index("    private fun log("); j = s.index(") {\n", i) + 4
open(f, "w").write(s[:j] + '        println("ROOM $level $message")\n' + s[j:])
P
git diff --stat -- shared
