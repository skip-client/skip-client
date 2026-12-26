"""Tylko do proby w CI: na prawdziwym Windowsie bierze wydany Skip Launcher, daje mu przygotowac gre, a potem sprawdza,
czy z tego, co zapisal (profil, biblioteki, mody), gra w ogole wstaje na Javie od Mojang. windows.py <exe> <wersja gry> <wyniki> [mod do proby]"""
import concurrent.futures as cf, ctypes, glob, hashlib, json, os, shlex, shutil, subprocess, sys, time, urllib.request, zipfile

if sys.argv[1] == 'xdotool':
    u = ctypes.windll.user32; u.SetProcessDPIAware(); a = sys.argv[2:]; K = {'BackSpace': 8, 'Escape': 27}
    from ctypes import wintypes as t
    def lewy():
        w = []
        @ctypes.WINFUNCTYPE(ctypes.c_bool, t.HWND, t.LPARAM)
        def f(h, _):
            b = ctypes.create_unicode_buffer(200); u.GetWindowTextW(h, b, 200)
            if u.IsWindowVisible(h) and b.value.startswith('Minecraft'): w.append(h)
            return True
        u.EnumWindows(f, 0); p = t.POINT(0, 0); u.ClientToScreen(w[0], ctypes.byref(p)); u.SetForegroundWindow(w[0]); return p.x, p.y
    def klawisz(k): u.keybd_event(k, u.MapVirtualKeyW(k, 0), 0, 0); time.sleep(.06); u.keybd_event(k, u.MapVirtualKeyW(k, 0), 2, 0); time.sleep(.06)
    if a[0] == 'mousemove':
        x, y = lewy(); u.SetCursorPos(x + int(a[1]), y + int(a[2])); time.sleep(.2)
        for _ in range(int(a[a.index('--repeat') + 1]) if '--repeat' in a else 1):
            if a[-1] == '1': u.mouse_event(2, 0, 0, 0, 0); time.sleep(.08); u.mouse_event(4, 0, 0, 0, 0)
            else: u.mouse_event(0x800, 0, 0, -120 if a[-1] == '5' else 120, 0)
            time.sleep(.08)
    elif a[0] == 'type':
        for c in a[-1]: klawisz(ord(c.upper()))
    else:
        for c in a[1:]:
            if c in K: klawisz(K[c])
    sys.exit()

from PIL import ImageGrab
exe, wer, wyniki, *proba = [os.path.abspath(x) if i != 1 else x for i, x in enumerate(sys.argv[1:])]
MC, dane = os.environ['APPDATA'] + '\\.minecraft', os.environ['LOCALAPPDATA'] + '\\SkipLauncher'
os.makedirs(wyniki, exist_ok=True); bledy = []

def pobierz(url, gdzie, sha=None):
    if not os.path.exists(gdzie):
        os.makedirs(os.path.dirname(gdzie), exist_ok=True)
        for raz in range(5):
            try: d = urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'skip-client'}), timeout=60).read(); break
            except Exception as e:
                if raz == 4: raise RuntimeError(f'{url}: {e}')
                time.sleep(3 * raz)
        assert not sha or hashlib.sha1(d).hexdigest() == sha, url
        open(gdzie, 'wb').write(d)
    return gdzie

# 1. Skip Launcher przygotowuje gre
p = subprocess.Popen([exe, '--serwer'])
while not os.path.exists(dane + '\\adres.txt'): time.sleep(.3)
time.sleep(1); u = open(dane + '\\adres.txt').read().strip()
post = lambda co, d='': subprocess.run(['curl.exe', '-s', '-X', 'POST', u + 'api/' + co, '--data-binary', d], capture_output=True, text=True, encoding='utf-8').stdout
if wer != '1.21.11': print('wersja:', post('wersja', json.dumps({'nazwa': wer})))
for co in 'graj', 'zlauncherem': # drugie to osobny przycisk, ktory stawia launcher Minecrafta i dopisuje mu profil
    print(co + ':', post(co)); s = {}; time.sleep(2)
    for _ in range(400):
        time.sleep(1)
        l = [x for x in subprocess.run(['curl.exe', '-sN', '--max-time', '1', u + 'api/zdarzenia'], capture_output=True, text=True, encoding='utf-8').stdout.splitlines() if x.startswith('data: ')]
        if l: s = json.loads(l[-1][6:])
        if s.get('etap') in ('blad', 'odpalone', 'pobrane'): break
time.sleep(10); subprocess.run('taskkill /f /t /im MinecraftLauncher.exe', capture_output=True)
print('stan:', json.dumps(s, ensure_ascii=False)[:1500]); p.kill()
if s.get('etap') == 'blad': sys.exit(1)

# 2. to samo, co potem robi launcher Minecrafta z profilem
prof = [x for x in json.load(open(MC + '\\launcher_profiles.json', encoding='utf-8'))['profiles'].values() if x['lastVersionId'] == ('skip-client-1.21.11' if wer == '1.21.11' else 'skip-fabric-' + wer)][0]
gra = prof.get('gameDir') or MC; prof.pop('icon', 0); print('profil:', prof)
f = json.load(open(f"{MC}\\versions\\{prof['lastVersionId']}\\{prof['lastVersionId']}.json", encoding='utf-8'))
w = json.load(open(f'{MC}\\versions\\{wer}\\{wer}.json', encoding='utf-8'))
def pasuje(x):
    ok = not x.get('rules')
    for r in x.get('rules', []):
        o = r.get('os', {})
        if not r.get('features') and o.get('name', 'windows') == 'windows' and o.get('arch', 'x64') != 'x86' and 'version' not in o: ok = r['action'] == 'allow'
    return ok
natywne = os.path.abspath('natywne'); os.makedirs(natywne, exist_ok=True); cp, byly, brak = [], set(), []
for l in f['libraries'] + w['libraries']:
    if not pasuje(l): continue
    n = l['name'].split(':'); kl = (n[0], n[1], n[3] if len(n) > 3 else ''); d = l.get('downloads', {}); a = d.get('artifact')
    if not d: a = {'path': f"{n[0].replace('.', '/')}/{n[1]}/{n[2]}/{n[1]}-{n[2]}.jar"}; a['url'] = l.get('url', 'https://libraries.minecraft.net/') + a['path']
    if a and kl not in byly:
        g = f"{MC}\\libraries\\{a['path']}".replace('/', '\\')
        if not os.path.exists(g): brak.append(l['name'])
        cp.append(pobierz(a['url'], g, a.get('sha1'))); byly.add(kl)
    if 'windows' in l.get('natives', {}):
        k = d['classifiers'][l['natives']['windows'].replace('${arch}', '64')]; g = f"{MC}\\libraries\\{k['path']}".replace('/', '\\')
        if not os.path.exists(g): brak.append(l['name'] + ' (natywne)')
        with zipfile.ZipFile(pobierz(k['url'], g, k['sha1'])) as z: [z.extract(x, natywne) for x in z.namelist() if x.endswith('.dll')]
klient = f'{MC}\\versions\\{wer}\\{wer}.jar'; cp.append(klient)
print('launcher nie pobral wczesniej:', brak or 'nic, wszystko bylo', '| klient:', os.path.exists(klient), '| zasoby:', len(glob.glob(MC + '\\assets\\objects\\*\\*')))

komp = w.get('javaVersion', {}).get('component', 'jre-legacy')
j = json.load(open(pobierz('https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json', os.path.abspath('java.json'))))['windows-x64'][komp][0]
pliki = json.load(open(pobierz(j['manifest']['url'], os.path.abspath(komp + '.json'))))['files']; J = os.path.abspath(komp)
with cf.ThreadPoolExecutor(16) as e: list(e.map(lambda x: pobierz(x[1]['downloads']['raw']['url'], f'{J}\\{x[0]}'.replace('/', '\\')), [x for x in pliki.items() if x[1]['type'] == 'file']))
java = J + '\\bin\\java.exe'; print('java:', komp, j['version']['name'], subprocess.run([java, '-version'], capture_output=True, text=True).stderr.strip().replace('\n', ' | '))
for d in glob.glob('mesa\\x64\\*.dll'): shutil.copy(d, J + '\\bin') # serwery GitHuba nie maja karty graficznej

pod = {'natives_directory': natywne, 'launcher_name': 'minecraft-launcher', 'launcher_version': '3', 'classpath': ';'.join(cp), 'classpath_separator': ';', 'library_directory': MC + '\\libraries', 'auth_player_name': 'Proba', 'version_name': prof['lastVersionId'],
       'game_directory': gra, 'assets_root': MC + '\\assets', 'assets_index_name': w['assetIndex']['id'], 'auth_uuid': '0' * 32, 'auth_access_token': '0', 'clientid': '0', 'auth_xuid': '0', 'user_type': 'legacy', 'version_type': 'release', 'user_properties': '{}'}
def wstaw(x):
    for k, v in pod.items(): x = x.replace('${' + k + '}', v)
    return x
def arg(co):
    for z in (w, f):
        for x in z.get('arguments', {}).get(co, []):
            if isinstance(x, str): yield wstaw(x)
            elif pasuje(x): yield from map(wstaw, [x['value']] if isinstance(x['value'], str) else x['value'])
jvm = list(arg('jvm')) or ['-XX:HeapDumpPath=MojangTricksIntelDriversForPerformance_javaw.exe_minecraft.exe.heapdump', '-Djava.library.path=' + natywne, '-cp', pod['classpath']]
game = [wstaw(x) for x in w['minecraftArguments'].split()] if 'minecraftArguments' in w else list(arg('game'))
cmd = [java, *jvm, *shlex.split(prof['javaArgs']), f['mainClass'], *game, '--width', '1280', '--height', '720']
os.makedirs(gra, exist_ok=True)

serwer = None
if proba:
    moje = gra + '\\skip-launcher\\moje'; os.makedirs(moje, exist_ok=True)
    for x in proba:
        if x.endswith('-proba.jar'): shutil.copy(x, moje); continue
        for y in glob.glob(gra + '\\skip-launcher\\mods\\skip-client*.jar'): os.remove(y)
        shutil.copy(x, gra + '\\skip-launcher\\mods')
    srv = os.path.abspath('serwer'); os.makedirs(srv, exist_ok=True); k = w['downloads']['server']
    open(srv + '\\eula.txt', 'w').write('eula=true\n'); open(srv + '\\server.properties', 'w').write('online-mode=false\nlevel-type=FLAT\nspawn-monsters=false\nview-distance=4\n')
    serwer = subprocess.Popen([java, '-Xmx1G', '-jar', pobierz(k['url'], srv + '\\serwer.jar', k['sha1']), 'nogui'], cwd=srv, stdin=subprocess.PIPE, stdout=open(wyniki + '\\serwer.log', 'w'), stderr=subprocess.STDOUT)
    open('xdotool.bat', 'w').write(f'@"{sys.executable}" "{os.path.abspath(__file__)}" xdotool %*\n')

o = gra + '\\options.txt'; print('ustawienia gry od launchera:', os.path.exists(o))
if not proba and not os.path.exists(o): open(o, 'w').write('onboardAccessibility:false\nskipMultiplayerWarning:true\n')
log = open(wyniki + '\\gra.log', 'wb'); t0 = time.time()
g = subprocess.Popen(cmd, cwd=gra, stdout=log, stderr=subprocess.STDOUT, env={**os.environ, 'GALLIUM_DRIVER': 'llvmpipe', 'PATH': os.getcwd() + ';' + os.environ['PATH']})
def zdjecie(n): ImageGrab.grab().save(f'{wyniki}\\{n}.png')
def xd(*a): subprocess.run([sys.executable, __file__, 'xdotool', *a])
if proba:
    while g.poll() is None and time.time() - t0 < 900:
        time.sleep(30); zdjecie(f'pulpit-{int(time.time() - t0):03}')
else:
    for i in range(10):
        time.sleep(10)
        if g.poll() is not None: break
    zdjecie('1-menu')
    if g.poll() is None:
        xd('mousemove', '640', '464', 'click', '1'); time.sleep(6); zdjecie('2-po-kliknieciu')
        xd('type', 'zoom'); time.sleep(3); zdjecie('3-szukanie'); xd('key', 'Escape'); time.sleep(4); zdjecie('4-esc')
print('gra dzialala', int(time.time() - t0), 's, kod', g.poll())
if not proba and g.poll() is not None: bledy.append('gra sie zamknela')
g.kill(); serwer and serwer.kill()
for d in ('screenshots', 'crash-reports', 'logs'):
    if os.path.isdir(f'{gra}\\{d}'): shutil.copytree(f'{gra}\\{d}', f'{wyniki}\\{d}', dirs_exist_ok=True)
if os.path.isdir(gra + '\\crash-reports'): bledy.append('crash')
tekst = open(wyniki + '\\gra.log', encoding='utf-8', errors='replace').read()
if proba and 'KONIEC, bledow w fazach: 0' not in tekst: bledy.append('proba')
print('\n'.join(x for x in tekst.splitlines() if any(k in x for k in ('[proba]', 'Skip Client', 'skip-client', 'ERROR', 'Exception')))[:6000]); print('WYNIK:', bledy or 'dobrze'); sys.exit(bool(bledy))
