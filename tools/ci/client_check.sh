#!/bin/bash
# Starts a server and a real client without a screen, plays a few seconds with every gadget and takes pictures (shots/).
# client_check.sh flat|vr   (vr = Vivecraft's pretend headset)
MODE=$1; ROOT=$PWD; mkdir -p shots
export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 & sleep 2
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
rcon "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" \
  "fill -9 -60 12 -7 -30 90 stone_bricks" "fill 7 -60 12 9 -30 90 stone_bricks" "fill -9 -30 12 9 -30 14 smooth_stone" "fill -9 -30 40 9 -30 42 smooth_stone" "fill -9 -30 70 9 -30 72 smooth_stone"

mkdir -p run/config
printf 'onboardAccessibility:false\nnarrator:0\npauseOnLostFocus:false\nrenderDistance:8\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:60\n' > run/options.txt
EXTRA=
if [ "$MODE" = vr ]; then
  EXTRA=-PwithVivecraft
  echo '{"stereoProviderPluginID":"NULLVR","vrEnabled":"true","displayMirrorMode":"SINGLE","seated":"false"}' > run/config/vivecraft-client-config.json
fi
(./gradlew runClient $EXTRA -PjoinServer=localhost --no-daemon > client.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" server.log && break; sleep 2; done
grep -q "Tester joined the game" server.log || { shot nojoin; tail -80 client.log; exit 1; }
sleep 25; xdotool mousemove 640 360; shot 00-joined

wear() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.5; xdotool click 3; sleep 1.5; }
rcon "tp Tester 0 -60 0 0 0"
if [ "$MODE" = flat ]; then
  for g in web_shooter web_shooter ricochet_shield sense_mask size_belt; do wear $g; done
  rcon "data get entity Tester neoforge:attachments"
  shot 01-first-person
  xdotool key g; sleep 2; shot 02-gear-screen; xdotool key Escape; sleep 1
  hold r; sleep 1; xdotool mousemove 700 300; sleep 1; shot 03-wheel; xdotool mousemove 640 360; up r; sleep 1
  xdotool key F5; sleep 1; shot 04-back; xdotool key F5; sleep 1; shot 05-front; xdotool key F5; sleep 1
  # swinging down the street, first in first person, then watched from behind
  for v in first third; do
    [ $v = third ] && xdotool key F5
    rcon "tp Tester 0 -36 4 0 -20"; hold w; sleep 0.3; hold b
    for i in 1 2 3 4 5; do sleep 0.45; shot "06-swing-$v-$i"; rcon "data get entity Tester Motion" "data get entity Tester Pos" "data get entity Tester Rotation"; done
    up b; sleep 0.4; shot "07-fling-$v"; rcon "data get entity Tester Motion"; sleep 0.8; rcon "data get entity Tester Motion"; up w; sleep 2
  done
  xdotool key F5; xdotool key F5; sleep 1
  rcon "data get entity Tester Health" "tp Tester 0 -60 0 0 0" "summon zombie 0 -60 9 {NoAI:1b}"; sleep 1
  for g in repulsor_gauntlet; do wear $g; done
  shot 08-repulsor; hold v; sleep 1.5; shot 09-charge; up v; sleep 0.12; shot 10-blast
  rcon "summon zombie 6 -60 7"; sleep 2; shot 11-danger; rcon "kill @e[type=zombie]"
else
  for g in web_shooter web_shooter ricochet_shield sense_mask; do wear $g; done
  rcon "data get entity Tester neoforge:attachments" "item replace entity Tester weapon.mainhand with air"; sleep 2
  shot 01-hands
  # the pretend headset: right ctrl + numpad 5 picks what to move (head -> hands), numpad moves it
  hold 105; xdotool key 84; up 105; sleep 0.5
  for i in $(seq 12); do xdotool key 81; sleep 0.05; done; sleep 0.5; shot 02-hands-up
  rcon "tp Tester 0 -40 4 0 0"; hold 105; hold 86
  for i in 1 2 3 4 5 6; do sleep 0.4; shot 03-swing-$i; rcon "data get entity Tester Motion" "data get entity Tester Pos"; done
  up 86; up 105; sleep 2; rcon "tp Tester 0 -60 0 0 0"; sleep 1
  # hands together, squeeze, and move to an icon
  for i in $(seq 30); do xdotool key 83; sleep 0.05; done; sleep 0.5; shot 04-hands-together
  hold 105; hold 86; sleep 0.8; shot 05-wheel
  for i in $(seq 11); do xdotool key 81; sleep 0.06; done; sleep 0.5; shot 06-wheel-hover; up 86; up 105; sleep 1
  rcon "data get entity Tester neoforge:attachments"; shot 07-after
fi
rcon "list"
echo "---- problems in the client log"; grep -nE "herovr|HeroVR|ERROR|Exception|mixin" client.log | grep -viE "realms|oshi|telemetry|authlib|narrator|openal|Mixing|REMAP|refmap" | cut -c1-260 | head -60
echo "---- problems in the server log"; grep -nE "ERROR|Exception|moved too quickly|wrongly" server.log | cut -c1-260 | head -30
