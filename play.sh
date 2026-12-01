#!/usr/bin/env bash
# Deep Signal launcher: builds the engine (only when it changed) and starts the game.
set -euo pipefail
cd "$(dirname "$0")"

if ! command -v javac >/dev/null 2>&1; then
  echo "Deep Signal needs a JDK 17 or newer (javac wasn't found)."
  echo "  Arch:    sudo pacman -S jdk-openjdk"
  echo "  Ubuntu:  sudo apt install openjdk-21-jdk"
  exit 1
fi

stamp=build/engine/.stamp
if [ ! -f "$stamp" ] || [ -n "$(find src -name '*.java' -newer "$stamp" -print -quit)" ]; then
  rm -rf build/engine
  mkdir -p build/engine
  javac -encoding UTF-8 -d build/engine $(find src -name '*.java')
  touch "$stamp"
fi

exec java -cp build/engine deepsignal.Main "$@"
