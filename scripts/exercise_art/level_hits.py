"""Seven hits from the app's own drop sound: each one lower, louder and longer than the one before."""
import sys, os, wave
import numpy as np
OUT = sys.argv[1]
w=wave.open('../../app/src/main/res/raw/drop_workout.wav');sr=w.getframerate();ch=w.getnchannels();x=np.frombuffer(w.readframes(w.getnframes()),np.int16).reshape(-1,ch).mean(1)/32768
os.makedirs(OUT,exist_ok=True);E=[];rg=np.random.default_rng(1)
for i in range(7):
    k=i/6;rate=1.12-.42*k;L=int(sr*(1.0+1.3*k));y=np.interp(np.arange(L)*rate,np.arange(len(x)),x,right=0);t=np.arange(L)/sr
    f=62-24*k;y=y+(.25+.45*k)*np.sin(2*np.pi*(f*t+(28/16)*(1-np.exp(-t*16))))*np.exp(-t*(9-5.8*k))*(1-np.exp(-t*900))
    n=np.convolve(rg.normal(size=L),np.ones(60)/60,'same')*7;y+=.22*k*n*np.exp(-t*(6-3.4*k))*np.clip(t*18,0,1)   # stones that roll on
    y=np.tanh(y*(1+1.5*k));y*=(.55+.4*k)/np.abs(y).max();y[-int(.12*sr):]*=np.linspace(1,0,int(.12*sr));E.append(np.sqrt((y**2).mean()));wv=wave.open(OUT+f'/level_hit_{i+2}.wav','wb');wv.setnchannels(1);wv.setsampwidth(2);wv.setframerate(sr);wv.writeframes((y*32767).astype(np.int16).tobytes())
print(sr,ch,len(x)/sr,np.round(E,3))
