import ctypes, ctypes.wintypes as wt, json, os, subprocess, sys, time, urllib.request, winreg, shutil, glob, struct, traceback
u=ctypes.windll.user32; u.SetProcessDpiAwarenessContext(ctypes.c_void_p(-4)); W=os.path.abspath('wyniki'); os.makedirs(W,exist_ok=True); PREF=sys.argv[1]
def rozdz(w,h):
    class DM(ctypes.Structure): _fields_=[('dev',ctypes.c_wchar*32),('spec',wt.WORD),('drv',wt.WORD),('size',wt.WORD),('extra',wt.WORD),('fields',wt.DWORD),('x',ctypes.c_long),('y',ctypes.c_long),('ori',wt.DWORD),('fix',wt.DWORD),('c1',ctypes.c_short),('c2',ctypes.c_short),('c3',ctypes.c_short),('c4',ctypes.c_short),('c5',ctypes.c_short),('form',ctypes.c_wchar*32),('log',wt.WORD),('bpp',wt.DWORD),('pw',wt.DWORD),('ph',wt.DWORD),('fl',wt.DWORD),('freq',wt.DWORD),('r',wt.DWORD*8)]
    d=DM(); d.size=ctypes.sizeof(DM); u.EnumDisplaySettingsW(None,-1,ctypes.byref(d)); print('bylo',d.pw,d.ph); tryby=set(); i=0
    while u.EnumDisplaySettingsW(None,i,ctypes.byref(d)): tryby.add((d.pw,d.ph)); i+=1
    print('tryby',sorted(tryby)); u.EnumDisplaySettingsW(None,-1,ctypes.byref(d)); d.pw,d.ph=w,h; d.fields=0x180000; print('zmiana',u.ChangeDisplaySettingsW(ctypes.byref(d),0)); time.sleep(2)
def skala(ile):
    n,m=ctypes.c_uint32(),ctypes.c_uint32(); print('bufory',u.GetDisplayConfigBufferSizes(2,ctypes.byref(n),ctypes.byref(m)),n.value,m.value)
    p=(ctypes.c_ubyte*(72*n.value))(); q=(ctypes.c_ubyte*(64*m.value))(); print('konfig',u.QueryDisplayConfig(2,ctypes.byref(n),p,ctypes.byref(m),q,None)); lo,hi,ID=struct.unpack_from('<IiI',bytes(p),0)
    g=ctypes.create_string_buffer(struct.pack('<iIIiIiii',-3,32,lo,hi,ID,0,0,0)); print('odczyt',u.DisplayConfigGetDeviceInfo(g),struct.unpack('<iIIiIiii',g.raw[:32])); mi,cur,ma=struct.unpack('<iIIiIiii',g.raw[:32])[5:]
    L=[100,125,150,175,200,225,250,300,350]; cel=L.index(ile)+mi; cel=min(ma,cel); s=ctypes.create_string_buffer(struct.pack('<iIIiIi',-4,24,lo,hi,ID,cel)); print('ustaw',cel,u.DisplayConfigSetDeviceInfo(s)); time.sleep(4)
def reg(k,n,v,t=winreg.REG_DWORD):
    with winreg.CreateKey(winreg.HKEY_CURRENT_USER,k) as h: winreg.SetValueEx(h,n,0,t,v)
from PIL import ImageGrab
import win32gui, win32con, win32api, win32com.client, win32process
def ramka(h): r=wt.RECT(); ctypes.windll.dwmapi.DwmGetWindowAttribute(wt.HWND(h),9,ctypes.byref(r),16); return [r.left,r.top,r.right,r.bottom]
OPIS={}
def zdj(n,h=None,**k): ImageGrab.grab().save(f'{W}/{PREF}-{n}.png'); OPIS[n]=dict(okno=ramka(h) if h else None,**k); print('zdjecie',n,OPIS[n],flush=True); json.dump(OPIS,open(f'{W}/{PREF}-opis.json','w'),indent=1)
def okna(): o=[]; win32gui.EnumWindows(lambda h,_: o.append((h,win32gui.GetWindowText(h),win32gui.GetClassName(h))) if win32gui.IsWindowVisible(h) else None,None); return o
def krok(f):
    print('krok',f.__name__,flush=True)
    try: f()
    except Exception: traceback.print_exc(); print('PADLO',f.__name__,flush=True)
print('start',flush=True); krok(lambda: rozdz(1920,1080)); krok(lambda: skala(175)); print('ekran',ImageGrab.grab().size)
A=r'Software\Microsoft\Windows\CurrentVersion\Explorer'; reg(A+r'\Advanced','HideFileExt',0); reg(A+r'\Advanced','Hidden',1); reg(A+r'\AutoComplete','AutoSuggest','no',winreg.REG_SZ); reg(A+r'\Modules\GlobalSettings\Sizer','PageSpaceControlSizer',bytes([0xA0,0,0,0,0,0,0,0,0,0,0,0,0xEC,3,0,0]),winreg.REG_BINARY)
reg(r'Software\Microsoft\Windows\CurrentVersion\Themes\Personalize','AppsUseLightTheme',1)
MC=os.environ['APPDATA']+r'\.minecraft'
for d in 'assets','libraries','logs','mods','resourcepacks','saves','screenshots','versions','config': os.makedirs(MC+'\\'+d,exist_ok=True)
json.dump({'profiles':{},'settings':{},'version':3},open(MC+r'\launcher_profiles.json','w')); open(MC+r'\options.txt','w').write('lang:pl_pl\n')
P=os.path.expanduser('~\\Pobrane'); os.makedirs(P,exist_ok=True)
def pobierz(url,o): r=urllib.request.Request(url,headers={'User-Agent':'skip-client/skip-client (tutorial)'}); open(o,'wb').write(urllib.request.urlopen(r).read())
def js(url): return json.load(urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'skip-client/skip-client (tutorial)'})))
def pliki():
    pobierz('https://github.com/skip-client/skip-client/releases/download/v2.10.0/skip-client-2.10.0.jar',P+r'\skip-client-2.10.0.jar')
    v=js('https://api.modrinth.com/v2/project/fabric-api/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D')[0]['files'][0]; pobierz(v['url'],P+'\\'+v['filename']); i=js('https://meta.fabricmc.net/v2/versions/installer')[0]; print(v['filename'],i); pobierz(i['url'],'instalator.jar')
krok(pliki)
subprocess.run('taskkill /f /im explorer.exe',shell=True); time.sleep(2); subprocess.Popen('explorer.exe'); time.sleep(8)
sh=win32com.client.Dispatch('Shell.Application'); sh.MinimizeAll(); time.sleep(2); print([x for x in okna() if x[1]]); zdj('pulpit')
def instalator():
    subprocess.run(['javac','-encoding','UTF-8','-cp','instalator.jar','film/Okno.java','-d','kl'],check=True); d=dict(PREF=PREF); p=subprocess.Popen(['java','-Duser.language=pl','-Duser.country=PL','-Dfile.encoding=UTF-8','-cp','instalator.jar;kl','Okno'])
    for k in range(5):
        t=time.time()
        while not os.path.exists(f'inst{k}.gotowe'):
            time.sleep(.1)
            if time.time()-t>90 or p.poll() is not None: raise Exception(f'instalator stoi na {k}')
        o=[x for x in okna() if x[2].startswith('SunAwt') and x[1]]; print(o); wer=lambda n:[int(x) for x in open(n+'.rect').read().split()] if os.path.exists(n+'.rect') else None
        if o:
            try: win32gui.SetForegroundWindow(o[0][0])
            except Exception as e: print(e)
        time.sleep(.5); zdj(f'inst{k}',o[-1][0] if o else None,wersja=wer('wersja'),guzik=wer('guzik'),dialog=wer('dialog'),wszystkie=[[x[1],ramka(x[0])] for x in o]); open(f'inst{k}.dalej','w').close()
    p.wait(20); print(os.listdir(MC+r'\versions'),open(MC+r'\launcher_profiles.json').read()[:300])
krok(instalator)
def uruchom():
    sh.MinimizeAll(); time.sleep(1); win32api.keybd_event(0x5B,0,0,0); win32api.keybd_event(0x52,0,0,0); win32api.keybd_event(0x52,0,2,0); win32api.keybd_event(0x5B,0,2,0); time.sleep(2.5)
    h=[x for x in okna() if x[2]=='#32770' and x[1]]; print(h)
    if not h: sh.FileRun(); time.sleep(2); h=[x for x in okna() if x[2]=='#32770' and x[1]]; print(h)
    h=h[0][0]; e=win32gui.FindWindowEx(h,0,'ComboBox',None); e2=win32gui.FindWindowEx(e,0,'Edit',None) or e; ok=win32gui.GetDlgItem(h,1); T=r'%appdata%\.minecraft'
    r=lambda q:list(win32gui.GetWindowRect(q)); win32gui.SendMessage(e2,0xB1,0,-1); win32gui.SendMessage(e2,win32con.WM_CHAR,8,1)
    for i in range(len(T)+1): (i and win32gui.SendMessage(e2,win32con.WM_CHAR,ord(T[i-1]),1)); time.sleep(.2); zdj(f'run{i:02}',h,ok=r(ok),pole=r(e2))
    win32gui.PostMessage(ok,0xF5,0,0); time.sleep(4)
krok(uruchom)
def okno_folderu(sciezka,w,hh,ikona=96):
    for x in list(sh.Windows()):
        try: x.Quit()
        except Exception: pass
    time.sleep(1); sh.Open(sciezka); time.sleep(4); x=[q for q in sh.Windows()][-1]; h=x.HWND; win32gui.ShowWindow(h,1); win32gui.SetWindowPos(h,0,60,60,w,hh,0); x.Document.CurrentViewMode=1; x.Document.IconSize=ikona; time.sleep(1.5); return x,h
def zazn(x,nazwy):
    d=x.Document
    for i,n in enumerate(nazwy): d.SelectItem(d.Folder.ParseName(n),1|(4 if i==0 else 0)|8)
def poz(x):
    # polozenie ikon przez UI Automation
    import uiautomation as a; o=a.ControlFromHandle(x.HWND); r={}
    for c,_ in a.WalkControl(o,maxDepth=12):
        if c.ControlTypeName=='ListItemControl': b=c.BoundingRectangle; r[c.Name]=[b.left,b.top,b.right,b.bottom]
    return r
def foldery():
    J=sorted(os.listdir(P)); print(J); S=dict(w=1130,hh=960)
    x,h=okno_folderu(MC,**S); zdj('mc',h,poz=poz(x)); zazn(x,['mods']); time.sleep(.6); zdj('mc-mods',h)
    x,h=okno_folderu(MC+r'\mods',1130,700); zdj('mods0',h,poz=poz(x)); 
    x,h=okno_folderu(P,1130,700); zdj('pob0',h,poz=poz(x)); zazn(x,J); time.sleep(.6); zdj('pob1',h,poz=poz(x))
    for j in J: shutil.move(P+'\\'+j,MC+'\\mods\\'+j)
    time.sleep(2); zdj('pob2',h); x,h=okno_folderu(MC+r'\mods',1130,700); zdj('mods1',h,poz=poz(x)); zazn(x,J); time.sleep(.6); zdj('mods2',h)
krok(foldery)
def strony():
    from playwright.sync_api import sync_playwright
    with sync_playwright() as p:
        b=p.chromium.launch(channel='msedge')
        for sz,n0 in ((720,''),(1000,'s')):
            c=b.new_context(viewport={'width':sz,'height':int(sz*16/9)},device_scale_factor=1080/sz,locale='pl-PL'); s=c.new_page()
            for n,url in ('fabric','https://fabricmc.net/use/installer/'),('api','https://modrinth.com/mod/fabric-api/versions?g=1.21.11&l=fabric'),('api2','https://modrinth.com/mod/fabric-api'):
                try: s.goto(url,wait_until='load',timeout=45000)
                except Exception as e: print(n,e)
                s.wait_for_timeout(5000); s.screenshot(path=f'{W}/www-{n}{n0}.png'); L=s.evaluate("()=>[...document.querySelectorAll('a,button')].map(e=>{const r=e.getBoundingClientRect();return [e.innerText.trim().slice(0,60),e.getAttribute('aria-label')||'',(e.href||'').slice(0,140),r.x,r.y,r.width,r.height]}).filter(e=>e[5]>0&&e[4]<1800)"); json.dump(L,open(f'{W}/www-{n}{n0}.json','w'),indent=0); print(n,s.title(),s.url)
        b.close()
if PREF=='en': krok(strony)
