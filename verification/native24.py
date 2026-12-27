"""Check actual packaged ELF dependencies with python3 verification/native24.py path.apk."""
import subprocess
import sys
import tempfile
import zipfile

with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as work:
    for abi in ('arm64-v8a', 'armeabi-v7a', 'x86_64', 'x86'):
        def elf(name):
            path = apk.extract('lib/' + abi + '/lib' + name + '.so', work)
            return subprocess.check_output(['readelf', '-dWV', '--dyn-syms', path], text=True)
        binding = elf('sherpa-onnx-jni')
        assert 'Shared library: [libpiperort117.so]' in binding
        assert 'File: libpiperort117.so' in binding
        assert 'OrtGetApiBase@VERS_1.17.1' in binding
        private = elf('piperort117')
        assert 'Library soname: [libpiperort117.so]' in private
        assert 'OrtGetApiBase@@VERS_1.17.1' in private
        assert 'Shared library: [libonnxruntime.so]' in elf('onnxruntime4j_jni')
        assert 'OrtGetApiBase@@VERS_1.22.0' in elf('onnxruntime')
        print(abi, 'OK')
