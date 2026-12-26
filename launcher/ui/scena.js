'use strict';
// Niebo i postac, te same co na stronie. Korzysta z niego app.js.
const $=i=>document.getElementById(i),spokoj=matchMedia('(prefers-reduced-motion:reduce)').matches;
const el=(t,o={},...k)=>{const e=document.createElement(t);for(const a in o)a in e?e[a]=o[a]:e.setAttribute(a,o[a]);e.append(...k);return e};
const UBRANIA={skrz:['frost','phoenix','dragon','angel','butterfly','monarch','void','energy'],pel:['','sunset','galaxy','aurora','royal','skip'],bron:['energy','katana','inferno','frost','void','royal','scythe','trident','battle_axe','mace','karambit','candy_cane'],pet:['ghost','cat','duck','robot','slime','bat']};
const mam={skrz:'frost',pel:'',bron:'energy',pet:'ghost'};let kat=-32;

/* ---------- niebo: aura z kwadracikow ---------- */
const niebo=$('niebo'),g2=niebo.getContext('2d');
const hex=c=>{const n=parseInt(c,16);return(255<<24|(n&255)<<16|(n>>8&255)<<8|n>>16)>>>0};
// motyw: 11 kolorow aury od ciemnego do jasnego, 5 kolorow gor, 2 kolory slonca i zmienne dla reszty okna
const MOTYWY={
	zachod:{nazwa:['Zachód','Sunset'],aura:'1b1442 281850 3a1f62 52256f 732e78 9b3a78 c74a70 e8655f ff8a57 ffb060 ffd27a',gory:'9b3f7c 82336f 5e2b72 4b2264 1b1440',slonce:'fff0b8 ffe08a',css:{noc:'1b1440',karta:'261c56',karta2:'33266f',jasny:'fff3e2',cichy:'cbbde2',slonce:'ffcf5c',zar:'e88a2f',lod:'5fdcff'}},
	aurora:{nazwa:['Aurora','Aurora'],aura:'0b1433 0d2145 0f3357 114a66 136672 1a8a7c 2fb488 5fd896 9aeea6 c8f8bd e6ffd9',gory:'1d6a78 15505f 123f55 0d2d42 0b1433',slonce:'f2fff0 c9f7c4',css:{noc:'0b1433',karta:'13224d',karta2:'1f3768',jasny:'eefff4',cichy:'aacbd2',slonce:'8ef0a8',zar:'3fae7d',lod:'6fd8ff'}},
	ocean:{nazwa:['Ocean','Ocean'],aura:'061a38 08264e 0a3768 0c4c84 0f66a3 1684c2 2aa4da 57c3ea 90ddf4 c2effa eafcff',gory:'14709c 0e5680 0b4268 083050 061a38',slonce:'ffffff d8f6ff',css:{noc:'061a38',karta:'0d2a54',karta2:'164076',jasny:'effbff',cichy:'a9c6de',slonce:'ffd97a',zar:'dd9c36',lod:'57e0ff'}},
	nether:{nazwa:['Nether','Nether'],aura:'1c0609 310a0e 4b0f12 6b1515 8f1d17 b62c19 d9471c f06a24 fb9234 ffb850 ffdc86',gory:'7a2420 5c1a1a 451316 300c11 1c0609',slonce:'ffe9a8 ffc65c',css:{noc:'1c0609',karta:'3a1213',karta2:'571d1c',jasny:'fff0e0',cichy:'e0b9ab',slonce:'ffb43d',zar:'d96a1c',lod:'5fe0c8'}},
	kres:{nazwa:['Kres','The End'],aura:'0b0714 150d24 211638 31224f 453367 5d4a80 7a6797 9c8bab bfb3b6 dcd8bb f2f3c4',gory:'6b5f86 524670 3a2f55 281f40 0b0714',slonce:'fbfbd8 e6e8a6',css:{noc:'0b0714',karta:'1f1537',karta2:'322456',jasny:'f8f5e6',cichy:'bdb2cf',slonce:'e3e58c',zar:'a9a24c',lod:'d79bff'}},
	wisnia:{nazwa:['Wiśnia','Cherry'],aura:'3b1d47 471f4f 562759 6a3266 834074 a65589 cd76a3 e99bbb f7bccb fdd9dc fff0ea',gory:'b0608f 944c7d 733a68 552b54 3b1d47',slonce:'fffaf0 ffe9c9',css:{noc:'3b1d47',karta:'512a5f',karta2:'6d3d79',jasny:'fff5f0',cichy:'e9cbde',slonce:'ffc1d4',zar:'e07fa4',lod:'9be8ff'}}};
let PAL,GORY,TARCZA;
function motyw(n){const m=MOTYWY[n]||MOTYWY.zachod;PAL=m.aura.split(' ').map(hex);GORY=m.gory.split(' ').map(hex);TARCZA=m.slonce.split(' ').map(hex);
	for(const k in m.css)document.documentElement.style.setProperty('--'+k,'#'+m.css[k]);const b=parseInt(m.css.noc,16);document.documentElement.style.setProperty('--nocrgb',[b>>16,b>>8&255,b&255].join());if(K)rozmiar()}
const BAY=[0,8,2,10,12,4,14,6,3,11,1,9,15,7,13,5].map(v=>v/16-.5);
let slonce=[.75,.45,400],K,R,baza,maska,obraz,piks,gwiazdy=[],kom=8;
const los=n=>{const s=Math.sin(n*127.1)*43758.5453;return s-Math.floor(s)};
function rozmiar(){
	const r=niebo.getBoundingClientRect(),t=$('scena').getBoundingClientRect();if(!r.width)return;
	if(t.width)slonce=[(t.left+t.width/2)/r.width,(t.top+t.height*.4)/r.height,t.height];const s={height:slonce[2]}; // na innych kartach slonce zostaje na miejscu
	kom=r.width<700?6:8;K=Math.ceil(r.width/kom);R=Math.ceil(r.height/kom);niebo.width=K;niebo.height=R;
	obraz=g2.createImageData(K,R);piks=new Uint32Array(obraz.data.buffer);baza=new Float32Array(K*R);maska=new Uint32Array(K*R);gwiazdy=[];
	const sx=slonce[0]*K,sy=slonce[1]*R,zas=Math.max(50,Math.min(K*.62,110)),b=Math.round(s.height*.3/kom);
	const e=$('napis').getBoundingClientRect(),n=[(e.left-r.left)/kom-1,(e.top-r.top)/kom-4,(e.right-r.left)/kom,(e.bottom-r.top)/kom+1];
	const gora=(x,a,h,k)=>{const q=Math.floor(x/4);return Math.round((h+Math.sin(q*a)*k+Math.sin(q*a*2.7+1)*k*.5+los(q+k)*1.6)/2)*2};
	for(let x=0;x<K;x++){
		const h1=gora(x,.21,17,5),h2=gora(x+90,.33,11,4),h3=gora(x+30,.5,5,2);
		for(let y=0;y<R;y++){const i=y*K+x,d=Math.hypot(x-sx,(y-sy)*1.15)/zas,dol=R-y;
			baza[i]=9.4-d*9+Math.max(0,y/R-.45)*3.2;
			const ax=Math.abs(x-sx),ay=Math.abs(y-sy);
			if(ax<b&&ay<b&&!(ax>b-3&&ay>b-3))maska[i]=TARCZA[+!(ax<b-3&&ay<b-3)];
			if(dol<=h1)maska[i]=GORY[dol>h1-2?0:1];
			if(dol<=h2)maska[i]=GORY[dol>h2-2?2:3];
			if(dol<=h3)maska[i]=GORY[4];
			if(!maska[i]&&baza[i]<2.6&&y*kom>88&&y<R*.7&&los(i)>.993&&(x<n[0]||x>n[2]||y<n[1]||y>n[3]))gwiazdy.push(i)}}
	maluj(performance.now())}
const chmury=[[.02,.2,22],[.3,.11,16],[.5,.47,26],[.78,.08,20],[.9,.42,24],[.18,.56,20]];
function maluj(t){t/=1000;
	for(let y=0,i=0;y<R;y++){const w=Math.sin(y*.09+t*.35)*2.2,b4=(y&3)*4;
		for(let x=0;x<K;x++,i++){if(maska[i]){piks[i]=maska[i];continue}
			const v=baza[i]+Math.sin(x*.07+w+t*.5)*.75+Math.sin((x+y)*.045-t*.4)*.6+BAY[b4+(x&3)]*.9;
			piks[i]=PAL[v<0?0:v>10?10:v|0]}}
	for(const s of gwiazdy)if(Math.sin(t*1.4+s)>-.5)piks[s]=los(s+1)>.6?0xffe2f3ff:0xffc39ab8;
	for(const[cx,cy,dl]of chmury){const X=Math.floor((cx*K+t*(1+cy*2))%(K+dl*2))-dl,Y=Math.floor(cy*R);
		for(let r=0;r<4;r++){const a=[4,0,2,7][r],o=dl-[9,3,0,5][r];for(let c=a;c<o;c++){const x=X+c,i=(Y+r)*K+x;if(x>=0&&x<K&&!maska[i]&&baza[i]>5.2){const v=baza[i]+(r<2?2.3:1.5);piks[i]=PAL[v<1?1:v>10?10:v|0]}}}}
	g2.putImageData(obraz,0,0)}
let widac=true,ost=0;const oko=new IntersectionObserver(e=>widac=e[0].isIntersecting);oko.observe(niebo);
motyw('zachod');const roz=new ResizeObserver(rozmiar);roz.observe(niebo);roz.observe($('scena'));roz.observe($('napis'));

/* ---------- postac: maly renderer WebGL, 1 jednostka = 1 piksel skina ---------- */
const mul=(a,b)=>{const o=new Float32Array(16);for(let c=0;c<4;c++)for(let r=0;r<4;r++)for(let k=0;k<4;k++)o[c*4+r]+=a[k*4+r]*b[c*4+k];return o};
const obrot=(os,st)=>{const a=st*Math.PI/180,c=Math.cos(a),s=Math.sin(a);return os==='x'?[1,0,0,0,0,c,s,0,0,-s,c,0,0,0,0,1]:os==='y'?[c,0,-s,0,0,1,0,0,s,0,c,0,0,0,0,1]:[c,s,0,0,-s,c,0,0,0,0,1,0,0,0,0,1]};
const przes=(x,y,z)=>[1,0,0,0,0,1,0,0,0,0,1,0,x,y,z,1],M=(...l)=>l.reduce(mul);
const CIEN=[0,.3,.24,.12,-.12,.5];
function klocek(w,h,d,x,y,z,uv){const o=[],X=[x-w/2,x+w/2],Y=[y-h/2,y+h/2],Z=[z-d/2,z+d/2];
	[[[0,0,1],[1,0,1],[1,1,1],[0,1,1]],[[1,0,0],[0,0,0],[0,1,0],[1,1,0]],[[0,0,0],[0,0,1],[0,1,1],[0,1,0]],[[1,0,1],[1,0,0],[1,1,0],[1,1,1]],[[0,0,0],[1,0,0],[1,0,1],[0,0,1]],[[0,1,1],[1,1,1],[1,1,0],[0,1,0]]].forEach((q,n)=>{const t=uv(n);if(!t)return;
		const[u,v,a,b]=t,k=[[u,v],[u+a,v],[u+a,v+b],[u,v+b]],p=q.map(([i,j,l],m)=>[X[i],Y[j],Z[l],...k[m],CIEN[n]]);o.push(...p[0],...p[1],...p[2],...p[0],...p[2],...p[3])});return o}
const plaski=(x,y,w,h,z=0,c=0)=>{const p=[[x,y,z,0,0,c],[x+w,y,z,1,0,c],[x+w,y+h,z,1,1,c],[x,y+h,z,0,1,c]];return[...p[0],...p[1],...p[2],...p[0],...p[2],...p[3]]};
const skin=(u,v,w,h,d)=>n=>[[u+d,v+d,w,h],[u+2*d+w,v+d,w,h],[u,v+d,d,h],[u+d+w,v+d,d,h],[u+d,v,w,d],[u+d+w,v,w,d]][n].map(q=>q/64);
const czlon=(x,y,z,...o)=>M(przes(x,y,z),...o);let mBron;
const KLOCEK=[
	['klocek-bok.png',klocek(24,7,24,0,19.5,0,n=>n<4&&[0,0,1.5,.875]),przes(0,0,0)],['klocek-gora.png',klocek(24,7,24,0,19.5,0,n=>n>3&&[0,0,1.5,1.5]),przes(0,0,0)]];
// cialo z obiema warstwami skina: druga jest odrobine wieksza, jak w grze
const SKIN='skin.png';let skinAdres='img/skin.png',cialo,reka;
function ubierz(adres,slim){skinAdres=adres;if(tekst)delete tekst[SKIN];const w=slim?3:4,x=slim?5.5:6;reka=czlon(-x,-6,0,obrot('x',24),obrot('z',3));
	const c=(a,b,c,y,u,v,u2,v2,m,g)=>[[SKIN,klocek(a,b,c,0,y,0,skin(u,v,a,b,c)),m],[SKIN,klocek(a+g,b+g,c+g,0,y,0,skin(u2,v2,a,b,c)),m]];
	const l=[c(8,12,4,-2,16,16,16,32,przes(0,0,0),.5),c(8,8,8,-4,0,0,32,0,czlon(0,-8,0,obrot('x',3)),1),c(4,12,4,6,0,16,0,32,czlon(-2,4,0,obrot('x',9)),.5),c(4,12,4,6,16,48,0,48,czlon(2,4,0,obrot('x',-9)),.5),
		c(w,12,4,4,40,16,40,32,reka,.5),c(w,12,4,4,32,48,48,48,czlon(x,-6,0,obrot('x',-14),obrot('z',-3)),.5)];cialo=[...l.map(q=>q[0]),...l.map(q=>q[1])];mBron=M(reka,przes(0,9,0),obrot('y',-90),obrot('z',14))}
const SKRZ=[1,-1].map(k=>plaski(0,-9,17*k,17)),PEL=klocek(10,16,.5,0,8,0,n=>n<2?[0,0,1,1]:[.5,0,.02,1]),PET=plaski(-4,-4,8,8),SLAD=plaski(-7,-5,14,10);
// bron jak w grze: przod, tyl i bok przy kazdym pikselu na krawedzi
const BRON={},GRUB=.53;function bryla(i){const N=i.width,c=el('canvas',{width:N,height:N}),g=c.getContext('2d'),s=17/N,o=[...plaski(-3,-14,17,17,GRUB),...plaski(-3,-14,17,17,-GRUB,.15)];
	try{g.drawImage(i,0,0,N,N);const d=g.getImageData(0,0,N,N).data,a=(x,y)=>x>=0&&y>=0&&x<N&&y<N&&d[(y*N+x)*4+3]>40;
		for(let y=0;y<N;y++)for(let x=0;x<N;x++)if(a(x,y))for(const[X,Y,k]of[[1,0,.25],[-1,0,.25],[0,-1,-.1],[0,1,.45]])if(!a(x+X,y+Y)){
			const u=(x+.5)/N,v=(y+.5)/N,x0=-3+(x+(X>0))*s,y0=-14+(y+(Y>0))*s,x1=x0+(Y?s:0),y1=y0+(X?s:0),q=[[x0,y0,GRUB],[x1,y1,GRUB],[x1,y1,-GRUB],[x0,y0,-GRUB]].map(e=>[...e,u,v,k]);o.push(...q[0],...q[1],...q[2],...q[0],...q[2],...q[3])}}catch{}return o}
const gl0=$('postac');let gl,pr,un,bufory,tekst;ubierz(skinAdres,false);
function gotuj(){
	gl=gl0.getContext('webgl2',{antialias:true,alpha:true});if(!gl)return false;bufory=new Map;tekst={};pr=gl.createProgram();
	const sh=(t,k)=>{const s=gl.createShader(t);gl.shaderSource(s,'#version 300 es\nprecision highp float;'+k);gl.compileShader(s);gl.attachShader(pr,s)};
	sh(gl.VERTEX_SHADER,'layout(location=0)in vec3 p;layout(location=1)in vec3 t;uniform mat4 m;uniform vec2 r;out vec3 w;void main(){vec4 q=m*vec4(p,1.);w=t;gl_Position=vec4(q.x*110./r.x,-(q.y-3.2)*110./r.y,-q.z,110.-q.z);}');
	sh(gl.FRAGMENT_SHADER,'in vec3 w;uniform sampler2D s;uniform float a;out vec4 o;void main(){vec4 c=a<0.?vec4(.06,.02,.14,1.)*-a:texture(s,w.xy);if(c.a<.06)discard;vec3 k=w.z>0.?vec3(.09,.04,.19):vec3(1.,.84,.59);o=vec4(mix(c.rgb,k*c.a,a<0.?0.:abs(w.z)),c.a);}');
	gl.linkProgram(pr);if(!gl.getProgramParameter(pr,gl.LINK_STATUS))return false;gl.useProgram(pr);
	un={};for(const n of['m','r','a'])un[n]=gl.getUniformLocation(pr,n);
	gl.enable(gl.DEPTH_TEST);gl.enable(gl.BLEND);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL,true);return true}
function obrazek(n){if(n in tekst)return tekst[n];tekst[n]=null;const i=new Image;i.onload=()=>{if(n===SKIN&&i.dataset.a!==skinAdres)return;const t=gl.createTexture(),g=/^(wing|cape)/.test(n),W=/^kl/.test(n)?gl.REPEAT:gl.CLAMP_TO_EDGE;gl.bindTexture(gl.TEXTURE_2D,t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,i);
	gl.generateMipmap(gl.TEXTURE_2D);for(const[a,b]of[[gl.TEXTURE_WRAP_S,W],[gl.TEXTURE_WRAP_T,W],[gl.TEXTURE_MAG_FILTER,g?gl.LINEAR:gl.NEAREST],[gl.TEXTURE_MIN_FILTER,g?gl.LINEAR_MIPMAP_LINEAR:gl.NEAREST]])gl.texParameteri(gl.TEXTURE_2D,a,b);tekst[n]=t;if(n[0]==='w'&&n[1]==='_')BRON[n]=bryla(i)};i.src=i.dataset.a=n===SKIN?skinAdres:'img/'+n;return null}
function daj(n,v,m,a=1){const t=n?obrazek(n):true;if(!t)return;if(n)gl.bindTexture(gl.TEXTURE_2D,t);
	let b=bufory.get(v);if(!b){b=gl.createVertexArray();gl.bindVertexArray(b);gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(v),gl.STATIC_DRAW);for(const l of[0,1]){gl.enableVertexAttribArray(l);gl.vertexAttribPointer(l,3,gl.FLOAT,false,24,l*12)}bufory.set(v,b)}
	gl.bindVertexArray(b);gl.uniformMatrix4fv(un.m,false,m);gl.uniform1f(un.a,a);gl.drawArrays(gl.TRIANGLES,0,v.length/6)}
function rysuj(t){
	if(!gl||gl.isContextLost())return;const w=gl0.clientWidth,h=gl0.clientHeight,d=Math.min(devicePixelRatio||1,2),u=h/46;if(!w)return;
	if(gl0.width!==Math.round(w*d)||gl0.height!==Math.round(h*d)){gl0.width=Math.round(w*d);gl0.height=Math.round(h*d)}
	gl.viewport(0,0,gl0.width,gl0.height);gl.clearColor(0,0,0,0);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);gl.uniform2f(un.r,w/u/2,23);
	const V=M(obrot('x',-13),obrot('y',kat)),D=(n,v,m,a)=>daj(n,v,mul(V,m),a);
	for(const c of KLOCEK)D(...c);for(const c of cialo)D(...c);D('',SLAD,czlon(0,15.96,0,obrot('x',90)),-.45);
	if(mam.pel)D(`cape_${mam.pel}.webp`,PEL,czlon(0,-7.8,-2.3,obrot('x',-10.5+4.5*Math.sin(t*1.5))));
	if(mam.bron){const n=`w_${mam.bron}.png`;D(n,BRON[n]||SLAD,mBron)}
	if(mam.pet)D(`pet_${mam.pet}.png`,PET,czlon(9.5,11-.8*(1+Math.sin(t*2.8)),7,obrot('y',-kat)));
	if(mam.skrz){const f=27+13*Math.sin(t*2.1),k=Math.sin(kat*Math.PI/180)>0?[0,1]:[1,0];gl.depthMask(false);for(const i of k)D(`wing_${mam.skrz}.png`,SKRZ[i],czlon(0,-4,-2.7,obrot('y',i?-f:f)));gl.depthMask(true)}}

