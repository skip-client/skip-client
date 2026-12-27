#!/usr/bin/env python3
"""Odpala stara gre dokladnie tak, jak zrobilby to launcher: pliki od Mojang, profil Legacy Fabric albo Forge (forge-<wersja>) i mody z folderu mods.
odpal.py <wersja gry> <wersja loadera> <java> <folder gry> <mod.jar>..."""
import concurrent.futures as cf, hashlib, json, os, shutil, subprocess, sys, urllib.request, zipfile

mc, loader, java, gra, *mody = sys.argv[1:]
KESZ = os.path.expanduser('~/.cache/skip-gra'); os.makedirs(KESZ, exist_ok=True)

def pobierz(url, gdzie, sha=None):
    if not (os.path.exists(gdzie) and (not sha or hashlib.sha1(open(gdzie, 'rb').read()).hexdigest() == sha)):
        os.makedirs(os.path.dirname(gdzie), exist_ok=True)
        for raz in range(4):
            try:
                d = urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'skip-client'}), timeout=60).read(); break
            except Exception as e:
                if raz == 3: raise RuntimeError(f'{url}: {e}')
        open(gdzie, 'wb').write(d)
    return gdzie

def spis(url, nazwa): return json.load(open(pobierz(url, f'{KESZ}/{nazwa}')))

wersje = spis('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json', 'wersje.json')['versions']
w = spis(next(x['url'] for x in wersje if x['id'] == mc), f'{mc}.json')
if loader.startswith('forge-'):
    n = f'{mc}-{loader[6:]}-{mc}'
    forge = pobierz(f'https://maven.minecraftforge.net/net/minecraftforge/forge/{n}/forge-{n}-universal.jar', f'{KESZ}/forge-{n}.jar')
    f = json.loads(zipfile.ZipFile(forge).read('version.json'))
    f['libraries'] = [l for l in f['libraries'] if l.get('clientreq', True) and not l['name'].startswith('net.minecraftforge:forge:')]
    for l in f['libraries']: l['url'] = 'https://maven.minecraftforge.net/' if 'minecraftforge' in l.get('url', '') else 'https://libraries.minecraft.net/'
else: forge, f = None, spis(f'https://meta.legacyfabric.net/v2/versions/loader/{mc}/{loader}/profile/json', f'{mc}-fabric-{loader}.json')
cp, natywne = [forge] if forge else [], f'{KESZ}/natywne-{mc}'
os.makedirs(natywne, exist_ok=True)
moje = {tuple(l['name'].split(':')[:2]) for l in f['libraries']}

def pasuje(l):
    ok = not l.get('rules')
    for r in l.get('rules', []):
        if r.get('os', {}).get('name', 'linux') == 'linux': ok = r['action'] == 'allow'
    return ok

for l in f['libraries']:
    g, a, v = l['name'].split(':')[:3]
    p = f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}.jar"
    cp.append(pobierz(l.get('url', 'https://maven.fabricmc.net/') + p, f'{KESZ}/libraries/{p}'))
for l in filter(pasuje, w['libraries']):
    d = l['downloads']
    if 'artifact' in d and tuple(l['name'].split(':')[:2]) not in moje: cp.append(pobierz(d['artifact']['url'], f"{KESZ}/libraries/{d['artifact']['path']}", d['artifact']['sha1']))
    n = l.get('natives', {}).get('linux')
    if n:
        k = d['classifiers'][n]
        with zipfile.ZipFile(pobierz(k['url'], f"{KESZ}/libraries/{k['path']}", k['sha1'])) as z:
            for x in z.namelist():
                if x.endswith('.so'): z.extract(x, natywne)
k = w['downloads']['client']
cp.append(pobierz(k['url'], f'{KESZ}/{mc}.jar', k['sha1']))
i = w['assetIndex']
zas = f'{KESZ}/assets'
obiekty = json.load(open(pobierz(i['url'], f"{zas}/indexes/{i['id']}.json", i['sha1'])))['objects']
with cf.ThreadPoolExecutor(24) as p:
    list(p.map(lambda o: pobierz(f"https://resources.download.minecraft.net/{o['hash'][:2]}/{o['hash']}", f"{zas}/objects/{o['hash'][:2]}/{o['hash']}"), obiekty.values()))

shutil.rmtree(gra, ignore_errors=True); os.makedirs(f'{gra}/mods')
opcje = ['-Dmixin.debug.countInjections=true'] if forge and len(mody) < 3 else [] # w wydaniu brak miejsca na wstrzykniecie nie wywala gry, a w probie ma byc bledem. Cudzych modow to nie dotyczy
for m in mody: shutil.copy(m, f'{gra}/mods')
# maly serwer obok, zeby sprawdzic tez zwykle wejscie do gry wieloosobowej
k = w['downloads']['server']
srv = f'{gra}-serwer'; shutil.rmtree(srv, ignore_errors=True); os.makedirs(srv)
pobierz(k['url'], f'{KESZ}/{mc}-serwer.jar', k['sha1'])
open(f'{srv}/eula.txt', 'w').write('eula=true\n')
open(f'{srv}/server.properties', 'w').write('online-mode=false\nlevel-type=FLAT\nspawn-monsters=false\nmotd=Proba\nview-distance=4\n')
serwer = subprocess.Popen([java, '-Xmx1G', '-jar', f'{KESZ}/{mc}-serwer.jar', 'nogui'], cwd=srv, stdin=subprocess.PIPE, stdout=open(f'{srv}/serwer.log', 'w'), stderr=subprocess.STDOUT)

cmd = [java, '-Xmx2G', *opcje, f'-Djava.library.path={natywne}', '-cp', ':'.join(cp), f['mainClass'], '--username', 'Player0', '--version', mc, '--gameDir', os.path.abspath(gra), '--assetsDir', zas,
       '--assetIndex', i['id'], '--uuid', '0' * 32, '--accessToken', '0', '--userProperties', '{}', '--userType', 'legacy', '--width', '1280', '--height', '720'] + (['--tweakClass', 'net.minecraftforge.fml.common.launcher.FMLTweaker'] if forge else [])
print('odpalam', mc, f['mainClass'], len(cp), 'bibliotek', flush=True)
kod = subprocess.run(['xvfb-run', '-a', '-s', '-screen 0 1280x720x24 +extension RANDR'] + cmd, cwd=gra, env={**os.environ, 'ALSOFT_DRIVERS': 'null'}).returncode
serwer.kill()
print(open(f'{srv}/serwer.log').read()[-3000:])
sys.exit(kod)
