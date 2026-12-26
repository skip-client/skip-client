'use strict';
// Wspolne rzeczy i ekran Graj.
let stan=null,karta='graj',en=false;const T=(p,e)=>en?e:p;
const api=(co,dane)=>fetch('api/'+co,{method:'POST',headers:{'Content-Type':'application/json'},body:dane?JSON.stringify(dane):null}).then(r=>r.json());
const wez=co=>fetch('api/'+co).then(r=>r.json());
const przyKarcie={},przyStanie=[],przyJezyku=[];

/* ---------- ikony z pikseli ---------- */
const PIKSELE={
	kosz:['...####...','##########','.#......#.','.#.#..#.#.','.#.#..#.#.','.#.#..#.#.','.#.#..#.#.','.#......#.','.########.'],
	lewo:['.....##','....##.','...##..','..##...','.##....','..##...','...##..','....##.','.....##'],
	dol:['#.....#','##...##','.##.##.','..###..','...#...'],
	prawo:['##.....','.##....','..##...','...##..','....##.','...##..','..##...','.##....','##.....'],
	klocek:['..######..','.#......#.','#........#','##########','#...##...#','#...##...#','#........#','#........#','##########'],
	serwer:['##########','#........#','#.##..##.#','#........#','##########','#........#','#.##..##.#','#........#','##########'],
	obraz:['##########','#........#','#.##.....#','#.##..#..#','#....###.#','#.#.#####.','#########.','#........#','##########']};
function ik(n){const w=PIKSELE[n],m=Math.max(w[0].length,w.length),x0=(m-w[0].length)/2,y0=(m-w.length)/2;let d='';w.forEach((r,y)=>[...r].forEach((c,x)=>{if(c==='#')d+=`M${x+x0} ${y+y0}h1v1h-1z`}));
	const s=document.createElementNS('http://www.w3.org/2000/svg','svg');s.setAttribute('viewBox',`0 0 ${m} ${m}`);s.setAttribute('aria-hidden','true');s.setAttribute('shape-rendering','crispEdges');const p=document.createElementNS(s.namespaceURI,'path');p.setAttribute('d',d);p.setAttribute('fill','currentColor');s.append(p);return s}
const zastepcza=n=>{const s=ik(n);s.setAttribute('class','ikona pix');return s};
function ikona(u,n){if(!u)return zastepcza(n);const i=el('img',{className:'ikona',alt:'',loading:'lazy',src:u.startsWith('data:')?u:'api/ikona?u='+encodeURIComponent(u)});i.onerror=()=>i.replaceWith(zastepcza(n));return i}
const guzikIk=(n,opis,f)=>{const b=el('button',{className:'ik',title:opis,'aria-label':opis,onclick:f});b.append(ik(n));return b};

/* ---------- komunikaty ---------- */
let toastCzas=0;function toast(t,zly){const o=$('toast');o.textContent=t;o.classList.toggle('zly',!!zly);o.hidden=false;clearTimeout(toastCzas);toastCzas=setTimeout(()=>o.hidden=true,zly?7000:3800)}
const KODY={
	internet:()=>T('Nie ma internetu albo serwer nie odpowiada. Spróbuj jeszcze raz.','No internet, or the server does not respond. Try again.'),
	serwer:()=>T('Serwer ma teraz problem. Spróbuj za chwilę.','The server has a problem right now. Try again in a moment.'),
	brak:()=>T(`Nie ma tego na Minecrafta ${stan.gra}.`,`There is no version for Minecraft ${stan.gra}.`),
	suma:()=>T('Pobrany plik był uszkodzony, więc go nie wgrałem. Spróbuj jeszcze raz.','The downloaded file was damaged, so it was not installed. Try again.'),
	zajety:()=>T('Gra trzyma ten plik. Zamknij Minecrafta i spróbuj jeszcze raz.','The game is using this file. Close Minecraft and try again.'),
	typ:()=>T('To nie jest mod do Fabrica, paczka zasobów ani shader.','This is not a Fabric mod, a resource pack or a shader.'),
	skip:()=>T('Skip Client już masz, launcher sam go aktualizuje.','You already have Skip Client, the launcher updates it.'),
	adres:()=>T('Ten adres serwera wygląda źle. Wpisz go na przykład tak: play.serwer.pl','This server address looks wrong. Type it like this: play.server.com'),
	nick:()=>T('Nie ma konta premium z takim nickiem.','There is no premium account with this name.'),
	skin:()=>T('Ten gracz nie ma własnego skina.','This player has no custom skin.'),
	pusto:()=>T('Nie ma jeszcze czego kopiować. Włącz najpierw grę.','There is nothing to back up yet. Start the game first.'),
	kopia:()=>T('Ta kopia jest uszkodzona, więc niczego nie zmieniłem.','This backup is damaged, so nothing was changed.'),
	zapis:()=>T('Nie mogę zapisać pliku. Sprawdź, czy jest miejsce na dysku.','Cannot save the file. Check if there is space on the disk.'),
	zajete:()=>T('Poczekaj, aż skończy się pobieranie.','Wait until the download finishes.'),
	inny:()=>T('Coś poszło nie tak. Szczegóły są w logu.','Something went wrong. The log has the details.')};
function zle(o){const[k,n]=(o.blad||'inny').split(':');toast(k==='kloci'?T(`Ten mod nie działa razem z ${n}.`,`This mod does not work together with ${n}.`):(KODY[k]||KODY.inny)(),1);return false}
const rob=(co,dane)=>api(co,dane).then(o=>o.ok||zle(o),()=>zle({}));
function zapytaj(tytul,tekst,tak,f,lagodne){$('pytTytul').textContent=tytul;$('pytTekst').textContent=tekst;$('tak').textContent=tak;$('tak').classList.toggle('zly',!lagodne);$('nie').textContent=T('Nie','No');$('tak').onclick=()=>{$('pytanie').close();f()};$('pytanie').showModal();$('nie').focus()}
$('nie').onclick=()=>$('pytanie').close();

/* ---------- postac ---------- */
let ciagne=null,poprz=0,pauza=0;const scena=$('scena');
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
	if(!spokoj&&t-ost>83&&K&&!$('podglad').open){ost=t;maluj(t)}
	requestAnimationFrame(klatka)}
requestAnimationFrame(klatka);

/* ---------- karty ---------- */
function zakladki(przyciski,wybor){przyciski.forEach((b,i)=>{b.onclick=()=>wybor(b);b.onkeydown=e=>{const d={ArrowRight:1,ArrowLeft:-1}[e.key];if(d){e.preventDefault();const n=przyciski[(i+d+przyciski.length)%przyciski.length];wybor(n);n.focus()}}})}
const zaznacz=(przyciski,ten)=>przyciski.forEach(b=>{b.setAttribute('aria-selected',b===ten);b.tabIndex=b===ten?0:-1});
const karty=[...$('karty').children];
function pokaz(k){karta=k;zaznacz(karty,karty.find(b=>b.dataset.karta===k));for(const b of karty)$(b.dataset.karta).hidden=b.dataset.karta!==k;if(przyKarcie[k])przyKarcie[k]()}
zakladki(karty,b=>pokaz(b.dataset.karta));

/* ---------- graj ---------- */
const TRWA=['sprawdzam','pobieram','instaluje','odpalam','zamykam'],trwa=()=>!stan||TRWA.includes(stan.etap);
const zLogiem=t=>[t,['log',T('Otwórz log','Open log')]];
const BLEDY={
	instalator:()=>[T('Nie udało się zainstalować launchera Minecrafta. Pobierz go sam z minecraft.net, a potem kliknij tu jeszcze raz.','The Minecraft Launcher did not install. Get it from minecraft.net yourself, then press the button here again.'),['minecraft',T('Otwórz minecraft.net','Open minecraft.net')]],
	zgoda:()=>[T('Windows pytał o zgodę na instalację launchera Minecrafta i dostał odmowę. Kliknij jeszcze raz i wybierz Tak.','Windows asked for permission to install the Minecraft Launcher and got a no. Press the button again and choose Yes.')],
	przerwane:()=>[T('Przerwane. Gdy klikniesz jeszcze raz, pobierze się tylko reszta.','Stopped. Press the button again and only the rest downloads.')],
	miejsce:n=>[T(`Za mało miejsca na dysku. Potrzeba około ${(n/1024).toLocaleString('pl',{maximumFractionDigits:1})} GB.`,`Not enough disk space. About ${(n/1024).toFixed(1)} GB is needed.`)],
	internet:()=>[KODY.internet()],serwer:()=>[KODY.serwer()],
	brak:()=>zLogiem(T('Nie znalazłem potrzebnego pliku w sieci. Zajrzyj do logu.','A file the launcher needs is missing online. Check the log.')),
	suma:()=>zLogiem(KODY.suma()),
	zajety:()=>[T('Gra trzyma stare pliki. Zamknij Minecrafta i kliknij jeszcze raz.','The game is still using the old files. Close Minecraft and try again.')],
	profil:()=>zLogiem(T('Plik z profilami launchera Minecrafta jest uszkodzony, więc go nie ruszam. Otwórz launcher, zamknij go i spróbuj jeszcze raz.','The Minecraft Launcher profile file is damaged, so I left it alone. Open and close that launcher, then try again.')),
	start:()=>[T('Mody są gotowe, ale nie udało się otworzyć launchera Minecrafta. Włącz go sam i wybierz profil Skip Client.','The mods are ready, but the Minecraft Launcher did not open. Start it yourself and pick the Skip Client profile.')],
	folder:()=>[T('Nie mogę podmienić pliku launchera w tym folderze. Przenieś go na przykład na Pulpit i spróbuj jeszcze raz.','Cannot replace the launcher file in this folder. Move it, for example to the Desktop, and try again.')],
	adres:()=>[KODY.adres()],zapis:()=>zLogiem(T('Nie mogę zapisać plików w folderze gry. Sprawdź, czy jest miejsce na dysku.','Cannot save files in the game folder. Check if there is space on the disk.')),
	inny:()=>zLogiem(KODY.inny())};
const ileMB=s=>s.razem?T(`${Math.round(s.jest/1048576)} z ${Math.round(s.razem/1048576)} MB. Gra pobiera się tylko raz.`,`${Math.round(s.jest/1048576)} of ${Math.round(s.razem/1048576)} MB. The game downloads only once.`):'';
const maly=(t,f)=>el('button',{className:'maly',textContent:t,onclick:f});
function awaria(a){
	const p=[],g=[],t={
		mody:()=>{p.push(T('Gra nie wystartowała, bo mody do siebie nie pasują.','The game did not start because some mods do not fit together.'));g.push(maly(T('Pokaż moje mody','Show my mods'),()=>{pokaz('mody');widok('moje')}))},
		pamiec:()=>{p.push(T('Grze zabrakło pamięci. Daj jej więcej w Ustawieniach.','The game ran out of memory. Give it more in Settings.'));g.push(maly(T('Zmień pamięć','Change memory'),()=>{pokaz('ustawienia');$('ram').focus()}))},
		grafika:()=>p.push(T('Karta graficzna nie dogadała się z grą. Zaktualizuj jej sterowniki i uruchom komputer ponownie.','The graphics card did not work with the game. Update its drivers and restart the computer.')),
		mod:()=>{p.push(a.mod==='skip-client'?T('Gra się wywaliła, a w raporcie jest Skip Client. Zgłoś to i dołącz raport, naprawię.','The game crashed and the report points at Skip Client. Please report it with the crash report.'):T(`Gra się wywaliła. Najpewniej przez mod ${a.nazwa}.`,`The game crashed. The likely cause is ${a.nazwa}.`));
			if(a.gdzie)g.push(maly(T('Wyłącz '+a.nazwa,'Turn off '+a.nazwa),()=>rob('awaria',{co:'wylacz'}).then(o=>o&&toast(T(a.nazwa+' wyłączony. Kliknij Graj.',a.nazwa+' is off. Press Play.')))));if(a.mod==='skip-client')g.push(maly(T('Zgłoś błąd','Report it'),()=>api('otworz?co=zglos')))},
		inna:()=>p.push(T('Ostatnim razem gra się wywaliła','The game crashed last time')+(a.opis?': '+a.opis:'.'))};
	(t[a.rodzaj]||t.inna)();
	g.push(maly(T('Otwórz raport','Open the report'),()=>rob('awaria',{co:'otworz'})),maly(T('Kopiuj raport','Copy the report'),async()=>{const o=await api('awaria',{co:'tekst'});try{await navigator.clipboard.writeText(o.tekst);toast(T('Raport skopiowany','Report copied'))}catch{zle({})}}),maly(T('Zamknij','Dismiss'),()=>rob('awaria',{co:'zamknij'})));
	return el('div',{className:'awaria'},...p.map(x=>el('p',{textContent:x})),...(a.rady&&a.rady.length?[el('ul',{},...a.rady.map(x=>el('li',{textContent:x})))]:[]),el('div',{className:'para2'},...g))}
let infoKlucz='';
function graj(){
	const s=stan,t=trwa(),p=$('play');p.classList.toggle('trwa',t);p.setAttribute('aria-disabled',t);
	$('pasek').style.width=t?s.postep*100+'%':'0';
	$('playTekst').textContent=s.etap==='sprawdzam'?T('Sprawdzam wersje','Checking versions'):s.etap==='pobieram'?`${s.co==='Launcher Minecrafta'?T(s.co,'Minecraft Launcher'):s.co} ${Math.floor(s.postep*100)}%`:s.etap==='instaluje'?T('Instaluję launcher Minecrafta','Installing the Minecraft Launcher'):s.etap==='odpalam'?T('Otwieram launcher','Opening the launcher'):s.etap==='zamykam'?T('Włączam nową wersję','Starting the new version'):s.gotowa?T('Graj','Play'):s.minecraft?T('Zainstaluj i graj','Install and play'):T('Pobierz Minecrafta','Download Minecraft');
	p.style.fontSize=!t&&!s.gotowa?'24px':'';
	$('tytul').textContent=s.zeSkipem?'Skip Client':'Minecraft';$('wersja').firstChild.textContent=`Minecraft ${s.gra}`;$('wersja').disabled=t;$('wersjaSkipa').textContent=s.zeSkipem?s.skip?`Skip Client ${s.skip}`:'':T('bez Skip Clienta','without Skip Client');
	$('nowosci').hidden=!s.zeSkipem||!(s.zmiany&&s.zmiany[0]&&s.zmiany[0].length);
	const godz=Math.floor(s.czas/3600),w=s.dodatki.filter(d=>s.ust.dodatki[d.id]).map(d=>d.nazwa);
	$('skrot').textContent=(!s.fabric?T('Zwykły Minecraft, bez modów','Plain Minecraft, no mods'):w.length?T('Dodatki: ','Add-ons: ')+w.slice(0,2).join(', ')+(w.length>2?T(` i jeszcze ${w.length-2}`,` and ${w.length-2} more`):''):T('Bez dodatków','No add-ons'))+(s.czas>=600?T(`. W grze: ${godz?godz+' h':Math.floor(s.czas/60)+' min'}`,`. Played: ${godz?godz+' h':Math.floor(s.czas/60)+' min'}`):'');
	if($('mb'))$('mb').textContent=ileMB(s);
	const k=JSON.stringify([en,s.razem>0,s.etap,s.blad,s.co==='naprawione'||s.co==='usuniete'?s.co:'',s.minecraft,s.gra,s.skip,s.nowa,s.nowyLauncher,s.uwagi,s.awaria]);if(k===infoKlucz)return;infoKlucz=k; // przyciski nie moga znikac pod myszka przy kazdym procencie pobierania
	const i=[],zPrzyciskiem=([t,b],cl='')=>{i.push(el('p',{className:cl,textContent:t}));if(b)i.push(maly(b[1],()=>api('otworz?co='+b[0])))};
	if(s.etap==='blad'){const[b,n]=s.blad.split(':');zPrzyciskiem((BLEDY[b]||BLEDY.inny)(n),b==='przerwane'?'':'bl')}
	else if(s.etap==='instaluje')i.push(el('p',{textContent:T('Windows zapyta o zgodę. Wybierz Tak.','Windows asks for permission. Choose Yes.')}));
	else if(s.etap==='pobieram')i.push(el('p',{id:'mb',textContent:ileMB(s)}),maly(T('Przerwij','Stop'),()=>api('przerwij')));
	else if(s.etap==='odpalone')i.push(el('p',{},T('Gra jest pobrana, otwiera się launcher Minecrafta. Zaloguj się w nim, jeśli o to prosi, wybierz profil ','The game is ready and the Minecraft Launcher is opening. Sign in there if it asks, pick the '),el('b',{textContent:s.zeSkipem?'Skip Client':'Minecraft '+s.gra}),T(' i kliknij Graj.',' profile and press Play.')+(s.zeSkipem?T(' W grze menu jest pod prawym Shiftem.',' In game, the menu is under Right Shift.'):'')));
	else if(s.etap==='pobrane')i.push(el('p',{textContent:T(`Minecraft ${s.gra}${s.zeSkipem?' ze Skip Clientem':''} jest pobrany. Żeby go włączyć, trzeba się zalogować na swoje konto, a do tego potrzebny jest launcher Minecrafta.`,`Minecraft ${s.gra}${s.zeSkipem?' with Skip Client':''} is downloaded. To start it you need to sign in to your account, and that takes the Minecraft Launcher.`)}),maly(T('Zainstaluj launcher Minecrafta','Install the Minecraft Launcher'),()=>api('zlauncherem')));
	else if(s.co==='naprawione')i.push(el('p',{textContent:T('Naprawione, wszystkie mody są świeżo pobrane.','Repaired, all mods were downloaded again.')}));
	else if(s.co==='usuniete')i.push(el('p',{textContent:T('Skip Client usunięty.','Skip Client removed.')}));
	else if(!t&&s.zeSkipem&&s.skip&&s.nowa&&s.nowa!==s.skip)i.push(el('p',{textContent:T(`Jest nowa wersja ${s.nowa}. Wgra się sama, gdy klikniesz Graj.`,`Version ${s.nowa} is out. It installs itself when you press Play.`)}));
	if(!t&&s.awaria)i.push(awaria(s.awaria));
	if(!t&&s.nowyLauncher)i.push(el('p',{textContent:T(`Jest nowy Skip Launcher ${s.nowyLauncher}.`,`Skip Launcher ${s.nowyLauncher} is out.`)}),maly(T('Zaktualizuj launcher','Update the launcher'),()=>api('zaktualizuj')));
	for(const u of s.uwagi||[]){const[k,n]=u.split(':');
		if(k==='offline')i.push(el('p',{textContent:T('Nie udało się sprawdzić aktualizacji, grasz na tym, co masz.','Could not check for updates, you play with what you have.')}));
		if(k==='restart')i.push(el('p',{textContent:T('Launcher Minecrafta był już włączony. Jak nie widać w nim Skip Client, zamknij go i włącz ponownie.','The Minecraft Launcher was already open. If Skip Client is not there, close it and open it again.')}));
		}
	const bez=(s.uwagi||[]).filter(u=>u.startsWith('pominiete:')).map(u=>u.slice(10));if(bez.length)i.push(el('p',{textContent:T(`Pominięte, bo nie ma ich na ${s.gra}: ${bez.join(', ')}.`,`Skipped, no version for ${s.gra}: ${bez.join(', ')}.`)}));
	$('info').replaceChildren(...i)}
przyStanie.push(graj);
const zagraj=adres=>{if(!trwa()){pokaz('graj');api('graj',{adres:adres||''})}};
$('play').onclick=()=>zagraj();
$('skrot').onclick=()=>{pokaz('mody');widok('polecane')};
$('nowosci').onclick=()=>{$('noweTytul').textContent=T('Co nowego w ','What is new in ')+stan.nowa;$('noweLista').replaceChildren(...(stan.zmiany[+en]&&stan.zmiany[+en].length?stan.zmiany[+en]:stan.zmiany[0]).map(z=>el('li',{textContent:z})));$('noweOkno').showModal()};
$('noweOk').onclick=()=>$('noweOkno').close();
