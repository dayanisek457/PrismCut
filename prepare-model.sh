#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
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
