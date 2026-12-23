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
assert func(e,'eglChooseConfig',I,P,P,P,I,P)(display,ints(0x3033,1,0x3040,4,0x3024,8,0x3023,8,0x3022,8,0x3038),c.byref(conf),1,c.byref(num)) and num.value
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
