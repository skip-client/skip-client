# Proba na Windowsie: prawdziwe okno (WebView2), prawdziwy Modrinth, Mojang i GitHub. Klikamy jak gracz i robimy zdjecia.
import glob, json, os, shutil, subprocess, sys, tempfile, time, urllib.request
from playwright.sync_api import sync_playwright

exe, wyniki = map(os.path.abspath, sys.argv[1:3])
bledy = []


def ok(co, tak, *wiecej):
    print('OK  ' if tak else 'ZLE ', co, *([] if tak else wiecej), flush=True)
    if not tak: bledy.append(co)


folder = tempfile.mkdtemp(prefix='Zażółć ')
mc, dane = folder + '\\R\\.minecraft', folder + '\\L\\SkipLauncher'
os.makedirs(mc + '\\screenshots'); os.makedirs(folder + '\\L')
open(mc + '\\launcher_profiles.json', 'w').write('{"profiles":{}}')
open(mc + '\\options.txt', 'w').write('version:4671\nresourcePacks:["vanilla"]\n')
for i, f in enumerate(glob.glob('strona/img/*.webp')[:0] + ['launcher/ui/img/ikona.png']): shutil.copy(f, mc + f'\\screenshots\\proba {i}.png')
env = dict(os.environ, APPDATA=folder + '\\R', LOCALAPPDATA=folder + '\\L', WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS='--remote-debugging-port=9333')
p = subprocess.Popen([exe], env=env)
ps = lambda c: subprocess.run(['powershell', '-NoProfile', '-Command', c], capture_output=True, text=True, encoding='utf-8', errors='replace').stdout.strip()

with sync_playwright() as w:
    for _ in range(60):
        try: b = w.chromium.connect_over_cdp('http://127.0.0.1:9333'); break
        except Exception as e: blad = e; time.sleep(.5)
    else:
        print(blad, p.poll(), ps('netstat -ano | Select-String 9333'))
        print(ps("Get-CimInstance Win32_Process -Filter \"Name='msedgewebview2.exe'\" | ForEach-Object { $_.CommandLine } | Select-Object -First 2"))
        print(open(dane + '\\log.txt', encoding='utf-8').read() if os.path.exists(dane) else os.listdir(folder))
        subprocess.run(['powershell', '-NoProfile', '-Command', "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $b=New-Object System.Drawing.Bitmap 1024,768; [System.Drawing.Graphics]::FromImage($b).CopyFromScreen(0,0,0,0,$b.Size); $b.Save('" + wyniki + "\\okno-start.png')"])
        raise SystemExit('okno nie odpowiada')
    while not (b.contexts and b.contexts[0].pages): time.sleep(.3)
    g = b.contexts[0].pages[0]
    konsola = []
    g.on('pageerror', lambda e: konsola.append(str(e))); g.on('console', lambda m: konsola.append(m.text + ' ' + m.location.get('url', '')) if m.type == 'error' and 'api/ikona' not in m.location.get('url', '') else None) # ikona, ktorej nie ma, zamienia sie w zastepcza
    def czekaj(js, sek=30): # bez wait_for_function, bo strona nie pozwala na eval
        for _ in range(sek * 4):
            try:
                if g.evaluate(js): return
            except Exception: pass # strona sie jeszcze laduje
            g.wait_for_timeout(250)
        raise AssertionError('nie doczekalem sie: ' + js)
    zdj = lambda n: (g.wait_for_timeout(500), g.screenshot(path=f'{wyniki}/okno-{n}.png'))
    karta = lambda i: g.click(f'#karty button:nth-child({i})')
    moje = lambda: json.loads(g.evaluate("wez('moje').then(JSON.stringify)"))
    czekaj("typeof gotowe!=='undefined'&&gotowe"); g.wait_for_timeout(2500)

    def dodaj(typ, szukaj):
        g.click(f'[data-w={typ}]'); g.fill('#szukaj', szukaj); g.wait_for_timeout(2500)
        t = g.locator('.traf').first; nazwa = t.locator('strong').inner_text(); zdj(typ)
        t.locator('.dodaj').click(); t.locator('.dodaj.jest').wait_for(timeout=60000)
        return nazwa

    karta(2)
    g.click('[data-w=mod]'); g.wait_for_timeout(3500); ok('popularne mody', g.locator('.traf').count() == 24, g.locator('.traf').count())
    ok('ikony modow', g.evaluate("[...document.querySelectorAll('.traf img.ikona')].filter(i=>i.complete&&i.naturalWidth).length") > 5); zdj('popularne')
    n = dodaj('mod', 'zoomify'); m = moje(); ok('mod z zaleznosciami', any(x['tytul'] == n for x in m) and any(x.get('dociag') for x in m), m)
    n = dodaj('resourcepack', 'faithful'); ok('paczka zasobow', any(x['typ'] == 'resourcepack' and x['wlaczony'] for x in moje()), moje())
    n = dodaj('shader', 'complementary'); ok('shader', any(x['typ'] == 'shader' and x['wlaczony'] for x in moje()) and g.evaluate('stan.ust.dodatki.iris'), moje())
    g.click('[data-w=moje]'); g.wait_for_timeout(2500); zdj('moje')

    karta(5); g.fill('#nick', 'Notch'); g.click('#wezSkin'); czekaj("stan.ust.nick==='Notch'", 30); ok('skin z Mojangu', True)
    g.click('#naStale'); czekaj('stan.naStale', 20)
    lnk = ps("$s=(New-Object -ComObject WScript.Shell).CreateShortcut([Environment]::GetFolderPath('Desktop')+'\\Skip Launcher.lnk'); $s.TargetPath")
    ok('skrot na pulpicie', lnk.endswith('SkipLauncher\\Skip-Launcher.exe'), lnk)
    ok('skrot w menu Start', ps("Test-Path ([Environment]::GetFolderPath('Programs')+'\\Skip Launcher.lnk')") == 'True')
    g.click('#zrobKopie'); g.locator('.kopia').first.wait_for(timeout=20000); ok('kopia ustawien', len(os.listdir(mc + '\\skip-launcher\\kopie')) == 1); zdj('ustawienia')

    karta(4); g.locator('.foto').first.click(); g.wait_for_timeout(500); g.click('#kopiuj'); g.wait_for_timeout(800)
    s = ps('Get-Clipboard -Format FileDropList | ForEach-Object { $_.FullName }'); ok('screen w schowku', s.endswith('proba 0.png'), s)
    g.click('#doKosza'); g.click('#tak'); g.wait_for_timeout(1500); ok('screen w koszu', not os.listdir(mc + '\\screenshots')); zdj('screeny')

    karta(3)
    for a in ('mc.hypixel.net', 'nie-ma-takiego-serwera.example'): g.fill('#adres', a); g.click('#nowySerwer button'); g.wait_for_timeout(800)
    g.wait_for_timeout(9000); zdj('serwery'); print('serwery:', [t.replace('\n', ' | ') for t in g.locator('.serw').all_inner_texts()])
    karta(1); zdj('graj')
    ok('skroty do serwerow', g.locator('.chip').count() >= 1)
    g.locator('.chip').first.click(); czekaj("stan.etap==='pobieram'&&stan.razem>0&&stan.jest>stan.razem/10", 200); zdj('pobieranie')
    czekaj("['blad','odpalone'].includes(stan.etap)", 420); zdj('po-graj')
    ok('zainstalowane', g.evaluate('stan.etap') == 'odpalone' and len(os.listdir(mc + '\\skip-launcher\\mods')) > 8, g.evaluate('stan.blad+" "+stan.szczegol'), os.listdir(mc + '\\skip-launcher\\mods'))
    ok('karteczka dla gry', open(mc + '\\skip-client\\wejdz.txt').read().startswith('mc.hypixel.net\n'))
    g.click('#wersja'); g.wait_for_timeout(2500); zdj('wersje'); g.locator('.wer', has_text='1.20.1').click(); czekaj("stan.gra==='1.20.1'", 20); zdj('1201'); ok('przelaczanie wersji', g.evaluate('!stan.zeSkipem&&stan.fabric') and not g.evaluate("$('wybor').open"))
    for m in ('aurora', 'nether'): g.evaluate(f"api('ustaw',{{motyw:'{m}'}})"); zdj('motyw-' + m)
    ok('bez bledow w oknie', not konsola, konsola)
    b.close()
print(open(dane + '\\log.txt', encoding='utf-8').read())
p.kill()
subprocess.run('del "%USERPROFILE%\\Desktop\\Skip Launcher.lnk"', shell=True)
open(wyniki + '/okno-bledy.txt', 'w', encoding='utf-8').write('\n'.join(bledy) or 'bez bledow')
if bledy: raise SystemExit(f'bledow: {len(bledy)}')
