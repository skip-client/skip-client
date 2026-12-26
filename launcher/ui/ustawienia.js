'use strict';
let ramCzas=0,ubranySkin='',motywTeraz='';
$('ram').oninput=()=>{$('ramIle').textContent=$('ram').value+' GB';clearTimeout(ramCzas);ramCzas=setTimeout(()=>{ramCzas=0;api('ustaw',{ram:+$('ram').value})},250)};
for(const b of $('jezyki').children)b.onclick=()=>api('ustaw',{jezyk:b.dataset.j});
document.querySelectorAll('[data-otworz]').forEach(b=>b.onclick=()=>api('otworz?co='+b.dataset.otworz));
$('napraw').onclick=()=>{pokaz('graj');api('napraw')};
$('usun').onclick=()=>zapytaj(T('Usunąć Skip Client?','Remove Skip Client?'),T('Zniknie profil Skip Client i pobrane mody. Przycisk Graj zainstaluje je z powrotem.','The Skip Client profile and the downloaded mods will be gone. You can install them again with Play.'),T('Usuń','Remove'),()=>{pokaz('graj');api('usun')});
$('zamykaj').onclick=()=>api('ustaw',{zamykaj:!stan.ust.zamykaj});
$('naStale').onclick=async()=>{const ma=!stan.naStale;if(await rob('skrot',{tak:ma})&&ma)toast(T('Gotowe, szukaj Skip Launchera na pulpicie.','Done, look for Skip Launcher on the desktop.'))};

/* ---------- motyw i skin ---------- */
$('motywy').replaceChildren(...Object.keys(MOTYWY).map(k=>{const a=MOTYWY[k].aura.split(' '),b=el('button',{onclick:()=>api('ustaw',{motyw:k})},el('i',{style:`background:linear-gradient(${[0,2,4,6,8,10].map((n,i)=>`#${a[n]} ${i*100/6}% ${(i+1)*100/6}%`).join()})`}),el('span'));b.dataset.m=k;return b}));
$('formaSkina').onsubmit=async e=>{e.preventDefault();const b=$('wezSkin');b.disabled=true;const n=$('nick').value.trim(),o=await rob('skin',{nick:n});b.disabled=false;if(o){$('nick').blur();toast(n?T('Skin założony, zobacz na ekranie Graj.','Skin on, see it on the Play screen.'):T('Wróciła postać Skip Client.','The Skip Client character is back.'))}};

/* ---------- kopie ---------- */
async function wezKopie(){const l=await wez('kopie').catch(()=>[]);$('kopie').replaceChildren(...l.slice(0,8).map(k=>{const d=new Date(k.kiedy).toLocaleString(en?'en':'pl',{day:'numeric',month:'long',hour:'2-digit',minute:'2-digit'});return el('div',{className:'kopia'},el('span',{},d,el('small',{textContent:(k.rozmiar<1e6?Math.ceil(k.rozmiar/1024)+' KB':(k.rozmiar/1048576).toLocaleString(en?'en':'pl',{maximumFractionDigits:1})+' MB')+(k.sama?T(', sprzed przywrócenia',', from before a restore'):'')})),el('span',{className:'akcje'},maly(T('Przywróć','Restore'),()=>zapytaj(T('Przywrócić ustawienia?','Restore settings?'),T(`Wrócą ustawienia z ${d}. Obecne zapiszę najpierw jako osobną kopię. Gra musi być wyłączona.`,`Settings from ${d} come back. The current ones are saved as another backup first. The game must be closed.`),T('Przywróć','Restore'),async()=>{if(await rob('kopia',{co:'przywroc',nazwa:k.nazwa}))toast(T('Ustawienia przywrócone.','Settings restored.'));wezKopie()},1)),guzikIk('kosz',T('Usuń kopię','Delete backup'),()=>rob('kopia',{co:'usun',nazwa:k.nazwa}).then(wezKopie))))}))}
$('zrobKopie').onclick=async()=>{const b=$('zrobKopie');b.disabled=true;if(await rob('kopia',{co:'zrob'}))toast(T('Kopia gotowa.','Backup ready.'));b.disabled=false;wezKopie()};
przyKarcie.ustawienia=()=>{wezKopie()};

przyStanie.push(()=>{
	const s=stan,u=s.ust,gora=s.ramCaly?Math.max(2,Math.min(16,s.ramCaly-2)):16;$('ram').max=gora;
	if(!ramCzas){$('ram').value=u.ram;$('ramIle').textContent=u.ram+' GB'}
	$('ramTekst').textContent=(s.ramCaly?T(`Ten komputer ma ${s.ramCaly} GB. `,`This computer has ${s.ramCaly} GB. `):'')+T('Zwykle wystarczą 4 GB, więcej daj przy shaderach.','4 GB is usually enough, give more for shaders.');
	for(const b of $('jezyki').children)b.setAttribute('aria-pressed',b.dataset.j===u.jezyk);
	for(const b of $('motywy').children)b.setAttribute('aria-pressed',b.dataset.m===u.motyw);
	$('zamykaj').setAttribute('aria-checked',!!u.zamykaj);$('naStale').setAttribute('aria-checked',s.naStale);
	$('napraw').disabled=$('usun').disabled=trwa();
	if(motywTeraz!==u.motyw){motywTeraz=u.motyw;motyw(u.motyw)}
	const k=u.nick?`api/skin?v=${s.skin}-${u.nick}`:'img/skin.png';if(k!==ubranySkin){ubranySkin=k;ubierz(k,u.slim);if(document.activeElement!==$('nick'))$('nick').value=u.nick}
	$('skinTekst').textContent=u.nick?T(`Postać nosi skin gracza ${u.nick}. Puste pole przywraca postać Skip Client.`,`The character wears ${u.nick}'s skin. An empty field brings back the Skip Client one.`):T('Wpisz nick z Minecrafta, a postać na ekranie Graj założy Twój skin.','Type a Minecraft name and the character on the Play screen wears that skin.');
	$('stopka').textContent=T(`Skip Launcher ${s.launcher}. Fanowski program, nie jest powiązany z Mojang ani Microsoftem. Nie widzi Twojego hasła, logujesz się w zwykłym launcherze.`,`Skip Launcher ${s.launcher}. Fan-made, not associated with Mojang or Microsoft. It never sees your password, you sign in with the normal launcher.`)});
przyJezyku.push(()=>{for(const b of $('motywy').children)b.lastChild.textContent=MOTYWY[b.dataset.m].nazwa[+en];$('nick').placeholder=T('Nick','Name');if(karta==='ustawienia')wezKopie()});
