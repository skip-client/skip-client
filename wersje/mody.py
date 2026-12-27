#!/usr/bin/env python3
"""Pobiera mody z Modrinth razem z tym, czego potrzebuja, tak jak robi to Skip Launcher. mody.py <wersja gry> <folder> <mod>..."""
import json, os, sys, urllib.error, urllib.parse, urllib.request

mc, gdzie, *chce = sys.argv[1:]
mc, forge = mc.removesuffix('-forge'), mc.endswith('-forge')
loadery = ['forge'] if forge else ['legacy-fabric', 'fabric'] if mc == '1.8.9' else ['fabric']
os.makedirs(gdzie, exist_ok=True)

def api(p): return json.load(urllib.request.urlopen(urllib.request.Request('https://api.modrinth.com/v2/' + p, headers={'User-Agent': 'skip-client build'}), timeout=60))

mam = {}
while chce:
    p, _, najnowsza = chce.pop(0).partition('@') # viafabric@nowa = takze wersja alfa
    try: l = api(f'project/{p}/version?' + urllib.parse.urlencode({'loaders': json.dumps(loadery), 'game_versions': json.dumps([mc])}))
    except urllib.error.HTTPError as e:
        if e.code != 404: raise
        l = []
    if not l:
        print('BRAK', p); continue
    w = l[0] if najnowsza else next((x for x in l if x['version_type'] == 'release'), l[0])
    if w['project_id'] in mam: continue
    mam[w['project_id']] = w
    f = next((x for x in w['files'] if x['primary']), w['files'][0])
    open(os.path.join(gdzie, f['filename'].replace(' ', '-')), 'wb').write(urllib.request.urlopen(urllib.request.Request(f['url'], headers={'User-Agent': 'skip-client build'}), timeout=120).read())
    print(p, w['version_number'], w['version_type'], f['filename'], flush=True)
    for d in w['dependencies']:
        if d['dependency_type'] != 'required': continue
        if d['version_id']: # konkretna wersja wygrywa z najnowsza, np. Iris chce swojego Sodium
            v = api('version/' + d['version_id'])
            if mc in v['game_versions'] and v['project_id'] not in mam:
                mam[v['project_id']] = v
                f = v['files'][0]
                open(os.path.join(gdzie, f['filename'].replace(' ', '-')), 'wb').write(urllib.request.urlopen(urllib.request.Request(f['url'], headers={'User-Agent': 'skip-client build'}), timeout=120).read())
                print('  ', v['name'], f['filename'], flush=True)
        elif d['project_id'] and d['project_id'] not in mam: chce.append(d['project_id'])
