#!/usr/bin/env bash
# Installs Fabric and Realm Helper for Minecraft 26.4.1. Close the game and the launcher first.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
minecraft="${1:-$HOME/.minecraft}"
if [ $# -eq 0 ] && pgrep -f "$minecraft/launcher/minecraft-launcher" > /dev/null; then
	echo "Please close Minecraft and its launcher first, then run this again." >&2
	exit 1
fi
if [ ! -f "$here/install/fabric-installer.jar" ]; then
	echo "install/fabric-installer.jar is missing. See the Install steps in README.md." >&2
	exit 1
fi
java -jar "$here/install/fabric-installer.jar" client -dir "$minecraft" -mcversion 26.4.1 -loader 0.20.1
mkdir -p "$minecraft/mods"
rm -f "$minecraft"/mods/realm-helper-*.jar
cp "$here"/install/fabric-api-*.jar "$here/build/libs/realm-helper-1.5.0.jar" "$minecraft/mods/"
echo "Done. Open the launcher, pick the fabric-loader-26.4.1 profile, and press Play."
