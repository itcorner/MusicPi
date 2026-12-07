#!/bin/sh
# Starts the dummy controller and the real web server on this Mac. See dev/README.md.
set -eu

backend_dir="${MPDRUSSOUND_DIR:-$HOME/Documents/MPDRussoundPi-dummy}"
python="${MPDRUSSOUND_PYTHON:-$HOME/Documents/MPDRussoundPi/.venv/bin/python}"
web_host="${WEB_HOST:-127.0.0.1}"
dev_dir="$(cd "$(dirname "$0")" && pwd)"
data_dir="$dev_dir/data"

for port in 6666 8000 8443; do
    if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
        echo "Port $port is already in use. Is the test environment already running?" >&2
        exit 1
    fi
done

if [ "${1:-}" = "--reset" ]; then
    rm -rf "$data_dir"
    shift
fi
mkdir -p "$data_dir"
# Working copies, so that changes made while testing never touch the templates.
[ -f "$data_dir/config.json" ] || cp "$dev_dir/config.json" "$data_dir/config.json"
[ -f "$data_dir/dummy-state.json" ] || cp "$dev_dir/dummy-state.json" "$data_dir/dummy-state.json"

cd "$backend_dir"
export PYTHONDONTWRITEBYTECODE=1
"$python" -m web.russound_server --host "$web_host" --port 8000 \
    --config "$data_dir/config.json" --state "$data_dir/web-state.json" >"$data_dir/web.log" 2>&1 &
pids=$!
trap 'kill $pids 2>/dev/null || true' EXIT
trap 'exit 130' INT TERM

# The same local CA as on a Pi; it is created once and only covers these names and private addresses.
mac_name="$(scutil --get LocalHostName).local"
"$python" tool/web_tls.py ensure --dir "$data_dir/tls" --label "MusicPi test" --dns localhost --dns "$mac_name" \
    --ip 10.0.2.2 --ip 127.0.0.1 --permit-ip 10.0.0.0/8 --permit-ip 127.0.0.0/8 >"$data_dir/tls.json"
"$python" "$dev_dir/https_proxy.py" "$web_host" 8443 "$data_dir/tls" >"$data_dir/https.log" 2>&1 &
pids="$pids $!"

# Announced like the Pi does it: only on this Mac, or to the network together with WEB_HOST.
if [ "$web_host" = "127.0.0.1" ]; then
    dns-sd -lo -R "Test environment" _mpdrussoundpi._tcp local 8443 txtvers=1 url=https://localhost:8443 >/dev/null 2>&1 &
else
    dns-sd -R "Test environment" _mpdrussoundpi._tcp local 8443 txtvers=1 "url=https://$mac_name:8443" >/dev/null 2>&1 &
fi
pids="$pids $!"

echo "Web UI: http://localhost:8000   Web server log: $data_dir/web.log"
echo "HTTPS:  https://localhost:8443  CA fingerprint:"
"$python" -c 'import json, sys; print("  " + json.load(open(sys.argv[1]))["ca"]["sha256_fingerprint"])' "$data_dir/tls.json"
if [ "${1:-}" = "--no-tui" ]; then
    "$python" -m tool.dummy_backend.dummy_backend --serve --state "$data_dir/dummy-state.json"
else
    "$python" -m tool.dummy_backend.dummy_backend --serve --tui --state "$data_dir/dummy-state.json"
fi
