import json,sys
from parts import *
X=pickle.load(open('parts.pkl','rb'));HV=np.array([4.,18.])
OUT=dict(leg='leg',trunkSquat='trunk',trunkDeadlift='trunkD',upperArm='upper',forearm='fore',armDeadlift='armD')
NM=dict(trunk='back',head='head',thigh='thigh',shin='shin',foot='foot',upper='upperArm',fore='forearm',hand='hand')
r=lambda x:round(float(x),2)
doc={'about':'The man of Body mechanics, side view, facing right. Cm, y up. Made by scripts/side_man/parts.py. See docs/side_man_v2_spec.md','parts':{}}
for k,src in OUT.items():
    A,J,segs=X[src];o=np.array(J['hip']);JJ=ext({**J,'_head':HV});fr=frames(JJ);used=sorted({segs[i] for _,_,w in A for i in range(len(segs)) if (w[:,i]>.02).any()})
    bones=[dict(name=NM[s],**{'from':[r(v) for v in fr[s][0]-o],'to':[r(v) for v in fr[s][1]-o]}) for s in used];paths=[]
    for t,P,w in A:
        w=np.where(w>.02,w,0);w/=w.sum(1,keepdims=True)
        paths.append(dict(tone='body' if t=='body' else 'line',points=[r(v) for v in (P-o).ravel()],weights=[[[used.index(segs[i]),round(float(q[i]),3)] for i in np.nonzero(q)[0]] for q in w]))
    paths.sort(key=lambda p:p['tone']!='body')
    p=dict(bones=bones,neck=[r(v) for v in J['neck']-o] if 'trunk' in src else None,shoulder=[r(v) for v in J['shoulder']-o] if 'trunk' in src else None,paths=paths);doc['parts'][k]={a:b for a,b in p.items() if b is not None}
json.dump(doc,open(sys.argv[1],'w'),separators=(',',':'))
