"""Bundle Google's web GenAI SDK for an offline, network-disabled WebView."""
from pathlib import Path
import hashlib, urllib.request, tarfile, io, os
dest=Path('app/src/main/assets')
def package(name,version,digest):
    filename=f"{name.split('/')[-1]}-{version}.tgz"
    cache=Path(os.environ.get("GRADLE_USER_HOME",Path.home()/".gradle"))/'prismcut'
    cache.mkdir(parents=True,exist_ok=True)
    file=cache/filename
    if not file.exists():
        data=urllib.request.urlopen(f"https://registry.npmjs.org/{name}/-/{filename}",timeout=60).read()
        if hashlib.sha256(data).hexdigest()!=digest:raise ValueError(filename)
        file.write_bytes(data)
    data=file.read_bytes()
    if hashlib.sha256(data).hexdigest()!=digest:raise ValueError(filename)
    archive=tarfile.open(fileobj=io.BytesIO(data))
    return lambda path:archive.extractfile("package/"+path).read().decode()
sdk=package('@google/genai','3.12.0','27ee1533ef4567a04e7c4e9225a6040ca824ba91668f208c5eef2e438cc02d61')
p=package('p-retry','4.6.2','21112bb484de3120e9e85f1ebe6a66125ecfda48072ae48b0d202693337fb558')
r=package('retry','0.13.1','7521d8445e845475e888ccb7af473c4afb17aabafefe35a23371a8a8c79b8084')
def wrap(src,dep="null"):
    return "(()=>{const module={exports:{}},exports=module.exports,require=()=>"+dep+";\n"+src+"\nreturn module.exports;})()"
deps=wrap(p('index.js'),wrap(r('lib/retry.js'),wrap(r('lib/retry_operation.js'))))
src=sdk('dist/web/index.mjs').split('\nexport {')[0].replace("import pRetry from 'p-retry';","const pRetry="+deps+";")
(dest/'genai-notices.txt').write_text('@google/genai 3.12.0\n'+sdk('LICENSE')+'\np-retry 4.6.2\n'+p('license')+'\nretry 0.13.1\n'+r('License'))
(dest/'genai.js').write_text("(()=>{'use strict';\n"+src+"\nwindow.GoogleGenAI=GoogleGenAI;})();")
