#!/bin/bash
# Starts a server and a real client without a screen, plays a few seconds with every gadget and takes pictures (shots/).
# client_check.sh flat|solo|vr|vr-old|chaos|chaos-off [fabric]
# chaos = web swinging with ChaosSuper installed (its jar in $CHAOS), chaos-off = the same without our override, chaos-none = without ChaosSuper, to compare
#   (solo = single player, vr = Vivecraft's pretend headset)
MODE=$1; LOADER=${2:-neoforge}; ROOT=$PWD; mkdir -p shots
# each loader has its own Gradle build and its own run folder
if [ "$LOADER" = fabric ]; then G="-p fabric"; RUN=fabric/run; DATA=fabric:attachments; CLIENT=packedClient; SERVER=runServer; else G=; RUN=run; DATA=neoforge:attachments; CLIENT=runClient; SERVER=runServer; fi
[[ "$MODE" == chaos* ]] && SERVER=packedServer
export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 >/dev/null 2>&1 & sleep 2
rcon() { python3 "$ROOT/tools/ci/rcon.py" "$@"; }
shot() { import -window root -quality 80 "shots/$MODE-$1.jpg"; echo "shot $1"; }
hold() { xdotool keydown "$1"; }
up() { xdotool keyup "$1"; }

# server, in its own copy so the two Gradle runs don't trip over each other
rm -rf /tmp/srv; cp -r "$ROOT" /tmp/srv; mkdir -p /tmp/srv/$RUN
echo eula=true > /tmp/srv/$RUN/eula.txt
if [[ "$MODE" == chaos* && "$MODE" != chaos-none ]]; then mkdir -p /tmp/srv/$RUN/mods $RUN/mods; cp "$CHAOS" /tmp/srv/$RUN/mods/; cp "$CHAOS" $RUN/mods/; fi
printf 'online-mode=false\nenforce-secure-profile=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nallow-flight=false\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\nview-distance=8\ndifficulty=easy\n' > /tmp/srv/$RUN/server.properties
(cd /tmp/srv && ./gradlew $G $SERVER --no-daemon > "$ROOT/server.log" 2>&1) &
for i in $(seq 150); do grep -q "RCON running" server.log && break; sleep 2; done
rcon "forceload add -16 0 16 112"; sleep 5
rcon "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" \
  "fill -9 -60 12 -7 -30 90 stone_bricks" "fill 7 -60 12 9 -30 90 stone_bricks" "fill -9 -30 12 9 -30 14 smooth_stone" "fill -9 -30 40 9 -30 42 smooth_stone" "fill -9 -30 70 9 -30 72 smooth_stone"

mkdir -p $RUN/config
KEYS=; [[ "$MODE" == chaos* ]] && for k in machine_boost ability1 ability2 ability3 machine transform menu aura emote; do KEYS+="key_key.chaossuper.$k:key.keyboard.unknown\n"; done
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\npauseOnLostFocus:false\nrenderDistance:8\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:60\n' > $RUN/options.txt; printf "$KEYS" >> $RUN/options.txt
EXTRA=
[[ "$MODE" == chaos* ]] && EXTRA=-Ptrace; [ "$MODE" = chaos-off ] && EXTRA="-Ptrace -PnoChaosCompat"
if [ "$MODE" = vr ] || [ "$MODE" = vr-old ]; then
  V=$(grep "^vivecraft_version" gradle.properties | cut -d= -f2); [ "$MODE" = vr-old ] && V=$(grep "^vivecraft_legacy" gradle.properties | cut -d= -f2)
  [ "$LOADER" = fabric ] && V=${V/neoforge/fabric}
  EXTRA="-PwithVivecraft=$V -PvrTest"
  echo '{"stereoProviderPluginID":"NULLVR","vrEnabled":"true","displayMirrorMode":"SINGLE","seated":"false"}' > $RUN/config/vivecraft-client-config.json
  # the older one keeps them elsewhere
  echo '{"selectedProfile":"Default","Profiles":{"Default":{"Mc":{},"Of":{},"Controller":{},"Vr":{"stereoProviderPluginID":"NULLVR","vrEnabled":"true","displayMirrorMode":"SINGLE","seated":"false","disableGarbageCollectorMessage":"true"}}}}' > $RUN/optionsviveprofiles.txt
fi
if [ "$MODE" = solo ]; then # the same world, but in your own game; what you need lies on the ground
  rcon 'summon item 0 -60 0 {Item:{id:"herovr:titan_suit",count:1}}' "summon husk 0 -60 7 {NoAI:1b,PersistenceRequired:1b}" "save-all flush"; sleep 3
  mkdir -p $RUN/saves; cp -r /tmp/srv/$RUN/world $RUN/saves/solo; rm -f $RUN/saves/solo/session.lock
  (./gradlew $G $CLIENT -Psolo --no-daemon > client.log 2>&1) &
  for i in $(seq 200); do grep -q "Tester joined the game" client.log && break; sleep 2; done
  sleep 25; xdotool mousemove 646 364; sleep 1; shot 00-joined; xdotool click 3; sleep 2; shot 01-worn; xdotool key u; sleep 7; shot 02-suited; xdotool key F5; sleep 1; shot 03-back; xdotool key F5; sleep 1; shot 04-front; xdotool key F5; sleep 1
  xdotool click 1; sleep 0.3; shot 05-click; sleep 1; xdotool keydown w; sleep 1.5; xdotool keyup w; xdotool click 3; sleep 0.3; shot 06-click; sleep 1; xdotool key Escape; sleep 2; shot 07-paused; xdotool key Escape; sleep 1; xdotool key u; sleep 6; shot 08-off
  grep -nE "ERROR|Exception|joined" client.log | cut -c1-240 | head -40; C=0; grep -qE 'Reported exception thrown|Crash report saved' client.log && C=1; pkill -f minecraft; pkill java; pkill Xvfb; exit $C
fi
(./gradlew $G $CLIENT $EXTRA -PjoinServer=localhost --no-daemon > client.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" server.log && break; sleep 2; done
grep -q "Tester joined the game" server.log || { shot nojoin; tail -80 client.log; exit 1; }
sleep 25; xdotool mousemove 646 364; shot 00-joined

wear() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.5; xdotool click 3; sleep 1.5; }
rcon "tp Tester 0 -60 0 0 0"
if [[ "$MODE" == chaos* ]]; then
  rcon "clear Tester"; sleep 0.5
  rcon "effect give Tester resistance infinite 4 true" "fill -9 -60 12 9 -30 90 air" "gamerule logAdminCommands false" "gamerule fallDamage false"
  # marks go through the chat, so they end up in the client's log
  mark() { rcon "say MARK $1" >/dev/null; sleep 0.2; }
  pick() { xdotool key r; sleep 0.9; read X Y < <(python3 -c "import math;a=2*math.pi*$1/$2;print(round(640+148*math.sin(a)), round(360-148*math.cos(a)))"); xdotool mousemove $X $Y; sleep 0.4; xdotool click ${3:-3}; sleep 0.9; }
  # name, item, how high: switch it on, hold forward and sprint for 5 seconds, let go for 2
  try() {
    rcon "clear Tester" "tp Tester 0 -60 0 0 0"; sleep 0.5; wear $2; rcon "clear Tester"; sleep 0.3
    pick 0 4 1; rcon "data get entity Tester $DATA" "tp Tester 0 $3 100 0 0"; sleep 0.1; hold w; hold Control_L; [ "$1" = levitate ] || true; mark $1; sleep 5; shot 02-$1; up w; up Control_L; mark "$1-released"; sleep 2; mark end; }
  try jet jet_pack 60; try comet comet_mantle 60; try glide blaze_wings 60; try levitate levitation_cloak 60; try hoverboard hoverboard -60
  # hands: repulsors straight up (Alt = the second power), then webs
  rcon "clear Tester" "tp Tester 0 -60 0 0 0"; wear repulsor_gauntlet; rcon "clear Tester" "tp Tester 0 -55 100 0 0"; hold Alt_L; sleep 0.1; hold w; mark thrust; xdotool mousedown 3; sleep 5; shot 02-thrust; xdotool mouseup 3; up Alt_L; mark thrust-released; sleep 3; up w; mark end
  rcon "clear Tester" "tp Tester 0 -60 0 0 0"; wear web_shooter; rcon "clear Tester" "fill -9 -60 112 -7 -30 180 stone_bricks" "fill 7 -60 112 9 -30 180 stone_bricks"
  for n in 1 2; do rcon "tp Tester 0 -40 113 0 -20"; sleep 0.3; mark web$n; xdotool mousedown 3; sleep 1; xdotool mouseup 3; mark web$n-released; sleep 4; mark end; done
  rcon "tp Tester 0 -60 0 180 0"; sleep 1; mark run; hold Control_L; hold w; sleep 3; up w; up Control_L; mark end
  grep -E "trace|MARK" client.log | sed 's/.*trace/trace/; s/.*MARK/MARK/' > trace.log; cp trace.log shots/
elif [ "$MODE" = flat ]; then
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
  on() { rcon "data get entity Tester $DATA"; }
  alt() { hold Alt_L; sleep 0.06; hold b; sleep ${1:-0.12}; }
  unalt() { up b; up Alt_L; }
  one() { rcon "clear Tester" "kill @e[type=!player]" "tp Tester 0 -60 0 0 6" "summon husk 0 -60 ${1:-6} {Health:200f,attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d},{id:\"minecraft:generic.max_health\",base:200.0d}],Rotation:[180f,0f]}"; sleep 0.6; }
  at() { xdotool mousemove $(( (176 + $1) * 2 )) $(( (87 + $2) * 2 )); sleep 0.15; }   # a spot in the book
  tap_at() { at $1 $2; xdotool click 1; sleep 0.25; }
  # some land to look at
  rcon "effect give Tester resistance infinite 4 true"
  rcon "fill -40 -60 20 -14 -56 60 grass_block" "fill -34 -55 26 -20 -51 50 stone" "fill 14 -61 10 40 -61 50 water" "fill 20 -60 60 40 -48 70 oak_log" "summon cow -6 -60 3 {NoAI:1b}"
  u() { xdotool key u; }
  quiet() { rcon "clear Tester" "kill @e[type=!player]" "tp Tester 0 -60 0 0 4"; sleep 0.4; }
  # special suits: going on from the front, then from your eyes with both powers. wheel: wrists, head, back, suit up, power, power..., so by name:
  give() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.2; xdotool click 3; sleep 1.2; rcon "clear Tester"; }
  special() { # name, seconds until it's on, slices on the wheel, first power's slice
    quiet; give ${6:-$1_suit}; quiet; f5; f5; u; for i in 1 2 3 4 5 6; do sleep $(python3 -c "print(max(0.05, $2 / 7 - 0.12))"); shot 21-$1-$i; done; sleep 2.2; rcon "summon husk 2 -60 0 {NoAI:1b}"; sleep 0.4; shot 21-$1-on; f5; shot 21-$1-self; f5; shot 21-$1-back; f5; f5
    one 5; pick $4 $3 3; hold b; sleep ${5:-0.35}; shot 22-$1-a1; up b; sleep 0.3; shot 22-$1-a2; sleep 0.6; shot 22-$1-a3; sleep 0.8
    one 5; pick $(( $4 + 1 )) $3 3; hold b; sleep ${5:-0.35}; shot 22-$1-b1; up b; sleep 0.3; shot 22-$1-b2; sleep 1; on; u; sleep 4; }
  # star cores: each device from the front and the back, then every power from your eyes
  ALL='["tether","echo","mirage","forge","dream","bloom","nova"]'
  look() { quiet; f5; f5; sleep 0.3; shot 30-$1-front; f5; shot 30-$1-self; f5; shot 30-$1-back; f5; f5; }
  bare() { rcon "kill Tester"; sleep 1; xdotool mousemove 640 345; xdotool click 1; sleep 1.5; }
  quiet; wear 'orbit_mantle[herovr:cores='$ALL']'; wear 'star_diadem[herovr:cores=["dream","nova"]]'; wear 'core_staff[herovr:cores=["forge","tether"]]'; wear 'orrery_bracer[herovr:cores=["mirage","echo","bloom"]]'; look cores
  quiet; hold b; sleep 0.25; shot 31-staff-slam; up b; sleep 1
  xdotool key r; sleep 0.8; shot 31-wheel; xdotool key Escape; sleep 0.5
  # powers by name, straight on the right hand
  try() { one ${3:-5}; rcon "summon zombie 2 -60 8 {NoAI:1b}" "summon husk -2 -60 7"; xdotool key r; sleep 0.7; read X Y < <(python3 -c "import math;a=2*math.pi*$2/$N;print(round(640+148*math.sin(a)), round(360-148*math.cos(a)))"); xdotool mousemove $X $Y; sleep 0.3; shot 32-$1-0; xdotool click 3; sleep 0.8; hold b; sleep ${4:-0.35}; shot 32-$1-1; up b; sleep 0.3; shot 32-$1-2; sleep 0.8; shot 32-$1-3; sleep 0.4; }
  N=26; for k in 2 3 4 14 15 22; do try s$k $k 5 0.7; done
  # the axe
  quiet; wear 'storm_axe[herovr:cores=["nova"]]'; look axe; one 7; hold b; sleep 0.1; up b; sleep 0.15; shot 33-swing; sleep 1; one 9; hold b; sleep 0.6; up b; sleep 0.15; shot 33-throw1; sleep 0.5; shot 33-throw2; sleep 0.6; f5; tap; sleep 0.1; shot 33-back1; sleep 0.15; shot 33-back2; f5; f5; sleep 1.5; shot 33-caught
  one 7; alt 0.3; shot 33-strike; unalt; sleep 1
  rcon "clear Tester" "item replace entity Tester weapon.mainhand with herovr:star_caller" "time set midnight"; sleep 1.5; xdotool click 3; sleep 0.9; shot 34-star1; sleep 0.6; shot 34-star2; sleep 1.5; shot 34-star3; rcon "time set noon" "clear Tester"
else
  for g in web_shooter web_shooter ricochet_shield sense_mask; do wear $g; done
  rcon "data get entity Tester $DATA" "item replace entity Tester weapon.mainhand with air"; sleep 2
  shot 01-hands
  # U = both triggers, I = right hand moved right (VRClient.test)
  rcon "tp Tester 0 -44 14 0 0"; sleep 0.2; hold u
  for i in 1 2 3 4; do sleep 0.5; shot 03-swing-$i; rcon "data get entity Tester Pos" "data get entity Tester Rotation"; done
  up u; sleep 0.7; shot 04-fling; rcon "data get entity Tester Pos"; sleep 3; rcon "data get entity Tester Pos" "data get entity Tester Health" "tp Tester 0 -60 0 0 0"; sleep 2
  hold r; sleep 2; shot 05-wheel; hold i; sleep 2; shot 06-wheel-hover; up r; sleep 0.5; up i; sleep 1.5
  rcon "data get entity Tester $DATA"; shot 07-after
  # real moves: the staff's slam waits for one ([ = hand goes down, ] = forwards), and the axe is swung
  xdotool key n; sleep 0.5 # the wheel just switched powers off
  mob() { rcon "kill @e[type=!player]" "tp Tester 0 -60 0 0 0" "summon husk 1.4 -60 0 {NoAI:1b,Tags:[a]}" "summon husk -1.4 -60 0 {NoAI:1b,Tags:[b]}" "summon husk 0 -60 1.4 {NoAI:1b,Tags:[c]}" "summon husk 0 -60 -1.4 {NoAI:1b,Tags:[d]}"; sleep 0.6; }
  hp() { for t in a b c d; do rcon "data get entity @e[tag=$t,limit=1] Health"; done; }
  wear 'core_staff[herovr:cores=["forge"]]'; wear 'core_staff[herovr:cores=["tether"]]'; rcon "item replace entity Tester weapon.mainhand with air"; mob; hold u; sleep 1; shot 08-armed; echo "MOVES armed"; hp; hold bracketleft; sleep 0.4; shot 08-slam; up bracketleft; echo "MOVES slammed"; hp; up u; sleep 1.5
  wear 'storm_axe[herovr:cores=["nova"]]'; rcon "item replace entity Tester weapon.mainhand with air"; mob; shot 09-axe; echo "MOVES axe"; hp; hold bracketright; sleep 0.5; shot 09-swing; up bracketright; echo "MOVES swung"; hp; echo "---- trace"; grep "trace" client.log | sed "s/.*trace/trace/" | tail -40
fi
rcon "list"
echo "---- problems in the client log"; grep -nE "herovr|HeroVR|ERROR|Exception|mixin" client.log | grep -viE "realms|oshi|telemetry|authlib|narrator|openal|Mixing|REMAP|refmap" | cut -c1-260 | head -60
echo "---- problems in the server log"; grep -nE "ERROR|Exception|moved too quickly|wrongly" server.log | cut -c1-260 | head -30
# leave nothing running, or the step never ends
CRASHED=0; grep -qE 'Reported exception thrown|Crash report saved|This crash report' client.log && { echo '---- THE GAME CRASHED'; CRASHED=1; }
pkill -f minecraft; pkill java; pkill Xvfb
exit $CRASHED
