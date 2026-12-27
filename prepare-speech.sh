#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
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
# Use the app's newer ONNX runtime for both engines. Only the JNI binding is needed.
python3 - <<'PY'
import zipfile
with zipfile.ZipFile("app/libs/sherpa-original.bin") as src,zipfile.ZipFile("app/libs/sherpa.aar","w") as dst:
    for name in src.namelist():
        if not name.endswith(".so") or name.endswith("libsherpa-onnx-jni.so"):
            dst.writestr(name,src.read(name))
PY
fetch https://repo.maven.apache.org/maven2/org/apache/commons/commons-compress/1.26.2/commons-compress-1.26.2.jar compress.jar 9168a03141d8fc7eda21a2360d83cc0412bcbb1d6204d992bd48c2573cb3c6b8
fetch https://repo.maven.apache.org/maven2/commons-io/commons-io/2.16.1/commons-io-2.16.1.jar io.jar f41f7baacd716896447ace9758621f62c1c6b0a91d89acee488da26fc477c84f
fetch https://repo.maven.apache.org/maven2/org/apache/commons/commons-lang3/3.14.0/commons-lang3-3.14.0.jar lang.jar 7b96bf3ee68949abb5bc465559ac270e0551596fa34523fddf890ec418dde13c
