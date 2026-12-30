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
[ "$MODE" = wii ] && EXTRA="-PwiiTest=/tmp/wii.txt"; [ "$MODE" = wii-one ] && EXTRA="-PwiiTest=/tmp/wii-one.txt"; [ "$MODE" = wii-pad ] && EXTRA="-PwiiTest=/tmp/wii-pad.txt"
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
elif [ "$MODE" = wii-one ]; then # one remote with a Nunchuk: that's the other hand
  r() { echo "right $1" > /tmp/wii.new; mv /tmp/wii.new /tmp/wii-one.txt; }
  give() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.2; xdotool click 3; sleep 1.2; rcon "clear Tester"; }
  r "yaw 0 pitch 0"; sleep 3; r "stick 33008"; sleep 1; r "stick 32896"; echo "== walked"; rcon "data get entity Tester Pos"
  rcon "tp Tester 0 -60 0 0 0"; r "press 8"; sleep 0.15; r "press 0"; sleep 0.1; echo "== jumped"; rcon "data get entity Tester Pos"; sleep 1
  r "press 2"; sleep 0.15; r "press 0"; sleep 0.3; echo "== next slot"; rcon "data get entity Tester SelectedItemSlot"; r "press 1"; sleep 0.15; r "press 0"; sleep 0.3
  r "yaw 25 pitch 0"; sleep 0.7; r "yaw 0"; sleep 0.4; echo "== turned a bit"; rcon "data get entity Tester Rotation"; rcon "tp Tester 0 -60 0 0 0"
  r "pitch 30"; sleep 1.5; echo "== looks up"; rcon "data get entity Tester Rotation"; r "pitch 0"; sleep 1.5; echo "== level again"; rcon "data get entity Tester Rotation"
  give repulsor_gauntlet; give repulsor_gauntlet; rcon "summon husk 0 -60 7 {NoAI:1b,Tags:[a]}"; sleep 0.5; shot 01-both; r "press 1024"; sleep 0.25; shot 02-right; r "press 0"; sleep 1; r "press 131072"; sleep 0.25; shot 03-left-by-z; r "press 0"; sleep 0.5
  echo "== hit"; rcon "data get entity @e[tag=a,limit=1] Health"
  give spell_tome; r "press 16"; sleep 0.15; r "press 0"; sleep 0.8; shot 04-wheel; r "press 16"; sleep 0.15; r "press 0"; sleep 0.8; shot 05-closed
  r "press 32768"; sleep 0.15; r "press 0"; sleep 0.8; shot 06-menu; r "press 32768"; sleep 0.15; r "press 0"; sleep 0.8; shot 07-back
elif [ "$MODE" = wii-pad ]; then # a Wii U Pro Controller; its buttons are Held's bits
  r() { echo "right press ${1:-0} lx ${2:-0} ly ${3:-0} rx ${4:-0} ry ${5:-0}" > /tmp/wii.new; mv /tmp/wii.new /tmp/wii-pad.txt; }
  t() { r $1; sleep 0.15; r; sleep ${2:-0.7}; }
  give() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.2; xdotool click 3; sleep 1.2; rcon "clear Tester"; }
  where() { echo "== $1"; rcon "data get entity Tester Pos" "data get entity Tester Rotation"; }
  r; sleep 3; r 0 0 1; sleep 1; r; where "walked forwards"; rcon "tp Tester 0 -60 0 0 0"; r 0 1 0; sleep 1; r; where "walked to its right, so x is less"
  rcon "tp Tester 0 -60 0 0 0"; r 1; sleep 0.25; where "in the air"; r; sleep 1; r 0 0 0 1 0; sleep 0.5; r; where "looks right"; r 0 0 0 0 1; sleep 0.4; r; where "and up"; rcon "tp Tester 0 -60 0 0 0"
  r 1024 0 1; sleep 0.15; r 0 0 1; sleep 1; where "sprinted"; rcon "data get entity Tester foodExhaustionLevel"; r; rcon "tp Tester 0 -60 0 0 0"
  t 32768 0.3; echo "== next slot"; rcon "data get entity Tester SelectedItemSlot"; t 16384 0.3
  rcon "setblock 0 -59 2 dirt" "gamemode survival Tester" "item replace entity Tester weapon.mainhand with diamond_shovel"; sleep 0.5; r 128; sleep 1.5; r; echo "== mined"; rcon "execute if block 0 -59 2 air" "clear Tester"
  t 4; r 0 1 1; sleep 0.5; r; sleep 0.3; shot 01-inventory; t 1; shot 02-closed-by-b
  give repulsor_gauntlet; give repulsor_gauntlet; rcon "summon husk 0 -60 7 {NoAI:1b,Tags:[a]}"; sleep 0.5; r 128; sleep 0.25; shot 03-right; r; sleep 1; r 64; sleep 0.25; shot 04-left; r; sleep 0.5; echo "== hit"; rcon "data get entity @e[tag=a,limit=1] Health"
  t 8; r 0 0.8 0.6; sleep 0.5; shot 05-wheel; r; t 1; shot 06-wheel-closed
  t 512; shot 07-pause; t 1; xdotool key o; sleep 1; xdotool mousemove 640 250; for i in 1 2 3 4 5; do xdotool click 5; sleep 0.1; done; sleep 0.4; shot 08-settings
  xdotool mousemove 640 226; sleep 0.3; t 2; r 4136 1 0.5 -0.5 -1; sleep 0.5; shot 09-page; r; sleep 0.5; shot 10-page
elif [ "$MODE" = wii ]; then # two made-up Wii Remotes that do what a file says (client/wii/FakeRemote)
  R="yaw 0 pitch 0 roll 0 press 0 push 0 speed 200"; L="$R"
  say() { printf 'right %s\nleft %s\n' "$R" "$L" > /tmp/wii.new; mv /tmp/wii.new /tmp/wii.txt; }
  r() { R="$1"; say; }; l() { L="$1"; say; }
  tapr() { r "$R press $1"; sleep 0.15; r "${R% press *} press 0"; }
  where() { rcon "data get entity Tester Pos" "data get entity Tester Rotation"; }
  say; sleep 3
  # menus: settings, the remotes' page (its line is the second after scrolling), pointing with the remote
  give() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.2; xdotool click 3; sleep 1.2; rcon "clear Tester"; }
  xdotool key o; sleep 1; xdotool mousemove 640 250; for i in 1 2 3 4 5; do xdotool click 5; sleep 0.1; done; sleep 0.5; shot 01-settings
  r "yaw 0.3 pitch 4.8 press 0"; sleep 0.8; shot 02-pointer; tapr 2048; sleep 0.8; r "yaw 12 pitch 8 roll 25 press 0"; l "yaw -10 pitch -5 press 65536 stick 57472"; sleep 0.8; shot 03-remotes
  l "yaw 0 pitch 0 press 0 stick 32896"; r "yaw 0 pitch 0 roll 0 press 0"; tapr 32768; sleep 0.6; tapr 32768; sleep 0.6
  xdotool key e; sleep 0.8; r "yaw -5 pitch -3 press 0"; sleep 0.8; shot 03-inventory; tapr 32768; sleep 0.6; shot 04-closed-by-home
  # in the world: dots, arms, turning
  r "yaw 8 pitch 6 roll 0 press 0"; l "yaw -9 pitch -4 press 0"; sleep 0.8; shot 05-dots; where
  r "yaw 30 pitch 0 press 0"; sleep 1.2; r "yaw 0 pitch 0 press 0"; sleep 0.4; echo "== should have turned right"; where; shot 06-turned
  rcon "tp Tester 0 -60 0 0 0"; l "stick 33008"; sleep 1; l "stick 32896"; echo "== should have walked (stick)"; where
  rcon "tp Tester 0 -60 0 0 0"; tapr 512; sleep 0.1; where; sleep 1
  # mining where it points, with a block in hand first: use = A places
  rcon "setblock 1 -59 3 dirt" "tp Tester 0.5 -60 0.5 0 0" "gamemode survival Tester" "item replace entity Tester weapon.mainhand with diamond_shovel"; sleep 0.5
  r "yaw -18 pitch 3 press 0"; sleep 0.25; shot 07-pointing; r "yaw -12 pitch 2 press 1024"; sleep 1.5; shot 08-mined; r "yaw 0 pitch 0 press 0"; rcon "execute if block 1 -59 3 air"
  rcon "clear Tester" "tp Tester 0 -60 0 0 0" "kill @e[type=!player]"
  # a power that wants its move: picked with the remote, hold B and swing down
  give bone_suit; xdotool key u; sleep 7; rcon "kill @e[type=!player]" "summon husk 0 -60 6 {NoAI:1b,Tags:[a]}"
  tapr 16; sleep 0.8; r "yaw 4.4 pitch -1.6 press 0"; sleep 0.8; shot 09-wheel; tapr 1024; sleep 0.6; r "yaw 0 pitch 5 press 0"; sleep 0.5; shot 10-picked
  r "pitch 5 press 1024 speed 200"; sleep 1; shot 11-armed; r "pitch 45 press 1024 speed 150"; sleep 0.6; r "pitch -40 press 1024 speed 700"; sleep 0.8; shot 12-grip; r "pitch 0 press 0 speed 200"; rcon "data get entity @e[tag=a,limit=1] Health"
  xdotool key u; sleep 4; rcon "kill @e[type=!player]" "tp Tester 0 -60 0 0 0"
  # web shooters: swinging from where the right one points
  give web_shooter; give web_shooter; r "yaw 11 pitch 22 press 0"; l "yaw -10 pitch 20 press 0"; sleep 0.4; r "yaw 11 pitch 22 press 1024"; sleep 0.5; shot 13-web; l "yaw -11 pitch 25 press 1024"; sleep 0.5; shot 14-webs; where; r "yaw 0 pitch 0 press 0"; l "yaw 0 pitch 0 press 0"; sleep 2
  # strength bracers: a punch, and a slam
  rcon "tp Tester 0 -60 0 0 0"; give strength_bracer; rcon "summon husk 0 -60 2 {NoAI:1b,Tags:[a]}"; sleep 0.6
  r "yaw 0 pitch 2 push 2.5"; sleep 0.14; r "yaw 0 pitch 2 push 0"; sleep 0.25; shot 15-punch; rcon "data get entity @e[tag=a,limit=1] Health"
elif [ "$MODE" = leaper ]; then
  give() { rcon "item replace entity Tester weapon.mainhand with herovr:$1"; sleep 1.2; xdotool click 3; sleep 1.2; rcon "clear Tester"; }
  tap() { hold b; sleep 0.1; up b; }
  quiet() { rcon "clear Tester" "kill @e[type=!player]" "tp Tester 0 -60 0 0 ${1:-4}"; sleep 0.4; }
  pick() { xdotool key r; sleep 0.7; read X Y < <(python3 -c "import math;a=2*math.pi*$1/$2;print(round(640+148*math.sin(a)), round(360-148*math.cos(a)))"); xdotool mousemove $X $Y; sleep 0.3; [ -n "$4" ] && shot wheel-$4; xdotool click ${3:-3}; sleep 0.8; }
  pos() { echo "== $1"; rcon "data get entity Tester Pos" "data get entity Tester Motion"; }
  give bounce_glove; quiet; shot 01-glove; rcon "summon husk 0 -60 9 {NoAI:1b,Tags:[a]}"; sleep 0.3; tap; for n in 1 2 3 4; do shot 02-fire$n; done; sleep 1; echo "== fire"; rcon "data get entity @e[tag=a,limit=1] Health"
  quiet; rcon "summon husk 0 -60 9 {NoAI:1b,Tags:[a]}" "fill -3 -60 14 3 -59 14 stone"; hold Alt_L; sleep 0.1; tap; up Alt_L; for n in 1 2 3; do shot 03-disc$n; sleep 0.1; done; sleep 1; rcon "fill -3 -60 14 3 -59 14 air"; quiet
  give pinwheel_cap; give jumper_belt; quiet; xdotool key F5; sleep 0.6; shot 04-back; xdotool key F5; sleep 0.6; shot 04-front; xdotool key F5; sleep 0.4
  xdotool key r; sleep 0.8; shot 05-wheel; xdotool key r; sleep 0.8
  # what's on it: cap, whirl, (cloud, prize,) chain, giant, rainbow, fire, disc, powers, gear
  pick 0 9 3 cap; quiet -10; tap; sleep 0.7; shot 06-cap-hangs; sleep 1; pos "hangs"; sleep 3; shot 06-cap-back
  pick 1 9 3 whirl; quiet; tap; sleep 0.3; shot 07-whirl; sleep 0.5; pos "whirled up"; sleep 6; pos "down"
  pick 2 9 1 chain; quiet; hold w; hold space; for n in 1 2 3 4 5 6 7 8 9 10 11 12 13 14; do rcon "data get entity Tester Pos[1]"; sleep 0.1; done; up space; up w
  rcon "fill 5 -60 -3 5 -40 40 stone" "fill 2 -60 -3 2 -40 40 stone" "tp Tester 3.5 -60 0 -90 0"; sleep 0.4; hold w; for n in 1 2 3 4 5 6 7; do hold space; sleep 0.12; up space; sleep 0.2; pos "wall $n"; [ $n = 3 ] && shot 08-wall; done; up w; rcon "fill 5 -60 -3 5 -40 40 air" "fill 2 -60 -3 2 -40 40 air"; sleep 1
  quiet 30; rcon "summon husk 0 -60 0.3 {NoAI:1b,Tags:[a]}" "tp Tester 0 -54 0 0 40"; sleep 0.75; pos "stomp"; rcon "data get entity @e[tag=a,limit=1] Health"; shot 09-stomp; sleep 1
  quiet; rcon "summon husk 0 -60 7 {NoAI:1b,Tags:[a]}"; pick 3 9 1 giant; sleep 0.8; shot 10-giant; hold w; sleep 0.8; up w; echo "== trampled"; rcon "data get entity @e[tag=a,limit=1] Health"; xdotool key F5; sleep 0.5; shot 10-giant-back; xdotool key F5; xdotool key F5; sleep 13
  quiet; pick 4 9 1 rainbow; xdotool key F5; sleep 0.5; hold w; sleep 0.5; shot 11-rainbow; up w; xdotool key F5; xdotool key F5; sleep 0.3; xdotool key r; sleep 0.5; xdotool key r; sleep 0.5
  give cloud_pack; quiet; xdotool key F5; sleep 0.5; shot 12-pack; xdotool key F5; xdotool key F5; sleep 0.4
  pick 2 11 3 cloud; quiet 20; tap; sleep 0.4; shot 13-step; rcon "tp Tester 0 -45 0 0 50"; sleep 0.5; tap; sleep 0.5; shot 13-cloud; pos "on a cloud"; sleep 8
  pick 3 11 3 prize; quiet -20; tap; sleep 0.5; shot 14-box; rcon "tp Tester 0 -60 1.3 0 -50"; sleep 0.3; for n in 1 2 3; do hold space; for q in 1 2 3; do rcon "data get entity Tester Pos[1]"; done; up space; sleep 0.3; echo "== jump $n"; shot 15-prize$n; for q in 3 2 1; do rcon "execute if block 0 -57 1 herovr:prize_box[left=$q]" | grep -q passed && echo "== left $q"; done; sleep 0.5; done; sleep 0.6; shot 15-after; echo "== meter, health"; rcon "data get entity Tester Health" "data get entity @e[type=item,limit=1] Item" "data get entity Tester active_effects"; xdotool key F5; sleep 0.5; shot 15-back; rcon "data get entity Tester $DATA"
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
  use() { xdotool key r; sleep 0.7; read X Y < <(python3 -c "import math;a=2*math.pi*$1/$2;print(round(640+148*math.sin(a)), round(360-148*math.cos(a)))"); xdotool mousemove $X $Y; sleep 0.3; shot 90-pick-${4:-x}$1; xdotool click ${3:-3}; sleep 0.8; }
  # the bones climb on, from the front and from your eyes
  quiet; give bone_suit; quiet; f5; f5; u; for n in 01 02 03 04 05 06 07 08 09 10 11 12; do shot 80-climb$n; sleep 0.22; done; sleep 2; shot 80-on; f5; shot 80-self; f5; shot 80-back; f5; f5
  u; sleep 5; quiet; rcon "tp Tester 0 -60 0 0 50"; sleep 0.3; u; for n in 1 2 3 4 5 6 7 8; do shot 81-own$n; sleep 0.4; done; sleep 2
  # wheel: claws, 2 powers a wrist; then suit up, grip, raise, throw, ossuary, faceplate
  quiet; rcon "summon husk 0 -60 6 {NoAI:1b}" "summon husk 2 -60 7 {NoAI:1b}"; N=${BONE_N:-10}; F=${BONE_F:-3}
  use $F $N 3 b; quiet; rcon "summon husk 0 -60 6 {NoAI:1b}" "summon husk 1.6 -60 7 {NoAI:1b}"; sleep 0.3; tap; for n in 1 2 3 4 5 6 7 8; do shot 82-grip$n; sleep 0.25; done; sleep 2
  use $((F+1)) $N 3 b; quiet; tap; for n in 1 2 3 4 5 6; do shot 83-dead$n; sleep 0.2; done; sleep 1.5; shot 83-dead7; rcon "summon husk 0 -60 12"; sleep 2; shot 83-dead8
  use $((F+2)) $N 3 b; quiet; rcon "summon husk 0 -60 8 {NoAI:1b}"; f5; f5; tap; sleep 0.2; shot 84-throw1; tap; sleep 0.6; tap; sleep 1; shot 84-throw2; f5; sleep 3; f5; f5; for n in 3 4 5 6 7 8; do shot 84-throw$n; sleep 0.3; done; f5
  use $((F+3)) $N 1 b; f5; shot 85-heap1; f5; sleep 0.6; shot 85-heap2; f5; sleep 0.3; shot 85-heap3; sleep 1; u; sleep 4
  # light, at night
  quiet; rcon "clear Tester" "time set 18000"; give prism_halo; quiet; f5; shot 86-halo-back; f5; shot 86-halo; f5
  use 0 8 3 h; for a in -30 0 30; do rcon "tp Tester 0 -60 0 $a 12"; sleep 0.3; tap; sleep 0.8; done; rcon "tp Tester 0 -60 0 0 4"; sleep 0.5; shot 87-hung
  rcon "fill -40 -60 -40 40 -58 40 air replace herovr:lumen"; use 2 8 1 h; sleep 0.8; shot 88-wisps; f5; shot 88-wisps-back; f5; shot 88-wisps-front; f5
  use 1 8 3 h; quiet; rcon "summon husk 0 -60 6 {NoAI:1b}" "summon cow 3 -60 9 {NoAI:1b}"; sleep 0.3; tap; shot 89-dazzle1; sleep 0.15; shot 89-dazzle2
  use 4 8 3 h; tap; sleep 0.2; shot 89-reveal; use 3 8 1 h; f5; shot 89-bend; f5; f5; rcon "data get entity Tester active_effects" "time set 2000"
else
  mob() { rcon "kill @e[type=!player]" "tp Tester 0 -60 0 0 0" "summon husk 1.4 -60 0 {NoAI:1b,Tags:[a]}" "summon husk -1.4 -60 0 {NoAI:1b,Tags:[b]}" "summon husk 0 -60 1.4 {NoAI:1b,Tags:[c]}" "summon husk 0 -60 -1.4 {NoAI:1b,Tags:[d]}"; sleep 0.6; }
  echo "MOVES hammer"
  rcon "gamerule doMobLoot false" "kill @e[type=item]" "clear Tester"
  rcon "tag Tester add worthy"; mob; hold apostrophe; sleep 1; up apostrophe; sleep 0.8; shot 10-comes; sleep 3.5; shot 10-worn; rcon "data get entity Tester $DATA"
  mob; rcon "summon husk 0 -60 9 {Tags:[f],NoAI:1b}"; hold u; sleep 0.8; hold bracketright; sleep 0.3; up bracketright; sleep 0.5; shot 11-thrown; up u; echo "MOVES thrown"; rcon "data get entity @e[tag=f,limit=1] Health"; sleep 2; shot 11-waits; rcon "data get entity Tester $DATA"
  hold apostrophe; sleep 1; up apostrophe; sleep 0.9; shot 12-back; sleep 1.5; echo "MOVES caught"; rcon "data get entity Tester $DATA"
  rcon "tag Tester remove worthy"; sleep 1.5; rcon "kill @e[type=herovr:mjolnir]" "data get entity Tester $DATA"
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
  wear 'storm_axe[herovr:cores=["nova"]]'; rcon "item replace entity Tester weapon.mainhand with air"; mob; shot 09-axe; echo "MOVES axe"; hp; hold bracketright; sleep 0.5; shot 09-swing; up bracketright; echo "MOVES swung"; hp; echo "MOVES occupied"; rcon "tag Tester add worthy" "gamerule doMobLoot false" "kill @e[type=item]" "clear Tester" "kill @e[type=!player]"; hold apostrophe; sleep 1; up apostrophe; sleep 1; shot 13-occupied; rcon "data get entity Tester $DATA"; echo "---- trace"; grep "trace" client.log | sed "s/.*trace/trace/" | tail -60
fi
rcon "list"
echo "---- problems in the client log"; grep -nE "herovr|HeroVR|ERROR|Exception|mixin" client.log | grep -viE "realms|oshi|telemetry|authlib|narrator|openal|Mixing|REMAP|refmap" | cut -c1-260 | head -60
echo "---- problems in the server log"; grep -nE "ERROR|Exception|moved too quickly|wrongly" server.log | cut -c1-260 | head -30
# leave nothing running, or the step never ends
CRASHED=0; grep -qE 'Reported exception thrown|Crash report saved|This crash report' client.log && { echo '---- THE GAME CRASHED'; CRASHED=1; }
pkill -f minecraft; pkill java; pkill Xvfb
exit $CRASHED
