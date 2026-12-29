from cut import *
import pickle
def frames(J):   # segment -> (from,to)
    return dict(trunk=(J['hip'],J['shoulder']),head=(J['neck'],J['headtop']),thigh=(J['hip'],J['knee']),shin=(J['knee'],J['ankle']),foot=(J['ankle'],J['toe']),upper=(J['shoulder'],J['elbow']),fore=(J['elbow'],J['wrist']),hand=(J['wrist'],J['handend']))
def move(P,w,segs,A,B):
    Q=np.zeros_like(P)
    for i,s in enumerate(segs):
        if w[:,i].max()<=0:continue
        (a0,b0),(a1,b1)=A[s],B[s];d0,d1=b0-a0,b1-a1;l0,l1=np.hypot(*d0),np.hypot(*d1);e0,e1=d0/l0,d1/l1;r=P-a0;u=r@e0;v=r@np.array([-e0[1],e0[0]])
        u=np.where(u<0,u,np.where(u>l0,u-l0+l1,u*l1/l0));Q+=w[:,i:i+1]*(a1+u[:,None]*e1+v[:,None]*np.array([-e1[1],e1[0]]))
    return Q
def ext(J):
    J=dict(J);J['headtop']=J['neck']+J.pop('_head');J['toe']=J['ankle']+np.array([10.,0]);J['handend']=J['wrist']+(J['wrist']-J['elbow'])/np.hypot(*(J['wrist']-J['elbow']))*5;return J
rot=lambda v,deg:np.array([v[0]*np.cos(np.radians(deg))+v[1]*np.sin(np.radians(deg)),-v[0]*np.sin(np.radians(deg))+v[1]*np.cos(np.radians(deg))])  # clockwise
PAL=dict(panel=(24,25,26),ink=(233,242,246),muscle=(68,44,255),helper=(163,147,255),red=(46,23,232))
class Canvas:
    def __init__(s,w,h,cm,floor=8,mid=-2):s.s=3;s.w,s.h=w*3,h*3;s.k=s.h/cm;s.I=np.full((s.h,s.w,3),PAL['panel'],np.uint8);s.fl=floor;s.mid=mid
    def p(s,P):P=np.atleast_2d(P);return np.stack([s.w/2+(P[:,0]-s.mid)*s.k,s.h-(P[:,1]+s.fl)*s.k],1)
    def fill(s,Ps,c):cv2.fillPoly(s.I,[np.round(s.p(P)*16).astype(np.int32) for P in Ps],c,cv2.LINE_AA,4)
    def line(s,P,c,w,closed=False):cv2.polylines(s.I,[np.round(s.p(P)*16).astype(np.int32)],closed,c,max(1,round(w*s.k)),cv2.LINE_AA,4)
    def circ(s,P,r,c,w=-1):cv2.circle(s.I,tuple(np.round(s.p(P)[0]*16).astype(int)),round(r*s.k*16),c,w if w<0 else max(1,round(w*s.k)),cv2.LINE_AA,4)
    def done(s):return cv2.resize(s.I,(s.w//3,s.h//3),interpolation=cv2.INTER_AREA)
def layer(C,part,segs,A,B,muscles,halo=None,shift=(0,0),gap=1.5):
    T=[(t,move(P,w,segs,A,B)+shift,w) for t,P,w in part]
    outer=[(P,w) for t,P,w in T if t=='body']
    big=max(outer,key=lambda q:cv2.contourArea(q[0].astype(np.float32)))
    if halo is None:C.line(big[0],PAL['panel'],2*gap,True)
    else:
        i=segs.index(halo);k=big[1][:,i]<.5;P=big[0]
        for a in range(len(P)):
            if not k[a]:C.line(np.array([P[a-1],P[a]]),PAL['panel'],2*gap)
    C.fill([P for P,_ in outer],PAL['ink'])     # holes are the ink grooves (even-odd)
    if muscles:
        for tone in('helper','muscle'):
            Q=[P for t,P,_ in T if t==tone]
            if Q:C.fill(Q,PAL[tone])
def man(C,art,pose,muscles=False,far=5,front=False):
    parts,J0,segs=art;ang=lambda v:np.degrees(np.arctan2(v[0],v[1]))
    J0=dict(J0);hv=np.array([4.,18.]);J0['_head']=hv;A=frames(ext(J0));lean0=ang(J0['shoulder']-J0['hip'])
    J=dict(pose);lean=ang(J['shoulder']-J['hip']);ex=J.pop('bar')
    # neck moves with the trunk, the head follows only half of it
    e=lambda a,b:(b-a)/np.hypot(*(b-a));d0,d1=e(J0['hip'],J0['shoulder']),e(J['hip'],J['shoulder']);r=J0['neck']-J0['shoulder'];n=lambda d:np.array([-d[1],d[0]])
    J['neck']=J['shoulder']+(r@d0)*d1+(r@n(d0))*n(d1);J['_head']=rot(hv,(lean-lean0)*.5);B=frames(ext(J))
    layer(C,parts['leg'],segs,A,B,muscles,shift=(-far,0));C.circ(ex,22.5+1.7,PAL['panel']);C.circ(ex,22.5,PAL['ink']);[C.circ(ex,q,PAL['panel'],1.5) for q in(17.5,8)]
    layer(C,parts['trunk'],segs,A,B,muscles);layer(C,parts['leg'],segs,A,B,muscles,halo='trunk')
    layer(C,parts['arm'],segs,A,B,muscles);C.circ(ex,2.8,PAL['panel']);C.circ(ex,1.5,PAL['ink'])
def floor(C):C.I[int(C.h-C.fl*C.k):int(C.h-(C.fl-2)*C.k)]=PAL['ink']
PARTS=dict(leg=['thighL','shinL','footL','pelvis'],trunk=['pelvis','chest','head'],arm=['upperL','fore0L','fore1L','fore2L','gripL'])
if __name__=='__main__':
    USE=body.uses(1);print(USE)
    art=rest('barbell-squat',.3,PARTS,USE);print({k:v.round(1) for k,v in art[1].items()},{k:(len(v),sum(len(q[1]) for q in v)) for k,v in art[0].items()})
    pickle.dump(art,open('squat.pkl','wb'))
