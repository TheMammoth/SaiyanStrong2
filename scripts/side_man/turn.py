"""The overhead press and the bench press of Body mechanics, from 45 degrees: python3 turn.py <folder>"""
from parts import *
import json,sys,os
PEAK={"barbell-overhead-press":.5,"barbell-bench-press":.5}
Z=640;N=25;COLS=5;AZ,EL,DIST=315,14,4.2
T0=float(os.environ.get('T0','.16'))
START={'barbell-overhead-press':0,'barbell-bench-press':T0}
def one(c,name,out):
    h,_=clip(c);R=rig(h['rig']);J,W=weights(R);p=PEAK[c];S=[]
    # frames at equal distances along the bar path, without the unracking of the bench press
    T=np.linspace(START[c],p,240);Q=[(lambda w:(w[0]+w[1])/2)(scene(c,t)[1]) for t in T];d=np.r_[0,np.cumsum([np.hypot(*(b-a)[1:]) for a,b in zip(Q,Q[1:])])]
    for t in np.interp(np.linspace(0,d[-1],N),d+np.arange(240)*1e-9,T):
        sc,wt=scene(c,t);q=[]
        for i,(v,tr,cl) in enumerate(sc):
            q.append((v,tr,cl))
        v=sc[0][0];jo=lambda a,b:(lambda w:(v*w[:,None]).sum(0)/w.sum())((lambda w:w*(w>.3))(np.minimum(W[:,J.index(a)],W[:,J.index(b)])))
        S.append((q,(jo('chest','upperL')+jo('chest','upperR'))/2,(wt[0]+wt[1])/2,np.array([min(a[0][:,0].min() for a in sc[1:] if a[2][0]==1)+.01,0,0])+(wt[0]+wt[1])/2*[0,1,1]))
    cam=Camera(AZ,EL,DIST);cam.fit([(q,[]) for q,*_ in S],1.06,machine=True);fl=min(q[0][0][:,1].min() for q,*_ in S);paint=body.paint(h['rig'],[],[]);fr=[];pts=[]
    for q,sh,bar,end in S:
        I=draw(q,cam,Z,paint);fr.append(cv2.resize(np.stack([(I==3)*255,0*I,(I==1)*255],2).astype(np.uint8),(Z,Z),interpolation=cv2.INTER_AREA)&0xE0)
        P=np.array([bar,[bar[0],fl,bar[2]],end]);x,y,_,_=cam.px(P,Z);pts.append([[round(float(a),1),round(float(b),1)] for a,b in zip(x,y)])
    fx,fy,_,_=cam.px(np.array([[0,fl,0]]),Z)
    sheet=np.vstack([np.hstack(fr[k:k+COLS]) for k in range(0,N,COLS)]);cv2.imencode('.webp',sheet,[cv2.IMWRITE_WEBP_QUALITY,101])[1].tofile(f'{out}/{name}.webp')
    yb=[b[1] for _,_,b,_ in S];print(name,os.path.getsize(f'{out}/{name}.webp')//1024,'KB','bar travel cm',round((max(yb)-min(yb))*100,1),'shoulder to bar cm',round(abs(S[0][1][2]-S[0][2][2])*100,1),round(abs(S[-1][1][2]-S[-1][2][2])*100,1));lo=min(S,key=lambda q:q[2][1]);hi=max(S,key=lambda q:q[2][1]);e=lo[3];x,y,_,_=cam.px(np.array([[e[0],e[1],e[2]],[e[0],hi[3][1],e[2]]]),Z);print('forward cm',[round(float(q[2][2]-lo[2][2])*100,1) for q in S][::2],'up cm',[round(float(q[2][1]-lo[2][1])*100) for q in S][::2])
    return dict(file=name+'.webp',points=pts,straight=[[round(float(a),1),round(float(b),1)] for a,b in zip(x,y)]),fr
if __name__=='__main__':
    out=sys.argv[1];os.makedirs(out,exist_ok=True);M={}
    a,f1=one('barbell-overhead-press','overhead_press',out);b,f2=one('barbell-bench-press','bench_press',out)
    json.dump(dict(about='Body mechanics from 45 degrees. points per frame: middle of the bar, floor under it, near end of the bar. See docs/turned_man_spec.md',size=Z,columns=COLS,frames=N,lifts=dict(OVERHEAD_PRESS=a,BENCH=b)),open(out+'/turned.json','w'),separators=(',',':'))
    
