import numpy as np
from scipy.signal import resample_poly
import json, subprocess, sys, wave, urllib.request, os
B='https://huggingface.co/rhasspy/piper-voices/resolve/main/pl/pl_PL/'
L=json.load(open('film/tekst.json'))
os.makedirs('wyniki',exist_ok=True)
from faster_whisper import WhisperModel
w=WhisperModel('small',compute_type='int8')
for v in 'mc_speech',:
    for r in '.onnx','.onnx.json': urllib.request.urlretrieve(f'{B}{v}/medium/pl_PL-{v}-medium{r}',f'{v}{r}')
    urllib.request.urlretrieve(f'{B}{v}/medium/MODEL_CARD',f'wyniki/{v}-licencja.txt')
    czasy=[]
    for i,t in enumerate(L):
        o=f'wyniki/{v}-{i}.wav'
        subprocess.run([sys.executable,'-m','piper','-m',f'{v}.onnx','-f',o,'--length-scale','0.88','--sentence-silence','0.12'],input=t.encode(),check=True)
        with wave.open(o) as f: d=f.getnframes()/f.getframerate(); a=np.frombuffer(f.readframes(f.getnframes()),np.int16).astype(np.float32)/32768; hz=f.getframerate()
        s,_=w.transcribe(resample_poly(a,16000//50,hz//50).astype(np.float32),language='pl',word_timestamps=True)
        sl=[[x.word.strip(),round(x.start,2),round(x.end,2)] for g in s for x in g.words]
        czasy.append({'t':t,'d':round(d,2),'slowa':sl}); print(v,i,round(d,2),' '.join(x[0] for x in sl))
    json.dump(czasy,open(f'wyniki/{v}.json','w'),ensure_ascii=False,indent=1)
