# Proba na Windowsie: otwarte okno starej wersji podmienia sie na nowa. GitHub jest tu podstawiony.
import hashlib, http.server, json, os, shutil, subprocess, sys, tempfile, threading, time, urllib.request

stary, nowy, wyniki = map(os.path.abspath, sys.argv[1:4])
nowe = open(nowy, 'rb').read()
zla_suma = True


class Github(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass

    def do_GET(self):
        kod, b = 200, b'{}'
        if self.path == '/pliki/Skip-Launcher.exe': b = nowe
        elif '/releases?' in self.path:
            suma = '0' * 64 if zla_suma else hashlib.sha256(nowe).hexdigest()
            b = json.dumps([{'tag_name': 'launcher-v99.0.0', 'draft': False, 'prerelease': False, 'assets': [{
                'name': 'Skip-Launcher.exe', 'size': len(nowe), 'digest': 'sha256:' + suma, 'browser_download_url': adres + '/pliki/Skip-Launcher.exe'}]}]).encode()
        else: kod = 404
        self.send_response(kod); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)


g = http.server.ThreadingHTTPServer(('127.0.0.1', 0), Github)
adres = f'http://127.0.0.1:{g.server_port}'
threading.Thread(target=g.serve_forever, daemon=True).start()

# exe lezy tam, gdzie u gracza: w Pobranych, ze spacja i polskimi literami w sciezce
folder = tempfile.mkdtemp(prefix='Zażółć ')
exe = os.path.join(folder, 'Skip-Launcher (1).exe'); shutil.copy(stary, exe)
env = dict(os.environ, SKIP_PROBA=adres, APPDATA=folder + '\\R', LOCALAPPDATA=folder + '\\L')
plik = folder + '\\L\\SkipLauncher\\adres.txt'
p = subprocess.Popen([exe], env=env)


def czekaj(co, ile=40):
    for _ in range(ile * 4):
        try:
            if w := co(): return w
        except (OSError, ValueError): pass
        time.sleep(.25)
    # co sie dzieje: log launchera, pliki, stan, procesy
    try: print('stan:', {k: v for k, v in stan(adres_okna()).items() if k in ('etap', 'co', 'postep', 'blad', 'szczegol', 'launcher', 'nowyLauncher')})
    except Exception as e: print('stan:', e)
    print('stary proces:', p.poll(), os.listdir(folder), os.listdir(os.path.dirname(plik)))
    print(open(os.path.dirname(plik) + '\\log.txt', encoding='utf-8').read())
    print(subprocess.run(['powershell', '-NoProfile', '-Command', 'Get-Process | Where-Object { $_.ProcessName -like "Skip-Launcher*" } | Format-Table Id, StartTime, MainWindowTitle'], capture_output=True, text=True).stdout)
    raise SystemExit('Nie doczekalem sie: ' + co.__name__)


def stan(u):
    with urllib.request.urlopen(u + 'api/zdarzenia', timeout=5) as r: return json.loads(r.readline()[6:])


def adres_okna(): return open(plik).read()
u = czekaj(adres_okna)
def propozycja(): return stan(u)['nowyLauncher'] == '99.0.0'
czekaj(propozycja); time.sleep(6)

urllib.request.urlopen(u + 'api/zaktualizuj', data=b'')
def odrzucona_zla_suma(): return stan(u)['blad'] == 'suma' and 'zrodlo' not in stan(u)['szczegol']
czekaj(odrzucona_zla_suma); assert open(exe, 'rb').read() == open(stary, 'rb').read()

zla_suma = False
urllib.request.urlopen(u + 'api/zaktualizuj', data=b'')
def nowe_okno(): return adres_okna() != u and stan(adres_okna())['etap'] == 'gotowy'
czekaj(nowe_okno)
def stare_zamkniete(): return p.poll() is not None
czekaj(stare_zamkniete)
def posprzatane(): return not [x for x in os.listdir(folder) if x.endswith(('.stary', '.nowy'))]
czekaj(posprzatane); time.sleep(6)
assert open(exe, 'rb').read() == nowe
tytuly = subprocess.run(['powershell', '-NoProfile', '-Command', 'Get-Process | Where-Object { $_.ProcessName -like "Skip-Launcher*" } | ForEach-Object { $_.MainWindowTitle }'],
                        capture_output=True, text=True).stdout.split('\n')
print('okna:', [x.strip() for x in tytuly if x.strip()], 'wersja:', stan(adres_okna())['launcher'], file=(f := open(os.path.join(wyniki, 'aktualizacja.txt'), 'w')))
f.close(); print(open(os.path.join(wyniki, 'aktualizacja.txt')).read())
subprocess.run(['taskkill', '/f', '/im', os.path.basename(exe)], capture_output=True)
if [x.strip() for x in tytuly if x.strip()] != ['Skip Launcher']: raise SystemExit('Po aktualizacji mialo byc jedno okno')
