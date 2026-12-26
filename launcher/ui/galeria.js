'use strict';
// Karta Screeny.
let screeny=[],ktory=0;const adresScreena=(co,n)=>`api/${co}?n=${encodeURIComponent(n)}`;
const dzien=t=>{const d=new Date(t),n=new Date,r=Math.round((new Date(n.getFullYear(),n.getMonth(),n.getDate())-new Date(d.getFullYear(),d.getMonth(),d.getDate()))/864e5);return r===0?T('Dzisiaj','Today'):r===1?T('Wczoraj','Yesterday'):d.toLocaleDateString(en?'en':'pl',{day:'numeric',month:'long',year:d.getFullYear()===n.getFullYear()?undefined:'numeric'})};
async function wezScreeny(){const n=await wez('screeny').catch(()=>screeny);if(JSON.stringify(n)===JSON.stringify(screeny)&&$('zdjecia').children.length)return;screeny=n;malujScreeny()}
przyKarcie.galeria=()=>{wezScreeny()};
function malujScreeny(){let ost='';const l=[];
	screeny.slice(0,400).forEach((s,i)=>{const d=dzien(s.kiedy);if(d!==ost){ost=d;l.push(el('h3',{textContent:d}))}l.push(el('button',{className:'foto','aria-label':T('Screen z ','Screenshot from ')+d,onclick:()=>otworzZdjecie(i)},el('img',{src:adresScreena('mini',s.nazwa),loading:'lazy',alt:''})))});
	$('zdjecia').replaceChildren(...(l.length?l:[el('div',{className:'pusto'},el('strong',{textContent:T('Nie ma jeszcze screenów','No screenshots yet')}),el('p',{textContent:T('W grze robisz je klawiszem F2, a potem zobaczysz je tutaj.','Take them in game with F2 and they show up here.')}))]))}
function otworzZdjecie(i){ktory=i;const s=screeny[i];$('duzy').src=adresScreena('screen',s.nazwa);$('kiedy').textContent=`${dzien(s.kiedy)}, ${new Date(s.kiedy).toLocaleTimeString(en?'en':'pl',{hour:'2-digit',minute:'2-digit'})}`;$('wLewo').style.visibility=i?'':'hidden';$('wPrawo').style.visibility=i<screeny.length-1?'':'hidden';if(!$('podglad').open){$('podglad').showModal();$('zamknijZdjecie').focus()}}
const obok=d=>{if(screeny[ktory+d])otworzZdjecie(ktory+d)};$('wLewo').append(ik('lewo'));$('wPrawo').append(ik('prawo'));$('wLewo').onclick=()=>obok(-1);$('wPrawo').onclick=()=>obok(1);
$('podglad').onkeydown=e=>{const d={ArrowLeft:-1,ArrowRight:1}[e.key];if(d)obok(d)};$('podglad').onclose=()=>$('duzy').removeAttribute('src');$('zamknijZdjecie').onclick=()=>$('podglad').close();$('duzy').onclick=()=>$('podglad').close();
$('kopiuj').onclick=async()=>{if(await rob('screen',{co:'kopiuj',nazwa:screeny[ktory].nazwa}))$('kopiuj').textContent=T('Skopiowane','Copied');setTimeout(()=>$('kopiuj').textContent=T('Kopiuj','Copy'),2000)};
$('wFolderze').onclick=()=>rob('screen',{co:'pokaz',nazwa:screeny[ktory].nazwa});
$('doKosza').onclick=()=>zapytaj(T('Usunąć ten screen?','Delete this screenshot?'),T('Trafi do kosza Windows, więc jeszcze go odzyskasz.','It goes to the Windows recycle bin, so you can still get it back.'),T('Usuń','Delete'),async()=>{if(!await rob('screen',{co:'usun',nazwa:screeny[ktory].nazwa}))return;screeny.splice(ktory,1);malujScreeny();if(screeny.length)otworzZdjecie(Math.min(ktory,screeny.length-1));else $('podglad').close()});
przyJezyku.push(()=>{$('wLewo').setAttribute('aria-label',T('Poprzedni','Previous'));$('wPrawo').setAttribute('aria-label',T('Następny','Next'));if(screeny.length)malujScreeny()});
