#!/bin/bash
# Starts a server and a real client without a screen, plays a few seconds with every gadget and takes pictures (shots/).
# client_check.sh flat|vr|vr-old   (vr = Vivecraft's pretend headset)
MODE=$1; ROOT=$PWD; mkdir -p shots
export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 >/dev/null 2>&1 & sleep 2
rcon() { python3 "$ROOT/tools/ci/rcon.py" "$@"; }
shot() { import -window root -quality 80 "shots/$MODE-$1.jpg"; echo "shot $1"; }
hold() { xdotool keydown "$1"; }
up() { xdotool keyup "$1"; }

# server, in its own copy so the two Gradle runs don't trip over each other
rm -rf /tmp/srv; cp -r "$ROOT" /tmp/srv; mkdir -p /tmp/srv/run
echo eula=true > /tmp/srv/run/eula.txt
printf 'online-mode=false\nenforce-secure-profile=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nallow-flight=false\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\nview-distance=8\ndifficulty=easy\n' > /tmp/srv/run/server.properties
(cd /tmp/srv && ./gradlew runServer --no-daemon > "$ROOT/server.log" 2>&1) &
for i in $(seq 150); do grep -q "RCON running" server.log && break; sleep 2; done
rcon "forceload add -16 0 16 112"; sleep 5
rcon "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" \
  "fill -9 -60 12 -7 -30 90 stone_bricks" "fill 7 -60 12 9 -30 90 stone_bricks" "fill -9 -30 12 9 -30 14 smooth_stone" "fill -9 -30 40 9 -30 42 smooth_stone" "fill -9 -30 70 9 -30 72 smooth_stone"

mkdir -p run/config
printf 'onboardAccessibility:false\nnarrator:0\npauseOnLostFocus:false\nrenderDistance:8\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:60\n' > run/options.txt
EXTRA=
if [ "$MODE" != flat ]; then
  V=$(grep "^vivecraft_version" gradle.properties | cut -d= -f2); [ "$MODE" = vr-old ] && V=$(grep "^vivecraft_legacy" gradle.properties | cut -d= -f2)
  EXTRA="-PwithVivecraft=$V -PvrTest"
  echo '{"stereoProviderPluginID":"NULLVR","vrEnabled":"true","displayMirrorMode":"SINGLE","seated":"false"}' > run/config/vivecraft-client-config.json
fi
(./gradlew runClient $EXTRA -PjoinServer=localhost --no-daemon > client.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" server.log && break; sleep 2; done
grep -q "Tester joined the game" server.log || { shot nojoin; tail -80 client.log; exit 1; }
sleep 25; xdotool mousemove 646 364; shot 00-joined

wear() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.5; xdotool click 3; sleep 1.5; }
rcon "tp Tester 0 -60 0 0 0"
if [ "$MODE" = flat ]; then
  for g in ricochet_shield web_shooter sense_mask spell_tome size_belt; do wear $g; done
  rcon "item replace entity Tester weapon.mainhand with air"; sleep 1; shot 01-first-person
  xdotool key g; sleep 2; shot 02-gear; xdotool key Escape; sleep 1
  xdotool key F5; sleep 1; shot 03-back; xdotool key F5; sleep 1; shot 04-front; xdotool key F5; sleep 1
  xdotool key j; sleep 2; shot 05-tome; xdotool key Right; sleep 0.4; xdotool key Right; sleep 1.2; shot 06-tome-ward; xdotool key j; sleep 1
  # the bench, opened with powers on
  rcon "give Tester iron_ingot 32" "give Tester redstone 16" "give Tester string 16" "give Tester leather 8" "give Tester herovr:gravity_glove" "clear Tester nothing" "setblock 0 -59 2 herovr:heros_bench" "tp Tester 0 -60 0 0 0"
  xdotool key 9; sleep 1; shot 07-bench-block; xdotool click 3; sleep 2; shot 08-bench-make
  # hotbar slot with the glove -> into the paint slot, then colors
  xdotool mousemove 646 364; sleep 0.5; rcon "data get entity Tester Inventory"
  for i in 1 2 3 4 5 6; do xdotool mousemove $((390 + 76 + 16 + (i-1)*36)) 542; sleep 0.2; xdotool keydown Shift_L; xdotool click 1; xdotool keyup Shift_L; sleep 0.3; done
  sleep 1; shot 09-bench-paint
  xdotool mousemove 575 312; sleep 0.2; xdotool click 1; sleep 0.8; shot 10-bench-painted; xdotool key Escape; sleep 1
  rcon "setblock 0 -59 2 air" "clear Tester" "data get entity Tester neoforge:attachments"
  # swap to magic on the right hand: draw a caret by looking around
  rcon "summon husk 0 -60 9 {NoAI:1b}"; wear gravity_glove; wear strength_bracer; rcon "clear Tester"; sleep 1; shot 11-bracer
  xdotool key F5; sleep 1; shot 12-back; xdotool key F5; sleep 1; shot 13-front; xdotool key F5; sleep 1
else
  for g in web_shooter web_shooter ricochet_shield sense_mask; do wear $g; done
  rcon "data get entity Tester neoforge:attachments" "item replace entity Tester weapon.mainhand with air"; sleep 2
  shot 01-hands
  # U = both triggers, I = right hand moved right (VRClient.test)
  rcon "tp Tester 0 -44 14 0 0"; sleep 0.2; hold u
  for i in 1 2 3 4; do sleep 0.5; shot 03-swing-$i; rcon "data get entity Tester Pos" "data get entity Tester Rotation"; done
  up u; sleep 0.7; shot 04-fling; rcon "data get entity Tester Pos"; sleep 3; rcon "data get entity Tester Pos" "data get entity Tester Health" "tp Tester 0 -60 0 0 0"; sleep 2
  hold r; sleep 2; shot 05-wheel; hold i; sleep 2; shot 06-wheel-hover; up r; sleep 0.5; up i; sleep 1.5
  rcon "data get entity Tester neoforge:attachments"; shot 07-after
fi
rcon "list"
echo "---- problems in the client log"; grep -nE "herovr|HeroVR|ERROR|Exception|mixin" client.log | grep -viE "realms|oshi|telemetry|authlib|narrator|openal|Mixing|REMAP|refmap" | cut -c1-260 | head -60
echo "---- problems in the server log"; grep -nE "ERROR|Exception|moved too quickly|wrongly" server.log | cut -c1-260 | head -30
# leave nothing running, or the step never ends
pkill -f minecraft; pkill java; pkill Xvfb; true
