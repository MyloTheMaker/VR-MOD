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
  click() { xdotool mousemove $1 $2; sleep 0.25; xdotool click ${3:-1}; sleep 0.7; }
  rcon "setblock 0 -59 2 herovr:heros_bench"; sleep 1; xdotool click 3; sleep 1.2; shot 01-bench; click 512 364; xdotool mousemove 418 200; sleep 0.4; shot 02-bench-sets; xdotool key Escape; rcon "setblock 0 -59 2 air"; sleep 0.5
  mobs() { rcon "kill @e[type=!player]" "tp Tester 0 -60 0 0 0"; for z in 5 8 11; do rcon "summon husk $(( z % 3 - 1 )) -60 $z {NoAI:1b,Rotation:[180f,0f]}"; done; sleep 0.8; }
  power() { hold b; sleep ${1:-0.1}; }
  # pick slice $1 of $2 on the wheel for the right hand (3) or as a toggle (1); slices go round from the top
  pick() { xdotool key r; sleep 0.7; read X Y < <(python3 -c "import math;a=2*math.pi*$1/$2;print(round(640+148*math.sin(a)), round(360-148*math.cos(a)))"); xdotool mousemove $X $Y; sleep 0.3; xdotool click ${3:-3}; sleep 0.8; }
  front() { rcon "clear Tester"; xdotool key F5; xdotool key F5; sleep 0.7; shot $1-front; xdotool key F5; sleep 0.2; xdotool key F5; sleep 0.6; shot $1-back; xdotool key F5; sleep 0.1; xdotool key F5; sleep 0.3; }
  f5() { xdotool key F5; sleep 0.6; }
  strip() { rcon "clear Tester" "kill @e[type=!player]" "tp Tester 0 -60 0 0 0"; }
  tap() { hold b; sleep 0.12; up b; }
  # what's on: wrists go right, left, right, right... ; wheel: left hand's powers, right hand's, then nothing and gear
  on() { rcon "data get entity Tester neoforge:attachments"; }
  alt() { hold Alt_L; sleep 0.06; hold b; sleep ${1:-0.12}; }
  unalt() { up b; up Alt_L; }
  # two buttons on one hand: blast, flight, and both
  wear repulsor_gauntlet; strip; shot 11-hud; hold b; sleep 0.6; shot 11-first; up b; sleep 0.5; alt 1; shot 11-second; rcon "data get entity Tester Pos"; hold v; sleep 0.1; unalt; up v; sleep 1.5
  strip; alt 0.8; up b; up Alt_L; sleep 1.5
  xdotool key r; sleep 0.7; hold Alt_L; sleep 0.2; shot 12-wheel; up Alt_L; xdotool key Escape; sleep 0.3
  # the new seconds: gadget, what to press
  one() { strip; wear $1; mobs; sleep 0.4; }
  one ricochet_shield; alt; sleep 0.1; shot 21-charge; rcon "data get entity Tester Pos"; unalt; sleep 1
  one gravity_glove; alt; sleep 0.1; shot 22-push; unalt; sleep 0.6
  wear levitation_cloak; mobs   # right hand: glove 0-1 come second; left hand's list (the back) is first
  pick 1 6; tap; sleep 0.1; f5; shot 23-sweep; f5; f5
  wear helper_arms; mobs; pick 1 6; tap; sleep 0.5; shot 24-grab; sleep 0.35; shot 24-toss; sleep 0.5; shot 24-tossed
  wear blaze_wings; mobs; pick 1 6; tap; shot 25-feathers; wear shadow_cape; mobs; pick 1 6; tap; sleep 0.3; shot 26-bind
  wear jump_pack; mobs; pick 1 6; rcon "tp Tester 0 -48 3 0 30"; sleep 0.1; tap; sleep 0.5; shot 27-pound; rcon "data get entity Tester Pos" "data get entity Tester Health"
  wear comet_mantle; mobs; pick 1 6; tap; sleep 0.6; f5; shot 28-nova; f5; f5
  strip; H=8   # head comes before the back in the list
  wear volt_goggles; mobs; pick 1 $H; tap; shot 31-gaze; wear ember_mask; mobs; pick 1 $H; tap; sleep 0.5; shot 32-breath
  wear tide_mask; mobs; pick 1 $H; tap; sleep 0.9; shot 33-bubble; wear dusk_hood; mobs; pick 1 $H; tap; sleep 0.4; shot 34-dread; wear bulwark_helm; mobs; pick 1 $H; tap; sleep 0.3; f5; shot 35-cry; f5; f5
  wear star_circlet; mobs; pick 1 $H; tap; sleep 0.4; f5; shot 36-heal; f5; f5; wear sense_mask; mobs; pick 1 $H; rcon "data get entity Tester Pos"; tap; shot 37-dodge; sleep 0.6; rcon "data get entity Tester Pos"
  wear dynamo_belt; mobs; pick 5 10; tap; shot 38-discharge; wear current_belt; mobs; pick 5 10; tap; sleep 0.4; shot 39-geyser
  xdotool key r; sleep 0.7; shot 40-wheel; xdotool key Escape; on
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
