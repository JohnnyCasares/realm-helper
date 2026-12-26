#!/usr/bin/env bash
# Runs the in-game tests in an invisible, muted Minecraft (about 85 seconds). Needs kwin_wayland and Xwayland.
# Results: build/ingame-test/. Screenshots: build/run/clientGameTest/screenshots/.
set -u
root="$(cd "$(dirname "$0")/.." && pwd)"
out="$root/build/ingame-test"
if [ "${1:-}" != inside ]; then
	free=$(free -m | awk 'NR==2 {print $7}')
	if [ "$free" -lt 2000 ]; then
		echo "Only $free MB of memory is available; the test needs about 2000. Not started." >&2
		exit 1
	fi
	rm -rf "$out" "$root/build/run"
	mkdir -p "$out"
	timeout 280 dbus-run-session bash "$0" inside > "$out/session.log" 2>&1 < /dev/null
	grep -E "PASSED: |Failed: " "$out/test.log" | sed 's/.*\(PASSED: \|Failed: \)/\1/' | sort -u
	result=$(tail -1 "$out/test.log")
	echo "$result (log: $out/test.log)"
	[ "$result" = "exit 0" ]
	exit
fi
socket=wl-realmhelper-test
kwin_wayland --virtual --no-lockscreen --socket "$socket" --width 1400 --height 900 > "$out/kwin.log" 2>&1 &
kwin=$!
for _ in $(seq 40); do [ -S "$XDG_RUNTIME_DIR/$socket" ] && break; sleep .5; done
WAYLAND_DISPLAY=$socket Xwayland :77 -geometry 1400x900 > "$out/xwayland.log" 2>&1 &
xwayland=$!
# KWin does not always stop when asked nicely.
trap 'kill $xwayland $kwin; sleep 1; kill -9 $kwin 2> /dev/null' EXIT
sleep 3
unset WAYLAND_DISPLAY XAUTHORITY
export DISPLAY=:77 XDG_SESSION_TYPE=x11 SDL_VIDEODRIVER=x11 SDL_VIDEO_DRIVER=x11 ALSOFT_DRIVERS=null SDL_AUDIO_DRIVER=dummy
# The test runs this script while the chat window is open.
echo "import -window root '$out/chat-window.png'" > "$out/hold.sh"
cd "$root"
JAVA_TOOL_OPTIONS="-Xmx1g -Drealmhelper.test.hold=$out/hold.sh" timeout 240 ./gradlew --console=plain runClientGameTest > "$out/test.log" 2>&1
echo "exit $?" >> "$out/test.log"
