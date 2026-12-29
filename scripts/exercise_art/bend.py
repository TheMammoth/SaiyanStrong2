"""Outlines with depth and bones, per frame: python3 bend.py out.json"""
from parts import *
import json,sys
G=['trunk','head','thighL','shinL','footL','upperL','foreL','handL','thighR','shinR','footR','upperR','foreR','handR']
def grp(j):
    if j in('pelvis','chest'):return 0
    if j=='head':return 1
    s=j[-1];b=j[:-1];return G.index({'thigh':'thigh','shin':'shin','foot':'foot','upper':'upper','fore0':'fore','fore1':'fore','fore2':'fore','grip':'hand'}[b]+s)
Z=640;N=25;START={'barbell-overhead-press':0,'barbell-bench-press':.16}
def contours(m,k,mn,fine=.13,hole=True):
    """k cm per px"""
    cs,hi=cv2.findContours(m.astype(np.uint8),cv2.RETR_CCOMP,cv2.CHAIN_APPROX_NONE);o=[]
    for i,c in enumerate(cs):
        inner=hi[0][i][3]>=0
        if cv2.contourArea(c)*k*k<mn or (inner and not hole):continue
        p=cv2.approxPolyDP(c,fine/k,True)[:,0].astype(float)+.5
        if len(p)<3:continue
        q=[]
        for a,b in zip(p,np.roll(p,-1,0)):n=max(1,int(np.hypot(*(b-a))*k/5));q+=[a+(b-a)*j/n for j in range(n)]
        o.append((np.array(q),inner))
    return o
def one(c):
    h,_=clip(c);R=rig(h['rig']);J,W=weights(R);T=np.linspace(START[c],.5,240);mid=lambda t:(lambda w:(w[0]+w[1])/2)(scene(c,t)[1]);Q=[mid(t) for t in T];d=np.r_[0,np.cumsum([np.hypot(*(b-a)[1:]) for a,b in zip(Q,Q[1:])])];ts=np.interp(np.linspace(0,d[-1],N),d+np.arange(240)*1e-9,T)
    S=[scene(c,t)[0] for t in ts];B=[mid(t) for t in ts];cam=Camera(315,14,4.2);cam.fit([(q,[]) for q in S],1.06,machine=True);SS=Z*3;k=cam.span/SS*100;white=body.paint(h['rig'],[],[])
    Wg=np.zeros((len(S[0][0][0]),len(G)));[np.add.at(Wg.T,grp(j),W[:,i]) for i,j in enumerate(J)]
    out=dict(cam=dict(f=cam.f.tolist(),r=cam.r.tolist(),u=cam.u.tolist(),c=cam.c.tolist(),d=cam.d,mid=cam.mid.tolist(),span=cam.span),frames=[],grip=float(abs({'barbell-overhead-press':.277,'barbell-bench-press':.41}[c])))
    # the bench: once, a flat picture in space (only projected)
    ms=[q for q in S[0][1:] if q[2][0]==3]
    if ms:
        I=draw([(S[0][0][0],S[0][0][1],None)]+ms,cam,Z,white);I2=None
        # alone, without the man in front of it
        far_=S[0][0][0]*0+np.array([0,-50,0.]);A=draw([(far_,S[0][0][1],None)]+ms,cam,Z,white);out['machine']=[np.round(p/3,1).ravel().tolist() for p,_ in contours(A==3,k,1,.13)]
    fl=S[0][0][0][:,1].min();out['floor']=float(fl)
    for q,bar in zip(S,B):
        v,tr,_=q[0];jo=lambda a,b:(lambda w:(v*w[:,None]).sum(0)/w.sum())((lambda w:w*(w>.3))(np.minimum(W[:,J.index(a)],W[:,J.index(b)])))
        jt=dict(neck=jo('chest','head'),bar=bar)
        for s in'LR':jt.update({'sh'+s:jo('chest','upper'+s),'el'+s:jo('upper'+s,'fore0'+s),'wr'+s:jo('fore2'+s,'grip'+s),'hip'+s:jo('pelvis','thigh'+s),'kn'+s:jo('thigh'+s,'shin'+s),'an'+s:jo('shin'+s,'foot'+s)})
        top=v[Wg[:,1]>.9];jt['top']=top[top[:,1].argmax()] if c.endswith('head-press') else jt['neck']+(top.mean(0)-jt['neck'])*1.8
        for s in'LR':ft=v[Wg[:,G.index('foot'+s)]>.9];jt['toe'+s]=np.array([ft[ft[:,2].argmax()][0],jt['an'+s][1],ft[:,2].max()])
        f=np.cross(v[tr[:,1]]-v[tr[:,0]],v[tr[:,2]]-v[tr[:,0]]);n=np.zeros_like(v);[np.add.at(n,tr[:,i],f) for i in range(3)];n/=np.linalg.norm(n,axis=1,keepdims=True)+1e-12
        x,y,z,w=cam.px(v,SS);ok=np.nonzero((n@cam.f>-.15)&(np.bincount(tr.ravel(),minlength=len(v))>0))[0];tree=cKDTree(np.stack([x,y],1)[ok])
        man=draw([q[0]],cam,Z,white);solid=cv2.morphologyEx((man>0).astype(np.uint8),cv2.MORPH_CLOSE,ell(1.6/k));
        inv=cv2.connectedComponentsWithStats(1-solid);keep=inv[2][:,4]*k*k>3;keep[0]=False;sil=~keep[inv[1]]
        ink=big((man==0)&(cv2.erode(sil.astype(np.uint8),ell(.5/k))>0),.25/k/k)
        def attach(P):
            dd,ix=tree.query(P,k=16,distance_upper_bound=1e9);res=[];g=[]
            for p,di,i in zip(P,dd,ix):
                j=ok[i[di<max(1.6/k,di[0]*1.5)]] if di[0]<1.6/k else ok[i[:3]];zz=z[j];j=j[zz>zz.max()-.05];dj=np.hypot(x[j]-p[0],y[j]-p[1])*k;a=np.exp(-(dj/1.2)**2)+1e-6;a/=a.sum();zv=(z[j]*a).sum();wg=(Wg[j]*a[:,None]).sum(0)
                sc=cam.d/(cam.d-zv);X=((p[0]-SS/2)*cam.span/SS+cam.mid[0])/sc;Y=(-(p[1]-SS/2)*cam.span/SS+cam.mid[1])/sc;q3=cam.c+cam.r*X+cam.u*Y+cam.f*zv
                g.append(wg);res.append(np.round(q3*1000).astype(int))
            Gm=np.array(g)   # even along the outline: neighbours may not belong to different bones from one point to the next
            for _ in range(2):
                near=lambda s_:np.exp(-(np.linalg.norm(np.array(res)-np.roll(res,s_,0),axis=1)/60)**2)[:,None]
                Gm=(Gm*2+np.roll(Gm,1,0)*near(1)+np.roll(Gm,-1,0)*near(-1))/(2+near(1)+near(-1))
            g=[]
            for wg in Gm:o=np.argsort(-wg)[:4];ww=wg[o]/wg[o].sum();g.append([[int(a_),round(float(b_),3)] for a_,b_ in zip(o,ww) if b_>.015])
            return np.array(res).ravel().tolist(),g
        P=[];
        for tone,m,mn in(('b',sil,3),('l',ink,.25)):
            for p,_ in contours(m,k,mn):a,g=attach(p);P.append([tone,a,g])
        bars=[(q_[0],q_[1],np.full(len(q_[1]),3)) for q_ in q[1:] if q_[2][0]==1];V=draw([q[0]]+bars,cam,Z,white)==3
        # the bar moves as a whole: its points in the plane through the bar
        BP=[]
        for p,_ in contours(V,k,.6,.13):
            X=(p[:,0]-SS/2)*cam.span/SS+cam.mid[0];Y=-(p[:,1]-SS/2)*cam.span/SS+cam.mid[1];o_=(bar-cam.c)
            D=np.outer(X,cam.r)+np.outer(Y,cam.u)-0;eye=cam.f*cam.d;dr=D-eye  # ray from the eye through the picture plane
            # vertical plane that holds the bar (its direction is x)
            nn=np.array([0,0,1.]);s=((o_-eye)@nn)/(dr@nn);q3=cam.c+eye+dr*s[:,None];BP.append(np.round(q3*1000).astype(int).ravel().tolist())
        out['frames'].append(dict(j={a_:[round(float(b_),4) for b_ in b] for a_,b in jt.items()},p=P,b=BP))
    print(c,'points',sum(len(p[1])//3 for f in out['frames'] for p in f['p'])//N,'paths',len(out['frames'][0]['p']));return out
if __name__=='__main__':
    D=dict(OVERHEAD_PRESS=one('barbell-overhead-press'),BENCH=one('barbell-bench-press'));json.dump(D,open(sys.argv[1],'w'),separators=(',',':'));import os;print(os.path.getsize(sys.argv[1])//1024,'KB')
