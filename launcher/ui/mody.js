'use strict';
// Karta Mody: polecane dodatki, szukanie na Modrinth i to, co gracz juz ma.
let widokMod='polecane',moje=[],trafienia=[],razem=0,szukam=0,szukCzas=0,bladSzukania='';
const widoki=[...$('widoki').children],PO_TYPIE={mod:['Mody','Mods'],resourcepack:['Paczki zasobów','Resource packs'],shader:['Shadery','Shaders']};
function widok(w){widokMod=w;zaznacz(widoki,widoki.find(b=>b.dataset.w===w));$('polecane').hidden=w!=='polecane';$('moje').hidden=w!=='moje';const s=!!PO_TYPIE[w];$('wyniki').hidden=!s;$('lupa').hidden=!s;$('mody').scrollTop=0;
	if(s){teksty();trafienia=[];razem=0;bladSzukania='';wyniki();szukaj()}if(w==='moje')wezMoje().then(()=>api('sprawdz')).then(wezMoje)}
zakladki(widoki,b=>widok(b.dataset.w));
przyKarcie.mody=()=>{wezMoje()};

/* ---------- polecane ---------- */
const GRUPY=[['fps','Więcej FPS','More FPS'],['wyglad','Wygląd','Looks'],['gra','Granie','Playing']];let dodKlucz='';
const ladnaWersja=w=>{const g=stan.gra.replace(/\./g,'\\.');return(w||'').replace(new RegExp(`^(mc|fabric-)?${g}-|^mc[\\d.]+-|[+-]?(mc)?${g}|[+-]fabric`,'g'),'').replace(/^[+-]|[+-]$/g,'')};
function dodatki(){
	const k=JSON.stringify([en,stan.gra,stan.fabric,stan.ust.dodatki,stan.wersje]);if(k===dodKlucz)return;dodKlucz=k;
	if(!stan.fabric)return $('lista').replaceChildren(bezFabrica());
	const byl=document.activeElement&&document.activeElement.dataset.id;
	$('lista').replaceChildren(...GRUPY.flatMap(([g,p,e])=>[el('h3',{textContent:T(p,e)}),el('div',{className:'siatka'},...stan.dodatki.filter(d=>d.grupa===g).map(d=>{const w=stan.wersje[d.nazwa],b=el('button',{className:'dod',role:'switch','aria-checked':!!stan.ust.dodatki[d.id],onclick(){api('ustaw',{dodatki:{[d.id]:!stan.ust.dodatki[d.id]}})}},el('span',{},el('strong',{textContent:d.nazwa}),...(w?[el('em',{textContent:ladnaWersja(w)})]:[])),el('i',{className:'suwak'}),el('small',{textContent:d.opis[+en]}));b.dataset.id=d.id;return b}))]));
	if(byl){const b=document.querySelector(`[data-id="${byl}"]`);if(b)b.focus()}}
przyStanie.push(dodatki);

const bezFabrica=()=>el('div',{className:'pusto',style:'grid-column:1/-1'},el('strong',{textContent:T(`Na ${stan.gra} nie ma Fabrica`,`There is no Fabric for ${stan.gra}`)}),el('p',{textContent:T('Ta wersja działa jako zwykły Minecraft. Możesz do niej dodać paczki zasobów.','This version runs as plain Minecraft. You can still add resource packs to it.')}));

/* ---------- szukanie ---------- */
function teksty(){const w=widokMod;$('szukaj').placeholder=w==='shader'?T('Szukaj shaderów','Search shaders'):w==='resourcepack'?T('Szukaj paczek','Search packs'):T('Szukaj modów','Search mods');$('szukaj').setAttribute('aria-label',$('szukaj').placeholder);
	$('opisWynikow').textContent=w==='shader'?T('Shadery z Modrinth. Wybrany włączy się sam razem z Irisem, daj wtedy grze więcej pamięci.','Shaders from Modrinth. The one you add turns on together with Iris, so give the game more memory.'):w==='resourcepack'?T(`Paczki z Modrinth na ${stan.gra}. Włączą się same przy następnym graniu.`,`Packs from Modrinth for ${stan.gra}. They turn on by themselves the next time you play.`):T(`Mody z Modrinth na ${stan.gra}. To, czego mod potrzebuje, dociągnie się samo.`,`Mods from Modrinth for ${stan.gra}. Anything a mod needs comes along with it.`)}
async function szukaj(dalej){
	const nr=++szukam,typ=widokMod,od=dalej?trafienia.length:0;if(!PO_TYPIE[typ]||!stan.fabric&&typ!=='resourcepack')return;
	const o=await wez(`szukaj?typ=${typ}&q=${encodeURIComponent($('szukaj').value.trim())}&od=${od}`).catch(()=>({blad:'internet'}));if(nr!==szukam)return;
	if(o.blad){bladSzukania=o.blad;if(!dalej)trafienia=[]}else{bladSzukania='';trafienia=dalej?trafienia.concat(o.trafienia):o.trafienia;razem=o.razem}
	wyniki(1)}
$('szukaj').oninput=()=>{clearTimeout(szukCzas);szukCzas=setTimeout(()=>szukaj(),280)};$('wiecej').onclick=()=>szukaj(1);
const mamProjekt=t=>moje.some(m=>m.projekt===t.project_id)||t.slug==='fabric-api'||t.slug==='skip-client'||stan.dodatki.some(d=>d.id===t.slug&&stan.ust.dodatki[d.id]);
const skrotLiczby=n=>new Intl.NumberFormat(en?'en':'pl',{notation:'compact',maximumFractionDigits:1}).format(n);
function wyniki(gotowe){
	const g=$('trafienia');if(!stan.fabric&&widokMod!=='resourcepack'){$('wiecej').hidden=true;$('opisWynikow').textContent='';return g.replaceChildren(bezFabrica())}
	if(!trafienia.length)g.replaceChildren(el('div',{className:'pusto',style:'grid-column:1/-1'},...(bladSzukania?[el('p',{textContent:(KODY[bladSzukania]||KODY.inny)()}),maly(T('Spróbuj ponownie','Try again'),()=>szukaj())]:[gotowe?T(`Nic takiego nie ma na ${stan.gra}. Spróbuj krócej albo po angielsku.`,`Nothing like that for ${stan.gra}. Try something shorter.`):T('Szukam','Searching')])));
	else g.replaceChildren(...trafienia.map(t=>el('article',{className:'traf'},ikona(t.icon_url,'klocek'),el('div',{},el('button',{className:'tytul',title:T('Otwórz stronę na Modrinth','Open the Modrinth page'),onclick:()=>api('otworz?co='+encodeURIComponent(`modrinth/${widokMod}/${t.slug}`))},el('strong',{textContent:t.title})),el('p',{textContent:t.description}),el('small',{textContent:T(`${t.author}, ${skrotLiczby(t.downloads)} pobrań`,`${t.author}, ${skrotLiczby(t.downloads)} downloads`)})),przyciskDodaj(t))));
	$('wiecej').hidden=!trafienia.length||trafienia.length>=razem}
function przyciskDodaj(t){const b=el('button',{className:'dodaj',onclick(){if(!b.classList.contains('jest')&&!b.classList.contains('trwa'))dodajProjekt(t)}},el('i'),el('span'));b.dataset.projekt=t.project_id;b.trafienie=t;maluje(b);return b}
function maluje(b){const p=stan.pobrania[b.dataset.projekt],j=mamProjekt(b.trafienie);b.classList.toggle('trwa',p!==undefined);b.classList.toggle('jest',j&&p===undefined);b.firstChild.style.width=(p||0)*100+'%';b.lastChild.textContent=p!==undefined?Math.round(p*100)+'%':j?T('Dodane','Added'):T('Dodaj','Add')}
const malujeWszystkie=()=>document.querySelectorAll('[data-projekt]').forEach(maluje);
async function dodajProjekt(t){const typ=widokMod;if(await rob('wgraj',{projekt:t.project_id})){await wezMoje();toast(typ==='mod'?T(`${t.title} dodany. Zadziała przy następnym graniu.`,`${t.title} added. It works the next time you play.`):typ==='shader'?T(`${t.title} dodany i włączony.`,`${t.title} added and turned on.`):T(`${t.title} dodana.`,`${t.title} added.`))}else malujeWszystkie()}
przyStanie.push(malujeWszystkie);

/* ---------- moje ---------- */
async function wezMoje(){moje=await wez('moje').catch(()=>moje);malujMoje();malujeWszystkie()}
function malujMoje(){
	const ile=moje.filter(m=>!m.dociag).length,nowe=moje.filter(m=>m.nowa).length;$('ileMoich').textContent=ile||'';
	$('opisMoich').textContent=moje.length?T('Możesz też przeciągnąć plik prosto na okno launchera.','You can also drag a file straight onto the launcher window.'):'';
	$('aktualizuj').hidden=!nowe;$('aktualizuj').textContent=T(`Zaktualizuj (${nowe})`,`Update (${nowe})`);
	const wiersz=m=>el('div',{className:'moj'+(m.wlaczony?'':' wyl')},ikona(m.ikona,'klocek'),el('div',{},el('strong',{textContent:m.tytul}),el('small',{},ladnaWersja(m.wersja)||m.nazwa,...(m.nowa?[' ',el('b',{textContent:T('jest nowa: ','new: ')+ladnaWersja(m.nowa)})]:[]))),el('div',{className:'akcje'},
		el('button',{className:'prz',role:'switch','aria-checked':m.wlaczony,'aria-label':T('Włączone: ','On: ')+m.tytul,onclick:()=>rob('przelacz',{typ:m.typ,nazwa:m.nazwa,tak:!m.wlaczony}).then(wezMoje)},el('i',{className:'suwak',style:'display:block'})),
		guzikIk('kosz',T('Usuń ','Remove ')+m.tytul,()=>zapytaj(T('Usunąć ','Remove ')+m.tytul+'?',m.typ==='mod'?T('Zniknie też to, co dociągnęło się tylko dla niego.','Anything that came only for it goes too.'):T('W każdej chwili dodasz to ponownie.','You can add it again at any time.'),T('Usuń','Remove'),()=>rob('usunmoj',{typ:m.typ,nazwa:m.nazwa}).then(wezMoje)))));
	const czesci=Object.entries(PO_TYPIE).map(([t,n])=>[n,moje.filter(m=>m.typ===t&&!m.dociag)]);czesci.push([['Potrzebne innym modom','Needed by other mods'],moje.filter(m=>m.dociag)]);
	$('listaMoich').replaceChildren(...(moje.length?czesci.flatMap(([n,l])=>l.length?[el('h3',{textContent:T(...n)}),...l.map(wiersz)]:[]):[el('div',{className:'pusto'},el('strong',{textContent:T('Nic tu jeszcze nie ma','Nothing here yet')}),el('p',{textContent:T('Dodaj coś z zakładki Mody albo przeciągnij plik .jar lub .zip na okno.','Add something from the Mods tab, or drag a .jar or .zip file onto the window.')}))]))}
$('aktualizuj').onclick=async()=>{const b=$('aktualizuj');b.disabled=true;b.textContent=T('Pobieram','Downloading');const o=await rob('aktualizujmoje');b.disabled=false;await wezMoje();if(o)toast(T('Wszystko jest w najnowszej wersji.','Everything is up to date.'))};

/* ---------- pliki z dysku ---------- */
async function wrzuc(pliki){
	const typy=[];for(const p of pliki){if(!/\.(jar|zip)$/i.test(p.name)){zle({blad:'typ'});continue}
		const o=await fetch('api/wrzuc?nazwa='+encodeURIComponent(p.name),{method:'POST',body:p}).then(r=>r.json()).catch(()=>({}));if(o.ok)typy.push(o.typ);else zle(o)}
	if(typy.length){pokaz('mody');widok('moje');toast(typy.length>1?T(`Dodane pliki: ${typy.length}`,`Files added: ${typy.length}`):{mod:T('Mod dodany','Mod added'),resourcepack:T('Paczka zasobów dodana','Resource pack added'),shader:T('Shader dodany','Shader added')}[typy[0]])}}
$('zPliku').onclick=()=>$('plik').click();$('plik').onchange=()=>{wrzuc([...$('plik').files]);$('plik').value=''};
let nad=0;const zPlikami=e=>e.dataTransfer&&[...e.dataTransfer.types].includes('Files');
addEventListener('dragenter',e=>{if(zPlikami(e)){nad++;$('upusc').hidden=false}});addEventListener('dragleave',e=>{if(zPlikami(e)&&--nad<=0){nad=0;$('upusc').hidden=true}});
addEventListener('dragover',e=>e.preventDefault());addEventListener('drop',e=>{e.preventDefault();nad=0;$('upusc').hidden=true;if(zPlikami(e))wrzuc([...e.dataTransfer.files])});
przyJezyku.push(()=>{dodKlucz='';if(PO_TYPIE[widokMod]){teksty();wyniki(1)}malujMoje()});
