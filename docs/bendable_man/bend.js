// The bendable man from 45 degrees (overhead press, bench press). Reference for docs/bendable_man_spec.md.
// K: how much longer than drawn, 1 = as drawn (Proportional); K.height in cm; K.gripCm = his own grip width, or nothing.
const MESH=1.812; // height of the drawn man, m
function open45(d){const m=a=>a.map(v=>v/1000);return{cam:d.camera,floor:d.floor/1000,grip:d.grip/1000,machine:d.bench.length?d.bench:null,frames:d.frames.map(f=>({j:Object.fromEntries(Object.entries(f.joints).map(([k,v])=>[k,m(v)])),b:f.bar,p:f.man.map(q=>{const w=[];for(let i=0;i<q.bones.length;){const n=q.bones[i++],z=[];for(let k=0;k<n;k++){z.push([q.bones[i],q.bones[i+1]/1000]);i+=2}w.push(z)}return[q.line?'l':'b',q.at,w]})}))}}
const V={add:(a,b)=>[a[0]+b[0],a[1]+b[1],a[2]+b[2]],sub:(a,b)=>[a[0]-b[0],a[1]-b[1],a[2]-b[2]],mul:(a,s)=>[a[0]*s,a[1]*s,a[2]*s],dot:(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],len:a=>Math.hypot(...a),unit:a=>{const l=Math.hypot(...a)||1e-9;return[a[0]/l,a[1]/l,a[2]/l]},cross:(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]]};
const MIX=(a,b,t)=>a+(b-a)*t,CL=(x,a,b)=>Math.max(a,Math.min(b,x));
function turnTo(a,b,v){ // the smallest turn that brings direction a to b
 const c=V.dot(a,b),x=V.cross(a,b),s=V.len(x);if(s<1e-7)return v;const k=V.mul(x,1/s);return V.add(V.add(V.mul(v,c),V.mul(V.cross(k,v),s)),V.mul(k,V.dot(k,v)*(1-c)))}
function elbow(S,W,U,F,S0,W0,E0){const d=V.sub(W,S),l=CL(V.len(d),Math.abs(U-F)+1e-4,U+F-1e-4),e=V.unit(d),e0=V.unit(V.sub(W0,S0)),p0=V.sub(E0,S0),side0=V.sub(p0,V.mul(e0,V.dot(p0,e0)));let side=turnTo(e0,e,side0);side=V.unit(V.sub(side,V.mul(e,V.dot(side,e))));const al=(U*U-F*F+l*l)/(2*l),h=Math.sqrt(Math.max(0,U*U-al*al));return V.add(V.add(S,V.mul(e,al)),V.mul(side,h))}
function pose(L,lift,i,K){ // the joints of frame i with other lengths
 const J=L.frames[i].j,A=L.frames[lift=='BENCH'?0:24].j,Z=L.frames[lift=='BENCH'?24:0].j,N={},hipM=V.mul(V.add(J.hipL,J.hipR),.5),shM=V.mul(V.add(J.shL,J.shR),.5),ax=V.sub(shM,hipM),axL=V.len(ax),axU=V.unit(ax);
 const wide=(p,u)=>[p[0]*MIX(K.hip,K.shoulder,CL(u/axL,0,1)),p[1],p[2]];
 let hip1,sh1;
 if(lift=='BENCH'){sh1=shM;hip1=V.sub(sh1,V.mul(ax,K.torso))}
 else{const up=V.add(V.mul(V.sub(J.knL,J.anL),K.shin),V.mul(V.sub(J.hipL,J.knL),K.thigh));hip1=[hipM[0],J.anL[1]+up[1],J.anL[2]+up[2]+(hipM[2]-J.hipL[2])];sh1=V.add(hip1,V.mul(ax,K.torso))}
 const trunk=p=>{const r=V.sub(p,hipM),u=V.dot(r,axU),q=wide(V.add(p,[0,0,0]),u),w=V.sub(V.sub(q,hipM),V.mul(axU,u)),v=u<0?u:u>axL?u-axL+axL*K.torso:u*K.torso;return V.add(V.add(hip1,V.mul(axU,v)),w)};
 N.trunk=trunk;N.neck=trunk(J.neck);N.top=V.add(N.neck,V.sub(J.top,J.neck));
 for(const s of 'LR'){N['sh'+s]=trunk(J['sh'+s]);N['hip'+s]=trunk(J['hip'+s]);const dx=N['hip'+s][0]-J['hip'+s][0];
  if(lift=='BENCH'){const sh=V.sub(J['kn'+s],J['an'+s]),ky=J['an'+s][1]+sh[1]*K.shin,th=V.sub(J['kn'+s],J['hip'+s]),T=V.len(th)*K.thigh,dy=CL(ky-N['hip'+s][1],-T*.98,T*.98),hz=V.unit([th[0],0,th[2]]),r=Math.sqrt(T*T-dy*dy);N['kn'+s]=[N['hip'+s][0]+hz[0]*r,N['hip'+s][1]+dy,N['hip'+s][2]+hz[2]*r];const q=V.mul(sh,K.shin);N['an'+s]=[N['kn'+s][0]-q[0],J['an'+s][1],N['kn'+s][2]-q[2]]}
  else{N['an'+s]=[J['an'+s][0]+dx,J['an'+s][1],J['an'+s][2]];N['kn'+s]=V.add(N['an'+s],V.mul(V.sub(J['kn'+s],J['an'+s]),K.shin));N['hip'+s]=[N['hip'+s][0],N['hip'+s][1],N['hip'+s][2]];}
  N['toe'+s]=V.add(N['an'+s],V.mul(V.sub(J['toe'+s],J['an'+s]),K.foot))}
 // the bar: touches the same place, ends where the arms are straight; the grip goes with the shoulders and the upper arm
 const nshx=Math.abs(N.shL[0])-Math.abs(J.shL[0]);const perCm=MESH/(K.height||183);let g=L.grip+nshx;if(lift=='BENCH')g=Math.min(40.5*perCm,g+Math.abs(Z.elL[0]-Z.shL[0])*(K.upper-1));if(K.gripCm)g=CL(K.gripCm/2*perCm,.2,.47);N.g=g;
 const len=(p,a,b)=>V.len(V.sub(p[b],p[a])),kArm=(len(A,'shL','elL')*K.upper+len(A,'elL','wrL')*K.fore)/(len(A,'shL','elL')+len(A,'elL','wrL')),a0=V.sub(A.wrL,A.shL),z0=V.sub(Z.wrL,Z.shL),r=V.len(a0)*kArm,dx=Math.abs(a0[0])+(g-L.grip)-nshx,lockY=Math.sqrt(Math.max(.01,r*r-dx*dx-a0[2]*a0[2])),slow=(lockY-z0[1])/(a0[1]-z0[1]);
 for(const q of 'LR'){const sg=Math.sign(J['sh'+q][0]),S0=J['sh'+q],W0=J['wr'+q],E0=J['el'+q],S=N['sh'+q],U=len(J,'sh'+q,'el'+q)*K.upper,F=len(J,'el'+q,'wr'+q)*K.fore,y=W0[1]-S0[1];
  let W=[W0[0]+sg*(g-L.grip),S[1]+z0[1]+(y-z0[1])*slow,S[2]+W0[2]-S0[2]];const d=V.sub(W,S),l=V.len(d),m=U+F-1e-4;if(l>m)W=V.add(S,V.mul(d,m/l));
  N['wr'+q]=W;N['el'+q]=elbow(S,W,U,F,S0,W0,E0)}
 N.bar=[0,J.bar[1]+N.wrL[1]-J.wrL[1],J.bar[2]+N.wrL[2]-J.wrL[2]];return N}
function bone(a0,b0,a1,b1){const d0=V.sub(b0,a0),d1=V.sub(b1,a1),l0=V.len(d0),l1=V.len(d1),e0=V.unit(d0),e1=V.unit(d1);return p=>{const r=V.sub(p,a0),u=V.dot(r,e0),w=V.sub(r,V.mul(e0,u)),v=u<0?u:u>l0?u-l0+l1:u*l1/l0;return V.add(V.add(a1,V.mul(e1,v)),turnTo(e0,e1,w))}}
function movers(J,N){const m=[N.trunk,p=>V.add(p,V.sub(N.neck,J.neck))];for(const s of 'LR'){m.push(bone(J['hip'+s],J['kn'+s],N['hip'+s],N['kn'+s]),bone(J['kn'+s],J['an'+s],N['kn'+s],N['an'+s]),bone(J['an'+s],J['toe'+s],N['an'+s],N['toe'+s]),bone(J['sh'+s],J['el'+s],N['sh'+s],N['el'+s]),bone(J['el'+s],J['wr'+s],N['el'+s],N['wr'+s]),p=>V.add(p,V.sub(N['wr'+s],J['wr'+s])))}return m}
function flat(c,p){const q=V.sub(p,c.c),z=V.dot(q,c.f),w=c.d/(c.d-z);return[(V.dot(q,c.r)*w-c.mid[0]),(V.dot(q,c.u)*w-c.mid[1])]} // metres on the picture, y up
// the gaps of the fingers go with the hands; the plates (more than 3 cm above or below the bar) stay
function alongBar(x,g0,g){const a=Math.abs(x),near=g0-.06,far=g0+.06;return x+Math.sign(x)*(g-g0)*(a<near?a/near:a<far?1:0)}
function drawTurned(g,L,lift,i,K,view,C,opt={}){ // view: x,y (px of the middle), s px per metre
 const F=L.frames[i],J=F.j,N=pose(L,lift,i,K),M=movers(J,N),P=q=>{const p=flat(L.cam,q);return[view.x+p[0]*view.s,view.y-p[1]*view.s]},px=view.s/100;
 const path=(pts)=>{g.moveTo(...pts[0]);for(let k=1;k<pts.length;k++)g.lineTo(...pts[k]);g.closePath()};
 if(L.machine){g.fillStyle=C.mach;g.beginPath();for(const m of L.machine){const o=[];for(let k=0;k<m.length;k+=2)o.push([view.x+(m[k]-320)/640*L.cam.span*view.s,view.y+(m[k+1]-320)/640*L.cam.span*view.s]);path(o)}g.fill('evenodd')}
 const at=([t,p,w])=>{const o=[];for(let k=0;k<w.length;k++){const q=[p[3*k]/1e3,p[3*k+1]/1e3,p[3*k+2]/1e3];let r=[0,0,0];for(const[b,s]of w[k])r=V.add(r,V.mul(M[b](q),s));o.push(P(r))}return o};
 const body=[],line=[];for(const q of F.p)(q[0]=='b'?body:line).push(at(q));
 g.lineJoin='round';g.beginPath();body.forEach(path);g.strokeStyle=C.panel;g.lineWidth=2.4*px;g.stroke();g.fillStyle=C.ink;g.fill('evenodd');g.beginPath();line.forEach(path);g.fillStyle=C.panel;g.fill();
 const db=V.sub(N.bar,J.bar),bp=F.b.map(m=>{const o=[];for(let k=0;k<m.length;k+=3){o.push(P(V.add([Math.abs(m[k+1]/1e3-J.bar[1])<.03?alongBar(m[k]/1e3,L.grip,N.g):m[k]/1e3,m[k+1]/1e3,m[k+2]/1e3],db)))}return o});
 g.beginPath();bp.forEach(path);g.lineWidth=1.8*px;g.strokeStyle=C.panel;g.stroke();g.fillStyle=C.ink;g.fill('evenodd');return{N,P,px}}
