#!/usr/bin/env bash
# Deep Signal launcher (Linux). Run from anywhere: ./play.sh
cd "$(dirname "$0")" || exit 1

if ! command -v javac >/dev/null 2>&1; then
  echo "Deep Signal needs a Java JDK, version 17 or newer (it compiles your code while you play)."
  echo "A plain Java runtime (JRE) is not enough: the 'javac' command must be available."
  echo
  echo "  Arch:           sudo pacman -S jdk-openjdk"
  echo "  Debian/Ubuntu:  sudo apt install openjdk-21-jdk"
  echo "  Fedora:         sudo dnf install java-21-openjdk-devel"
  echo "  Anything else:  https://adoptium.net (Temurin JDK 21)"
  exit 1
fi

exec java -jar DeepSignal.jar "$@"
