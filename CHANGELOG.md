# Changelog

Every release of HeroVR (Minecraft 1.21.1, NeoForge and Fabric). The newest is at the top.

## [0.22.0]
### Added
- **The Leaper set**, for jump-and-run heroes:
  - **Jumper's Belt:** *Jump Chain* (three jumps in a row go higher and higher, slide down walls and kick off them, land on enemies to hurt them and bounce), *Giant Rush* (three times your size for 12 seconds, and you walk through everyone) and *Rainbow Rush* (10 seconds in which nothing hurts you and touching is enough).
  - **Pinwheel Cap:** *Cap Toss* (it flies out and hangs there; land on it and it throws you up) and *Whirl Up* (high up, then sail down).
  - **Bounce Glove:** *Bouncing Fire* hops along the ground, and *Spin Disc* slides, knocks people over and turns back at walls.
  - Full set: enemies you beat drop **Hero Coins**, which heal you and fill your hero meter.
- **Cloud Pack** (back): *Cloud Step* puts a cloud under your feet in the air, or where you point from the ground. *Prize Box* hangs a box over your way: bump it from below three times for coins, strength, or something else.
- In VR you throw the fire, disc and cap for real, swing your hand up for Whirl Up and the Prize Box, and punch the box with your fist.

## [0.21.0]
### Added
- **Many more controllers** for playing without a headset. The page is now called *Connect controllers* (O), and shows every one's sticks and buttons live.
  - Wii U: the Wii Remote Plus, and the **Wii U Pro Controller**, paired in the game like a Wii Remote. The GamePad with the screen can't work with a computer.
  - **Joy-Cons**, each one a hand that points and makes real moves, like a Wii Remote.
  - **Switch Pro**, SNES and N64 for Switch, **PlayStation 3, 4 and 5**, the **GameCube** adapter, the Wii's **Classic Controller**, and **Xbox** and every other gamepad your system knows. Both triggers and shoulder buttons are your hands' powers.
  - **Balance Board:** lean to walk, jump to jump, together with whatever is in your hands.
  - They rumble, PlayStation 4 and 5 glow in your gear's color, and with *Aim by tilting* (off by default) tilting one moves your view.
- *Stop using* on that page leaves all controllers alone until you open it again.
### Changed
- Pairing on Windows clears half-finished and outdated pairings by itself and tries again.
- With a Nunchuk or Joy-Con in both hands, one stick walks and the other looks around.

## [0.20.0]
### Added
- **Wii Remotes**, for motion controls without a headset. Connect them in the game (O, then *Connect Wii Remotes*): press the red SYNC button in the battery compartment, and the mod gives the remote its PIN, which Windows' own settings can't. Next time any button on it is enough.
  - One remote is your main hand; a second one is the other hand, and each points, punches and fires by itself. A Nunchuk's stick walks, and with only one remote its Z and C are your other hand's powers.
  - Motion Plus (built into newer remotes, or the add-on) is read with its own calibration and learns its zero whenever the remote lies still. A sensor bar is used if there is one. Without either, up, down and tilt work, but not left and right.
  - Powers want their real move: hold the button and punch, throw, slam, raise or pull. Strength bracers, the axe and the hammer feel your swings, and magic is drawn in the air.
  - Menus and the ability wheel are pointed at. The remotes rumble, and their page shows live how they're read.
  - Windows and Linux.
- **RGB keyboard link** (O, *Link my keyboard*): the keyboard glows in your gear's color, F1 to F12 are your health, the number row is the hero meter, power keys go dark while they recharge, and powers and hits send waves over it. Works through OpenRGB's SDK Server (most brands) or Razer Synapse.

## [0.19.0]
### Added
- **Bone Armor** (Suit slot): bones dig themselves out of the ground around you, drag themselves over and climb up your legs, hand over hand. The dead take you for one of them as long as you leave them alone. Its powers:
  - **Grave Grip:** bony hands reach out of the ground and hold everyone there. Whoever you point at gets dragged down into the earth. In VR you point, hold the button and swing your hand down.
  - **Raise the Dead:** three skeletons climb out of the ground and fight for you for 40 seconds. In VR you swing your hand up.
  - **Spare Bones:** tear a piece off your armor and throw it, very hard. You're less protected until it has crawled back up you, and weak for a moment. Four pieces can be gone at once. In VR you really throw.
  - **Ossuary:** many more bones pile onto you. You're slow, but very hard to hurt, and you hit harder.
- **Prism Halo** (head), for photokinesis:
  - **Hang a Light:** a light floats where you point, for five minutes; ten at once.
  - **Will-o'-Wisps:** three lights go round you and light up everything wherever you are.
  - **Dazzle:** a flash blinds everyone in front of you.
  - **Bend Light:** you're invisible, and so are friends and pets close to you.
  - **Reveal:** everyone around you glows through walls, and nobody stays invisible.
- Both have their own upgrade trees.

## [0.18.0]
### Added
- **Gjallarhorn**, the horn of the rainbow bridge (belt):
  - **Bifröst:** a rainbow comes down and takes you where you point. Point at the sky to go home to your bed, from any world, and from there again to go back. Your pets come along, and so do players who crouch next to you. In VR you point, hold the button and swing your arm up.
  - **Rainbow Road:** a road of light grows under your feet, up, down or straight on. You're faster on it, and the red in it burns monsters. Crouch to get off.
  - **Sound the Horn:** enemies far around glow, weaken and stagger; you and your friends get stronger and faster. In VR you hold the button and put your hand to your mouth.
- **Raven Mantle:** Huginn and Muninn ride on your shoulders. One flies out and shows you everyone around the place you point at; both together go for somebody's eyes.
- **Draupnir**, the gold ring: throws nine rings at once, or closes one round somebody and holds them. Every ninth night it drips eight gold ingots.
- All three have their own upgrade trees.
### Changed
- **Mjölnir only comes to a free wrist.** Holding your hand out in VR does nothing if there's a gadget on that wrist. The Y key uses your other wrist if that's free.
- The bands of light of upgraded gear stay on your arm when you throw an axe, hammer or shield.
- Long descriptions in the ability wheel wrap.

Server and players both need this version.

## [0.17.0]
### Added
- **An upgrade tree for every gadget and suit.** Open it with Upgrades at the Hero's Bench; it works on what you wear and what you carry.
  - It starts with **Mk II**, then there's a branch for each of its powers (force, reach, area, recharge, speed, duration), one for its **signature** and one for how it **fits**. Every branch ends in a choice: one or the other.
  - Signatures suit the gadget: burning, freezing, chain lightning, poison, life leech, stagger, shockwaves, marks, pulling, weakening or knockback on whoever its powers hit, or high jumps, recovery, quick hands, soft landings, gills or fireproofing for you.
  - Fit gives armor and a heart, and then more armor or a lighter frame.
  - With two branches finished it can become a **Mk III**.
  - Reset takes everything out again and gives half of the cost back.
- **Seventeen gadgets have a new, sleeker model as a Mk II** and do something new: webs and hooks reach 70% further, the drill digs three by three, the shield bounces twice as often, the missile rack fires twelve, and so on. The others get bands of light.
- **Thunder Armor** in the ability wheel calls Mjölnir's armor or sends it away.
- A setting for whether Mjölnir brings its armor by itself (Settings > Mjölnir brings its armor). Off: you keep what you wear.
### Changed
- Mjölnir works together with any suit you have on.

Server and players both need this version.

## [0.16.0]
### Added
- **Mjölnir**, from the old stories: a square block of iron on a handle that came out too short. There is only one in the world. It can fall in a thunderstorm, and it's too heavy for anyone who isn't tagged worthy (`/tag Name add worthy`).
  - The worthy can lift it or call it from anywhere, even if it has never been found: hold an empty hand out straight in VR, or press Y.
  - Lightning strikes and puts **Thunder Armor** on you: mail, iron and wolf fur over your own skin, with your face free. What you wore in its place comes back when the hammer goes.
  - Click to swing, hold and let go to throw. In VR you swing it yourself, or hold the trigger and throw with your arm. It doesn't miss, and giants feel it most.
  - **Thunder:** lightning where you point. **Hallow:** heals and cleanses everyone good around you, burns the undead, makes animals fall in love, and turns four bones on the ground into a goat. **Tuck Away:** shrinks it to fit under your shirt.
- **Megingjörð**, the belt (Might, Ground Pound): Mjölnir hits half as hard again. **Járngreipr**, the iron glove (Power Punch, Thunderclap): it flies faster.
- Server setting `wildHammer`: whether thunderstorms can bring it.
### Changed
- **A thrown Skysplitter or Mjölnir flies until it hits a wall or the ground, however far away that is, and never comes back by itself.** Call it and it comes, also from places that aren't loaded.

Server and players both need this version.

## [0.15.0]
### Added
- **Seven star cores.** Each gives two powers once it's set into a device:
  - **Tether Core:** Tether Step: Pull yourself to where you point. Orbit: Everyone around you, and every arrow, circles you and then flies off the way you look.
  - **Echo Core:** Echo Strike: For ten seconds, every hit happens again a second later. Echo Field: A dome in which time crawls for your enemies.
  - **Mirage Core:** Trade Places: You and whoever you point at swap places. Harmless: Turns a monster into something harmless for fifteen seconds.
  - **Forge Core:** Forge Beam: Hold: a beam through everyone in line. It gets hotter. Shatter: The ground breaks open where you point.
  - **Dream Core:** Lullaby: Puts everyone in front of you to sleep. Waking up hurts. Nightmare: Everyone in front of you runs for it.
  - **Bloom Core:** Full Bloom: Heals you and your friends and makes plants grow. Wither: Hold: takes their life and gives it to you.
  - **Nova Core:** Little Sun: Hold to make it grow, let go to throw it. Halo: For six seconds nothing hurts you and nobody can come near.
- **Star Caller:** use it under a night sky and a star comes down with a core you don't have yet, and two guards.
- **Four devices for them:** the **Orrery Bracer** (three cores round your arm), the **Astral Staff** (two; core powers hit 40% harder), the **Star Diadem** (two; they recharge 35% faster) and the **Orbit Mantle** (all seven, in a wheel behind you).
  - Use a core to set it into what you wear, or right-click a device with it in your inventory. In VR, push it onto the device on your other arm or your head. Right-click a device with nothing, or sneak and use it, to take one out.
- **Convergence:** with all seven cores on you, hold until they're lit and let go. Every enemy far around is struck. It takes half your health. In VR you hold your hand up high for it.
- **The Skysplitter**, a storm axe. Click to swing, hold and let go to throw; it sticks where it lands and comes back when you press again. Call Lightning and Storm Ride are its other powers. One core fits in it and changes what happens when it hits. In VR you swing and throw it yourself, and raise your open hand to call it back.
- **Real moves in VR.** Almost a hundred powers now want a move instead of only a button: hold the button and punch, throw, slam, swing up, pull or sweep. Hold on and do it again for another. The wheel says which move a power takes, and sparks show where it will go. You can turn this off in the settings (Real moves for powers).
### Fixed
- Meteors could start in a part of the world that wasn't running and never land.

Server and players both need this version.

## [0.14.0]
### Added
- **Six more mechanical suits**, each with its own way of getting onto you, moving parts and two powers of its own:
  - **Arsenal Suit:** A supply crate drops from the sky and bolts it onto you. Two guns over your shoulders, very strong armor and 5 more hearts. Bigger than you. Powers: Miniguns, Missile Barrage, Chest Beam.
  - **Skyhawk Suit:** It makes a pass over you and its pieces drop into place. Wings that open in flight, two turbines, and quick on its feet. Powers: Airstrike, Sonic Dash, Chest Beam.
  - **Leviathan Suit:** A whirlpool rises around you and leaves you standing in it. A diving suit with a propeller: breathes and swims under water. Heavy armor, tide gauntlets. Powers: Harpoon, Depth Charge, Chest Beam.
  - **Excavator Suit:** It drills up out of the ground around you. Drills for hands, heavy armor and 5 more hearts. Bigger than you. Powers: Tunnel Bore, Rock Breaker, Chest Beam.
  - **Railgun Suit:** Its pieces are pulled onto you by magnets. Coils that spin around your arms, gravity gloves and jets. Powers: Railgun, Magnet Storm, Chest Beam.
  - **Clockwork Suit:** Gears wind themselves up around you, tick by tick. Brass, steam and a big key on your back. Its gauntlets slow time. Powers: Steam Burst, Stop the Clock, Chest Beam.
- **Five more symbiotes:**
  - **Rampage Symbiote:** A living slime that creeps up from your feet. All claws. Hits harder than any other symbiote. Powers: Blade Arms, Spike Burst.
  - **Blight Symbiote:** A living slime that creeps up from your feet. Rotten and poisonous, with venom gauntlets. Powers: Acid Spit, Corrode.
  - **Brute Symbiote:** A living slime that creeps up from your feet. Makes you almost half as big again. Heavy armor, 7 more hearts, strength bracers. Powers: Hammer Arms, Goo Shield.
  - **Hive Symbiote:** A living slime that creeps up from your feet. Webs to swing with, and it makes others fight for you. Powers: Infect, Call the Brood.
  - **Remedy Symbiote:** A living slime that creeps up from your feet. The kind one. Heals you faster than any other. Powers: Cleanse, Purge.
- **A bond with your symbiote.** It grows as you fight together, in five steps. Each one makes you tougher, stronger and faster to heal. It's yours, not the suit's, so it counts for all of them and stays when you die.
- **Wild symbiotes.** At night a monster near you sometimes catches one: stronger, faster, and it leaps. It leaves samples behind. Now and then a meteor comes down with a few of them and a puddle of goo. Meteors break no blocks. You can turn all of this off in the server settings (`wildSymbiotes`).
- **Symbiote Samples.** On a creature: it fights for you for 90 seconds. On yourself: 20 wild seconds, then hunger. At the Hero's Bench: symbiotes. You can also craft them if you'd rather not hunt.
- **Symbiote Goo** slows everyone down, unless you wear a symbiote: then it heals you. Shears pick it up.
- **Symbiotes hate noise.** A ringing bell or a sonic power close by makes them recoil, and their powers stop for three seconds. Fire still hurts them twice as much.
- **Six new gadgets:**
  - **Construct Gauntlet:** Light Bridge: A path of solid light the way you look, up or down too. It fades by itself. Light Hammer: A huge hammer of light falls where you point.
  - **Size Blaster:** Shrink Ray: Makes them tiny and weak for fifteen seconds. Grow Ray: Makes a friend or pet twice as big and stronger, and heals it.
  - **Magnet Gauntlet:** Metal Pull: Pulls in items, and the metal out of your enemies' hands. Scrap Shot: A handful of scrap, thrown very hard. Best up close.
  - **Vine Bracer:** Vine Snare: Vines hold everyone around the spot you point at. Thorn Wall: A wall of thorns in front of you that throws them back.
  - **Sand Gauntlet:** Sand Blast: Hold: a stream of sand that pushes and blinds. Sandstorm: Six seconds of storm around you that carries everyone along.
  - **Psychic Crown:** Mind Blast: Throws back everyone in front of you and makes them forget why they came. Mind Control: The creature you look at fights for you for 45 seconds.
### Changed
- The Symbiote Suit's recipe now takes six symbiote samples.

Server and players both need this version.

## [0.13.1]
### Fixed
- **With ChaosSuper installed (Fabric), swinging gave you nearly endless speed.** Both mods kept your momentum, and together they added to it every tick. Now ChaosSuper's movement waits while one of your powers moves you, and carries on from the speed you have when you land. This goes for every power that moves you: webs, dashes, flying, gliding and climbing. You don't need a new ChaosSuper.
- Speed you carry after a swing or dash can't grow by itself anymore, whatever other mods do.

Works together with 0.13.0 on servers; only the players' games need this one.

## [0.13.0]
### Added
- **A Fabric version** with everything the NeoForge one has, made from the same code. It needs Fabric API; Vivecraft (1.1.14, or 1.3 and newer) and Mod Menu are optional.
### Fixed
- With Vivecraft 1.3, starting the game straight into a server could throw you back to the title screen.

NeoForge players can't join Fabric servers or the other way round. Worlds don't carry worn gear over from one to the other: take it off first.

## [0.12.0]
### Added
- **Eight special suits**, called like the mechanical ones, each with its own way of getting onto you, its own strengths and two powers of its own:
  - **Symbiote Suit:** A living slime that creeps up from your feet. Webs to swing and climb with. It heals you slowly, but fire hurts it twice as much. Powers: Tendrils, Devour.
  - **Titan Suit:** Huge pieces fall from the sky and you grow into them. A machine more than twice your size, all pistons, pipes and a spinning turbine: 10 more hearts, very strong armor, repulsors and jets. Needs four blocks of headroom. Powers: Piston Fists, Titan Slam, Chest Beam.
  - **Phantom Suit:** It was there all along: it flickers into sight. Vanishing, throwing stars and quick feet. Powers: Phase Strike, EMP Pulse.
  - **Magma Suit:** Lava rises up your legs and sets hard. Can't burn, sets fire to whoever hits you, with flame gauntlets and jets. Powers: Eruption, Heat Wave.
  - **Storm Suit:** Lightning strikes and burns it onto you. Very fast, lightning can't hurt it, with shock gauntlets and a storm cape. Powers: Sky Strike, Bolt Ride.
  - **Crystal Suit:** Grows over you in crystals. Attackers take part of the damage themselves. Barriers and comet flight. Powers: Crystal Spikes, Crystal Prison.
  - **Weaver Suit:** Spun over you from your hands inwards. Four mechanical legs on your back, webs and danger sense. Powers: Leg Flurry, Web Trap.
  - **Ronin Suit:** Its plates circle you and fall into place. Hits hard. Light blades and rocket jumps. Powers: Blade Storm, Counter.
- Eight new built-in skins to go with them, for any suit.
### Fixed
- The Sentry suit could get stuck in the air on its way to you.

The server and all players need this version.

## [0.11.0]
### Added
- **Mechanical suits**, worn in the Suit slot. Press U (or pick Suit Up on the wheel) to call yours, and again to send it off. There are four:
  - **Sentry:** the whole suit flies in, lands in front of you and opens its back; walk into it. If there's no ground under you, it catches you.
  - **Briefcase:** a case you hold to your chest that unfolds into the suit.
  - **Scatter:** twelve pieces fly to you and lock on one by one.
  - **Nanotech:** grows out of your chest, pixel by pixel.
- They're strong armor with repulsors, boot jets and the visor display built in, plus a **Chest Beam** and a **Faceplate** that opens. Gear you wear or merge in takes the place of the built-in kind.
- Name, skin and merge them on the Suits page like a Super Suit: any 64x64 skin becomes the plating. Four new built-in skins, with lights that glow in the dark. The bench colors their plates, joints and lights.

The server and all players need this version.

## [0.10.0]
### Added
- **Holograms:** a radar, a 3D map of the land around you, a target scanner, a visor display and waypoints. In VR the radar and map float over your watch and line up with the real world around you; on a flat screen they sit at the sides of your view. "Hologram size" is in the settings.
- **Holo Watch** (wrist): Waypoint, Radar, Holo Map.
- **Tactical Visor** (head): Visor Display, Target Scan.
- **Drone Pack** (back): Drone, Drone Strike.
- **Hoverboard** (back): Hoverboard, Kickflip.
- **Gravity Belt:** Low Gravity, Gravity Crush.
- **Medic Belt:** Healing Field, Adrenaline.
- **Holo Projector** (belt): Hologram Decoy, Flashbang.
- **Drill Gauntlet:** Drill, Ore Scan.
- **Sonic Cannon:** Sonic Wave, Bass Drop.
- **Arrow Launcher:** Blast Arrow, Arrow Rain.
- **Energy Whip:** Whip Crack, Whip Grab.
- **Venom Gauntlet:** Venom Spit, Toxic Cloud.
### Fixed
- Transmute: creatures that turn back beside a wall no longer get stuck in it.

The server and all players need this version.

## [0.9.0]
### Added
- **20 new spells:** Ice Lance, Meteor, Arcane Missiles, Chain Spark, Fangs, Black Hole, Tornado, Tide, Ice Wall, Sunburst, Drain, Transmute, Growth, Swap, Skybound, Haste, Stone Skin, Gather, Phoenix and Echo.
- **Merging:** put two or three spells into one. If one of them flies, the others go off where it lands.
- **Your own sigils:** draw any pattern in the tome, name it, and cast with it. It tells you if it's too much like another one. Up to 16.
- The pattern of a spell lights up in the air when you cast it, and everyone sees it.
- The tome has two bookmarks and scrolls.

The server and all players need this version.

## [0.8.0]
### Added
- **Hero meter:** fighting fills it. When it's full, press **H**, hold both hands over your head in VR, or pick it on the wheel: for 15 seconds you hit half again as hard and everything recharges twice as fast.
- **Comic hits:** POW! BAM! KAPOW! where your hits land.
- **Speed trails** behind fast heroes, and a sonic boom when they get really fast.
- **Camera shake** with big hits, on a flat screen only. All three can be turned off in the settings.
- **Laser Visor:** Laser Eyes, Optic Blast.
- **Spirit Gauntlet:** Spirit Wave (hold to charge a huge beam), Spirit Flurry.
- **Elastic Gauntlet:** Long Punch, Slingshot.
- **Beast Claws:** Claw Slash, Pounce.
- **Ninja Bracer:** Throwing Stars, Shadow Clones.
- **Light Ring:** Light Fist, Light Dome.
- **Grapple Launcher:** Grapple, Sticky Bomb.

The server and all players need this version.

## [0.7.0]
### Added
- **Two powers per hand.** In VR the trigger fires the first and the grip the second. On a flat screen it's the mouse or V / B, and the same with Alt held. A held power goes on by itself after you use the other one in between.
- **Every gadget has at least two powers.** New: Shield Charge, Force Push, Cloak Sweep, Grab and Toss, Ember Feathers, Shadow Bind, Ground Pound, Supernova, Quick Dodge, Static Gaze, Fire Breath, Bubble Trap, Dread, Battle Cry, Healing Light, Discharge and Geyser.
- The wheel picks for either button: squeeze the finger you want a power on, or hold Alt. Both show beside the hotbar.

With a web shooter on, the grip still holds webs and walls. Turn "Grip grabs" off to have it fire the second power too.
### Fixed
- Missiles no longer blow up on a low ceiling.

The server and all players need this version.

## [0.6.0]
### Added
- **Frost Gauntlet:** Ice Beam, Frost Burst, and Frost Path, which lays ice under your feet wherever you go.
- **Photon Bracer:** a blade of light to swing in VR (it slashes by itself without), and a beam that goes through everyone.
- **Rift Bracer:** opens two connected holes in space. You, creatures and shots go through and keep their speed.
- **Chrono Gauntlet:** stop someone in time, or go back to where you were 5 seconds ago.
- **Jet Pack:** jet flight and an afterburner.
- **Missile Rack:** a swarm of homing missiles and a turret that shoots by itself.
- **Helper Arms:** four mechanical arms that fight, catch shots and climb walls.
- **Storm Cape:** ride the wind up, or call a thunderstorm.

### Changed
- **Engulf** is instant: in one frame they're gone and only a black shadow with soft edges is left, in the shape they stood in. It lies over steps and edges too. Release Shadows brings them back just as suddenly.

The server and all players need this version.

## [0.5.0]
### Added
- **Six gear sets**, one to go with each built-in suit skin: Voltage, Ember, Riptide, Dusk, Bulwark and Stardust. Each has something for the head, the back or belt, and a wrist: 18 new gadgets with 24 new powers.
- **Umbral Gauntlet:** sweep your hand over people to turn them into shadows on the ground, let them go again, or go all black yourself.
- Wearing all three pieces of a set gives its **bonus**. Pieces merged into a Super Suit count.
- The Hero's Bench has pages: single gadgets first, then one set per row. Hovering shows what a gadget can do.
- Powers with a longer wait show it on their icon beside the hotbar.
- **Settings page:** press O, or use the Settings button on the gear screen, which is now the last icon on the wheel.
- **Lean while swinging** (VR) and **flips** (enough speed takes you upside down), both off by default.
- **Holding on in VR:** the grip holds your web, the other hand's web or a wall, so you can climb both.
- Web shooters stick to walls without VR too: keep jumping against one to climb it, sneak to hang on.
### Fixed
- VR: the wheel opened above your head when you grabbed your chest or wrist, so it looked like nothing happened.
- VR: spells were drawn high up in the air instead of at your hand.
### Changed
- VR: with a web shooter on, only the trigger shoots webs. The old way is in the settings.
- The spots to grab for the wheel are a bit bigger.
- A hand only starts with a power from its own wrist, or spells. Powers from your head, back or belt are picked on the wheel, so wearing just a cape no longer takes over your clicks.
- Everything worn on the back protects from falls, not only the Levitation Cloak.

## [0.4.0]
### Added
- **Super Suits:** made at the Hero's Bench, worn in the new Suit slot. On the bench's new Suits page you merge a whole set of gear into one (and can take pieces out again), give it a hero name and pick its skin, with a preview.
- While you're suited up, all its gear counts as worn, you look like the suit, and chat, name tags and death messages show your hero name. The player list keeps your real name, and so does hovering over the name in chat.
- **Suit up or down** from the wheel or with U. Your own gear stays on underneath and fills any slot the suit leaves empty.
- **Suit skins:** six built-in ones, your own 64x64 PNG files (drop them on the window or put them in config/herovr/skins), or any player's skin by name. Everyone on the server sees them. Servers can turn file uploads off in herovr-server.toml.
### Changed
- The shared part of the mod talks a little differently, so server and players both need this version.

## [0.3.0]
### Added
- **VR:** grab your chest to open the ability wheel. It stays open without holding: point at an icon (or reach for it) and squeeze. Squeezing an empty spot closes it. The quick hold on your other wrist still works.
- **Flat screen:** every ability has its own animation, in first person (you now see both arms) and on the player model for others: flicking and hauling webs, charging and recoil, slinging the shield, punches, claps, casting, floating, reading the tome and more.
- **Flat screen:** drawing a spell keeps your view still. The mouse draws on the screen instead. A quick tap on the wheel key keeps the wheel open.
- Hero landings: drop from high up with a power catching you and you hit the ground with a shockwave.
- Advancements that lead through the mod, and a tip with the controls when you first suit up. Hold Shift on a gadget to see what its powers do.
### Changed
- The Ricochet Shield is properly round, and so are the lights and gems on the other gear.
- The shield comes back to the arm it belongs on.
- The wind follows your speed smoothly. Webs leave a splat where they stick. The wheels open and highlight smoothly, and spell trails follow your hand without steps.

## [0.2.0]
### Added
- **Hero's Bench** (iron, redstone and a crafting table): makes all the gear, and recolors it. Every gadget has three parts to color, and webs, beams and magic use the glow color.
- **Magic:** wear a Spell Tome (new Tome slot), pick Cast Spells, then hold the button and draw a pattern in the air. Nine spells: Fire Bolt, Lightning, Ward, Gust, Lift, Quake, Mend, Blink and Slow Time.
- **Read the tome** with J or from the wheel. Each page draws its pattern for you.
- **Strength Bracer:** in VR, really punch, slam the ground, or clap for a thunderclap.
- **Gravity Glove:** grab creatures and items from afar, move them with your hand and flick to throw.
- **Blocking:** raise your shield arm towards an attack in VR, or hold the throw button on a flat screen.
### Changed
- The Ricochet Shield is worn on an arm, so you can see when you have it. It's gone from your arm while it's flying. One on your back from before goes to your inventory.
- Gear is made at the Hero's Bench, no longer at a crafting table.
- On a flat screen, right-clicking doors, chests and benches opens them even with powers on.

## [0.1.1]
### Changed
- In VR, webs no longer spring you towards them. They stick and hold you, and you pull your arm back to launch: a harder pull goes further, and pulling with both arms adds up. Web Zip works the same way. (Config: "Pull your arm to launch" and "Arm pull distance".)
### Added
- Repulsor blasts launch you. Aim down, behind you or to the side and you're thrown the other way, more the longer you charge. Aiming ahead at an enemy only gives a small kick, and you land safely. (Config: "Repulsor launch power".)

## [0.1.0]
The first build.
### Added
- **Gear slots:** head, back, belt, left wrist and right wrist. Use an item to put it on, or open the gear screen (G).
- **Ability wheel:** hold R on a flat screen. In VR, touch your other wrist and squeeze, then move your hand to an icon.
- **Web Shooter** (one per wrist): swing, zip, web shot and web yank. The swinging comes from ChaosSuper's Swing Line, with much more momentum, a bigger fling, and it turns you with the swing.
- **Repulsor Gauntlet:** a charged blast, and flight (in VR you go where your palms push).
- **Ricochet Shield:** throw it; it bounces between walls and enemies and comes back.
- **Levitation Cloak:** hover flight, and no fall damage while you wear it.
- **Danger Sense Mask:** warns you which way trouble is coming from, plus Hero Vision.
- **Size Belt:** shrink to bug size or grow into a giant.
- **Vivecraft support** (1.1.14, and 1.3 or newer)**:** each hand's own trigger or grip fires that wrist, real aiming, rumble, yanking on webs, and a shield you grab off your back.
