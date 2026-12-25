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
  one() { rcon "clear Tester" "kill @e[type=!player]" "tp Tester 0 -60 0 0 6" "summon husk 0 -60 ${1:-6} {Health:200f,attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d},{id:\"minecraft:generic.max_health\",base:200.0d}],Rotation:[180f,0f]}"; sleep 0.6; }
  at() { xdotool mousemove $(( (176 + $1) * 2 )) $(( (87 + $2) * 2 )); sleep 0.15; }   # a spot in the book
  tap_at() { at $1 $2; xdotool click 1; sleep 0.25; }
  # some land to look at
  rcon "effect give Tester resistance infinite 4 true"
  rcon "fill -40 -60 20 -14 -56 60 grass_block" "fill -34 -55 26 -20 -51 50 stone" "fill 14 -61 10 40 -61 50 water" "fill 20 -60 60 40 -48 70 oak_log" "summon cow -6 -60 3 {NoAI:1b}"
  # watch: waypoint, radar, map (one wrist: right). wheel: 3 powers, powers off, gear
  wear holo_watch; one 9; rcon "summon cow 4 -60 12 {NoAI:1b}" "summon husk -4 -60 14 {NoAI:1b}"; tap; sleep 0.3
  pick 1 5 1; pick 2 5 1; sleep 1; shot 11-watch; xdotool mousemove_relative -- 300 0; sleep 0.6; shot 11-watch-turned; xdotool mousemove_relative -- 0 160; sleep 0.6; shot 11-watch-down
  # visor: display, scan
  strip; wear tactical_visor; pick 0 7 1; pick 1 7 1; one 7; rcon "summon husk 1 -60 -5 {NoAI:1b}" "summon cow -3 -60 9 {NoAI:1b}"; sleep 1.2; shot 12-visor; f5; f5; shot 12-visor-front; f5
  rcon "tp Tester 0 -60 0 25 0"; sleep 1; shot 12-visor-cow
  # back: drone, board
  wear drone_pack; one 9; pick 2 9 1; sleep 1.5; shot 13-drone; f5; shot 13-drone-back; f5; f5; on
  strip; wear hoverboard; one 12; pick 2 9 1; sleep 1; shot 14-board; hold w; sleep 1; shot 14-board-ride; f5; shot 14-board-back; f5; sleep 0.2; shot 14-board-front; f5; up w
  # belts
  strip; wear holo_projector; one 9; on; pick 4 11 3; tap; sleep 1; shot 18-decoy; pick 5 11 3; tap; sleep 0.35; shot 18-flash; sleep 1; front 18-projector
  strip; wear medic_belt; one 9; pick 4 11 3; tap; sleep 0.8; shot 19-heal; front 19-medic
  strip; wear gravity_belt; one 9; pick 5 11 3; tap; sleep 0.8; shot 19-crush; front 19-gravity
  rcon "kill @e[type=!player]" "tp Tester 27 -60 14 0 10"; sleep 0.5; hold w; sleep 0.8; shot 20-water; up w; rcon "tp Tester -10 -60 30 90 0"; sleep 1.2; shot 20-hills
  # hands: watch right, drill left, then the others take turns on the right
  strip; wear drill_gauntlet; wear sonic_cannon; rcon "tp Tester 0 -60 0 0 25" "fill -2 -60 3 2 -58 4 stone" "setblock 0 -59 6 diamond_ore" "setblock 2 -61 5 gold_ore" "setblock -2 -60 5 iron_ore"; sleep 0.5
  hold v; sleep 0.5; shot 15-drill; up v; hold Alt_L; sleep 0.06; hold v; sleep 0.12; up v; up Alt_L; sleep 0.8; shot 15-ores; f5; hold v; sleep 0.4; shot 15-drill-back; up v; f5; f5
  rcon "fill -2 -60 3 2 -58 6 air"; one 5; power 0.6; shot 16-sonic; f5; shot 16-sonic-back; up b; f5; f5; alt; unalt; sleep 0.7; shot 16-bass; sleep 1
  for g in arrow_launcher energy_whip venom_gauntlet; do
    strip; wear $g; one 6; tap; shot 17-$g-1; sleep 0.1; shot 17-$g-2; sleep 1; alt; unalt; sleep 0.25; shot 17-$g-3; sleep 0.5; shot 17-$g-4; sleep 0.6; front 17-$g; done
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
