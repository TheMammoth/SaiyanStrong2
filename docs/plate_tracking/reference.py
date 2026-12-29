"""Reference for docs/plate_tracking_spec.md. The method that was tested, in Python; not used by the app.
Test code: read it for the steps and the numbers, don't copy its style.
Since v0.168.1: `second_look.new` at each tap, `sharp` as the last step for a very clear edge, `hidden` when no outline is good enough.
Usage: python3 reference.py clip_720_wide.mp4 firstFrame lastFrame frame,x,y [frame,x,y ...]   (taps in px of the clip)
"""
import sys,cv2,numpy as np
AN=np.linspace(0,2*np.pi,180,endpoint=False);ca,sa=np.cos(AN),np.sin(AN)
REF=4.0   # 80th percentile of the edge strength in a normally lit gym clip
def grads(g):
    """Brightness change in x and y, scaled so a dark clip gives the same values as a well lit one."""
    g=g.astype(np.float32);b=cv2.GaussianBlur(g,(0,0),1.5);X,Y=cv2.Sobel(b,cv2.CV_32F,1,0,scale=.125),cv2.Sobel(b,cv2.CV_32F,0,1,scale=.125)
    k=REF/max(.05,np.percentile(np.hypot(X,Y)[::4,::4],80))
    if k>1.6:   # dark or flat picture: smooth more, then lift
        b=cv2.GaussianBlur(g,(0,0),2.5);X,Y=cv2.Sobel(b,cv2.CV_32F,1,0,scale=.125),cv2.Sobel(b,cv2.CV_32F,0,1,scale=.125)
        k=REF/max(.05,np.percentile(np.hypot(X,Y)[::4,::4],80))
    k=min(max(k,1.0),12.0);return X*k,Y*k
SIDE_COVERED=False   # set to True when the left or right side of the plate is hidden
def ringscore(gx,gy,P):  # P: N x (cx,cy,a,b,rot) -> saturated normal gradient mean
    P=np.atleast_2d(P);cx,cy,a,b,ro=[P[:,i:i+1] for i in range(5)];c,s=np.cos(ro),np.sin(ro)
    u=ca*a;v=sa*b;nu=ca/a;nv=sa/b;l=np.hypot(nu,nv);nx=(nu*c-nv*s)/l;ny=(nu*s+nv*c)/l
    x=(cx+u*c-v*s).astype(np.float32);y=(cy+u*s+v*c).astype(np.float32)
    g=abs(cv2.remap(gx,x,y,1)*nx+cv2.remap(gy,x,y,1)*ny)
    v=np.minimum(g,8)/8
    if not SIDE_COVERED:return v.mean(1)
    part=lambda m:(v*m).sum(1)/np.maximum(1,m.sum(1));top,bottom,left,right=part(ny<-.7),part(ny>.7),part(nx<-.7),part(nx>.7)
    return .35*top+.35*bottom+.22*np.maximum(left,right)+.08*np.minimum(left,right)
def fitrim(g,p0,free=5):
    gx,gy=grads(g);best=np.array(p0,float);sc=ringscore(gx,gy,best)[0]
    st=np.array([8,8,6,6,.15])[:free]
    while st[0]>.05:
        C=[best]
        for i in range(free):
            for q in(-2,-1,1,2):
                z=best.copy();z[i]+=q*st[i];C.append(z)
        for sx in(-1,1):
            for sy in(-1,1):z=best.copy();z[0]+=sx*st[0];z[1]+=sy*st[1];C.append(z)
        S=ringscore(gx,gy,np.array(C));k=S.argmax()
        if k:best=C[k];sc=S[k]
        else:st/=2
    return best,sc
def load(f):
    c=cv2.VideoCapture(f);G=[]
    while 1:
        ok,x=c.read()
        if not ok:break
        G.append(cv2.cvtColor(x,cv2.COLOR_BGR2GRAY))
    return G
def angs(gx,gy,q):
    cx,cy,a,b,ro=q;c,s=np.cos(ro),np.sin(ro);u=ca*a;v=sa*b;nu=ca/a;nv=sa/b;l=np.hypot(nu,nv);nx=(nu*c-nv*s)/l;ny=(nu*s+nv*c)/l
    B=0
    for o in(-1.5,0,1.5):
        x=(cx+u*c-v*s+o*nx).astype(np.float32)[None];y=(cy+u*s+v*c+o*ny).astype(np.float32)[None]
        X=cv2.remap(gx,x,y,1)[0];Y=cv2.remap(gy,x,y,1)[0];m=np.hypot(X,Y);d=abs(X*nx+Y*ny);B=np.maximum(B,np.where(d>.9*m,np.minimum(d,6)/6,0))
    return B
W=720
def cands(g,tx,ty,n=14):
    gx,gy=grads(g);C=np.array([(tx+dx,ty+dy,r,r,0) for r in np.arange(.08*W,.30*W,5) for dx in np.arange(-.85*r,.86*r,8) for dy in np.arange(-.85*r,.86*r,8) if dx*dx+dy*dy<(.9*r)**2],np.float32)
    sc=np.concatenate([ringscore(gx,gy,C[i:i+3000]) for i in range(0,len(C),3000)]);top=[]
    for i in np.argsort(-sc):
        if all(np.hypot(*(C[i,:2]-q[:2]))+abs(C[i,2]-q[2])>12 for q in top):top.append(C[i])
        if len(top)==n:break
    F=[fitrim(g,c) for c in top];return [(q,s) for q,s in F if min(q[2:4])>.72*max(q[2:4]) and max(q[2:4])<.32*W and np.hypot(q[0]-tx,q[1]-ty)<1.02*max(q[2:4])]
def near(g,q,R=10,st=5):   # refit the position only, a few starts
    gx,gy=grads(g);P=np.array([(q[0]+dx,q[1]+dy,*q[2:]) for dx in np.arange(-R,R+1,st) for dy in np.arange(-R,R+1,st)]);k=ringscore(gx,gy,P).argmax();return fitrim(g,P[k],2)
def follow(G,start,frames,seq):
    """One direction from a tap. Covered plate: stay, then look around the last place with the same size."""
    a=start.copy();v=np.zeros(2);good=[];lost=0
    for i in frames:
        z=a.copy();z[:2]+=v;n,s=fitrim(G[i],z,2);usual=np.median(good[-60:]) if len(good)>5 else s
        if s<.7*usual:
            lost+=1;R=min(12+4*lost,.8*max(a[2:4]))
            m,t=near(G[i],a,R,max(5,R/6))
            if t>=.8*usual:n,s,lost=m,t,0;v=np.zeros(2);a=n
            else:v=np.zeros(2);seq[i]=(*a,0.);continue      # lost: filled in later from the frames around it
        else:v=.5*(n[:2]-a[:2]);a=n;lost=0
        good.append(s);seq[i]=(*a,s)
def fill(A):
    ok=A[:,5]>0;k=np.arange(len(A))
    for c in(0,1):A[:,c]=np.interp(k,k[ok],A[ok,c])
    return A
def quarters(gx,gy,q):   # which points are at the top, the bottom, the left and the right
    c,s=np.cos(q[4]),np.sin(q[4]);nu,nv=ca/q[2],sa/q[3];l=np.hypot(nu,nv);nx=(nu*c-nv*s)/l;ny=(nu*s+nv*c)/l;return ny<-.7,ny>.7,nx<-.7,nx>.7
def hidden(GR,at,q):
    """Both sides, the top or the bottom of the followed plate are missing. at = its centre in each frame, taken exactly."""
    m=np.median([angs(gx,gy,np.r_[c,q[2:]]) for (gx,gy),c in zip(GR,at)],0);t,b,l,r=[m[k].mean() for k in quarters(0,0,q)];return t<.15 or b<.15 or max(l,r)<.15
def fine(gx,gy,P):   # ringscore with a small extra for the sharpest edge
    P=np.atleast_2d(P);cx,cy,a,b,ro=[P[:,i:i+1] for i in range(5)];c,s=np.cos(ro),np.sin(ro);u=ca*a;v=sa*b;nu=ca/a;nv=sa/b;l=np.hypot(nu,nv);nx=(nu*c-nv*s)/l;ny=(nu*s+nv*c)/l
    x=(cx+u*c-v*s).astype(np.float32);y=(cy+u*s+v*c).astype(np.float32);g=abs(cv2.remap(gx,x,y,1)*nx+cv2.remap(gy,x,y,1)*ny);return ringscore(gx,gy,P)+.02*(np.minimum(g,60)/60).mean(1)
def sharp(GR,at,q0,size=.04,centre=.08):
    """Size and centre (an offset from at) to the sharpest edge over all frames, never further than these shares of the radius."""
    R=max(q0[2:4]);moves=[(i,j) for i in(-2,-1,0,1,2) for j in(-2,-1,0,1,2) if (i==0)|(j==0)|(abs(i)==abs(j)==1) and (i,j)!=(0,0)]
    def place(gx,gy,start):
        z=start.copy();sc=fine(gx,gy,z)[0];st=2.
        while st>.05:
            C=np.array([(z[0]+i*st,z[1]+j*st,*z[2:]) for i,j in moves]);S=fine(gx,gy,C);S[np.hypot(C[:,0]-start[0],C[:,1]-start[1])>centre*R]=-1;k=S.argmax()
            if S[k]>sc:z,sc=C[k],S[k]
            else:st/=2
        return z[:2]-start[:2],sc
    def fit(q):F=[place(gx,gy,np.r_[c+q[:2],q[2:]]) for (gx,gy),c in zip(GR,at)];return np.mean([f[1] for f in F]),[f[0] for f in F]
    q=q0.copy();sc,mv=fit(q);st=2.
    while st>.2:
        better=False
        for i,j in((1,1),(-1,-1),(1,0),(-1,0),(0,1),(0,-1)):
            z=q+[0,0,i*st,j*st,0]
            if abs(z[2:4]-q0[2:4]).max()>size*R:continue
            s,m=fit(z)
            if s>sc:q,sc,mv,better=z,s,m,True
        if not better:st/=2
    m=np.median(mv,0);q[:2]=q0[:2]+m*min(1,centre*R/max(np.hypot(*m),1e-9));return q
DBG=0
def run(G,taps,lo,hi,verbose=1,edge=None):
    from second_look import new   # the first search and the second look
    taps=sorted(taps);L=[new(G[i],x,y) for i,x,y in taps]
    # same size must fit at every tap
    best=[]
    for j,c in enumerate(L):
        for q,s in c:
            tot=[s];pos=[None]*len(taps);pos[j]=q
            for k,c2 in enumerate(L):
                if k==j:continue
                opt=[near(G[taps[k][0]],np.array([*p[:2],*q[2:]]),8,4) for p,_ in sorted(c2,key=lambda c:-c[1])[:17]];b=max(opt,key=lambda o:o[1]);tot.append(b[1]);pos[k]=b[0]
            best.append((min(tot),q,pos))
    best.sort(key=lambda b:-b[0]);s0,_,pos=best[0]
    # track the clearest ring from the nearest tap
    seq={}
    for j,(i0,_,_) in enumerate(taps):
        l=lo if j==0 else (taps[j-1][0]+i0)//2;h=hi if j==len(taps)-1 else (taps[j+1][0]+i0)//2
        for rng in(range(i0,h),range(i0-1,l-1,-1)):
            follow(G,pos[j],rng,seq)
    A=fill(np.array([seq[i] for i in range(lo,hi)]));sz=A[0,2:5]
    fr=sorted(set(np.linspace(lo,hi-1,12).astype(int))|{t[0] for t in taps});GR=[grads(G[k]) for k in fr]
    # bigger rings round it: seen in most frames, all the way round
    def cover(q):
        S=[]
        for (gx,gy),k in zip(GR,fr):
            p=q.copy();p[:2]+=A[k-lo,:2];P=np.array([(p[0]+dx,p[1]+dy,*p[2:]) for dx in range(-6,7,3) for dy in range(-6,7,3)]);p=P[ringscore(gx,gy,P).argmax()];S.append(angs(gx,gy,p))
        m=np.median(S,0);return (m>.35).mean(),m.reshape(12,15).mean(1)
    base=np.array([0,0,*sz]);rings=[]
    cc=[]
    k0=[fr.index(t[0]) for t in taps]+[len(fr)//2]
    for k in set(k0):
        gx,gy=GR[k];x,y=A[fr[k]-lo,:2];r0=max(sz[:2]);ra=min(sz[:2])/r0
        C=np.array([(x+dx,y+dy,r*(sz[0]/r0)**e,r*(sz[1]/r0)**e,sz[2]) for r in np.arange(.9*r0,min(2.4*r0,.31*W),2.5) for dx in np.arange(-.25*r,.26*r,5) for dy in np.arange(-.25*r,.26*r,5) for e in(0,1)]);sc=np.concatenate([ringscore(gx,gy,C[i:i+3000]) for i in range(0,len(C),3000)])
        for lo_ in np.arange(.9,2.4,.06):
            m=(C[:,2:4].max(1)>=lo_*r0)&(C[:,2:4].max(1)<(lo_+.06)*r0)
            if m.any():
                q,s=fitrim(G[fr[k]],C[m][sc[m].argmax()]);cc.append(np.array([q[0]-x,q[1]-y,*q[2:]]))
    for q in[base]+cc:
        if all(abs(q-e[1])[:4].sum()>5 for e in rings) and min(q[2:4])>.72*max(q[2:4]):c,m=cover(q);rings.append((c,q,m))
    # one size for all frames: joint refinement
    def joint(z):
        t=0
        for (gx,gy),k in zip(GR,fr):
            p=z.copy();p[:2]+=A[k-lo,:2];P=np.array([(p[0]+dx,p[1]+dy,*p[2:]) for dx in range(-8,9,2) for dy in range(-8,9,2)]);t+=ringscore(gx,gy,P).max()
        return t/len(fr)
    def refine(q):
        q=q.copy();js=joint(q)
        for st in(4,2,1):
            for _ in range(5):
                mv=False
                for d in((2,1),(2,-1),(3,1),(3,-1),(0,1),(0,-1),(1,1),(1,-1)):
                    z=q.copy();z[d[0]]+=d[1]*st;j=joint(z)
                    if j>js+1e-4:q,js,mv=z,j,True
                if not mv:break
        return q,js
    rad=lambda q:max(q[2:4]);final=[]
    hi_=max(map(lambda r:rad(r[1]),rings));lo_=.95*rad(sz_:=np.array([0,0,*sz]))
    while hi_>lo_:
        grp=[r for r in rings if .93*hi_<rad(r[1])<=hi_]
        for r in sorted(grp,key=lambda r:-r[0])[:2]:
            if r[0]>.45:
                q,js=refine(r[1]);cv,m=cover(q);final.append((cv,q,js,m))
        hi_*=.93
    def holds(q):
        for i,x,y in taps:
            if np.hypot(x-A[i-lo,0]-q[0],y-A[i-lo,1]-q[1])>1.04*rad(q):return False
        return True
    final=[f for f in final if holds(f[1])] or final
    if edge is not None:
        i,x,y=edge;final=[min(final,key=lambda f:abs(np.hypot(x-A[i-lo,0]-f[1][0],y-A[i-lo,1]-f[1][1])-(f[1][2]+f[1][3])/2)-6*f[0])]
    ok=[f for f in final if f[0]>=.77 and f[3].min()>.15] or [max(final,key=lambda f:f[0])]
    big=max(rad(f[1]) for f in ok);pick=max([f for f in ok if rad(f[1])>.96*big],key=lambda f:f[2])
    if DBG:print('   ',sorted({(round(float(rad(f[1]))),round(float(f[0]),2),round(float(f[2]),2),round(float(f[3].min()),2)) for f in final},reverse=True))
    at=np.array([A[k-lo,:2] for k in fr])
    if verbose and not any(f[0]>=.77 and f[3].min()>.15 for f in final) and hidden(GR,at,base):print('  something is in front of the plate')
    if pick[2]>=.97 and not SIDE_COVERED:   # only a very clear edge: on the real deadlift this made the size worse
        z=sharp(GR,at,pick[1]);c,m=cover(z);pick=(c,z,pick[2],m)
    q=pick[1]
    if verbose:
        0 and print('  clearest',sz.round(1),'score',round(float(s0),2),'| rings',[(round(float(c),2),round(float(max(q[2:4])))) for c,q,m in sorted(rings,key=lambda r:-max(r[1][2:4]))])
    seq={}
    for j,(i0,_,_) in enumerate(taps):
        l=lo if j==0 else (taps[j-1][0]+i0)//2;h=hi if j==len(taps)-1 else (taps[j+1][0]+i0)//2
        z=q.copy();z[:2]+=A[i0-lo,:2];z0,_=near(G[i0],z,8,4)
        for rng in(range(i0,h),range(i0-1,l-1,-1)):
            follow(G,z0,rng,seq)
    return fill(np.array([seq[i] for i in range(lo,hi)])),pick,A
def sheet(f,O,lo,hi,out,scale=1):
    c=cv2.VideoCapture(f);o=[];w=set(np.linspace(lo,hi-1,8).astype(int));a,b=O[0,2:4];m=int(1.35*max(a,b))
    for i in range(hi):
        _,x=c.read()
        if i in w:
            X,Y=O[i-lo,:2];P=cv2.copyMakeBorder(x,300,300,300,300,0);P=cv2.resize(P[int(Y)+300-m:int(Y)+300+m,int(X)+300-m:int(X)+300+m],(460,460));s=460/(2*m)
            cv2.ellipse(P,(230,230),(int(a*s),int(b*s)),np.degrees(O[0,4]),0,360,(0,255,255),2);cv2.drawMarker(P,(230,230),(0,255,255),0,30,2);cv2.putText(P,f'{i/30:.1f}',(10,40),0,1,(255,255,255),2);o.append(P)
    cv2.imwrite(out,np.vstack([np.hstack(o[:4]),np.hstack(o[4:])]))

if __name__=='__main__':
    G=load(sys.argv[1]);lo,hi=int(sys.argv[2]),int(sys.argv[3]);taps=[(int(a),float(b),float(c)) for a,b,c in (s.split(',') for s in sys.argv[4:])]
    O,p,A=run(G,taps,lo,hi,0)
    print('plate width, height px:',(2*O[0,2:4]).round(1),' seen all round:',round(float(p[0]),2))
    sheet(sys.argv[1],O,lo,hi,'result.png')
