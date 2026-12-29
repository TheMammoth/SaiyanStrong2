"""Cuts the muscle man, seen from the side, into parts that can be bent: every point of an outline knows its bones."""
import sys;sys.path.insert(0,__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)),'..','exercise_art'))   # man.py and body.py
from man import *;import body
from scipy.spatial import cKDTree
SEG=dict(pelvis='trunk',chest='trunk',head='head',thighL='thigh',shinL='shin',footL='foot',upperL='upper',fore0L='fore',fore1L='fore',fore2L='fore',gripL='hand')
def weights(R):
    J=R[0]['joints'];W=np.zeros((R[6],len(J)));np.add.at(W,(R[3],R[4]),R[5][:,3]);W/=W.sum(1,keepdims=True);return J,W
def rest(clipname,t,parts,uses,S=1500):
    """parts: name -> bones. Returns per part the areas with points (cm), and weights per segment; and the joints (cm)."""
    h,_=clip(clipname);R=rig(h['rig']);J,W=weights(R);sc,_=scene(clipname,t);v,tri,_=sc[0]
    cam=Camera(270,0,60);cam.fit([(sc[:1],[])],1.08);paint=body.paint(h['rig'],*uses)
    def flat(V):
        x,y,z,_=cam.px(V,S);k=cam.span/S*100;return np.stack([x*k,-y*k],1)
    def jt(a,b):q=np.minimum(W[:,J.index(a)],W[:,J.index(b)]);q=q*(q>.3);return flat(((v*q[:,None]).sum(0)/q.sum())[None])[0]
    JT=dict(hip=jt('pelvis','thighL'),knee=jt('thighL','shinL'),ankle=jt('shinL','footL'),shoulder=jt('chest','upperL'),elbow=jt('upperL','fore0L'),wrist=jt('fore2L','gripL'),neck=jt('chest','head'))
    segs=sorted(set(SEG.values()));out={}
    for name,bones in parts.items():
        ids=[J.index(b) for b in bones];wt=W[:,ids].sum(1);keep=wt[tri].max(1)>.12 
        side=v[:,0][tri].mean(1)<.02 if name!='trunk' else np.ones(len(tri),bool);keep&=side
        I=draw([(v,tri[keep],np.ones(keep.sum(),int))],cam,S//3,paint[keep],3)
        Sg=np.zeros((len(v),len(segs)))
        for b in bones:Sg[:,segs.index(SEG[b])]+=W[:,J.index(b)]
        used=np.unique(tri[keep]);tree=cKDTree(flat(v[used]));A=[]
        for tone,m in(('body',(I>0)),('helper',I==4),('muscle',I==2)):
            cs,hi=cv2.findContours(m.astype(np.uint8),cv2.RETR_CCOMP,cv2.CHAIN_APPROX_NONE)
            for i,c in enumerate(cs):
                k=cam.span/S*100
                if cv2.contourArea(c)*k*k<.6:continue
                p=cv2.approxPolyDP(c,.16/k,True)[:,0].astype(float)+.5
                if len(p)<3:continue
                # long straight pieces get points in between, so they can bend
                q=[]
                for a,b in zip(p,np.roll(p,-1,0)):
                    n=max(1,int(np.hypot(*(b-a))*k/2.5));q+=[a+(b-a)*j/n for j in range(n)]
                P=np.array(q)*k*[1,-1]
                d,ix=tree.query(P,k=24);g=np.exp(-(d/2.)**2)+1e-6;w=(Sg[used][ix]*g[...,None]).sum(1);w/=w.sum(1,keepdims=True)+1e-9
                A.append((tone,P,w))
        out[name]=A
    return out,JT,segs
