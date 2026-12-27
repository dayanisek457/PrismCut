"""Rebuild TorchAudio conv_tasnet_base as an ONNX graph for 4 s at 8 kHz."""
import collections, hashlib, io, pickle, sys, zipfile
import numpy as np
from onnx import helper as h, numpy_helper, TensorProto, checker, save

source, dest = sys.argv[1:]
if hashlib.sha256(open(source,'rb').read()).hexdigest() != 'ddf97d8341f616c6d8d1a4b20dd51042760392c6543e9eaac276c9f96eba0f0e':
    raise ValueError('Expected TorchAudio Libri2Mix checkpoint')
z=zipfile.ZipFile(source)
def rebuild(storage,offset,shape,stride,*_):
    result=storage[offset:].reshape(shape)
    assert result.flags.c_contiguous
    return result
class Weights(pickle.Unpickler):
    def find_class(self,module,name):
        return {('torch','FloatStorage'):float,('collections','OrderedDict'):collections.OrderedDict,
                ('torch._utils','_rebuild_tensor_v2'):rebuild}[module,name]
    def persistent_load(self,ref):
        return np.frombuffer(z.read('archive/data/'+ref[2]),dtype='<f4')
params=Weights(io.BytesIO(z.read('archive/data.pkl'))).load()
nodes=[]
weights=[]
def const(data):
    key='w'+str(len(weights))
    weights.append(numpy_helper.from_array(np.asarray(data),key))
    return key
def op(kind,*args,**kw):
    key='n'+str(len(nodes))
    nodes.append(h.make_node(kind,list(args),[key],**kw))
    return key
def conv(x,name,d=0):
    return op('Conv',x,const(params[name+'.weight']),const(params[name+'.bias']),
              dilations=[d or 1],pads=[d,d],group=512 if d else 1)
def norm(x,name):
    flat=op('Reshape',x,const([1,1,-1]))
    normalized=op('InstanceNormalization',flat,const(np.ones(1,np.float32)),const(np.zeros(1,np.float32)),epsilon=1e-8)
    scaled=op('Mul',op('Reshape',normalized,const([1,512,-1])),const(params[name+'.weight'][:,None]))
    return op('Add',scaled,const(params[name+'.bias'][:,None]))
def prelu(x,name):
    return op('PRelu',x,const(params[name+'.weight']))
m='mask_generator.'
enc=op('Conv','pcm',const(params['encoder.weight']),strides=[8],pads=[8,8])
x=conv(norm(enc,m+'input_norm'),m+'input_conv')
for i in range(24):
    b=m+'conv_layers.'+str(i)+'.'
    a=b+'conv_layers.'
    v=norm(prelu(conv(x,a+'0'),a+'1'),a+'2')
    v=norm(prelu(conv(v,a+'3',2**(i%8)),a+'4'),a+'5')
    if i<23:x=op('Add',x,conv(v,b+'res_out'))
    y=conv(v,b+'skip_out')
    accum=y if i==0 else op('Add',accum,y)
mask=op('Relu',conv(prelu(accum,m+'output_prelu'),m+'output_conv'))
mix=op('Mul',op('Reshape',mask,const([2,512,-1])),enc)
out=op('ConvTranspose',mix,const(params['decoder.weight']),pads=[8,8],strides=[8])
def spec(name,channels):return h.make_tensor_value_info(name,TensorProto.FLOAT,[channels,1,32000])
graph=h.make_graph(nodes,'Two speakers',[spec('pcm',1)],[spec(out,2)],weights)
model=h.make_model(graph,opset_imports=[h.make_opsetid('',17)],ir_version=9)
checker.check_model(model)
save(model,dest)
