#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
mkdir -p app/libs app/src/main/assets
fetch(){
  if [ ! -f "$2" ]; then
    curl -fsSL --retry 3 "$1" -o "$2.part"
    echo "$3  $2.part" | sha256sum -c -
    mv "$2.part" "$2"
  fi
  echo "$3  $2" | sha256sum -c -
}
fetch https://storage.googleapis.com/mediapipe-models/image_segmenter/deeplab_v3/float32/latest/deeplab_v3.tflite app/src/main/assets/deeplab_v3.tflite ff36e24d40547fe9e645e2f4e8745d1876d6e38b332d39a82f0bf0f5d1d561b3
for artifact in litert litert-api; do
  file="$artifact-1.4.0.aar"
  digest=54b567572cb2d1295571c785198f87597809cbf22d6cb8acfeac23869041887d
  if [ "$artifact" = litert-api ]; then digest=6308d3789d7905d36f7aa98111295dde3e57f094f16b76794d5c41f1e1919865; fi
  fetch "https://dl.google.com/dl/android/maven2/com/google/ai/edge/litert/$artifact/1.4.0/$file" "app/libs/$file" "$digest"
done
fetch https://repo.maven.apache.org/maven2/com/alphacephei/vosk-android/0.3.75/vosk-android-0.3.75.aar app/libs/vosk-android-0.3.75.aar ab2f8b91ac8051561aa325546b35fed9a68b36b8121bac5c6fb927525c4adfad
fetch https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.17.0/jna-5.17.0.aar app/libs/jna-5.17.0.aar 4dbeffffa665d97ad5aa7eee297531d3c841a86716ab7f774fd6956422b3cf38
fetch https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip app/src/main/assets/vosk-model-small-en-us-0.15.zip 30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498
fetch https://alphacephei.com/vosk/models/vosk-model-small-fr-0.22.zip app/src/main/assets/vosk-model-small-fr-0.22.zip cabf6180e177eb9b3a9a9d43a437bd5e549f3a7d09525e5d69a3fed787be12ad
fetch https://storage.googleapis.com/download.tensorflow.org/models/tflite/esrgan/ESRGAN.tflite app/src/main/assets/ESRGAN.tflite 1a380d3744103e11ef343534aaff54815cae40769dcd00c023652a7e5bc47f4b
fetch https://raw.githubusercontent.com/breizhn/DTLN/master/pretrained_model/model_1.tflite app/src/main/assets/dt1.tflite 91281a38e80fe9fd330e28eda7e16fe4e483ee5199a3e687a099939013c25de0
fetch https://raw.githubusercontent.com/breizhn/DTLN/master/pretrained_model/model_2.tflite app/src/main/assets/dt2.tflite 7ae37ec802862d8a65b5cdabfbcbbe22caaf7cd39e79adf574d15837d1520830
fetch https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.22.0/onnxruntime-android-1.22.0.aar app/libs/onnxruntime-android-1.22.0.aar 04a4617a9c797cf49225595e45b5546081cb34c86ac817581141577d3b7dbfe2
fetch https://huggingface.co/andraniksargsyan/migan/resolve/main/migan_pipeline_v2.onnx app/src/main/assets/mi.onnx 6f1f3530a1a2324b19752018ce756088b07973cda8d7d890034ace5c8a48c40b
if [ ! -f app/src/main/assets/speakers.onnx ]; then
  mkdir -p build/models
  fetch https://download.pytorch.org/torchaudio/models/conv_tasnet_base_libri2mix.pt build/models/conv_tasnet_base_libri2mix.pt ddf97d8341f616c6d8d1a4b20dd51042760392c6543e9eaac276c9f96eba0f0e
  python3 -m venv build/convert
  build/convert/bin/pip install numpy==2.2.6 onnx==1.17.0
  build/convert/bin/python scripts/convert_speakers.py build/models/conv_tasnet_base_libri2mix.pt app/src/main/assets/speakers.onnx
fi
echo 'f46fee4d4d97ce1b9859853e640f8af0aed8bce0f63e0d90a363d0dc69f978f4  app/src/main/assets/speakers.onnx' | sha256sum -c -
