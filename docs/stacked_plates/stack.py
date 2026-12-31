"""One plate swept along the bar: half an ellipse at each end, straight in between. q=(cx,cy,a,b,rot,L): a = half axis along the bar, L = stack length in px."""
import numpy as np,cv2
N=180;AN=np.linspace(0,2*np.pi,N,endpoint=False);ca,sa=np.cos(AN),np.sin(AN)
def pts(P):
    P=np.atleast_2d(P);cx,cy,a,b,ro,L=[P[:,i:i+1] for i in range(6)];c,s=np.cos(ro),np.sin(ro)
    # points spread evenly in angle on the ellipse, plus the straight parts
    u=ca*a+np.sign(ca)*L/2;v=np.broadcast_to(sa*b,u.shape);nu=ca/a;nv=sa/b;l=np.hypot(nu,nv);nx=(nu*c-nv*s)/l;ny=(nu*s+nv*c)/l
    return (cx+u*c-v*s).astype(np.float32),(cy+u*s+v*c).astype(np.float32),nx,ny
def per(gx,gy,P,cap=8):
    x,y,nx,ny=pts(P);return np.minimum(abs(cv2.remap(gx,x,y,1)*nx+cv2.remap(gy,x,y,1)*ny),cap)/cap
def score(gx,gy,P):return per(gx,gy,P).mean(1)
def vert(q):return 2*np.hypot(q[2]*np.sin(q[4]),q[3]*np.cos(q[4]))
def fit(GR,C,q,free=(1,1,1,1,1,1),rng=None):
    """one shape for all frames; C = centres of the followed point; each frame gets a few px of play"""
    q=np.array(q,float);D=[(dx,dy) for dx in range(-6,7,3) for dy in range(-6,7,3)]
    def S(Q):
        T=0
        for (gx,gy),c in zip(GR,C):
            P=np.repeat(Q,len(D),0);P[:,:2]+=np.tile(D,(len(Q),1))+c;T=T+score(gx,gy,P).reshape(len(Q),-1).max(1)
        return T/len(GR)
    sc=S(q[None])[0];st=np.array([4,4,5,5,.12,8.])*free
    while st.max()>.25:
        M=[]
        for i in range(6):
            if free[i]:
                for k in(-2,-1,1,2):z=q.copy();z[i]+=k*st[i];M.append(z)
        for i,j in((2,5),(3,5),(0,5),(2,3),(3,4),(1,3)):
            if free[i] and free[j]:
                for k in((1,1),(1,-1),(-1,1),(-1,-1)):z=q.copy();z[i]+=k[0]*st[i];z[j]+=k[1]*st[j];M.append(z)
        M=[z for z in M if 0<=z[5]<=.8*z[3] and z[2]>.4*z[3] and z[2]<=1.03*z[3] and abs(z[4])<.7]
        if not M:break
        M=np.array(M);s=S(M);k=s.argmax()
        if s[k]>sc+1e-5:q,sc=M[k],s[k]
        else:st=st/2
    return q,sc
