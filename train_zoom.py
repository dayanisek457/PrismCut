"""Train a small 2x residual subpixel network on synthetic edges, lines and waves."""
import numpy as np
rng=np.random.default_rng(42)
y,x=np.mgrid[-2.5:3,-2.5:3]*.5
def batch(n):
    def r():return rng.random((n,1,1))
    a=r()*np.pi
    d=x*np.cos(a)+y*np.sin(a)+r()*2-1
    v=np.where(r()<.3,np.sin(d*(r()*4+.1)),
               np.tanh(np.where(r()<.5,d,abs(d)-r())*(r()*20+1)))
    hi=v*r()*.5+.5
    lo=hi.reshape(n,3,2,3,2).mean((2,4))
    return (lo-lo[:,1:2,1:2]).reshape(n,9), (hi[:,2:4,2:4]-lo[:,1:2,1:2]).reshape(n,4)
w,b,o=rng.normal(size=(9,24))*.24,np.zeros(24),rng.normal(size=(24,4))*.1
m=[0]*3
s=[0]*3
for i in range(6000):
    X,Y=batch(384)
    h=np.maximum(0,X@w+b)
    e=h@o-Y
    g=(e@o.T)*(h>0)
    for j,(p,grad) in enumerate(zip([w,b,o],[X.T@g,g.sum(0),h.T@e])):
        m[j]=.9*m[j]+.1*grad
        s[j]=.999*s[j]+.001*grad**2
        p-=.005*(1-i/6200)*m[j]/(np.sqrt(s[j])+1e-8)
X,Y=batch(6000)
pred=np.maximum(0,X@w+b)@o
print('test MSE neural',np.mean((pred-Y)**2),'nearest',np.mean(Y**2))
with open('app/src/main/assets/zoom.glsl','w') as f:
    def vec(v):return 'vec4('+','.join('%.7f'%a for a in v)+')'
    print('vec4 residual=vec4(0.);',file=f)
    for k in range(24):
        terms=['%.7f'%b[k]]+['(%.7f)*x%d'%(a,j) for j,a in enumerate(w[:,k]) if j!=4]
        print('residual+='+vec(o[k])+'*max(0.,'+'+'.join(terms)+');',file=f)
