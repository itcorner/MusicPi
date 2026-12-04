#!/bin/sh
# Starts the dummy controller and the real web server on this Mac. See dev/README.md.
set -eu

backend_dir="${MPDRUSSOUND_DIR:-$HOME/Documents/MPDRussoundPi-dummy}"
python="${MPDRUSSOUND_PYTHON:-$HOME/Documents/MPDRussoundPi/.venv/bin/python}"
web_host="${WEB_HOST:-127.0.0.1}"
dev_dir="$(cd "$(dirname "$0")" && pwd)"
data_dir="$dev_dir/data"

for port in 6666 8000; do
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
web_pid=$!
trap 'kill "$web_pid" 2>/dev/null || true' EXIT
trap 'exit 130' INT TERM

echo "Web UI: http://localhost:8000   Web server log: $data_dir/web.log"
if [ "${1:-}" = "--no-tui" ]; then
    "$python" -m tool.dummy_backend.dummy_backend --serve --state "$data_dir/dummy-state.json"
else
    "$python" -m tool.dummy_backend.dummy_backend --serve --tui --state "$data_dir/dummy-state.json"
fi
