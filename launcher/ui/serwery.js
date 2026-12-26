'use strict';
// Karta Serwery i skroty do serwerow na ekranie Graj.
let serwery=[],pingi={},pingCzas=0,pingam=false,pingKiedy=0;
$('nowySerwer').onsubmit=async e=>{e.preventDefault();const a=$('adres').value.trim();if(a&&await rob('dodajserwer',{adres:a})){$('adres').value='';wezSerwery()}};
async function wezSerwery(){serwery=await wez('serwery').catch(()=>serwery);malujSerwery();if(pingam||!serwery.length)return;pingam=true;pingKiedy=Date.now();pingi=await wez('pingi').catch(()=>pingi);pingam=false;malujSerwery();if(serwery.some(s=>!pingi[s.adres]))wezSerwery()}
przyKarcie.serwery=()=>{wezSerwery()};
setInterval(()=>{if(!document.hidden&&(karta==='serwery'||karta==='graj'&&Date.now()-pingKiedy>9e4))wezSerwery()},3e4);
const zasieg=p=>{const n=p<0?3:p<60?5:p<120?4:p<200?3:p<350?2:1;return el('span',{className:'zasieg',title:p<0?'':p+' ms'},...[1,2,3,4,5].map(i=>el('i',{className:i<=n?'on':'',style:`height:${i*20}%`})))};
const liczba=n=>n.toLocaleString(en?'en':'pl');
function malujSerwery(){
	$('listaSerwerow').replaceChildren(...(serwery.length?serwery.map(s=>{const p=pingi[s.adres],d=p&&p.dziala;return el('div',{className:'serw'+(p&&!d?' nie':'')},ikona(d&&p.ikona,'serwer'),
		el('div',{},el('strong',{textContent:s.nazwa||s.adres}),el('small',{textContent:p?d?p.opis||s.adres:T('Nie odpowiada','Not responding'):T('Sprawdzam','Checking')}),...(s.nazwa&&s.nazwa!==s.adres||d&&p.opis?[el('small',{textContent:s.adres})]:[])),
		el('div',{className:'akcje'},d?el('div',{className:'ile'},zasieg(p.ping),liczba(p.gracze),el('small',{textContent:T('z ','of ')+liczba(p.miejsc)})):'',...(stan.zeSkipem?[el('button',{className:'dodaj',onclick:()=>zagraj(s.adres)},T('Wejdź','Join'))]:[]),
			...(s.zGry?[]:[guzikIk('kosz',T('Usuń ','Remove ')+s.nazwa,()=>rob('usunserwer',{adres:s.adres}).then(wezSerwery))])))}):[el('div',{className:'pusto'},el('strong',{textContent:T('Nie masz jeszcze serwerów','No servers yet')}),el('p',{textContent:T('Wpisz adres u góry. Serwery dodane w grze pojawią się tu same.','Type an address above. Servers you add in game show up here by themselves.')}))]));
	const l=[...serwery].sort((a,b)=>(b.adres===stan.serwer)-(a.adres===stan.serwer)).filter(s=>!pingi[s.adres]||pingi[s.adres].dziala).slice(0,3);$('szybkie').hidden=!l.length||!stan.zeSkipem;
	$('szybkieLista').replaceChildren(...l.map(s=>{const p=pingi[s.adres];return el('button',{className:'chip',title:s.adres,onclick:()=>zagraj(s.adres)},ikona(p&&p.ikona,'serwer'),el('span',{},s.nazwa||s.adres,el('small',{textContent:p?T(`${liczba(p.gracze)} graczy`,`${liczba(p.gracze)} players`):T('Sprawdzam','Checking')})))}))}
przyJezyku.push(()=>{$('adres').placeholder=T('Adres serwera','Server address');$('adres').setAttribute('aria-label',$('adres').placeholder);malujSerwery()});
