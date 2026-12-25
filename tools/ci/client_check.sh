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
  one() { rcon "clear Tester" "kill @e[type=!player]" "tp Tester 0 -60 0 0 6" "summon husk 0 -60 ${1:-6} {Health:200f,Attributes:[{Name:\"generic.movement_speed\",Base:0.0},{Name:\"generic.max_health\",Base:200.0}],Rotation:[180f,0f]}"; sleep 0.6; }
  # every pair on the right hand: B, and Alt+B
  wear spirit_gauntlet; strip; front 11-spirit; one 9; hold b; sleep 1; shot 21-charge; f5; f5; shot 21-charge-front; f5; sleep 0.7; up b; for i in 1 2 3; do shot 21-wave-$i; done; sleep 1; alt 0.7; shot 21-flurry; unalt; sleep 1
  wear elastic_gauntlet; strip; wear elastic_gauntlet; one 10; hold b; for i in 1 2 3 4; do shot 22-punch-$i; done; up b; sleep 1; rcon "tp Tester 0 -60 0 0 -25"; alt 1.4; shot 22-sling; unalt; for i in 1 2 3; do sleep 0.15; shot 22-slung-$i; done; rcon "data get entity Tester Pos"; f5; shot 22-slung-3rd; f5; f5; sleep 2
  wear beast_claws; strip; one 2; tap; shot 23-claws; sleep 1; one 7; alt; shot 23-pounce; unalt; sleep 0.3; shot 23-pounce-2; sleep 1
  wear ninja_bracer; strip; front 14-ninja; one 7; tap; shot 24-stars; sleep 1; alt; unalt; sleep 0.6; shot 24-clones; f5; shot 24-clones-3rd; f5; shot 24-clones-front; f5
  wear light_ring; one 9; tap; for i in 1 2 3; do shot 25-fist-$i; done; sleep 1; alt; unalt; sleep 0.8; shot 25-dome; f5; shot 25-dome-3rd; f5; f5
  wear grapple_launcher; one 8; alt; unalt; sleep 0.5; shot 26-bomb; sleep 1; shot 26-boom; sleep 1; rcon "tp Tester 0 -60 0 0 -40"; tap; for i in 1 2 3; do sleep 0.12; shot 26-grapple-$i; done; sleep 2
  wear laser_visor; one 8; xdotool key r; sleep 0.8; shot 27-wheel; xdotool key Escape; sleep 0.3; pick 2 8; hold b; sleep 0.6; shot 27-lasers; f5; shot 27-lasers-3rd; f5; shot 27-lasers-front; f5; sleep 2; up b; pick 3 8; tap; shot 27-optic; sleep 0.3
  # fill the meter and let it out
  wear beast_claws; one 2; for i in $(seq 1 26); do tap; sleep 0.35; done; shot 31-full; xdotool key h; sleep 0.1; shot 31-surge; sleep 0.4; f5; shot 31-surging; f5; f5
  # trails and the boom
  wear jet_pack; strip; rcon "tp Tester 0 -20 -60 0 0"; pick 2 9; f5; tap; for i in 1 2 3 4; do sleep 0.1; shot 32-trail-$i; done; f5; f5
  xdotool key o; sleep 0.8; xdotool mousemove 560 300; xdotool click 5 click 5 click 5 click 5 click 5; sleep 0.4; shot 41-settings; xdotool key Escape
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
