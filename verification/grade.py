import os,re,ctypes as c
os.environ['EGL_PLATFORM']='surfaceless'
os.environ['LIBGL_ALWAYS_SOFTWARE']='1'
e=c.CDLL('libEGL.so.1')
g=c.CDLL('libGLESv2.so.2')
I,P,F=c.c_int,c.c_void_p,c.c_float
def func(l,name,result,*args):
 f=getattr(l,name);f.restype=result;f.argtypes=args;return f
def ints(*args):return (I*len(args))(*args)
def floats(*args):return (F*len(args))(*args)
display=func(e,'eglGetDisplay',P,P)(None)
assert func(e,'eglInitialize',I,P,P,P)(display,None,None)
conf=P();num=I()
assert func(e,'eglChooseConfig',I,P,P,P,I,P)(display,ints(0x3033,1,0x3040,4,0x3024,8,0x3023,8,0x3022,8,0x3021,8,0x3038),c.byref(conf),1,c.byref(num)) and num.value
surface=func(e,'eglCreatePbufferSurface',P,P,P,P)(display,conf,ints(0x3057,2,0x3056,2,0x3038))
ctx=func(e,'eglCreateContext',P,P,P,P,P)(display,conf,None,ints(0x3098,2,0x3038))
assert func(e,'eglMakeCurrent',I,P,P,P,P)(display,surface,surface,ctx)
print(func(g,'glGetString',c.c_char_p,I)(0x1f02))
code=open('app/src/main/java/studio/prismcut/Grade.java').read()
program=g.glCreateProgram();ok=I();msg=c.create_string_buffer(4096)
for kind,source in zip([0x8B31,0x8B30],re.findall(r'="""(.*?)"""',code,re.S)):
 shader=g.glCreateShader(kind)
 g.glShaderSource(shader,1,c.byref(c.c_char_p(source.encode())),None)
 g.glCompileShader(shader);g.glGetShaderiv(shader,0x8B81,c.byref(ok));g.glGetShaderInfoLog(shader,4096,None,msg)
 assert ok.value,msg.value
 g.glAttachShader(program,shader)
g.glBindAttribLocation(program,0,b'position');g.glLinkProgram(program);g.glGetProgramiv(program,0x8B82,c.byref(ok));g.glGetProgramInfoLog(program,4096,None,msg)
assert ok.value,msg.value
g.glUseProgram(program)
def loc(name):
 i=g.glGetUniformLocation(program,name.encode());assert i>=0,name;return i
for name in ['balance','low','mid','high']:g.glUniform3fv(loc(name),1,floats(*([1 if name=='balance' else 0]*3)))
for name in ['vignette','contrast','saturation']:g.glUniform1f(loc(name),F(name!='vignette'))
g.glUniform3fv(loc('curve'),1,floats(.25,.5,.75));g.glUniform3fv(loc('qualifier'),1,floats(0,0,1));g.glUniform4fv(loc('windowMask'),1,floats(.5,.5,.3,0));g.glUniform3fv(loc('offset'),1,floats(0,0,0))
g.glUniform1i(loc('frame'),0);g.glBindTexture(0x0de1,1);g.glTexParameteri(0x0de1,0x2801,0x2600);g.glTexParameteri(0x0de1,0x2800,0x2600)
data=bytes([128,30,65,255]*4);g.glTexImage2D(0x0de1,0,0x1908,2,2,0,0x1908,0x1401,data)
v=floats(-1,-1,1,-1,-1,1,1,1);g.glVertexAttribPointer(0,2,0x1406,0,0,v);g.glEnableVertexAttribArray(0)
def draw():
 g.glDrawArrays(5,0,4);out=(c.c_ubyte*16)();g.glReadPixels(0,0,2,2,0x1908,0x1401,out);assert not g.glGetError();print(list(out[:4]));return list(out[:3])
for channel in ["redCurve","greenCurve","blueCurve"]:g.glUniform3fv(loc(channel),1,floats(.25,.5,.75))
a=draw();assert max(abs(i-j) for i,j in zip(data,a))<=1
g.glUniform1f(loc('saturation'),F(0));a=draw();assert max(a)-min(a)<=1
g.glUniform1f(loc('saturation'),F(1));g.glUniform3fv(loc('balance'),1,floats(2,2,2));a=draw();assert a[0]>=253 and abs(a[1]-60)<=1
print('GLSL compile, link, neutral grade, desaturation, exposure OK')
g.glUniform3fv(loc('balance'),1,floats(1,1,1));g.glUniform1f(loc('saturation'),F(0))
g.glUniform3fv(loc('qualifier'),1,floats(3.14,.20,1));assert draw()==[128,30,65]
g.glUniform3fv(loc('qualifier'),1,floats(0,0,1));g.glUniform4fv(loc('windowMask'),1,floats(.5,.5,.1,1));assert draw()==[128,30,65]
g.glUniform4fv(loc('windowMask'),1,floats(.5,.5,.1,-1));a=draw();assert max(a)-min(a)<=1
g.glUniform4fv(loc('windowMask'),1,floats(.5,.5,.1,0));g.glUniform3fv(loc('curve'),1,floats(.35,.68,.85));assert draw()[0]>a[0]
print('Qualifier, window, inverted window and RGB curve OK')
g.glUniform1f(loc('saturation'),F(1))
g.glUniform3fv(loc('curve'),1,floats(.25,.5,.75))
neutral=draw()
for n,channel in enumerate(["redCurve","greenCurve","blueCurve"]):
 g.glUniform3fv(loc(channel),1,floats(.45,.7,.95))
 result=draw()
 assert result[n]>neutral[n] and all(result[i]==neutral[i] for i in range(3) if i!=n)
 g.glUniform3fv(loc(channel),1,floats(.25,.5,.75))
print('Independent RGB curves OK')

# Compile the actual merge and mask shaders against the shared vertex source.
def source_of(file,name):
 text=open('app/src/main/java/studio/prismcut/'+file+'.java').read()
 return re.search(name+r'="""(.*?)"""',text,re.S).group(1)
def program_for(file,name):
 program=g.glCreateProgram()
 for kind,src in [(0x8B31,source_of('Cutout','VERT')),(0x8B30,source_of(file,name))]:
  shader=g.glCreateShader(kind)
  g.glShaderSource(shader,1,c.byref(c.c_char_p(src.encode())),None)
  g.glCompileShader(shader);g.glGetShaderiv(shader,0x8B81,c.byref(ok));g.glGetShaderInfoLog(shader,4096,None,msg)
  assert ok.value,msg.value
  g.glAttachShader(program,shader)
 g.glBindAttribLocation(program,0,b'position');g.glLinkProgram(program);g.glGetProgramiv(program,0x8B82,c.byref(ok))
 assert ok.value
 g.glUseProgram(program)
 return program
program=program_for('Fork','MERGE')
g.glUniform1i(loc('frame'),0);g.glUniform1i(loc('other'),1)
g.glActiveTexture(0x84C1);g.glBindTexture(0x0de1,2)
g.glTexParameteri(0x0de1,0x2801,0x2600);g.glTexParameteri(0x0de1,0x2800,0x2600)
g.glTexImage2D(0x0de1,0,0x1908,2,2,0,0x1908,0x1401,bytes([128,128,128,255]*4))
for mode,expected in [(14,[255,60,131]),(15,[2,0,0]),(16,[255,60,129]),(17,[1,0,0]),(18,[128,30,65])]:
 g.glUniform2fv(loc('mixMode'),1,floats(mode,1))
 actual=draw()
 assert all(abs(a-b)<=2 for a,b in zip(actual,expected)),(mode,actual)
out=(c.c_ubyte*16)();g.glReadPixels(0,0,2,2,0x1908,0x1401,out);assert out[3]==0
print('Merge modes OK')
program=program_for('Matte','FRAG')
g.glUniform1i(loc('frame'),0)
for i,points in enumerate([(.1,.1,.5,.1),(.9,.1,.9,.5),(.9,.9,.5,.9),(.1,.9,.1,.5)]):
 g.glUniform4fv(loc('p'+str(i)),1,floats(*points))
for inverse,grow,expected in [(0,0,255),(1,0,0),(0,-.2,0)]:
 g.glUniform4fv(loc('controls'),1,floats(.01,inverse,1,grow))
 draw();out=(c.c_ubyte*16)();g.glReadPixels(0,0,2,2,0x1908,0x1401,out)
 assert out[3]==expected,(out[3],expected)
print('Matte alpha, inversion and erosion OK')

program=program_for('Filters','FRAG')
g.glUniform1i(loc('frame'),0)
g.glUniform2fv(loc('stepSize'),1,floats(.5,.5))
base=draw()
for mode in range(1,11):
 g.glUniform1f(loc('style'),F(mode))
 g.glUniform1f(loc('intensity'),F(0))
 assert draw()==base
 g.glUniform1f(loc('intensity'),F(1))
 result=draw()
 if mode==3:assert all(abs(a+b-255)<2 for a,b in zip(result[:3],base[:3]))
 if mode not in [6,7]:assert result!=base,(mode,base,result)
print('Creative filters and zero strength OK')

program=program_for('Lens','FRAG')
g.glUniform1i(loc('frame'),0)
def vec(name,*v): g.glUniform4fv(loc(name),1,floats(*v))
vec('box',.25,.75,.32,.32)
vec('spot',.25,.75,.6,0)
vec('trail',0,0,1,1)
vec('settings',.5,0,1,0)
for k in range(1,10):
 for sign in [1,-1]:
  vec('matte',k,1,0,.001*sign)
  draw()
  out=(c.c_ubyte*16)();g.glReadPixels(0,0,2,2,0x1908,0x1401,out)
  expected=64 if k==3 else 128 if sign>0 else 0
  assert abs(out[3]-expected)<=1,(k,sign,out[3])
vec('settings',1,0,0,0)
vec('matte',1,1,0,-.001)
assert draw()==[0,0,0]
vec('matte',0,1,0,.001)
vec('spot',.25,.75,.6,1)
assert draw()[0]>250
vec('spot',.25,.75,.6,0)
vec('trail',.1,0,1,1)
assert abs(draw()[0]-128)<=1
print('Shape masks, opacity, inversion, relighting and uniform blur OK')

# Foreground, background, inversion and bypass from the exact GPU subject shader.
program=program_for('Cutout','FRAG')
g.glUniform1i(loc('frame'),0);g.glUniform1i(loc('matte'),1)
def mask_param(n,x):g.glUniform1f(loc(n),F(x))
for n,x in [('mode',3),('edge',.25),('amount',1),('feather',1),('flip',0),('backdrop',4)]:mask_param(n,x)
g.glActiveTexture(0x84C1);g.glBindTexture(0x0de1,2)
g.glTexImage2D(0x0de1,0,0x1908,2,2,0,0x1908,0x1401,bytes([0,0,0,255]*4))
grey=draw();assert max(grey)-min(grey)<=1
mask_param('flip',1);assert draw()==base
mask_param('backdrop',7);assert draw()[0]>base[0]
mask_param('amount',0)
for mode in range(8):
 mask_param('backdrop',mode)
 assert draw()==base
print('Smart mask color pop, inversion, lift and zero strength OK')
