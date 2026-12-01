#!/usr/bin/env bash
# Deep Signal launcher (macOS). Double-click in Finder.
# If macOS refuses to open it: right-click > Open, or run   chmod +x play.command   in Terminal.
cd "$(dirname "$0")" || exit 1

if ! /usr/libexec/java_home -v 17+ >/dev/null 2>&1 && ! command -v javac >/dev/null 2>&1; then
  echo "Deep Signal needs a Java JDK, version 17 or newer (it compiles your code while you play)."
  echo "Install Temurin JDK 21 from https://adoptium.net (or: brew install --cask temurin), then try again."
  read -r -p "Press Enter to close."
  exit 1
fi

java -jar DeepSignal.jar "$@"
