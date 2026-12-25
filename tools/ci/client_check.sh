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
  S=0
  for set in "shock_gauntlet volt_goggles dynamo_belt" "tide_gauntlet tide_mask current_belt" "flame_gauntlet ember_mask blaze_wings" "moon_launcher dusk_hood shadow_cape" "barrier_gauntlet bulwark_helm jump_pack" "nebula_glove star_circlet comet_mantle"; do
    S=$((S+1)); set -- $set
    rcon "kill @e[type=!player]" "tp Tester 0 -60 0 0 0"; [ $S = 1 ] && wear $1
    for g in $set; do wear $g; done
    front 1$S-$1; mobs
    case $S in
      1) hold b; sleep 0.15; up b; shot 21-chain; xdotool key r; sleep 0.8; shot 21-wheel; xdotool key Escape; sleep 0.4; rcon "data get entity Tester neoforge:attachments";;
      2) hold b; sleep 1; shot 22-jet; up b; sleep 0.5;;
      3) hold b; sleep 0.8; shot 23-flames; up b; rcon "tp Tester 0 -25 -30 0 20"; ;;
      4) hold b; sleep 0.12; up b; sleep 0.1; shot 24-disc; sleep 1;;
      5) hold b; sleep 1; shot 25-barrier; xdotool key F5; xdotool key F5; sleep 0.5; shot 25-barrier-front; xdotool key F5; up b; sleep 0.5;;
      6) hold b; sleep 0.12; up b; sleep 0.25; shot 26-star; sleep 1;;
    esac
    rcon "data get entity Tester neoforge:attachments"
  done
  # comet flight: slices are shock x2, circlet, mantle, belt (still on), glove x2, powers = 8
  mobs; pick 6 9; hold b; sleep 0.1; up b; sleep 1; shot 31-well; sleep 1; pick 2 9; hold b; sleep 0.1; up b; sleep 1; shot 32-starfall; sleep 1.5
  rcon "tp Tester 0 -30 -40 0 0"; pick 3 9 1; xdotool key F5; hold space; sleep 0.3; up space; hold w; hold Control_L; sleep 1.2; shot 33-comet; rcon "data get entity Tester Pos"; up w; up Control_L; sleep 1; shot 34-hover; rcon "data get entity Tester Pos"; xdotool key F5; xdotool key F5
  wear blaze_wings; rcon "clear Tester" "tp Tester 0 0 -80 0 20"; pick 3 9 1; xdotool key F5; hold w; sleep 1.5; shot 35-glide; rcon "data get entity Tester Pos"; sleep 1; hold space; sleep 0.15; shot 36-flap; up space; up w; rcon "data get entity Tester Pos" "data get entity Tester neoforge:attachments"
  xdotool key F5; xdotool key F5; pick 3 9 1; sleep 1
  # shadows
  for g in umbral_gauntlet; do wear $g; done; mobs; hold b; sleep 0.75; shot 61-engulf; sleep 0.5; shot 61-falling; sleep 1.2; up b; rcon "tp Tester 0 -57 1 0 35"; sleep 0.3; shot 62-shadows; rcon "tp Tester 0 -60 1 0 10"; sleep 0.5
  xdotool key r; sleep 0.8; shot 63-wheel; xdotool key Escape; sleep 0.3
  # settings, wall climbing, flips
  xdotool key o; sleep 1; xdotool mousemove 560 280; sleep 0.3; shot 41-settings; click 845 296; shot 42-flips-on; xdotool key Escape; sleep 0.5; grep -A1 -i flips run/config/herovr-client.toml
  for g in web_shooter web_shooter; do wear $g; done; rcon "clear Tester" "tp Tester 6.6 -60 30 -90 0"; sleep 1; hold w; hold space; sleep 1.6; shot 43-climb; xdotool key F5; sleep 0.4; shot 43-climb-3rd; xdotool key s; rcon "data get entity Tester Pos"; xdotool key F5; xdotool key F5; up w; up space; sleep 2
  xdotool key r; sleep 0.8; shot 44-wheel; xdotool key Escape; sleep 0.4
  for t in 1 2; do
    rcon "tp Tester 0 -40 16 0 -30"; sleep 0.15; hold v; hold b
    for i in $(seq 1 12); do sleep 0.12; shot 5$t-swing-$(printf %02d $i); [ $((i % 3)) = 0 ] && rcon "data get entity Tester Pos"; done
    up v; up b; for i in 1 2 3; do sleep 0.25; shot 5$t-swing-let-$i; done; sleep 3
  done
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
