#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
trap 'if [[ -n "${pid:-}" ]]; then kill "$pid" || true; fi; rm -rf "$tmp"' EXIT
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -days 1 \
    -keyout "$tmp/key" -out "$tmp/cert" -subj "/CN=localhost" -addext "subjectAltName=IP:127.0.0.1"
keytool -importcert -noprompt -file "$tmp/cert" -keystore "$tmp/ca" -storepass changeit
python3 - "$tmp" <<'PY' &
import ssl,sys
from relay.server import create
from pathlib import Path
p=Path(sys.argv[1])
ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
ctx.load_cert_chain(p/'cert',p/'key')
with create(0) as server:
    server.socket=ctx.wrap_socket(server.socket,server_side=True)
    (p/'port').write_text(str(server.server_port))
    server.serve_forever()
PY
pid=$!
for i in {1..50}; do [[ -s "$tmp/port" ]] && break; sleep .1; done
export SAFE_TEST_CA="$tmp/ca" SAFE_TEST_RELAY="https://127.0.0.1:$(cat "$tmp/port")"
gradle testDebugUnitTest assembleDebug "$@"
