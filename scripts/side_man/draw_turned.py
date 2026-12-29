"""Paints the two presses of Body mechanics from the app's files alone: python draw_turned.py <folder with turned.json> out.png"""
import json,sys,cv2,numpy as np
d=sys.argv[1]+'/';M=json.load(open(d+'turned.json',encoding='utf-8'));Z,COLS=M['size'],M['columns'];PANEL,INK,MACH,RED,DOTS=(24,25,26),(233,242,246),(120,128,132),(46,23,232),(190,200,205)
def paint(lift,i,k=1.5):
    m=M['lifts'][lift];s=cv2.imread(d+m['file']);y,x=i//COLS*Z,i%COLS*Z;S=int(Z*k);f=cv2.resize(s[y:y+Z,x:x+Z],(S,S),interpolation=cv2.INTER_CUBIC)/224.
    man,mac=np.clip(f[...,2],0,1),np.clip(f[...,0],0,1);I=np.full((S,S,3),PANEL,float);on=lambda a,c:I*(1-a[...,None])+np.array(c)*a[...,None]
    I=on(mac,MACH);I=on(cv2.dilate(man,cv2.getStructuringElement(2,(7,7))),PANEL);I=on(man,INK).astype(np.uint8).copy()
    P=lambda q:tuple(int(round(v*k*16)) for v in q);ln=lambda a,b,c,w:cv2.line(I,P(a),P(b),c,max(1,round(w*k)),16,4)
    bar,floor,end=[np.array(q) for q in m['points'][i]];n=int(np.hypot(*(floor-bar))/15)
    for c,w in((PANEL,7.4),(RED,3.4)):
        for j in range(n):ln(bar+(floor-bar)*j/n,bar+(floor-bar)*(j+.52)/n,c,w)
    a,b=[np.array(q) for q in m['straight']];n=int(np.hypot(*(b-a))/9)
    for j in range(n):ln(a+(b-a)*j/n,a+(b-a)*(j+.45)/n,DOTS,2)
    W=np.round(np.array([p[2] for p in m['points']])*k*16).astype(np.int32)
    for c,w in((PANEL,9),(RED,4.6)):cv2.polylines(I,[W],False,c,round(w*k),16,4)
    for q,r in((end,7),(bar,7),(floor,5)):cv2.circle(I,P(q),int((r+2)*k*16),PANEL,-1,16,4);cv2.circle(I,P(q),int(r*k*16),RED,-1,16,4)
    return I
if __name__=='__main__':cv2.imwrite(sys.argv[2],np.vstack([np.hstack([cv2.resize(paint(l,i),(520,520),interpolation=3) for i in(0,8,16,24)]) for l in('OVERHEAD_PRESS','BENCH')]))
