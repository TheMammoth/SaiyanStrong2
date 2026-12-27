import json,base64,numpy as np,sys
from scipy.signal import butter,sosfilt
from scipy.io import wavfile
U='/mnt/user-data/uploads/ZUDON/app/src/main'
d=json.load(open(U+'/assets/exercise_drawings.json'))
from fontTools.ttLib import TTFont
f=TTFont(U+'/res/font/dela_gothic_one.ttf');cm=f.getBestCmap()
print('kana',[c for c in 'ズドンガ×→' if ord(c) in cm])
print([k for k in d['drawings']])
use=['squat','deadlift','bench','ohp','front_squat','rdl','incline_db','hip_thrust','leg_press','good_morning','dip','push_up','lunge','split_squat','leg_ext','seated_leg_curl','calf','cable_fly','db_bench','incline_bench','box_squat','sumo','hack','clean']
use+= [k for k in d['drawings'] if any(s in k for s in('pull_up','pulldown','row','curl','lateral')) and k not in use][:10]
print(len(use),use)
json.dump({k:{s:d['drawings'][k][s] for s in('start','finish')} for k in use},open('drawings.json','w'),separators=(',',':'))
def sched(first,n,a,b):
    # n flips, gaps from a to b seconds
    g=[a*(b/a)**(i/(n-1)) for i in range(n)];t=[first]
    for x in g[:-1]:t.append(t[-1]+x)
    return [round(x,3) for x in t],t[-1]+g[-1]
def make(kind):
    if kind=='week': fl,e=sched(.85,16,.34,.085);pr=e;wall=pr+.6;morph=wall+.85;hit=morph+.95;end=hit+2.9
    else: fl,e=sched(1.0,36,.36,.075);pr=e;wall=pr+.7;morph=wall+1.35;hit=morph+1.1;end=hit+3.2
    return dict(flips=fl,pr=round(pr,3),wall=round(wall,3),morph=round(morph,3),hit=round(hit,3),end=round(end,3))
T={k:make(k) for k in('week','month')};print(json.dumps(T))
json.dump(T,open('times.json','w'))
sr=44100;rng=np.random.default_rng(7)
def bp(x,lo,hi):return sosfilt(butter(2,[lo,hi],'band',fs=sr,output='sos'),x)
def flip(dur,g,br):
    n=int(dur*sr);x=rng.normal(size=n);t=np.linspace(0,1,n)
    a=bp(x,350*br,1500*br)*np.sin(np.pi*t**.8)**2*.9     # air under the page
    b=bp(rng.normal(size=n),1800*br,7000)*(t**2.2)*(1-t)**.35 # paper sliding
    fl=1+.55*np.sin(2*np.pi*(38+30*t)*t*dur*2.2+rng.uniform(0,6))
    y=(a+b*fl)*g
    m=int(.035*sr);s=np.zeros(n+m);s[:n]=y
    k=np.exp(-np.arange(m)/(.006*sr));s[n-60:n-60+m]+=(bp(rng.normal(size=m),700,5200)*1.5+bp(rng.normal(size=m),120,420)*2.2)*k*g # page lands
    return s
for k,v in T.items():
    o=np.zeros(int((v['hit']+.1)*sr))
    ev=[(.12,.3,.8)]+[(t,min(.3,.26 if i<3 else .16 if i<9 else .1),.62+.3*i/len(v['flips'])) for i,t in enumerate(v['flips'])]+[(v['pr'],.2,1.25)]
    for t,dur,g in ev:
        s=flip(dur,g,rng.uniform(.8,1.25));a=max(0,int((t-dur*.45)*sr));b=min(len(o),a+len(s));o[a:b]+=s[:b-a]
    # many pages: the wall
    for t in np.sort(rng.uniform(v['wall'],v['morph']+.55,26 if k=='week' else 60)):
        s=flip(rng.uniform(.07,.14),rng.uniform(.18,.4),rng.uniform(.8,1.5));a=int(t*sr);b=min(len(o),a+len(s));o[a:b]+=s[:b-a]
    o=np.tanh(o/np.percentile(np.abs(o),99.7)*.8)*.75;o[int((v['hit']-.12)*sr):]*=0
    wavfile.write(f'flips_{k}.wav',sr,(o*32767).astype('int16'))
