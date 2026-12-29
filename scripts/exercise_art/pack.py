"""bend.json -> one small file per lift: python3 pack.py bend.json <folder>"""
import json,sys,os
D=json.load(open(sys.argv[1]));o=sys.argv[2];os.makedirs(o,exist_ok=True)
for k,L in D.items():
    f=[]
    for F in L['frames']:
        P=[]
        for t,p,w in F['p']:
            q=[]
            for z in w:
                s=[[b,round(v*1000)] for b,v in z];s[0][1]+=1000-sum(v for _,v in s);q+=[len(s)]+[x for y in s for x in y]
            P.append(dict(line=t=='l',at=p,bones=q))
        f.append(dict(joints={a:[round(v*1000) for v in b] for a,b in F['j'].items()},man=P,bar=F['b']))
    c=L['cam'];d=dict(about='The man of Body mechanics from 45 degrees. mm; x = his left, y = up, z = forward. See docs/bendable_man_spec.md',size=640,floor=round(L['floor']*1000),grip=round(L['grip']*1000),camera={a:([round(v,6) for v in b] if isinstance(b,list) else round(b,6)) for a,b in c.items()},bench=L.get('machine',[]),frames=f)
    n=o+'/'+('man_overhead_press.json' if 'OVER' in k else 'man_bench_press.json');json.dump(d,open(n,'w'),separators=(',',':'));import zlib;print(n,os.path.getsize(n)//1024,'KB, in the app about',len(zlib.compress(open(n,'rb').read(),9))//1024)
