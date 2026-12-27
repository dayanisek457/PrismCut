"""Small boundary-conditioned RGB inpainting network trained on lines and edges."""
import numpy as np
rng=np.random.default_rng(31)
def batch(n):
    def r():return rng.random((n,1))
    u,v=r(),r()
    x=np.hstack([0*u,u,1+0*u,1+0*u,1+0*u,u,0*u,0*u,u])
    y=np.hstack([0*v,0*v,0*v,v,1+0*v,1+0*v,1+0*v,v,v])
    a=r()*np.pi
    d=(x-.5)*np.cos(a)+(y-.5)*np.sin(a)+r()-.5
    z=np.tanh(np.where(r()<.6,d,abs(d)-r()*.4)*(r()*24+1))*r()*.5
    base=.5*((1-u)*z[:,7:8]+u*z[:,3:4]+(1-v)*z[:,1:2]+v*z[:,5:6])
    return np.hstack([z[:,:8]-base,u-.5,v-.5]),z[:,8:]-base
w,b,o=rng.normal(size=(10,48))*.32,np.zeros(48),rng.normal(size=(48,1))*.1
m=[0]*3
s=[0]*3
for i in range(12000):
    X,Y=batch(384)
    h=np.maximum(0,X@w+b)
    e=h@o-Y
    g=(e@o.T)*(h>0)
    for j,(p,grad) in enumerate(zip([w,b,o],[X.T@g,g.sum(0),h.T@e])):
        m[j]=.9*m[j]+.1*grad
        s[j]=.999*s[j]+.001*grad**2
        p-=.005*(1-i/12500)*m[j]/(np.sqrt(s[j])+1e-8)
X,Y=batch(12000)
pred=np.maximum(0,X@w+b)@o
print('test MSE neural',np.mean((pred-Y)**2),'cross fill',np.mean(Y**2))
with open('app/src/main/assets/fill.glsl','w') as f:
    print('vec3 residual=vec3(0.);',file=f)
    for k in range(len(b)):
        terms=['vec3(%.7f)'%b[k]]+['(%.7f)*x%d'%(a,j) for j,a in enumerate(w[:,k])]
        print('residual+=(%.7f)*max(vec3(0.),'%o[k,0]+'+'.join(terms)+');',file=f)
