"""The second look of v0.168.1: reference for PlateFinder.platesAt. `new` gives the plates at a tap (frame px).
Tried on the tripod bench and the 250 kg deadlift, see the numbers in docs/test_results.md."""
import reference as ref,numpy as np,cv2
cv2.setNumThreads(1)
old=ref.cands
def ok(q,tx,ty):return min(q[2:4])>.72*max(q[2:4]) and max(q[2:4])<.32*ref.W and np.hypot(q[0]-tx,q[1]-ty)<1.02*max(q[2:4])
def second(g,F,tx,ty,top=3,R=12,st=4,keep=3):
    """The best outlines once more from circles close to them: the first search can stop on a wrong hill."""
    gx,gy=ref.grads(g);S=[]
    for q,s in sorted(F,key=lambda f:-f[1])[:top]:
        r0=max(q[2:4]);C=np.array([(q[0]+dx,q[1]+dy,r,r,0) for r in np.arange(.82*r0,1.06*r0,2.5) for dx in np.arange(-R,R+1,st) for dy in np.arange(-R,R+1,st)])
        sc=np.concatenate([ref.ringscore(gx,gy,C[i:i+3000]) for i in range(0,len(C),3000)]);n=0;T=[]
        for i in np.argsort(-sc):
            if all(np.hypot(*(C[i,:2]-t[:2]))+abs(C[i,2]-t[2])>8 for t in T):T.append(C[i]);n+=1
            if n==keep:break
        S+=T
    return F+[(q,s) for q,s in(ref.fitrim(g,c) for c in S) if ok(q,tx,ty)]
def new(g,tx,ty,n=14):
    F=old(g,tx,ty,n);return second(g,F,tx,ty) if F else F
