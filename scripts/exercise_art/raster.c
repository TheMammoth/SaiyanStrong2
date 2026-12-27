#include <math.h>
// z-buffer triangles: pts x,y (px), z depth, class per tri
void ras(const float*p,const int*t,const unsigned char*c,int n,int S,float*D,unsigned char*I,int*T){
 for(int k=0;k<n;k++){const float*a=p+3*t[3*k],*b=p+3*t[3*k+1],*d=p+3*t[3*k+2];
  float A=(b[0]-a[0])*(d[1]-a[1])-(b[1]-a[1])*(d[0]-a[0]);if(fabsf(A)<1e-6f)continue;
  int x0=fmaxf(0,floorf(fminf(a[0],fminf(b[0],d[0])))),x1=fminf(S-1,ceilf(fmaxf(a[0],fmaxf(b[0],d[0]))));
  int y0=fmaxf(0,floorf(fminf(a[1],fminf(b[1],d[1])))),y1=fminf(S-1,ceilf(fmaxf(a[1],fmaxf(b[1],d[1]))));
  for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){float X=x+.5f,Y=y+.5f;
   float w=((b[0]-a[0])*(Y-a[1])-(b[1]-a[1])*(X-a[0]))/A,v=((X-a[0])*(d[1]-a[1])-(Y-a[1])*(d[0]-a[0]))/A,u=1-v-w;
   if(u<-1e-4f||v<-1e-4f||w<-1e-4f)continue;float z=u*a[2]+v*b[2]+w*d[2];int i=y*S+x;if(z>D[i]){D[i]=z;I[i]=c[k];T[i]=k;}}}}
