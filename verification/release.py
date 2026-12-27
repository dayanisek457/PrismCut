"""Check the current checkout for accidental local files. Print paths only."""
from pathlib import Path
import re
import subprocess

files = subprocess.check_output(['git', 'ls-files', '-z', '--cached', '--others', '--exclude-standard']).decode().split('\0')
private = re.compile(r'(?i)(^|/)(\.env(\..*)?|local.properties|google-services.json|key.properties|keystore.properties)$|\.(apk|jks|pass|aab|p12|key|pem|keystore|idsig|log|onnx|aar|tflite)$')
literal = re.compile(rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|AIza[\w-]{35}|gh[pousr]_[A-Za-z0-9]{36}|(?i:api_?key|password|storePassword)\s*[:=]\s*["\'][a-zA-Z0-9_+/-]{16,}["\']')
bad = []
for name in filter(None, files):
    path = Path(name)
    if private.search(name) or path.is_symlink() or literal.search(path.read_bytes().replace(b'native-transport', b'')):
        bad.append(name)
if bad:
    raise SystemExit('Review before packaging\n' + '\n'.join(bad))
version = re.search("versionName '([^']+)'", Path('app/build.gradle').read_text())[1]
if 'releases/tag/v' + version not in Path('README.md').read_text():
    raise SystemExit('Update the release link')
print(f'Checked {len(files)-1} paths for {version}')
