"""Temporary: walks the app on a virtual TV with remote keys only and prints one RESULT line per feature."""
import glob, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
P = 'io.github.fihee.auxly.debug'
os.makedirs('shots', exist_ok=True)
n = 0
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
def dump():
    for _ in range(3):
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
    last = None; stuck = 0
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
            if cy > fb[3]: k = 'DPAD_DOWN'
            elif cy < fb[1]: k = 'DPAD_UP'
            elif cx > fb[2]: k = 'DPAD_RIGHT'
            else: k = 'DPAD_LEFT'
        now = (name(f), k)
        stuck = stuck+1 if now == last else 0
        last = now
        if stuck == 2: k = {'DPAD_DOWN': 'DPAD_RIGHT', 'DPAD_UP': 'DPAD_LEFT', 'DPAD_RIGHT': 'DPAD_DOWN', 'DPAD_LEFT': 'DPAD_UP'}[k]
        if stuck > 4: break
        key(k, wait=0.6)
    print('  UNREACHED', pat, 'focus', name(focused(dump())), 'screen', screen()); return False
def has(pat): return bool(find(dump(), pat))
def state():
    m = re.search(r'state=PlaybackState \{state=(\w+)\(\d+\), position=(\d+)', sh('dumpsys media_session'))
    return (m.group(1), int(m.group(2))) if m else ('NONE', 0)
def result(i, ok, note=''): print('RESULT %s %s %s' % (i, 'PASS' if ok else 'FAIL', note), flush=True)
def step(i, fn):
    print('==', i, flush=True)
    try: fn()
    except SystemExit: raise
    except Exception as e: result(i, False, 'script error %r' % e)
    if not sh('pidof ' + P).strip(): result(i, False, 'APP CLOSED'); launch()
def launch():
    sh('monkey -p %s -c android.intent.category.LEANBACK_LAUNCHER 1' % P); time.sleep(12)
def rail(page):
    for _ in range(8):
        f = focused(dump())
        if f is not None and box(f)[0] < 20 and box(f)[2] < 260: break
        key('DPAD_LEFT', wait=.6)
    ok = go(page, 10)
    if ok: key('DPAD_CENTER', wait=5)
    return ok
def home():
    for _ in range(6):
        if find(dump(), 'Library') and find(dump(), 'Home'): return
        key('BACK', wait=2)
        if P not in sh('dumpsys activity activities | grep -m1 ResumedActivity'): launch()
def player():
    """Opens the player for the song that plays, and pauses it so that its buttons stay."""
    home()
    if state()[0] == 'PLAYING': key('MEDIA_PAUSE', wait=2)
    go('.*Never Gonna Give You Up.*', 8); key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', wait=.5)
    key('DPAD_CENTER', wait=4)
    return has('Play|Pause') and has('Queue')

adb('install', '-r', sys.argv[1], t=300)
for p in ('POST_NOTIFICATIONS', 'RECORD_AUDIO', 'NEARBY_WIFI_DEVICES', 'ACCESS_LOCAL_NETWORK', 'ACCESS_FINE_LOCATION'): sh('pm grant %s android.permission.%s' % (P, p))
sh("run-as %s mkdir -p shared_prefs" % P)
open('ob.xml', 'w').write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="completed_v1" value="true" /></map>\n')
adb('push', 'ob.xml', '/data/local/tmp/ob.xml')
sh("cat /data/local/tmp/ob.xml | run-as %s sh -c 'cat > shared_prefs/metrolist_onboarding.xml'" % P)
adb('logcat', '-c'); launch(); time.sleep(20)

def f_home():
    r = dump(); shot('home'); result('home', len(labels(r)) > 10, 'focus ' + name(focused(r)) + ' ' + screen(r)[:200])
    key('DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', 'DPAD_RIGHT', 'DPAD_RIGHT', wait=.7); shot('home-down'); print('  focus', name(focused(dump())))
def f_play():
    sh('am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=dQw4w9WgXcQ" ' + P); time.sleep(25)
    s = state(); ok = player(); shot('player'); result('f45', s[0] == 'PLAYING' and ok, str(s))
def f_karaoke():
    if not go('Karaoke', 12): return result('f07', False, 'mic not reached')
    key('DPAD_CENTER', wait=8); shot('karaoke-on'); bar = go('Vocal level', 4)
    key(*['DPAD_RIGHT'] * 6, wait=.5); shot('karaoke-bar')
    lines = has('Queue'); back = go('Karaoke', 4); key('MEDIA_PLAY', wait=8); s = state(); shot('karaoke-playing')
    key('MEDIA_PAUSE', wait=2); off = go('Karaoke', 5)
    if off: key('DPAD_CENTER', wait=3)
    gone = not has('Vocal level'); shot('karaoke-off')
    result('f07', bar and back and off and gone and s[0] == 'PLAYING', 'bar %s back %s off %s %s' % (bar, back, gone, s))
    key('BACK', wait=2)
def f_jam():
    if not go('Jam', 12): return result('f47', False, 'button not reached')
    key('DPAD_CENTER', wait=4); shot('jam-menu'); print('  focus', name(focused(dump())))
    if not go('Start a jam', 8): return result('f47', False, 'start not reached')
    key('DPAD_CENTER', wait=8); shot('jam-host'); qr = has('QR code for joining this jam'); print('  ', screen())
    end = go('End jam', 8)
    if end: key('DPAD_CENTER', wait=4)
    key('BACK', wait=2); shot('jam-closed'); f = focused(dump())
    result('f47', qr and end and f is not None, 'qr %s end %s focus after %s' % (qr, end, name(f)))
def menu(item, i, after):
    if not has('More options'): player()
    if not go('More options', 12): return result(i, False, 'menu not reached')
    key('DPAD_CENTER', wait=3)
    if not go(item, 24): shot('menu-' + i); key('BACK', wait=2); return result(i, False, 'not in menu')
    key('DPAD_CENTER', wait=4); after(); 
def f_timer():
    def a():
        r = dump(); shot('sleep-timer'); f = focused(r); result('f34', f is not None and len(labels(r)) > 3, 'focus ' + name(f) + ' ' + screen(r)[:250]); key('BACK', wait=2); key('BACK', wait=2)
    menu('Sleep timer.*', 'f34', a)
def f_eq():
    def a():
        r = dump(); shot('equalizer'); f = focused(r); result('f15', f is not None, 'focus ' + name(f) + ' ' + screen(r)[:250]); key('BACK', wait=2)
    menu('.*Equalizer.*', 'f15', a)
def f_download():
    def a():
        time.sleep(45); home(); ok = rail('Library'); shot('library'); print('  ', screen())
        d = go('Downloaded.*|Downloads', 14)
        if d: key('DPAD_CENTER', wait=5)
        shot('downloads'); there = has('.*Never Gonna Give You Up.*'); result('f33', ok and d and there, screen()[:300])
        sh('svc wifi disable; svc data disable; cmd connectivity airplane-mode enable'); sh('am force-stop ' + P); launch(); time.sleep(8); shot('offline-home')
        rail('Library'); go('Downloaded.*|Downloads', 14); key('DPAD_CENTER', wait=5)
        if go('.*Never Gonna Give You Up.*', 14): key('DPAD_CENTER', wait=12)
        s = state(); shot('offline-play'); result('f33-offline', s[0] == 'PLAYING', str(s))
        if player() and go('Lyrics', 12):
            key('DPAD_CENTER', wait=5); shot('offline-lyrics'); result('f21', has('.*gonna.*|.*no strangers to love.*'), screen()[:200])
        sh('cmd connectivity airplane-mode disable; svc wifi enable; svc data enable'); time.sleep(15); key('BACK', wait=2)
    menu('Download', 'f33', a)
def f_search():
    home(); ok = rail('Search'); shot('search'); print('  focus', name(focused(dump())), screen()[:200])
    for _ in range(4):
        f = focused(dump())
        if f is not None and ('EditText' in f.get('class', '') or any('search' in l.lower() for l in labels(f))): break
        key('DPAD_UP', wait=.6)
    key('DPAD_CENTER', wait=3); sh('input text "never%sgonna%sgive%syou%sup"'); time.sleep(2); shot('search-typed'); key('ENTER', wait=6)
    shot('search-results'); hit = go('.*Never Gonna Give You Up.*', 14)
    result('search', ok and hit, 'focus ' + name(focused(dump())))
def f_recognize():
    home(); rail('Search'); ok = go('Recognize music', 14)
    if ok: key('DPAD_CENTER', wait=6)
    shot('recognize'); f = focused(dump()); result('f37', ok and f is not None, name(f) + ' ' + screen()[:250]); key('BACK', wait=2)
def f_settings():
    home(); rail('Home'); key('DPAD_RIGHT', wait=.6); ok = go('Account.*|Settings|Profile.*', 14, 'DPAD_UP')
    if ok: key('DPAD_CENTER', wait=4)
    shot('account')
    if not has('Playback.*') and go('Settings', 14): key('DPAD_CENTER', wait=4)
    shot('settings'); print('  ', screen())
    pb = go('Playback.*', 24)
    if pb: key('DPAD_CENTER', wait=4)
    cf = go('Crossfade', 40)
    if cf: key('DPAD_CENTER', wait=2)
    shot('settings-playback'); result('f16', pb and cf, 'focus ' + name(focused(dump())))
    key('DPAD_CENTER', wait=1); k = go('Karaoke', 20, 'DPAD_UP'); shot('settings-karaoke'); key('BACK', wait=3)
    ap = go('Appearance.*', 24, 'DPAD_UP')
    if ap: key('DPAD_CENTER', wait=4)
    th = go('Theme', 20)
    if th: key('DPAD_CENTER', wait=4)
    tm = go('Theme mode', 20)
    if tm: key('DPAD_CENTER', wait=3)
    shot('theme-mode'); result('f12', tm, screen()[:200]); key('BACK', 'BACK', 'BACK', wait=2)
def f_together():
    def a():
        r = dump(); shot('listen-together'); f = focused(r); result('f35', f is not None, name(f) + ' ' + screen(r)[:200])
        if go('Start or join a jam', 10): key('DPAD_CENTER', wait=4); result('f25-page', has('Start a jam'), ''); key('BACK', wait=2)
        key('BACK', wait=2)
    menu('Listen Together', 'f35', a)
def f_lyrics():
    if not has('More options'): player()
    ok = go('Lyrics', 12)
    if ok: key('DPAD_CENTER', wait=8)
    shot('lyrics'); key('DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_RIGHT'); key('DPAD_DOWN', 'DPAD_DOWN'); shot('lyrics-lines')
    key('BACK', wait=2); f = focused(dump()); result('f22-open', ok and f is not None, 'after Back ' + name(f))
def f_speed():
    print(sh('dumpsys meminfo %s | grep -E "TOTAL PSS|Native Heap  |Graphics:"' % P)[:400])
    print(sh('dumpsys gfxinfo %s | grep -E "Total frames|Janky frames:|percentile"' % P)[:500])
for i, fn in (('home', f_home), ('f45', f_play), ('f22', f_lyrics), ('f07', f_karaoke), ('f47', f_jam), ('f34', f_timer), ('f15', f_eq), ('f35', f_together),
              ('f33', f_download), ('search', f_search), ('f37', f_recognize), ('f16', f_settings), ('speed', f_speed)): step(i, fn)
print('==== CRASHES'); print(adb('logcat', '-d', '-b', 'crash')[-5000:])
print('==== ERRORS'); print('\n'.join(l[:260] for l in adb('logcat', '-d', '*:E').split('\n') if re.search('metrolist|auxly|Karaoke|onnx', l, re.I))[-5000:])
