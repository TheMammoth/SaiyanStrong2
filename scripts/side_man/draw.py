"""Draws the man of Body mechanics from side_man.json alone, the way the app does it (docs/side_man_v2_spec.md).
python draw.py side_man.json out.png [--numbers]      needs numpy and opencv"""
import json,sys,numpy as np,cv2
D=json.load(open(sys.argv[1]))['parts'];INK=(233,242,246);PANEL=(24,25,26);RED=(46,23,232)
a=lambda *v:np.array(v,float);L=lambda v:float(np.hypot(*v));unit=lambda p,q:(q-p)/L(q-p);left=lambda d:a(-d[1],d[0]);deg=lambda v:np.degrees(np.arctan2(v[0],v[1]))
def turn(v,g):g=np.radians(g);return a(v[0]*np.cos(g)+v[1]*np.sin(g),-v[0]*np.sin(g)+v[1]*np.cos(g))     # clockwise
def along(p,q,t,f=0):d=q-p;return p+d*t+f*a(d[1],-d[0])/L(d)
def bones(part,p):
    """Where each bone is now. p: ankle, knee, hip, shoulder, bar, squat(bool), lean, foot"""
    sh=along(p['hip'],p['shoulder'],.95,4.5 if p['squat'] else 0);b={}
    if p['squat']:
        g=np.radians(16+.5*p['lean']);el=p['bar']-21*a(np.sin(g),np.cos(g));wr=along(el,p['bar'],.8)
    else:el=along(sh,p['bar'],.5,-1);wr=p['bar']-7*unit(sh,p['bar'])
    b['thigh']=(p['hip'],p['knee']);b['shin']=(p['knee'],p['ankle']);b['foot']=(p['ankle'],p['ankle']+a(10*p['foot'],0));b['back']=(p['hip'],sh)
    b['upperArm']=(sh,el);b['forearm']=(el,wr);b['hand']=(wr,wr+5*unit(el,wr))
    if 'neck' in part:
        r={q['name']:(a(*q['from']),a(*q['to'])) for q in part['bones']};h0,s0=r['back'];n=a(*part['neck'])-s0;d0,d1=unit(h0,s0),unit(p['hip'],sh)
        neck=sh+(n@d0)*d1+(n@left(d0))*left(d1);b['head']=(neck,neck+turn(r['head'][1]-r['head'][0],(deg(d1)-deg(d0))*.5))
    return b
def moved(part,p):
    now=bones(part,p);out=[]
    for path in part['paths']:
        P=np.array(path['points']).reshape(-1,2);Q=np.zeros_like(P)
        for i,ws in enumerate(path['weights']):
            for k,w in ws:
                f0,t0=a(*part['bones'][k]['from']),a(*part['bones'][k]['to']);f1,t1=now[part['bones'][k]['name']];d0,d1=unit(f0,t0),unit(f1,t1);l0,l1=L(t0-f0),L(t1-f1)
                u=(P[i]-f0)@d0;v=(P[i]-f0)@left(d0);u=u if u<0 else u-l0+l1 if u>l0 else u*l1/l0;Q[i]+=w*(f1+u*d1+v*left(d1))
        out.append(Q)
    return out
class C:
    def __init__(s,w,h,cm):s.k=h*3/cm;s.I=np.full((h*3,w*3,3),PANEL,np.uint8);s.w,s.h=w*3,h*3;s.I[int(s.h-8*s.k):int(s.h-5.4*s.k)]=INK
    def px(s,P):P=np.atleast_2d(P);return np.round(np.stack([s.w/2+(P[:,0]+2)*s.k,s.h-(P[:,1]+8)*s.k],1)*16).astype(np.int32)
    def line(s,P,c,w,closed=False):cv2.polylines(s.I,[s.px(P)],closed,c,round(w*s.k),cv2.LINE_AA,4)
    def fill(s,P,c):   # NonZero
        z=np.zeros(s.I.shape[:2],np.uint8);cv2.fillPoly(z,[s.px(P)],255,cv2.LINE_AA,4);q,_=cv2.findContours((z>100).astype(np.uint8),0,1);f=np.zeros_like(z);cv2.drawContours(f,q,-1,255,-1);z=np.maximum(z,f)[...,None]/255.;s.I[:]=s.I*(1-z)+np.array(c)*z
    def circle(s,P,r,c,w=0):cv2.circle(s.I,tuple(int(v) for v in s.px(P)[0]),round(r*s.k*16),c,round(w*s.k) if w else -1,cv2.LINE_AA,4)
def part(c,name,p,open_at=None):
    q=D[name];M=moved(q,p);k=[b['name'] for b in q['bones']].index(open_at) if open_at else -1
    for path,P in zip(q['paths'],M):
        if path['tone']=='body':
            if k<0:c.line(P,PANEL,2.8,True)
            else:
                for i,ws in enumerate(path['weights']):
                    if dict(map(tuple,ws)).get(k,0)<.55:c.line(P[[i-1,i]],PANEL,2.8)
            c.fill(P,INK)
    for path,P in zip(q['paths'],M):
        if path['tone']=='line':c.fill(P,PANEL)
def plate(c,b):c.circle(b,24.2,PANEL);c.circle(b,22.5,INK);c.circle(b,17.5,PANEL,1.5);c.circle(b,8,PANEL,1.5)
def man(c,p):
    far=dict(p);far['knee']=p['knee']-a(4,0);far['ankle']=p['ankle']-a(5,0);part(c,'leg',far)
    if p['squat']:plate(c,p['bar']);part(c,'trunkSquat',p);part(c,'leg',p,'back');part(c,'upperArm',p);part(c,'forearm',p)
    else:part(c,'trunkDeadlift',p);part(c,'leg',p,'back');part(c,'armDeadlift',p);plate(c,p['bar'])
    c.circle(p['bar'],2.8,PANEL);c.circle(p['bar'],1.4,INK)
H,A0,MID=183,7.1,.036*183;up=lambda p,l,g:p+l*a(np.sin(np.radians(g)),np.cos(np.radians(g)))
def squat(s,t,b,u,w=0):S=b-.012*H;k=up(a(0,A0),s,30*u);h=up(k,t*(1-w*u),-90*u);l=np.degrees(np.arcsin(np.clip((MID-h[0])/S,-.98,.98)));return dict(ankle=a(0,A0),knee=k,hip=h,shoulder=up(h,b,l),bar=up(h,S,l),lean=l,squat=True,foot=1)
def dead(s,t,b,arm,u):
    kc=A0+s;top=kc+t+b-np.sqrt(arm**2-MID**2);y=22.5+(top-22.5)*np.sin(u*np.pi/2);f=MID+.02*H;tk=np.clip((y-22.5)/(kc-22.5),0,1);ak=np.clip((y-kc)/(top-kc),0,1);k=up(a(0,A0),s,np.degrees(np.arcsin(f/s))*(1-tk));sh=a(f*(1-ak*ak),0);sh[1]=y+np.sqrt(arm**2-(sh[0]-MID)**2)
    d=L(sh-k);al=np.clip((t*t-b*b+d*d)/(2*d),-t,t);o=np.sqrt(max(0,t*t-al*al));e=(sh-k)/d;h=k+al*e+o*left(e);return dict(ankle=a(0,A0),knee=k,hip=h,shoulder=sh,bar=a(MID,y),lean=deg(sh-h),squat=False,foot=1)
if __name__=='__main__':
    P={'squat standing':squat(49.4,42,53,0),'squat half':squat(49.4,42,53,.5),'squat bottom':squat(49.4,42,53,1),'long femur bottom':squat(43.9,47.6,47.6,1),'short femur bottom':squat(54.9,36.6,58.6,1),'deadlift start':dead(49.4,42,53,69,0),'deadlift half':dead(49.4,42,53,69,.5),'deadlift lockout':dead(49.4,42,53,69,1),'long femur start':dead(43.9,47.6,47.6,69,0),'short femur start':dead(54.9,36.6,58.6,69,0)}
    o=[]
    for p in P.values():c=C(330,420,200);man(c,p);o.append(cv2.resize(c.I,(330,420),interpolation=cv2.INTER_AREA))
    cv2.imwrite(sys.argv[2],np.vstack([np.hstack(o[:5]),np.hstack(o[5:])]))
    if '--numbers' in sys.argv:
        for n in('squat bottom','deadlift start'):
            p=P[n];print(n,{k:(v.round(3).tolist() if hasattr(v,'round') and np.ndim(v) else v if isinstance(v,(bool,int)) else round(float(v),3)) for k,v in p.items()})
            for q in(('leg','trunkSquat','upperArm','forearm') if p['squat'] else ('leg','trunkDeadlift','armDeadlift')):M=moved(D[q],p)[0];print('  ',q,'body point 0, 20, 40:',M[[0,20,40]].round(2).tolist())
