'use strict';
{
let stan=null,karta='graj',en=false;const T=(p,e)=>en?e:p;
const api=(co,dane)=>fetch('api/'+co,{method:'POST',headers:{'Content-Type':'application/json'},body:dane?JSON.stringify(dane):null}).then(r=>r.json());

/* ---------- postac ---------- */
let widac=true,ciagne=null,ost=0,poprz=0,pauza=0;const scena=$('scena');
const losuj=()=>{for(const k in UBRANIA){const l=UBRANIA[k].filter(x=>x!==mam[k]);mam[k]=l[Math.random()*l.length|0]}try{localStorage.setItem('ubranie',JSON.stringify(mam))}catch{}};
try{const u=JSON.parse(localStorage.getItem('ubranie')||'{}');for(const k in UBRANIA)if(UBRANIA[k].includes(u[k]))mam[k]=u[k]}catch{}
scena.onpointerdown=e=>{ciagne=[e.clientX,kat,0];scena.setPointerCapture(e.pointerId)};
scena.onpointermove=e=>{if(ciagne){const d=e.clientX-ciagne[0];ciagne[2]=Math.max(ciagne[2],Math.abs(d));kat=ciagne[1]+d*.6}};
scena.onpointerup=scena.onpointercancel=e=>{if(ciagne&&ciagne[2]<4&&e.type==='pointerup')losuj();ciagne=null;pauza=performance.now()+2500};
if(!gotuj())gl0.replaceWith(el('img',{id:'postac',src:'img/postac.webp',alt:''}));
gl0.addEventListener('webglcontextlost',e=>e.preventDefault());gl0.addEventListener('webglcontextrestored',gotuj);
function klatka(t){
	const dt=Math.min(.05,(t-poprz)/1000);poprz=t;
	if(karta==='graj'){if(!ciagne&&!spokoj&&t>pauza)kat+=dt*12;rysuj(spokoj?0:t/1000)}
	if(!spokoj&&t-ost>83&&K){ost=t;maluj(t)}
	requestAnimationFrame(klatka)}
requestAnimationFrame(klatka);

/* ---------- karty ---------- */
const karty=[...$('karty').children];
function pokaz(k,f){karta=k;for(const b of karty){const o=b.dataset.karta===k;b.setAttribute('aria-selected',o);b.tabIndex=o?0:-1;$(b.dataset.karta).hidden=!o;if(o&&f)b.focus()}if(k==='dodatki')moje()}
karty.forEach((b,i)=>{b.onclick=()=>pokaz(b.dataset.karta);b.onkeydown=e=>{const d={ArrowRight:1,ArrowLeft:-1}[e.key];if(d){e.preventDefault();pokaz(karty[(i+d+karty.length)%karty.length].dataset.karta,1)}}});

/* ---------- graj ---------- */
const TRWA=['sprawdzam','pobieram','odpalam','zamykam'];
const BLEDY={
	minecraft:()=>[T('Najpierw potrzebny jest launcher Minecrafta. Zainstaluj go, zaloguj się i włącz choć raz, a potem wróć tutaj.','You need the Minecraft Launcher first. Install it, sign in and open it once, then come back.'),['launcher',T('Otwórz albo pobierz launcher','Open or get the launcher')]],
	internet:()=>[T('Nie ma internetu albo serwer nie odpowiada. Sprawdź połączenie i kliknij jeszcze raz.','No internet, or the server does not respond. Check your connection and try again.')],
	serwer:()=>[T('Serwer z modami ma teraz problem. Spróbuj za chwilę.','The mod server has a problem right now. Try again in a moment.')],
	brak:()=>[T('Nie znalazłem potrzebnego pliku w sieci. Zajrzyj do logu.','A file the launcher needs is missing online. Check the log.'),['log',T('Otwórz log','Open log')]],
	suma:()=>[T('Pobrany plik jest inny, niż powinien, więc go nie wgrałem. Spróbuj jeszcze raz.','The downloaded file is not what it should be, so it was not installed. Try again.'),['log',T('Otwórz log','Open log')]],
	zajety:()=>[T('Gra trzyma stare pliki. Zamknij Minecrafta i kliknij jeszcze raz.','The game is still using the old files. Close Minecraft and try again.')],
	profil:()=>[T('Plik z profilami launchera Minecrafta jest uszkodzony, więc go nie ruszam. Otwórz launcher, zamknij go i spróbuj jeszcze raz.','The Minecraft Launcher profile file is damaged, so I left it alone. Open and close that launcher, then try again.'),['log',T('Otwórz log','Open log')]],
	start:()=>[T('Mody są gotowe, ale nie udało się otworzyć launchera Minecrafta. Włącz go sam i wybierz profil Skip Client.','The mods are ready, but the Minecraft Launcher did not open. Start it yourself and pick the Skip Client profile.')],
	folder:()=>[T('Nie mogę podmienić pliku launchera w tym folderze. Przenieś go na przykład na Pulpit i spróbuj jeszcze raz.','Cannot replace the launcher file in this folder. Move it, for example to the Desktop, and try again.')],
	zapis:()=>[T('Nie mogę zapisać plików w folderze gry. Sprawdź, czy jest miejsce na dysku.','Cannot save files in the game folder. Check if there is space on the disk.'),['log',T('Otwórz log','Open log')]],
	inny:()=>[T('Coś poszło nie tak. Szczegóły są w logu.','Something went wrong. The log has the details.'),['log',T('Otwórz log','Open log')]]};
function graj(){
	const s=stan,trwa=TRWA.includes(s.etap),p=$('play');p.classList.toggle('trwa',trwa);p.setAttribute('aria-disabled',trwa);
	$('pasek').style.width=trwa?s.postep*100+'%':'0';
	$('playTekst').textContent=s.etap==='sprawdzam'?T('Sprawdzam wersje','Checking versions'):s.etap==='pobieram'?`${s.co} ${Math.round(s.postep*100)}%`:s.etap==='odpalam'?T('Otwieram launcher','Opening the launcher'):s.etap==='zamykam'?T('Włączam nową wersję','Starting the new version'):s.skip?T('Graj','Play'):T('Zainstaluj i graj','Install and play');
	if(!trwa)p.style.fontSize=s.skip?'':'24px';else p.style.fontSize='';
	$('wersja').textContent=`Minecraft ${s.gra}`+(s.skip?`, Skip Client ${s.skip}`:'');
	const i=[];
	if(s.etap==='blad'){const[t,b]=(BLEDY[s.blad]||BLEDY.inny)();i.push(el('p',{className:'bl',textContent:t}));if(b)i.push(el('button',{className:'maly',textContent:b[1],onclick:()=>api('otworz?co='+b[0])}))}
	else if(s.etap==='odpalone')i.push(el('p',{},T('Otworzył się launcher Minecrafta. Wybierz w nim profil ','The Minecraft Launcher is open. Pick the '),el('b',{textContent:'Skip Client'}),T(' i kliknij Graj. W grze menu jest pod prawym Shiftem.',' profile and press Play. In game, the menu is under Right Shift.')));
	else if(!trwa&&!s.minecraft&&s.co!=='usuniete'){const[t,b]=BLEDY.minecraft();i.push(el('p',{textContent:t}),el('button',{className:'maly',textContent:b[1],onclick:()=>api('otworz?co='+b[0])}))}
	else if(s.co==='naprawione')i.push(el('p',{textContent:T('Naprawione, wszystkie mody są świeżo pobrane.','Repaired, all mods were downloaded again.')}));
	else if(s.co==='usuniete')i.push(el('p',{textContent:T('Skip Client usunięty.','Skip Client removed.')}));
	else if(!trwa&&s.skip&&s.nowa&&s.nowa!==s.skip)i.push(el('p',{textContent:T(`Jest nowa wersja ${s.nowa}. Wgra się sama, gdy klikniesz Graj.`,`Version ${s.nowa} is out. It installs itself when you press Play.`)}));
	if(!trwa&&s.nowyLauncher)i.push(el('p',{textContent:T(`Jest nowy Skip Launcher ${s.nowyLauncher}.`,`Skip Launcher ${s.nowyLauncher} is out.`)}),el('button',{className:'maly',textContent:T('Zaktualizuj launcher','Update the launcher'),onclick:()=>api('zaktualizuj')}));
	for(const u of s.uwagi||[]){const[k,n]=u.split(':');
		if(k==='offline')i.push(el('p',{textContent:T('Nie udało się sprawdzić aktualizacji, grasz na tym, co masz.','Could not check for updates, you play with what you have.')}));
		if(k==='restart')i.push(el('p',{textContent:T('Launcher Minecrafta był już włączony. Jak nie widać w nim Skip Client, zamknij go i włącz ponownie.','The Minecraft Launcher was already open. If Skip Client is not there, close it and open it again.')}));
		if(k==='pominiete')i.push(el('p',{textContent:T(`${n} nie ma teraz wersji na ${s.gra}, więc go pominąłem.`,`${n} has no version for ${s.gra} right now, so it was skipped.`)}))}
	$('info').replaceChildren(...i);
	const w=s.dodatki.filter(d=>s.ust.dodatki[d.id]).map(d=>d.nazwa);
	$('skrot').textContent=w.length?T('Dodatki: ','Add-ons: ')+w.slice(0,2).join(', ')+(w.length>2?T(` i jeszcze ${w.length-2}`,` and ${w.length-2} more`):''):T('Bez dodatków','No add-ons')}
$('play').onclick=()=>{if(stan&&!TRWA.includes(stan.etap))api('graj')};
$('skrot').onclick=()=>pokaz('dodatki',1);

/* ---------- dodatki ---------- */
const GRUPY=[['fps','Więcej FPS','More FPS'],['wyglad','Wygląd','Looks'],['gra','Granie','Playing']];
function dodatki(){
	const mam=document.activeElement&&document.activeElement.dataset.id;
	$('lista').replaceChildren(...GRUPY.flatMap(([g,p,e])=>[el('h3',{textContent:T(p,e)}),el('div',{className:'siatka'},...stan.dodatki.filter(d=>d.grupa===g).map(d=>{const w=stan.wersje[d.nazwa],b=el('button',{className:'dod',role:'switch','aria-checked':!!stan.ust.dodatki[d.id],onclick(){api('ustaw',{dodatki:{[d.id]:!stan.ust.dodatki[d.id]}})}},el('span',{},el('strong',{textContent:d.nazwa}),...(w?[el('em',{textContent:w.replace(/^mc[\d.]+-|[+-]?(mc)?1\.21\.11|[+-]fabric/g,'').replace(/^[+-]|[+-]$/g,'')})]:[])),el('i',{className:'suwak'}),el('small',{textContent:d.opis[+en]}));b.dataset.id=d.id;return b}))]));
	if(mam){const b=document.querySelector(`[data-id="${mam}"]`);if(b)b.focus()}}
async function moje(){const l=await fetch('api/moje').then(r=>r.json()).catch(()=>[]);$('mojeTekst').textContent=l.length?l.join(', '):T('Wrzuć tu pliki .jar, wczytają się razem ze Skip Client.','Drop .jar files here, they load together with Skip Client.')}
addEventListener('focus',()=>{api('odswiez');if(karta==='dodatki')moje()});

/* ---------- ustawienia ---------- */
let ramCzas=0;
$('ram').oninput=()=>{$('ramIle').textContent=$('ram').value+' GB';clearTimeout(ramCzas);ramCzas=setTimeout(()=>{ramCzas=0;api('ustaw',{ram:+$('ram').value})},250)};
for(const b of $('jezyki').children)b.onclick=()=>api('ustaw',{jezyk:b.dataset.j});
document.querySelectorAll('[data-otworz]').forEach(b=>b.onclick=()=>api('otworz?co='+b.dataset.otworz));
$('napraw').onclick=()=>{pokaz('graj');api('napraw')};
$('usun').onclick=()=>$('pytanie').showModal();$('nie').onclick=()=>$('pytanie').close();$('tak').onclick=()=>{$('pytanie').close();pokaz('graj');api('usun')};
function ustawienia(){
	const s=stan,gora=s.ramCaly?Math.max(2,Math.min(16,s.ramCaly-2)):16;$('ram').max=gora;
	if(!ramCzas){$('ram').value=s.ust.ram;$('ramIle').textContent=s.ust.ram+' GB'}
	$('ramTekst').textContent=(s.ramCaly?T(`Ten komputer ma ${s.ramCaly} GB. `,`This computer has ${s.ramCaly} GB. `):'')+T('Zwykle wystarczą 4 GB, więcej daj przy shaderach.','4 GB is usually enough, give more for shaders.');
	for(const b of $('jezyki').children)b.setAttribute('aria-pressed',b.dataset.j===s.ust.jezyk);
	$('napraw').disabled=$('usun').disabled=TRWA.includes(s.etap);
	$('stopka').textContent=T(`Skip Launcher ${s.launcher}. Fanowski program, nie jest powiązany z Mojang ani Microsoftem. Nie widzi Twojego hasła, logujesz się w zwykłym launcherze.`,`Skip Launcher ${s.launcher}. Fan-made, not associated with Mojang or Microsoft. It never sees your password, you sign in with the normal launcher.`)}

function wszystko(){
	const e=stan.ust.jezyk==='en';if(e!==en||!document.body.dataset.gotowe){en=e;document.body.dataset.gotowe=1;document.documentElement.lang=T('pl','en');document.querySelectorAll('[data-en]').forEach(x=>{x.dataset.pl??=x.textContent;x.textContent=en?x.dataset.en:x.dataset.pl});scena.title=T('Kliknij, żeby zmienić strój','Click to change the outfit');if(karta==='dodatki')moje()}
	graj();dodatki();ustawienia()}
pokaz('graj');
const zd=new EventSource('api/zdarzenia');zd.onmessage=e=>{stan=JSON.parse(e.data);wszystko()};
addEventListener('contextmenu',e=>e.preventDefault());addEventListener('wheel',e=>{if(e.ctrlKey)e.preventDefault()},{passive:false});
addEventListener('keydown',e=>{if(e.key==='F5'||(e.ctrlKey&&/^[rpsfg+=0-]$/i.test(e.key)))e.preventDefault()});
}
