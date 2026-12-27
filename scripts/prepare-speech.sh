#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
mkdir -p app/libs
fetch(){
  if [ ! -f "app/libs/$2" ]; then
    curl -fsSL --retry 3 "$1" -o "app/libs/$2.part"
    echo "$3  app/libs/$2.part" | sha256sum -c -
    mv "app/libs/$2.part" "app/libs/$2"
  fi
  echo "$3  app/libs/$2" | sha256sum -c -
}
fetch https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.12.20/sherpa-onnx-1.12.20.aar sherpa-original.bin e3905b1258b577d8d374db798618602ceaaff5805cbf9b356ab25267cd98144d
# Sherpa imports OrtGetApiBase@VERS_1.17.1. Isolate its bundled runtime
# from the Java ONNX binding (1.22). Equal-length replacement keeps ELF offsets
# intact, including DT_SONAME, DT_NEEDED and version dependency strings.
python3 - <<'PYTHON'
import zipfile,os
old,new="libonnxruntime.so","libpiperort117.so"
assert len(old)==len(new)
with zipfile.ZipFile("app/libs/sherpa-original.bin") as src,zipfile.ZipFile("app/libs/sherpa117.tmp","w") as dst:
    for name in src.namelist():
        if not name.endswith(".so"):
            dst.writestr(name,src.read(name))
        elif name.endswith((old,"libsherpa-onnx-jni.so")):
            data=src.read(name)
            assert old.encode() in data
            dst.writestr(name.replace(old,new),data.replace(old.encode(),new.encode()))
os.replace("app/libs/sherpa117.tmp","app/libs/sherpa117.aar")
PYTHON
# Prepare small pronunciation assets once at build time. Android never expands bzip2.
fetch https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-fr_FR-siwis-medium.tar.bz2 pronunciation.bin 375909aa30842b3a4efa10b1beb1d761af792960ae6873b4d53889f96c66195b
fetch https://huggingface.co/csukuangfj/vits-piper-en_US-lessac-high/resolve/main/tokens.txt en_US-lessac-high.bin 87c8ef66eae5473ed0cc0366b3964c736ca6c5f676c979522ea31234e47430b9
fetch https://huggingface.co/csukuangfj/vits-piper-fr_FR-siwis-medium/resolve/main/tokens.txt fr_FR-siwis-medium.bin 87c8ef66eae5473ed0cc0366b3964c736ca6c5f676c979522ea31234e47430b9
fetch https://huggingface.co/csukuangfj/vits-piper-en_US-ryan-high/resolve/main/tokens.txt en_US-ryan-high.bin 42d1a69ed2b91a51928a711aa228ed9f3dc021c6d359a3e9c4f37eb1d20f80bd
fetch https://huggingface.co/csukuangfj/vits-piper-fr_FR-tom-medium/resolve/main/tokens.txt fr_FR-tom-medium.bin ef3a7e4a8d1af0c9d4dc45aaae1a6242ebe24a7ed6f3d025a49eb29682784c6d
python3 - <<'PY'
import os,tarfile,zipfile
path="app/src/main/assets/phonemes.zip"
with zipfile.ZipFile(path+".tmp","w",zipfile.ZIP_DEFLATED) as out:
    with tarfile.open('app/libs/pronunciation.bin','r|bz2') as src:
        for m in src:
            name=m.name.partition('/')[2]
            if m.isfile() and name.startswith('espeak-ng-data/') and '..' not in name.split('/'):
                out.writestr(name,src.extractfile(m).read())
    for name in ['en_US-lessac-high','en_US-ryan-high','fr_FR-siwis-medium','fr_FR-tom-medium']:
        out.write('app/libs/'+name+'.bin',name+'.tokens')
    assert 'espeak-ng-data/phontab' in out.namelist()
os.replace(path+".tmp",path)
PY
