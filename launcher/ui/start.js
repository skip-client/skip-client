'use strict';
// Na koncu: polaczenie ze stanem launchera i skroty klawiszowe.
let gotowe=false,ostGra='';
function wszystko(){
	const e=stan.ust.jezyk==='en',zmiana=e!==en||!gotowe;en=e;
	if(zmiana){document.documentElement.lang=T('pl','en');document.querySelectorAll('[data-en]').forEach(x=>{x.dataset.pl??=x.textContent;x.textContent=en?x.dataset.en:x.dataset.pl});scena.title=T('Kliknij, żeby zmienić strój','Click to change the outfit')}
	if(!gotowe){gotowe=true;ostGra=stan.gra;widok('polecane');wezMoje();wezSerwery()}
	else if(ostGra!==stan.gra){ostGra=stan.gra;widok(widokMod);wezMoje();wezSerwery();wezScreeny();if(karta==='ustawienia')wezKopie()} // inna wersja gry ma wlasny folder
	for(const f of przyStanie)f();if(zmiana)for(const f of przyJezyku)f()}
pokaz('graj');
const zd=new EventSource('api/zdarzenia');zd.onmessage=e=>{stan=JSON.parse(e.data);wszystko()};
addEventListener('focus',()=>{api('odswiez');if(karta==='mody')wezMoje();if(karta==='galeria')wezScreeny()});
addEventListener('contextmenu',e=>{if(!e.target.closest('input'))e.preventDefault()});addEventListener('wheel',e=>{if(e.ctrlKey)e.preventDefault()},{passive:false});
addEventListener('keydown',e=>{if(e.ctrlKey&&e.key.toLowerCase()==='f'){e.preventDefault();pokaz('mody');if(!PO_TYPIE[widokMod])widok('mod');$('szukaj').focus()}else if(e.key==='F5'||(e.ctrlKey&&/^[rpsg+=0-]$/i.test(e.key)))e.preventDefault()});
