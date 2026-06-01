#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -x ".venv/bin/python" ]; then
  ./install_linux.sh
fi

".venv/bin/python" app.py --self-test
