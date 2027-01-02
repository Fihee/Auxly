"""Temporary: walks the app on a virtual TV with remote keys only and prints one RESULT line per feature."""
import os, re, sqlite3, subprocess, sys, time
import xml.etree.ElementTree as ET
P = 'io.github.fihee.auxly.debug'
os.makedirs('shots', exist_ok=True)
n = len(os.listdir('shots')); done = open('done').read().split() if os.path.exists('done') else []
def adb(*a, t=60, raw=False):
    try: o = subprocess.run(['adb', *a], capture_output=True, timeout=t).stdout
    except subprocess.TimeoutExpired: o = b''
    return o if raw else o.decode('utf8', 'replace')
def sh(c, t=60): return adb('shell', c, t=t)
def key(*ks, wait=1.0):
    for k in ks: sh('input keyevent ' + k); time.sleep(wait)
def shot(name):
    global n; n += 1
    b = adb('exec-out', 'screencap', '-p', raw=True)
    open('shots/%02d-%s.png' % (n, name), 'wb').write(b)
    print('SHOT %02d-%s' % (n, name), flush=True)
    if len(b) < 1000: print('LOST'); sys.exit(1)
def box(e): return list(map(int, re.findall(r'-?\d+', e.get('bounds', '[0,0][0,0]'))))
def labels(e):
    return [v for d in e.iter() for v in (d.get('text'), d.get('content-desc')) if v]
try:
    import uiautomator2; U2 = uiautomator2.connect('emulator-5554')
except Exception as e: print('U2', e); U2 = None
def dump():
    for _ in range(3):
        if U2:
            try: return ET.fromstring(U2.dump_hierarchy(compressed=False))
            except Exception as e: print('U2', repr(e)[:150])
        sh('rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml', t=40)
        x = sh('cat /sdcard/u.xml')
        if '<hierarchy' in x:
            try: return ET.fromstring(x[x.index('<?xml'):])
            except Exception as e: print('XML', e)
        time.sleep(1)
    print('NO DUMP'); return ET.Element('hierarchy')
def focused(r):
    f = [e for e in r.iter('node') if e.get('focused') == 'true' and box(e) != [0, 0, 1920, 1080]]
    return min(f, key=lambda e: (box(e)[2]-box(e)[0])*(box(e)[3]-box(e)[1])) if f else None
def name(e): return 'nothing' if e is None else ('|'.join(labels(e))[:80] or '?') + str(box(e))
def near(e, pat):
    return e is not None and any(re.fullmatch(pat, l.strip(), re.I) for l in labels(e))
def screen(r=None):
    return ' / '.join(l[:30] for l in dict.fromkeys(labels(r if r is not None else dump())))[:700]
def find(r, pat):
    return [e for e in r.iter('node') if any(re.fullmatch(pat, (e.get(k) or '').strip(), re.I) for k in ('text', 'content-desc'))]
def go(pat, steps=28, scroll='DPAD_DOWN'):
    """Moves towards the label with arrow keys, one at a time, until what has the focus holds it."""
    last = None; stuck = 0; path = []; seen = {}
    for _ in range(steps):
        r = dump(); f = focused(r)
        if near(f, pat): return True
        hits = find(r, pat)
        if not hits or f is None: k = scroll
        else:
            fb = box(f)
            h = min(hits, key=lambda e: abs(box(e)[1]-fb[1])*3 + abs(box(e)[0]-fb[0])); b = box(h)
            inside = fb[0] <= b[0] and fb[1] <= b[1] and fb[2] >= b[2] and fb[3] >= b[3]
            if inside: return True
            cy = (b[1]+b[3])/2; cx = (b[0]+b[2])/2
            # Only Right leaves the menu at the left, and only Left enters it.
            if fb[0] < 60 and fb[2] < 260 and b[0] >= 150: k = 'DPAD_RIGHT'
            elif b[2] < 150 and fb[0] >= 150: k = 'DPAD_LEFT'
            elif cy > fb[3]: k = 'DPAD_DOWN'
            elif cy < fb[1]: k = 'DPAD_UP'
            elif cx > fb[2]: k = 'DPAD_RIGHT'
            else: k = 'DPAD_LEFT'
            if seen.get((name(f), k), 0) >= 2 and not fb[0] <= cx <= fb[2]: k = 'DPAD_RIGHT' if cx > fb[2] else 'DPAD_LEFT'
        now = (name(f), k); seen[now] = seen.get(now, 0) + 1
        stuck = stuck+1 if now == last else 0
        last = now
        if stuck == 2: k = {'DPAD_DOWN': 'DPAD_RIGHT', 'DPAD_UP': 'DPAD_LEFT', 'DPAD_RIGHT': 'DPAD_DOWN', 'DPAD_LEFT': 'DPAD_UP'}[k]
        if stuck > 4: break
        path.append(k[5] + ':' + name(f)[:18]); key(k, wait=0.6)
    print('  PATH', ' '.join(path)); print('  UNREACHED', pat, 'focus', name(focused(dump())), 'screen', screen()); return False
def has(pat): return bool(find(dump(), pat))
def state():
    m = re.search(r'state=PlaybackState \{state=(\w+)\(\d+\), position=(\d+)', sh('dumpsys media_session'))
    return (m.group(1), int(m.group(2))) if m else ('NONE', 0)
def result(i, ok, note=''): print('RESULT %s %s %s' % (i, 'PASS' if ok else 'FAIL', note), flush=True)
def step(i, fn):
    # A virtual TV can die on the way. The next one goes on after the step that killed it.
    if fn.__name__ in done: return
    open('done', 'a').write(fn.__name__ + '\n'); print('==', i, fn.__name__, flush=True)
    try: fn()
    except SystemExit: raise
    except Exception as e: result(i, False, 'script error %r' % e)
    if not sh('pidof ' + P).strip(): result(i, False, 'APP CLOSED')
def launch():
    sh('am force-stop ' + P); sh('monkey -p %s -c android.intent.category.LEANBACK_LAUNCHER 1' % P); time.sleep(12)
    if has('Enjoying the app.*'):
        if go('Never show.*', 12): key('DPAD_CENTER', wait=1)
        go('OK|Close|Not now|Dismiss', 8); key('DPAD_CENTER', wait=2); print('  closed the support window', has('Enjoying the app.*'))
def rail(page):
    for _ in range(8):
        f = focused(dump())
        if f is not None and box(f)[0] < 60 and box(f)[2] < 260: break
        key('DPAD_LEFT', wait=.6)
    ok = go(page, 10)
    if ok: key('DPAD_CENTER', wait=5)
    return ok
RICK, SHAPE, IDOL = "dQw4w9WgXcQ", "JGwWNGJdvx8", "ZRtdQ81jPUQ"
def seed():
    """Adds three downloads the way the app's own import does, because YouTube refuses to stream to data centers."""
    base = 'https://librosa.org/data/audio/'
    songs = ((RICK, 'Never Gonna Give You Up', 'Rick Astley', "Karissa_Hobbs_-_Let's_Go_Fishin'.ogg"), (SHAPE, 'Shape of You', 'Ed Sheeran', 'Kevin_MacLeod_-_Vibe_Ace.ogg'), (IDOL, 'アイドル', 'YOASOBI', '147793__setuniman__sweet-waltz-0i-22mi.hq.ogg'))
    D = '/data/user/0/' + P; files = []
    sh('am force-stop ' + P)
    for f in ('song.db', 'song.db-wal', 'song.db-shm'):
        b = adb('exec-out', 'run-as', P, 'cat', 'databases/' + f, raw=True)
        if f == 'song.db': print('DB', len(b), b[:15])
        if len(b) > 200: open(f, 'wb').write(b)
    db = sqlite3.connect('song.db'); now = int(time.time() * 1000)
    sh('run-as %s mkdir -p files/downloads' % P)
    for i, (v, t, a, f) in enumerate(songs):
        subprocess.run(['curl', '-fsSL', '--retry', '3', '-o', 's%d.ogg' % i, base + f])
        r = subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-stream_loop', '3', '-i', 's%d.ogg' % i, '-t', '200', '-vn', '-map_metadata', '-1', '-ac', '2', '-ar', '48000', '-c:a', 'libopus', '-b:a', '128k', v + '.opus'], capture_output=True, text=True)
        size = os.path.getsize(v + '.opus'); print('SONG', v, size, r.stderr[-200:])
        adb('push', v + '.opus', '/data/local/tmp/' + v); sh("chmod 644 /data/local/tmp/%s; cat /data/local/tmp/%s | run-as %s sh -c 'cat > files/downloads/%s.opus'" % (v, v, P, v))
        th = 'https://i.ytimg.com/vi/%s/hqdefault.jpg' % v
        db.execute('INSERT OR REPLACE INTO song (id,title,duration,thumbnailUrl,liked,totalPlayTime,isDownloaded,dateDownload) VALUES (?,?,?,?,0,0,1,?)', (v, t, 200, th, now))
        db.execute('INSERT OR REPLACE INTO artist (id,name,lastUpdateTime) VALUES (?,?,?)', ('LA' + v, a, now))
        db.execute('INSERT OR REPLACE INTO song_artist_map (songId,artistId,position) VALUES (?,?,0)', (v, 'LA' + v))
        db.execute('INSERT OR REPLACE INTO cached_audio (songId,title,artist,thumbnailUrl,filePath,mimeType,fileSize,cachedAt,lastAccessedAt,cacheLocation,kind) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
                   (v, t, a, th, D + '/files/downloads/%s.opus' % v, 'audio/ogg', size, now, now, 'DOWNLOAD_INTERNAL', 'DOWNLOAD'))
    db.commit(); print('CHECKPOINT', db.execute('PRAGMA wal_checkpoint(TRUNCATE)').fetchall()); db.close()
    adb('push', 'song.db', '/data/local/tmp/song.db'); sh("chmod 644 /data/local/tmp/song.db; run-as %s rm -f databases/song.db-wal databases/song.db-shm; cat /data/local/tmp/song.db | run-as %s sh -c 'cat > databases/song.db'" % (P, P))
    print(sh('run-as %s ls -l databases files/downloads' % P))
def rail(page):
    for _ in range(8):
        f = focused(dump())
        if f is not None and box(f)[0] < 60 and box(f)[2] < 260: break
        key('DPAD_LEFT', wait=.6)
    ok = go(page, 10)
    if ok: key('DPAD_CENTER', wait=5)
    return ok
def library():
    """The library remembers the list that was open, so this goes back to its first page."""
    a = rail('Library')
    if not has('Playlists') and go('Back', 8, 'DPAD_UP'): key('DPAD_CENTER', wait=3)
    return a
def play(title='Never Gonna Give You Up'):
    """Library, Downloaded, song: all with the remote."""
    launch(); a = library(); b = go('Downloaded|Offline songs', 14)
    if b: key('DPAD_CENTER', wait=4)
    c = go(title, 14, 'DPAD_DOWN')
    if c: key('DPAD_CENTER', wait=8)
    print('  play', a, b, c, state()); return c and state()[0] == 'PLAYING'
def player(retry=True):
    """Opens the player from the small player under the menu, and pauses so that the buttons stay."""
    if state()[0] == 'PLAYING': key('MEDIA_PAUSE', wait=1)
    if has('Queue') and has('More options') and has('Lyrics'): return True
    rail('Now playing')
    ok = has('Queue') and has('Lyrics')
    if not ok and retry: play(); return player(False)
    if not ok: shot('no-player'); print('  PLAYER NOT OPEN', screen())
    if state()[0] == 'PLAYING': key('MEDIA_PAUSE', wait=1)
    return ok
def fresh():
    launch(); return player()

def f_home():
    r = dump(); shot('home'); result('home', len(labels(r)) > 10, 'focus ' + name(focused(r)) + ' | ' + screen(r)[:400])
    key('DPAD_RIGHT', 'DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', wait=.8); shot('home-down'); print('  focus', name(focused(dump())))
def f_tvhome():
    f = lambda: name(focused(dump()))
    shot('tv-start'); print('  start', f()); key('DPAD_RIGHT', wait=2); shot('tv-first-cover'); first = f(); print('  right', first)
    key('DPAD_RIGHT', 'DPAD_RIGHT', wait=1); time.sleep(1); shot('tv-third-cover'); print('  ', f())
    for k in range(1, 7): key('DPAD_DOWN', wait=1.5); shot('tv-down-%d' % k); print('  down', k, f())
    for k in range(9): key('DPAD_UP', wait=.8); print('  up', k, f())
    shot('tv-up'); top = f(); seen = []
    for k in range(7): seen.append(f()); key('DPAD_RIGHT', wait=.7)
    shot('tv-header'); print('  header', seen); key('DPAD_CENTER', wait=6); shot('tv-chip'); print('  after chip', f())
    result('tv-home', not first.startswith('nothing') and 'Shuffle' in top + ' '.join(seen), first + ' top ' + top)
def f_tvall():
    launch(); key('DPAD_RIGHT', wait=1.5); ok = go('See all', 40, 'DPAD_RIGHT'); shot('tv-see-all')
    if ok: key('DPAD_CENTER', wait=7)
    shot('tv-see-all-open'); result('tv-see-all', ok, name(focused(dump()))); key('BACK', wait=3); print('  back', name(focused(dump())))
def f_tvback():
    launch(); key('DPAD_RIGHT', wait=1.5); key('DPAD_DOWN', 'DPAD_DOWN', wait=1.5); key('DPAD_RIGHT', wait=1.5); a = name(focused(dump())); key('DPAD_CENTER', wait=8); shot('tv-open'); print('  open', name(focused(dump()))); key('BACK', wait=3); b = name(focused(dump())); shot('tv-back'); result('tv-back', a.split('[')[0] == b.split('[')[0], a + ' then ' + b)
def f_tvpages():
    for p in ('New', 'Jam', 'Library', 'Search', 'Home'):
        ok = rail(p); shot('tv-page-' + p); r = dump(); print('  focus', name(focused(r)), '|', screen(r)[:250]); key('DPAD_RIGHT', wait=1.5); shot('tv-in-' + p); result('tv-' + p, ok, name(focused(dump())))
    ok = rail('Profile'); shot('tv-profile'); print('  ', screen()); key('BACK', wait=2); result('tv-profile', ok, name(focused(dump())))
    key('DPAD_RIGHT', wait=1); h = go('History', 12, 'DPAD_UP')
    if h: key('DPAD_CENTER', wait=5)
    shot('tv-history'); result('tv-history', h, screen()[:200])
def f_play():
    ok = play(); shot('after-play'); p = player(); shot('player'); a = screen()[:120]
    n = go('Next', 6)
    if n: key('DPAD_CENTER', wait=4)
    shot('next'); b = screen()[:120]; result('f45', ok and p and n and a != b, str(state()) + ' | ' + b)
def f_lyrics():
    player(); ok = go('Lyrics', 12)
    if ok: key('DPAD_CENTER', wait=10)
    shot('lyrics'); key('DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT'); key('DPAD_DOWN', 'DPAD_DOWN'); shot('lyrics-lines'); line = name(focused(dump())); p0 = state()
    key('DPAD_CENTER', wait=3); p1 = state(); key('MEDIA_PLAY', wait=6); shot('lyrics-playing'); key('MEDIA_PAUSE', wait=1)
    key('BACK', wait=2); f = focused(dump()); result('f22', ok and p0 != p1, 'line %s %s to %s, after Back %s' % (line, p0, p1, name(f)))
def f_karaoke():
    player()
    if not go('Karaoke', 12): return result('f07', False, 'mic not reached')
    key('DPAD_CENTER', wait=8); shot('karaoke-on'); bar = go('Vocal level', 4)
    print('  bar', name(focused(dump()))); key(*['DPAD_RIGHT'] * 6, wait=.5); shot('karaoke-bar'); print('  bar', name(focused(dump()))); key(*['DPAD_LEFT'] * 6, wait=.5)
    back = go('Karaoke', 4); mic = go('Karaoke mic|Phone mic', 3)
    if mic:
        key('DPAD_CENTER', wait=6); shot('phone-mic'); r = dump(); qr = bool(find(r, 'QR code for using.*')); f = focused(r); key('BACK', wait=3); gone = not has('QR code for using.*'); shot('phone-mic-closed')
        result('f08', qr and f is not None and gone, 'focus %s, closed %s, after %s' % (name(f), gone, name(focused(dump()))))
    else: result('f08', False, 'button not reached')
    key('MEDIA_PLAY', wait=10); s = state(); shot('karaoke-playing'); print(sh('top -b -n 1 -m 5 | tail -5')); key('MEDIA_PAUSE', wait=2); off = go('Karaoke', 6)
    if off: key('DPAD_CENTER', wait=3)
    gone = not has('Vocal level'); shot('karaoke-off'); result('f07', bar and back and off and gone and s[0] == 'PLAYING', 'bar %s back %s off %s %s' % (bar, back, gone, s)); key('BACK', wait=2)
def f_jam():
    player()
    if not go('Jam', 12): return result('f47', False, 'button not reached')
    key('DPAD_CENTER', wait=4); shot('jam-menu'); print('  focus', name(focused(dump())))
    if not go('Start', 8): return result('f47', False, 'start not reached')
    key('DPAD_CENTER', wait=8); shot('jam-host'); qr = has('QR code for joining.*'); print('  ', screen()); end = go('End jam', 8)
    if end: key('DPAD_CENTER', wait=4)
    key('BACK', wait=2); shot('jam-closed'); f = focused(dump()); result('f47', qr and end and f is not None, 'qr %s end %s focus after %s' % (qr, end, name(f)))
def f_queue():
    player()
    if not go('Queue', 12): return result('f16-queue', False, 'not reached')
    key('DPAD_CENTER', wait=4); shot('queue'); key('DPAD_RIGHT', wait=1); f0 = name(focused(dump())); ed = go('Edit', 6, 'DPAD_DOWN')
    if ed: key('DPAD_CENTER', wait=4)
    shot('queue-full'); mo = go('More options', 8, 'DPAD_UP')
    if mo: key('DPAD_CENTER', wait=3)
    shot('queue-menu'); print('  ', screen()); sf = go('Shuffle', 8)
    if sf: key('DPAD_CENTER', wait=2)
    rp = go('Repeat.*', 8)
    if rp: key('DPAD_CENTER', wait=2)
    shot('queue-shuffled'); dn = go('Done', 8); key('DPAD_CENTER', wait=2); key('DPAD_DOWN','DPAD_DOWN', wait=1); song = bool(re.search('アイドル|Never Gonna|Shape of', name(focused(dump())) or ''))
    shot('queue-song'); result('f16-queue', ed and sf and rp and dn and song, '%s | %s %s %s %s %s' % (f0, ed, sf, rp, dn, song)); key('BACK', 'BACK', wait=2)
def menu(item, i, after):
    if not player(): fresh()
    if not go('More options', 12): return result(i, False, 'menu not reached')
    key('DPAD_CENTER', wait=3)
    if not go(item, 26): shot('menu-' + i); key('BACK', wait=2); return result(i, False, 'not in menu')
    key('DPAD_CENTER', wait=4); after()
def page(i, n):
    r = dump(); shot(n); f = focused(r); print('  focus', name(f), '|', screen(r)); return f
def f_leave():
    player(); key('BACK', wait=2.5); shot('player-left'); a = name(focused(dump())); key('DPAD_UP', wait=1.5); b = name(focused(dump())); result('leave-player', not a.startswith('nothing') and a != b, a + ' then ' + b)
def f_timer():
    def a():
        page('f34', 'sleep-timer'); key('DPAD_RIGHT'); print('  ', name(focused(dump()))); key('DPAD_DOWN', 'DPAD_DOWN'); print('  ', name(focused(dump()))); key('DPAD_CENTER', wait=1.5); print('  after OK', name(focused(dump()))); st = go('Start', 8); shot('sleep-timer-start')
        if st: key('DPAD_CENTER', wait=3)
        print('  ', screen()); key('BACK', wait=2); player(); go('More options', 12); key('DPAD_CENTER', wait=3); run = go('Sleep timer.*', 26); shot('sleep-timer-running'); f = name(focused(dump())); result('f34', st and bool(re.search(r'\d:\d\d|left|min|remain', f)), 'focus ' + f); key('BACK', wait=2)
    menu('Sleep timer.*', 'f34', a)
def f_eq():
    def a():
        f = page('f15', 'equalizer'); m = go('MetroEQ', 6)
        if m: key('DPAD_CENTER', wait=3); page('f15', 'metroeq')
        key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_RIGHT', 'DPAD_RIGHT'); page('f15', 'metroeq-moved'); result('f15', f is not None, name(focused(dump())))
    menu('.*Equalizer.*', 'f15', a)
def f_together():
    def a():
        f = page('f35', 'listen-together'); h = go('Start|Host a room|Host', 14); result('f35', f is not None and h, 'focus ' + name(focused(dump()))); key('BACK', wait=2)
    menu('Jam|Listen Together', 'f35', a)
def f_offline():
    play(); player(); go('Lyrics', 12); key('DPAD_CENTER', wait=15); shot('online-lyrics')
    # Moves the emulator into its own group and cuts that group off the internet, which no setting inside it can undo.
    os.system('sudo mkdir -p /sys/fs/cgroup/emu; for p in $(pgrep -f "qemu-system|netsimd|emulator -avd"); do echo $p | sudo tee /sys/fs/cgroup/emu/cgroup.procs > /dev/null; done; sudo iptables -I OUTPUT ! -o lo -m cgroup --path emu -j REJECT; sudo iptables -I OUTPUT -o lo -p udp --dport 53 -m cgroup --path emu -j REJECT; cat /sys/fs/cgroup/emu/cgroup.procs | wc -l')
    sh('cmd connectivity airplane-mode enable'); time.sleep(4); print('  net', sh('ping -c1 -W2 8.8.8.8 | tail -2'), sh('echo x | nc -w 4 1.1.1.1 80 | head -2; echo nc $?')); launch(); shot('offline-home'); print('  ', screen()[:300])
    play(); shot('offline-play'); key('MEDIA_PLAY', wait=6); a = state(); time.sleep(4); ok = a[0] == 'PLAYING' and state() != ('NONE', 0); key('MEDIA_PAUSE', wait=1); result('f33', ok, 'plays a download in airplane mode ' + str(state())); player(); shot('offline-player')
    if go('Karaoke', 12): key('DPAD_CENTER', wait=5)
    shot('offline-karaoke'); t = screen(); result('f21', bool(re.search('gonna|strangers', t, re.I)), t[:300]); key('MEDIA_PLAY', wait=8); st = state(); key('MEDIA_PAUSE', wait=2); result('f05', has('Vocal level') and st[0] == 'PLAYING', str(st))
    os.system('sudo iptables -L OUTPUT -v -n | head -6')
    sh('cmd connectivity airplane-mode disable')
def f_menu():
    fresh(); go('More options', 12); key('DPAD_CENTER', wait=3); seen = []
    for k in range(24):
        f = name(focused(dump())); seen.append(f); key('DPAD_DOWN', wait=.5)
        if k in (0, 8, 16): shot('menu-%d' % k)
        if len(seen) > 3 and len(set(seen[-3:])) == 1: break
    result('menu', len(set(seen)) > 6, ' ; '.join(dict.fromkeys(re.sub(r'\[.*', '', x) for x in seen)))
def f_search():
    launch(); ok = rail('Search'); shot('search'); inp = go('Search songs.*', 8, 'DPAD_UP')
    if inp: key('DPAD_CENTER', wait=3)
    time.sleep(3); shot('search-keyboard'); sh('input text "ben%sand%sben"'); time.sleep(3); shot('search-typed'); key('ENTER', wait=8); shot('search-results'); print('  focus', name(focused(dump())), screen()[:400])
    hit = go('.*Ben ?& ?Ben.*', 14); shot('search-hit')
    if hit: key('DPAD_CENTER', wait=8)
    shot('search-open'); result('search', ok and inp and hit, 'focus ' + name(focused(dump())) + ' | ' + screen()[:200])
def f_recognize():
    launch(); rail('Search'); ok = go('Recognize music', 14)
    if ok: key('DPAD_CENTER', wait=6)
    shot('recognize'); f = focused(dump()); result('f37', ok and f is not None, name(f) + ' ' + screen()[:250])
def settings(*names):
    launch()
    if not rail('Profile'): return False
    shot('profile')
    for n in ('Settings',) + names:
        if not go(n, 40): shot('lost-' + re.sub(r'\W', '', n)); return False
        key('DPAD_CENTER', wait=4)
        if n == names[0]: key('DPAD_RIGHT', wait=1); print('  right pane', name(focused(dump())))
    return True
def f_crossfade():
    ok = settings('Player and audio'); shot('settings-audio'); c = ok and go('Crossfade.*', 45)
    if c: key('DPAD_CENTER', wait=3)
    shot('crossfade'); result('f16-crossfade', c, name(focused(dump())))
def f_theme():
    ok = settings(r'Appearance\|?.*'); f = page('f12', 'theme-mode'); l = ok and go('Light.*', 14)
    if l: key('DPAD_CENTER', wait=4)
    shot('light'); launch(); shot('light-home'); result('f12', ok and l, name(f))
def f_romanize():
    ok = settings('Lyrics', 'Romanization', 'Show romanization'); shot('romanization'); play('アイドル'); player(); go('Lyrics', 12); key('DPAD_CENTER', wait=12); shot('romanized'); t = screen(); result('f23', ok and bool(re.search('[ぁ-んァ-ン]', t)), t[:400])
def f_backup():
    ok = settings('Storage.*', 'Backup.*'); f = page('f38', 'backup'); result('f38', ok and f is not None, name(f))
def f_signin():
    launch(); rail('Profile'); ok = go('Sign in.*|Log ?in.*', 10)
    if ok: key('DPAD_CENTER', wait=12)
    f = page('f32', 'sign-in'); result('f32-signin', ok, name(f))
def f_playlist():
    launch(); library(); ok_on('Playlists', 10, 4); ok = go('New playlist|Create playlist', 14)
    if ok: key('DPAD_CENTER', wait=3)
    go('Create playlist', 4); key('DPAD_CENTER', wait=5); shot('new-playlist'); sh('input text "TV%stest"'); time.sleep(2); c = go('Create.*|Save|OK|Done', 8)
    if c: key('DPAD_CENTER', wait=4)
    shot('playlist-made'); result('f32-playlist', has('TV test'), 'button %s create %s' % (ok, c))
def f_speed():
    print(sh('dumpsys meminfo %s | grep -E "TOTAL PSS|Native Heap  |Graphics:"' % P)[:400])
def see(n, note=True):
    time.sleep(1); shot(n)
    if note: r = dump(); print('  ', n, name(focused(r)), '|', screen(r)[:160])
def ok_on(pat, steps=14, wait=5, scroll='DPAD_DOWN'):
    ok = go(pat, steps, scroll)
    if ok: key('DPAD_CENTER', wait=wait)
    return ok
def f_look1():
    launch(); rail('Home'); key('DPAD_RIGHT', wait=2); key('DPAD_RIGHT', wait=3); see('home'); key('DPAD_DOWN', 'DPAD_DOWN', wait=2); see('home2')
    rail('New'); see('new'); key('DPAD_RIGHT', wait=2); see('new-in'); key('DPAD_DOWN', 'DPAD_DOWN', wait=2); see('new-down'); key('DPAD_CENTER', wait=8); see('new-open'); key('DPAD_DOWN', 'DPAD_DOWN', wait=1.5); see('new-open-down')
    b = go('Back|Go back', 8, 'DPAD_UP'); see('album-bar'); key('DPAD_DOWN', wait=1); d = name(focused(dump())); key('DPAD_UP', wait=1); key('DPAD_RIGHT', wait=1); m = name(focused(dump())); key('DPAD_DOWN', wait=1); e = name(focused(dump())); see('album-bar-down'); result('album-bar', b and not re.match('Back|Go back', d) and m != e, 'down %s right %s down %s' % (d, m, e))
    launch(); rail('New'); key('DPAD_RIGHT', wait=1); ok_on('Moods.*|Charts.*|New releases.*', 12); see('browse')
    result('look1', True)
def f_look2():
    launch(); library(); see('library'); key('DPAD_RIGHT', wait=2); see('library-in'); key('DPAD_DOWN', 'DPAD_DOWN', wait=1.5); see('library-down')
    ok_on('Downloaded|Offline songs', 14); see('offline'); key('DPAD_DOWN', 'DPAD_DOWN', wait=1.5); see('offline-down'); sh('input keyevent --longpress DPAD_CENTER'); time.sleep(3); a = has('Start radio|Add to playlist'); see('song-menu'); key('DPAD_DOWN', 'DPAD_DOWN', wait=1); see('song-menu-down')
    launch(); library(); ok_on('Songs', 12); see('library-songs'); ok_on('Date added.*|Sort.*', 8, 3, 'DPAD_UP'); see('sort-menu')
    launch(); library(); ok_on('Playlists', 10, 4); see('playlists'); p = ok_on('New playlist|Create playlist', 14, 3); print('  new playlist', p); see('playlist-menu'); ok_on('Create playlist', 4); see('playlist-dialog')
    result('look2', a)
def f_look3():
    settings('Appearance.*'); see('settings-look'); key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', wait=1); see('settings-look-down')
    settings('Player and audio'); see('settings-audio'); launch(); rail('Profile'); see('profile'); ok_on('Settings', 12); see('settings')
    result('look3', True)
def f_look4():
    play(); key('BACK', wait=2); see('mini'); key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', wait=1); see('mini-focus')
    player(); see('player'); key('DPAD_DOWN', wait=1); see('player-row2'); go('More options', 12); key('DPAD_CENTER', wait=3); see('player-menu'); key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', wait=.7); see('player-menu-down'); key('BACK', wait=2)
    go('Lyrics', 12); key('DPAD_CENTER', wait=5); see('lyrics'); go('Queue', 12); key('DPAD_CENTER', wait=4); see('queue'); ok_on('Edit', 6, 4); see('queue-edit')
    result('look4', True)
def f_look5():
    launch(); rail('Search'); see('search'); key('DPAD_RIGHT', 'DPAD_DOWN', wait=1.5); see('search-in'); go('Search songs.*', 8, 'DPAD_UP'); key('DPAD_CENTER', wait=3); sh('input text "ed%ssheeran"'); time.sleep(3); key('ENTER', wait=8); see('results'); key('DPAD_DOWN', 'DPAD_DOWN', wait=1); see('results-down'); ok_on('Ed Sheeran.*', 10, 9); see('artist'); key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', wait=1.5); see('artist-down')
    result('look5', True)
PARTS = dict(look=(('look1', f_look1), ('look2', f_look2), ('look3', f_look3), ('look4', f_look4), ('look5', f_look5)), home=(('home', f_tvhome), ('back', f_tvback), ('all', f_tvall), ('pages', f_tvpages), ), player=(('f45', f_play), ('f22', f_lyrics), ('f07', f_karaoke), ('f47', f_jam), ('queue', f_queue)),
             menus=(('f45', f_play), ('menu', f_menu), ('leave', f_leave), ('f34', f_timer), ('f15', f_eq), ('f35', f_together), ('offline', f_offline)),
             pages=(('search', f_search), ('f37', f_recognize), ('f16', f_crossfade), ('f32', f_playlist), ('f38', f_backup), ('f23', f_romanize), ('f12', f_theme)))

print(adb('install', '-r', '-g', sys.argv[2], t=300))
sh("run-as %s mkdir -p shared_prefs" % P)
open('ob.xml', 'w').write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="completed_v1" value="true" /></map>\n')
adb('push', 'ob.xml', '/data/local/tmp/ob.xml')
sh("cat /data/local/tmp/ob.xml | run-as %s sh -c 'cat > shared_prefs/metrolist_onboarding.xml'" % P)
adb('logcat', '-c'); launch(); time.sleep(15); seed(); launch(); time.sleep(8)
for i, fn in PARTS[sys.argv[1]] + (('speed', f_speed),): step(i, fn)
print('==== CRASHES'); print(adb('logcat', '-d', '-b', 'crash')[-5000:])
print('==== ERRORS'); print('\n'.join(l[:260] for l in adb('logcat', '-d', '*:W').split('\n') if re.search('karaoke|onnx|ExoPlayer|FATAL|ANR in|SQLite|download', l, re.I))[-5000:])
