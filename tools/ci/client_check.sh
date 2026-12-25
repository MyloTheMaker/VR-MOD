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
  sleep 3; shot 01-arms
  xdotool key F5; sleep 0.4; xdotool key F5; sleep 0.6; hold b; sleep 0.6; shot 02-guard-front; up b; sleep 0.12; shot 03-sling-front; sleep 2; xdotool key F5; sleep 0.4
  hold b; sleep 0.5; up b; sleep 0.2; shot 04-sling; sleep 2.5
  xdotool key r; sleep 0.8; shot 05-wheel; xdotool key Escape; sleep 0.8
  rcon "tp Tester 0 -44 14 0 -28"; sleep 0.1; hold v; sleep 0.45; shot 06-swing; rcon "data get entity Tester Pos"; sleep 0.5; shot 07-swing; rcon "data get entity Tester Pos"; up v; sleep 0.2; shot 08-fling; rcon "data get entity Tester Pos"; sleep 3
  xdotool key F5; rcon "tp Tester 0 -44 14 0 -28"; sleep 0.1; hold v; sleep 0.7; shot 09-swing-back; up v; sleep 0.25; shot 10-fling-back; sleep 3; xdotool key F5; xdotool key F5; sleep 0.4
  rcon "data get entity Tester Health" "tp Tester 0 -60 0 0 0" "clear Tester"
  # no web shooter: the tome's casting is then what the left hand does by itself
  rcon "summon husk 0 -60 9 {NoAI:1b}"; xdotool key g; sleep 1.2; xdotool mousemove 575 303; sleep 0.3; xdotool keydown Shift_L; xdotool click 1; xdotool keyup Shift_L; sleep 0.5; xdotool key Escape; sleep 0.8
  hold v; sleep 0.3; for i in $(seq 12); do xdotool mousemove_relative -- 9 -14; sleep 0.05; done; for i in $(seq 12); do xdotool mousemove_relative -- 9 14; sleep 0.05; done; sleep 0.4; shot 11-drawing; up v; sleep 0.25; shot 12-cast; sleep 1.5
  rcon "data get entity @e[type=husk,limit=1] Health" "data get entity Tester Rotation"
  rcon "clear Tester"; wear repulsor_gauntlet; rcon "clear Tester"; sleep 0.8; hold v; sleep 1; shot 13-charge; up v; sleep 0.06; shot 14-recoil; sleep 1
  wear strength_bracer; rcon "clear Tester"; sleep 0.8; hold b; sleep 0.16; shot 15-punch; up b; sleep 0.8
  xdotool key F5; sleep 0.3; xdotool key F5; sleep 0.4; hold b; sleep 0.14; shot 16-punch-front; up b; sleep 0.8; xdotool key F5
  rcon "kill @e[type=husk]"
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
