#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if ! command -v python3 >/dev/null 2>&1; then
  echo "python3 is required. On Ubuntu/Debian: sudo apt install python3 python3-venv python3-pip python3-tk ffmpeg"
  exit 1
fi

if [ ! -d ".venv" ]; then
  python3 -m venv .venv
fi

. ".venv/bin/activate"
python -m pip install --upgrade pip
python -m pip install -r requirements.txt --disable-pip-version-check

if [ -f "requirements-video-optional.txt" ]; then
  python -m pip install -r requirements-video-optional.txt --disable-pip-version-check
fi

mkdir -p exports models

echo "CardioConsult Linux dependencies installed."
echo "If the GUI fails to open, install python3-tk. On Ubuntu/Debian: sudo apt install python3-tk"
