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
  for g in ricochet_shield web_shooter spell_tome; do wear $g; done
  for g in levitation_cloak sense_mask size_belt; do wear $g; done
  mkdir -p run/config/herovr/skins; cp src/main/resources/assets/herovr/textures/suit/ember.png run/config/herovr/skins/my_own.png
  rcon "clear Tester" "setblock 0 -59 2 herovr:heros_bench" "give Tester herovr:super_suit"; xdotool key 9; sleep 1; xdotool click 3; sleep 1.5; shot 01-bench
  click() { xdotool mousemove $1 $2; sleep 0.25; xdotool click 1; sleep 0.7; }
  click 828 170; sleep 1; shot 02-suits-empty
  # window is 278x224 at gui scale 2: its corner is at (362, 136)
  xdotool mousemove 490 546; sleep 0.2; xdotool keydown Shift_L; xdotool click 1; xdotool keyup Shift_L; sleep 0.8
  click 516 356; sleep 0.8; shot 03-merged
  click 760 198; xdotool type --delay 60 "Nova Nine"; xdotool key Return; sleep 0.6
  click 760 290; shot 04-builtin; click 760 334; shot 05-voltage
  xdotool mousemove 760 310; for i in 1 2 3; do xdotool click 5; sleep 0.2; done; click 740 382; xdotool type --delay 60 jeb_; xdotool key Return; sleep 6; shot 06-account; click 760 356; sleep 1; xdotool mousemove 400 300; sleep 0.3; shot 06-own-file
  click 382 188; xdotool mousemove 490 546; sleep 0.2; xdotool click 1; sleep 0.5; xdotool key Escape; sleep 0.8
  rcon "data get entity Tester Inventory" "setblock 0 -59 2 air"
  xdotool key 1; sleep 0.4; xdotool click 3; sleep 0.3; shot 07-suiting; sleep 1.5; shot 08-suited-hands
  xdotool key F5; sleep 0.5; shot 09-back; xdotool key F5; sleep 0.5; shot 10-front
  xdotool key t; sleep 0.5; xdotool type --delay 40 "Hello citizens"; xdotool key Return; sleep 0.8; shot 11-chat
  rcon "data get entity Tester neoforge:attachments" "list"
  xdotool key u; sleep 0.35; shot 12-down-anim; sleep 1.5; shot 13-down; xdotool key t; sleep 0.5; xdotool type --delay 40 "just me"; xdotool key Return; sleep 0.8; shot 14-chat-own
  xdotool key F5; xdotool key u; sleep 1.5; xdotool key r; sleep 0.8; shot 15-wheel; xdotool key Escape; sleep 0.5; xdotool key g; sleep 1; shot 16-gear; xdotool key Escape
  rcon "gamerule keepInventory true" "gamerule doImmediateRespawn true" "kill Tester"; sleep 3; rcon "data get entity Tester Health"; xdotool key F5; xdotool key F5; sleep 0.4; xdotool key t; sleep 0.5; xdotool type --delay 40 "back again"; xdotool key Return; sleep 0.8; shot 17-respawned
  ls -la /tmp/srv/run/world/herovr_skins; grep -E "\[Server thread.*(<|joined)" server.log | tail -4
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
