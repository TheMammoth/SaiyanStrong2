#include <math.h>
/* z-buffer: nearest surface per pixel. p = x y depth per corner, at = the way each corner faces (3 numbers), t = triangles, c = class.
   D depth, I class, T triangle, O the way the surface faces. */
void ras(const float*p,const float*at,const int*t,const unsigned char*c,int n,int S,float*D,unsigned char*I,int*T,float*O){
 for(int k=0;k<n;k++){const float*a=p+3*t[3*k],*b=p+3*t[3*k+1],*d=p+3*t[3*k+2];
  float R=(b[0]-a[0])*(d[1]-a[1])-(b[1]-a[1])*(d[0]-a[0]);if(fabsf(R)<1e-6f)continue;
  int x0=fmaxf(0,floorf(fminf(a[0],fminf(b[0],d[0])))),x1=fminf(S-1,ceilf(fmaxf(a[0],fmaxf(b[0],d[0]))));
  int y0=fmaxf(0,floorf(fminf(a[1],fminf(b[1],d[1])))),y1=fminf(S-1,ceilf(fmaxf(a[1],fmaxf(b[1],d[1]))));
  for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){float X=x+.5f,Y=y+.5f;
   float w=((b[0]-a[0])*(Y-a[1])-(b[1]-a[1])*(X-a[0]))/R,v=((X-a[0])*(d[1]-a[1])-(Y-a[1])*(d[0]-a[0]))/R,u=1-v-w;
   if(u<-1e-4f||v<-1e-4f||w<-1e-4f)continue;float z=u*a[2]+v*b[2]+w*d[2];int i=y*S+x;if(z>D[i]){D[i]=z;I[i]=c[k];T[i]=k;
    for(int q=0;q<3;q++)O[i*3+q]=u*at[t[3*k]*3+q]+v*at[t[3*k+1]*3+q]+w*at[t[3*k+2]*3+q];}}}}
