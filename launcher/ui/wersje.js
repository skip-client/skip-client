'use strict';
// Wybor wersji Minecrafta na ekranie Graj.
$('wersja').append(ik('dol'));$('wyborZamknij').onclick=()=>$('wybor').close();
async function wybierz(id){if(id===stan.gra)return $('wybor').close();if(await rob('wersja',{nazwa:id}))$('wybor').close()}
$('wersja').onclick=async()=>{
	const l=await wez('wersje').catch(()=>({blad:'internet'}));if(l.blad)return zle(l);
	const opis=w=>w.skip?T('Skip Client i mody na FPS','Skip Client and FPS mods'):w.fabric?T('Fabric i mody na FPS','Fabric and FPS mods'):T('zwykły Minecraft, bez modów','plain Minecraft, no mods');
	$('polecaneWersje').replaceChildren(...l.filter(w=>w.polecana).map(w=>el('button',{className:'wer','aria-pressed':w.id===stan.gra,onclick:()=>wybierz(w.id)},el('strong',{textContent:w.id}),el('span',{textContent:opis(w)}),el('em',{textContent:w.jest?T('pobrana','downloaded'):''}))));
	$('wszystkieWersje').replaceChildren(...l.filter(w=>!w.polecana).map(w=>el('button',{textContent:w.id,title:opis(w),'aria-pressed':w.id===stan.gra,onclick:()=>wybierz(w.id)})));
	$('wybor').showModal();(document.querySelector('#wybor [aria-pressed=true]')||$('wyborZamknij')).focus()};
