import cut;from cut import *
from pose import *
def art_of(clipname,t,bones,uses,clips=None,keepw=.02,extra=None,S=1500,wide=None):
    """One part. clips: list of (kind, joint, joint2, radius): the smooth edge where the part ends."""
    h,_=clip(clipname);R=rig(h['rig']);J,W=weights(R);sc,_=scene(clipname,t);v,tri,_=sc[0]
    cam=Camera(270,0,60);cam.fit([(sc[:1],[])],1.08);paint=body.paint(h['rig'],*uses);k=cam.span/S*100
    flat=lambda V:np.stack([(q:=cam.px(V,S))[0]*k,-q[1]*k],1)
    def jt(a,b):q=np.minimum(W[:,J.index(a)],W[:,J.index(b)]);q=q*(q>.3);return flat(((v*q[:,None]).sum(0)/q.sum())[None])[0]
    JT=dict(hip=jt('pelvis','thighL'),knee=jt('thighL','shinL'),ankle=jt('shinL','footL'),shoulder=jt('chest','upperL'),elbow=jt('upperL','fore0L'),wrist=jt('fore2L','gripL'),neck=jt('chest','head'),waist=jt('pelvis','chest'))
    ids=[J.index(b) for b in bones];allow=ids+[J.index(b) for b in(extra or [])];wt=W[:,allow].sum(1);keep=wt[tri].min(1)>.5 if extra else W[:,ids].sum(1)[tri].max(1)>keepw
    if bones[0]!='pelvis':keep&=v[:,0][tri].mean(1)<.0
    I=draw([(v,tri[keep],np.ones(keep.sum(),int))],cam,S//3,paint[keep],3)
    solid=cv2.morphologyEx((I>0).astype(np.uint8),cv2.MORPH_CLOSE,ell(2.2/k))
    n,lb,st,_=cv2.connectedComponentsWithStats(solid);solid=lb==1+np.argmax(st[1:,4])
    inv=cv2.connectedComponents((~solid).astype(np.uint8))[1];solid=inv!=inv[0,0]
    y,x=np.mgrid[:I.shape[0],:I.shape[1]];X=x*k;Y=-y*k;M=solid.copy()
    for a_,b_,r in clips or []:   # past joint a_ (away from b_) only what lies in a circle
        A_,B_=JT[a_],JT[b_];d=(B_-A_)/np.hypot(*(B_-A_));u=(X-A_[0])*d[0]+(Y-A_[1])*d[1];M&=(u>(9 if a_=='hip' and b_=='shoulder' else 0))|(np.hypot(X-A_[0],Y-A_[1])<r)
    if wide:
        A_,B_=JT[wide[0]],JT[wide[1]];d=(B_-A_)/np.hypot(*(B_-A_));M&=~(((X-A_[0])*d[0]+(Y-A_[1])*d[1]<np.hypot(*(B_-A_)))&((lambda q:-q if wide[0]=='hip' else abs(q))((X-A_[0])*d[1]-(Y-A_[1])*d[0])>wide[2]))
    M=cv2.GaussianBlur(M.astype(np.float32),(0,0),.35/k)>.5
    n,lb,st,_=cv2.connectedComponentsWithStats(M.astype(np.uint8));M=lb==1+np.argmax(st[1:,4])
    ink=(I==0)&solid&(cv2.erode(M.astype(np.uint8),ell(1.2/k))>0);
    if wide and wide[0]=='hip':ink&=(np.hypot(X-JT['hip'][0],Y-JT['hip'][1])>7.5)
    if bones[0]=='pelvis':ink&=(np.hypot(X-JT['hip'][0],Y-JT['hip'][1])>8)&(np.hypot(X-JT['shoulder'][0],Y-JT['shoulder'][1])>7.5)
    ink=big(ink,.5/k/k)
    segs=sorted(set(SEG.values()));Sg=np.zeros((len(v),len(segs)));use=[J.index(b) for b in bones]
    for b in bones:Sg[:,segs.index(SEG[b])]+=W[:,J.index(b)]
    used=np.unique(tri[keep]);used=used[Sg[used].sum(1)>.05];tree=cKDTree(flat(v[used]));A=[]
    for tone,m in(('body',M),('ink',ink),('helper',(I==4)&M&~ink),('muscle',(I==2)&M&~ink)):
        cs,hi=cv2.findContours(m.astype(np.uint8),cv2.RETR_EXTERNAL if tone in('body','ink') else cv2.RETR_CCOMP,cv2.CHAIN_APPROX_NONE)
        for i,c in enumerate(cs):
            if cv2.contourArea(c)*k*k<(.5 if tone=='ink' else 1.2):continue
            p=cv2.approxPolyDP(c,(.1 if tone!='body' else .12)/k,True)[:,0].astype(float)+.5
            if len(p)<3:continue
            q=[]
            for a,b in zip(p,np.roll(p,-1,0)):n=max(1,int(np.hypot(*(b-a))*k/2.5));q+=[a+(b-a)*j/n for j in range(n)]
            P=np.array(q)*k*[1,-1];d,ix=tree.query(P,k=24);g=np.exp(-(d/2.)**2)+1e-6;w=(Sg[used][ix]*g[...,None]).sum(1);w/=w.sum(1,keepdims=True)+1e-9;A.append((tone,P,w))
    return A,JT,segs
import os
LT=float(os.environ.get('LT','.24'))
LEG=['thighL','shinL','footL','pelvis'];TR=['pelvis','chest','head']
def solid(C,P):   # non-zero fill: no holes where the outline crosses itself
    q=np.round(C.p(P)*16).astype(np.int32);z=np.zeros(C.I.shape[:2],np.uint8);cv2.fillPoly(z,[q],255,cv2.LINE_AA,4)
    cs,_=cv2.findContours((z>100).astype(np.uint8),cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE);f=np.zeros_like(z);cv2.drawContours(f,cs,-1,255,-1);z=np.maximum(z,f)[...,None]/255.
    C.I[:]=(C.I*(1-z)+np.array(PAL['ink'])*z).astype(np.uint8)
def layer2(C,part,pose_to,muscles,halo=None,shift=(0,0),gap=1.4):
    A_,J0,segs=part;A=pose_to[0](J0);B=pose_to[1](J0);T=[(t,move(P,w,segs,A,B)+shift,w) for t,P,w in A_]
    for t,P,w in T:
        if t!='body':continue
        if halo is None:C.line(P,PAL['panel'],2*gap,True)
        else:
            i=segs.index(halo);kk=w[:,i]<.55
            for a in range(len(P)):
                if kk[a]:C.line(np.array([P[a-1],P[a]]),PAL['panel'],2*gap)
    for tones in(('body',),('helper',),('muscle',),('ink',)):
        Q=[P for t,P,_ in T if t in tones]
        if tones[0]=='body':
            for P in Q:solid(C,P)
            continue
        if Q and (muscles or tones[0] in('body','ink')):C.fill(Q,PAL['ink' if tones[0]=='body' else 'panel' if tones[0]=='ink' else tones[0]])
if __name__=='__main__':
    U=D=([],[]);X={}
    X['leg']=art_of('barbell-squat',LT,LEG,U,[('hip','knee',15.5)],wide=('hip','knee',14.5))
    X['legD']=art_of('barbell-squat',LT,LEG,D,[('hip','knee',15.5)],wide=('hip','knee',14.5))
    X['trunk']=art_of('barbell-squat',.3,TR,U,[('hip','shoulder',11)],keepw=.5)
    X['trunkD']=art_of('barbell-deadlift',.2,TR,D,[('hip','shoulder',11)],keepw=.5)
    X['upper']=art_of('barbell-curl',.0,['upperL','fore0L'],U,[('shoulder','elbow',9),('elbow','shoulder',5.5)],keepw=.35,wide=('shoulder','elbow',10))
    X['fore']=art_of('barbell-curl',.0,['fore0L','fore1L','fore2L','gripL','upperL'],U,[('elbow','wrist',5.5)])
    X['armD']=art_of('barbell-deadlift',.5,['upperL','fore0L','fore1L','fore2L','gripL'],D,[('shoulder','elbow',9)],keepw=.35,wide=('shoulder','elbow',10))
    pickle.dump(X,open('parts.pkl','wb'));o=[]
    for n,(A,J,s) in X.items():
        P=np.vstack([q[1] for q in A if q[0]=='body']);c=(P.max(0)+P.min(0))/2;C=Canvas(300,420,125,0,c[0]);C.fl=-(c[1]-62)
        for t in('body','helper','muscle','ink'):
            Q=[q[1] for q in A if q[0]==t]
            if Q:C.fill(Q,PAL['ink' if t=='body' else 'panel' if t=='ink' else t])
        for j in J.values():C.circ(j,1,(0,200,0))
        I=C.done();cv2.putText(I,n,(8,24),0,.8,(0,255,255),2);o.append(I);print(n,len(A),sum(len(q[1]) for q in A))
    cv2.imwrite('parts.png',np.hstack(o))
