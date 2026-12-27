import time
from playwright.sync_api import sync_playwright
U='https://skip-client.vercel.app/'
with sync_playwright() as p:
    for n,b,k in (('android',p.chromium,'Pixel 7'),('iphone',p.webkit,'iPhone 13'),('pc',p.chromium,None),('firefox',p.firefox,None)):
        try:
            br=b.launch(); d=p.devices[k] if k else {'viewport':{'width':1280,'height':800}}
            if n=='android': d={**d,'user_agent':d['user_agent']+' musical_ly_2023 BytedanceWebview/d8a21c6'} # przegladarka w TikToku
            g=br.new_context(**d,locale='pl-PL').new_page(); er=[]; zl=[]
            g.on('pageerror',lambda e:er.append(str(e))); g.on('response',lambda r:zl.append(f'{r.status} {r.url}') if r.status>=400 else None); g.on('requestfailed',lambda r:zl.append(f'padlo {r.url}'))
            t=time.time(); r=g.goto(U,wait_until='load',timeout=30000); ms=int((time.time()-t)*1000); g.wait_for_timeout(3000)
            print('##',n,r.status,ms,'ms |',g.title(),'|',g.inner_text('h1')[:80].replace('\n',' '),'|',g.inner_text('#stan')[:200].replace('\n',' '))
            print('   guziki',g.evaluate("[...document.querySelectorAll('[data-plik]')].map(a=>a.dataset.plik+' '+a.href)")); print('   bledy',er,zl)
            g.wait_for_timeout(3000); g.locator('#inne').scroll_into_view_if_needed(); print('   inne',g.inner_text('#inne p'),g.evaluate("[...document.querySelectorAll('#inneJary a')].map(a=>a.textContent+' '+a.href)")); g.locator('#inne').screenshot(path=f'inne-{n}.png')
            g.screenshot(path=f'{n}.png'); br.close()
        except Exception as e: print('##',n,'NIE DZIALA',str(e)[:400])
