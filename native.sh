#!/bin/bash
set -eu
cd "$(dirname "$0")"
D="$PWD/go2rtc-1.10.0"
if [ ! -d "$D" ]; then
 curl -fsSL https://codeload.github.com/AlexxIT/go2rtc/tar.gz/refs/tags/v1.10.0 | tar xz
fi
cp tv.go "$D/tv.go"
cd "$D"
python3 - <<'PY'
from pathlib import Path
p=Path("internal/rtsp/rtsp.go")
p.write_text(p.read_text().replace('net.SplitHostPort(address)','net.SplitHostPort(ln.Addr().String())'))
PY
if [ "${1:-}" = test ]; then
 go build -o ../build/testhost tv.go
else
 export GOOS=android GOARCH=arm GOARM=7 CGO_ENABLED=1
 export CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/bin/armv7a-linux-androideabi21-clang"
 go build -trimpath -ldflags="-s -w" -o ../jni/armeabi-v7a/libmicam.so tv.go
fi
