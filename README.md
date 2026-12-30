# HeroVR

Superhero gadgets for Minecraft 1.21.1 on NeoForge or Fabric, made for VR with [Vivecraft](https://modrinth.com/mod/vivecraft)
(1.1.14, or 1.3 and newer). Vivecraft is optional: everything also works on a flat screen. On a server, the mod goes on both the
server and the players' games.

## Controls

| | VR (standing) | Flat screen |
|---|---|---|
| Put gear on | use the item | use the item, or **G** for the gear screen |
| A hand's first power | that hand's **trigger**, hand empty | **left / right mouse** with an empty main hand, or **V / B** any time |
| Its second power | that hand's **grip** (with a web shooter it holds on instead) | the same with **Alt** held |
| Ability wheel | **grab your chest** (squeeze once), then point at an icon and squeeze the finger you want it on. Quick way: hold a squeeze on your other wrist, move to an icon, let go | hold **R** and let go = both hands; tap **R** and click = that hand. With **Alt**: its second power |
| Hero Surge (meter full) | hold **both hands over your head** for a moment, or on the wheel | **H**, or on the wheel |
| Read the spell tome | on the wheel | **J**, or on the wheel |
| Hold on (web shooter) | **grip**: your web, the other hand's web, or a wall | walls: keep jumping against one to climb, sneak to hang on |
| Settings | on the gear screen (last icon on the wheel) | **O**, or on the gear screen |
| Suit up / down | on the wheel | **U**, or on the wheel |
| Powers on/off | on the wheel | **N**, or on the wheel |
| Normal click | turn powers off, or hold something | sneak + click |

- **Swinging:** hold to swing, let go at the front of the arc to fling, sneak to reel in. A quick tap zips on a flat screen.
- **Swinging in VR:** a web only sticks and holds you. Pull your arm back to launch yourself along it; a harder pull goes further. Web Zip works the same way, but takes you all the way there. Both the pull distance and going back to automatic webs are in the config.
- **Grip in VR:** with a web shooter on, the trigger shoots and the grip holds. Grip while a web is out and you can let go of the trigger. Grab the other hand's web to pull yourself up it, hand over hand. Grip a wall to climb it, and pull hard as you let go to jump off.
- **Lean and flips** are off by default; turn them on in the settings. Leaning tilts your whole view with a swing in VR. With flips on, enough speed takes you over the top, upside down, and letting go halfway finishes the somersault.
- **Hero meter:** hits fill the bar beside the hotbar. A surge lasts 15 seconds: more damage, recharging twice as fast, and it heals you a bit to start with.
- **Mechanical suits:** put one in the Suit slot and press U (or pick Suit Up on the wheel) to call it. Sentry: walk into its open back. Briefcase, Scatter and Nanotech come to you. U while it's on its way sends it back. Skins from the Suits page become its plating.
- **Special suits:** Symbiote, Titan, Phantom, Magma, Storm, Crystal, Weaver and Ronin work the same way, and each has two powers nobody else has. The Titan makes you more than twice as big, so call it where there's room.
- **Star cores:** call one down with a Star Caller at night and set it into an Orrery Bracer, Astral Staff, Star Diadem, Orbit Mantle or the Skysplitter. All seven together give you Convergence.
- **Skysplitter:** an axe you swing, throw, call back and fly with.
- **Controllers:** Wii Remotes and Joy-Cons as your two hands, or any gamepad, without a headset. See [below](#controllers).
- **Leaper set and Cloud Pack:** bouncing fire, sliding discs, a cap you throw and jump on, triple jumps, wall kicks, stomps, a giant and a rainbow rush, clouds to stand on, and boxes to bump for coins.
- **RGB keyboard:** glows with your gear, health and powers, through OpenRGB or Razer Synapse.
- **Bone Armor:** bones climb onto you out of the ground; drag enemies into the earth, raise skeletons, throw pieces of yourself.
- **Prism Halo:** hang lights, take them along, blind people, bend light around you, see everyone.
- **Gjallarhorn, Raven Mantle and Draupnir:** travel by rainbow, build a road of it in the air, send out two ravens, throw nine rings.
- **Upgrades:** every gadget has its own upgrade tree at the Hero's Bench, from Mk II to Mk III. To add to it, see `gear/Trees.java`: one line per gadget and one word per power.
- **Mjölnir:** one in the world, for players tagged worthy (`/tag Name add worthy`). Hold your hand out straight (or press Y) to call it; lightning brings armor with it. Its belt and glove make it stronger and faster.
- **Real moves in VR:** many powers want a punch, throw, slam, swing up, pull or sweep with the button held. Turn it off in the settings if you'd rather only press.
- **More machines:** Arsenal, Skyhawk, Leviathan, Excavator, Railgun and Clockwork. The bigger ones make you bigger too.
- **Symbiotes:** Rampage, Blight, Brute, Hive and Remedy besides the first one. They're made from samples, which wild ones leave behind at night and meteors bring. The longer you fight together, the stronger your bond. Keep them away from bells, sonic powers and fire.
- **Holograms:** the Holo Watch has a radar, a 3D map and waypoints (point at a spot to mark it, at a mark to take it away). The Tactical Visor has a display and a target scanner. In VR look at your watch; on a flat screen they're at the sides of your view.
- **Hoverboard:** walking keys push, jump hops, sneak brakes. It goes over water and up single blocks.
- **Drill:** digs only where you may dig, and the blocks drop as with a diamond pickaxe.
- **Umbral Gauntlet:** hold Engulf and sweep your hand over people. In an instant they're nothing but a shadow on the ground, for 45 seconds (players 5), can't act or be hurt, and come back unharmed, or earlier with Release Shadows. Anything with 100 health or more only gets hurt.
- **Rift Bracer:** the first press opens one end, the second the other, the third moves the first end, and so on. They stay for 5 minutes.
- **Photon Blade:** in VR it points where your hand points and hurts what it touches. Without VR, hold it and it slashes in front of you.
- **Frost Path** and Ice Beam only put ice in air and water, only where you may build, and it melts after a few seconds.
- **Repulsor launch:** a blast aimed down, behind you or to the side throws you the other way. Charge it for more, or fire both at once.
- **Shield:** it's on your arm while you have it. Hold, throw, let go. In VR, raise that arm towards an attack to block; on a flat screen, hold the throw button.
- **Magic:** wear a Spell Tome and pick Cast Spells for a hand. Hold the button, draw the pattern, let go. Your hand buzzes and the trail turns white once it looks like a spell. On a flat screen, hold the button and draw with the mouse; your view stays still.
- **Sigils:** in the tome, open **My sigils** or press **Merge / own sigil** on a spell. Pick one to three spells, draw a pattern in one stroke (in VR: point and hold the trigger), save. From then on you cast it like any other spell. It recharges as long as its slowest spell plus half of the others.
- **Strength Bracer in VR:** no buttons. Punch, slam the ground with your fist, or clap.
- **Gravity Glove:** hold to grab, reach out or pull in to change the distance, flick and let go to throw.
- Doors, chests and creatures you reach into still work in VR with powers on.
- Swinging turns you with the curve. If that's uncomfortable in VR, set "Turn with swings (VR)" to 0 in Mods > HeroVR > Config.

## Controllers

Open *Connect controllers* in the settings (**O**). It shows live how each one is read. This is for playing without a headset.

| | How it connects | What it is |
|---|---|---|
| Wii Remote, Wii Remote Plus (the Wii U's), with or without Nunchuk | *Pair a Wii one*, then its red SYNC button | one hand each, pointing and real moves |
| Joy-Cons | your computer's Bluetooth settings | one hand each, pointing and real moves |
| Wii U Pro Controller; Classic Controller on a Wii Remote | *Pair a Wii one*, then SYNC | both hands |
| Balance Board | *Pair a Wii one*, then SYNC | lean to walk, jump to jump; together with any other |
| Switch Pro, SNES and N64 for Switch; PlayStation 4 and 5 | cable or Bluetooth settings | both hands; the PlayStation light has your gear's color |
| GameCube adapter (switch at *Wii U*), PlayStation 3 | cable; on Windows both need a driver that shows them as HID | both hands |
| Xbox and anything else your system sees as a gamepad | cable or Bluetooth settings | both hands, no rumble |

The Wii U GamePad, the one with the screen, can't work: it speaks its own kind of Wi-Fi that computers don't.

For both hands: **R2 / R1** are your right hand's two powers (or hit and use), **L2 / L1** your left hand's. Lowest button jump, right sneak, left inventory, top wheel. D-pad: left and right hotbar, up gear, down suit. Select powers on/off, Start menu, left stick in sprint, right stick in Hero Surge.

On Linux your user needs access to them. Put this in `/etc/udev/rules.d/70-herovr.rules` and plug them in again:
```
KERNEL=="hidraw*", KERNELS=="*:057E:*", TAG+="uaccess"
KERNEL=="hidraw*", KERNELS=="*:054C:*", TAG+="uaccess"
```

## The Hero's Bench

Make it on a crafting table: iron, redstone, iron / iron, crafting table, iron / iron, nothing, iron. It makes all the gear from
what's in your inventory, and recolors the three parts of anything you put in its slot.

## Gear sets

Three pieces each: head, back or belt, and wrist. All three together give the bonus.

| Set | Head | Back or belt | Wrist | Bonus |
|---|---|---|---|---|
| Voltage | Volt Goggles: Overclock, Static Gaze | Dynamo Belt: Super Speed, Discharge | Shock Gauntlet: Chain Lightning, Volt Dash | running into someone at super speed shocks them |
| Ember | Ember Mask: Flame Aura, Fire Breath, fireproof | Blaze Wings: Blaze Glide, Ember Feathers | Flame Gauntlet: Flame Stream, Flame Nova | fire hits half again as hard |
| Riptide | Tide Mask: Sonar, Bubble Trap, breathe under water | Current Belt: Torrent, Geyser | Tide Gauntlet: Water Jet, Tidal Wave | heal while wet, water hits harder |
| Dusk | Dusk Hood: Vanish, Dread | Shadow Cape: Shadow Step, Shadow Bind | Moon Launcher: Moon Disc, Smoke Bomb | double damage from behind or while vanished |
| Bulwark | Bulwark Helm: Fortify, Battle Cry | Jump Pack: Rocket Leap, Ground Pound | Barrier Gauntlet: Barrier, Fissure | less damage, barriers send shots back |
| Stardust | Star Circlet: Starfall, Healing Light | Comet Mantle: Comet Flight, Supernova | Nebula Glove: Star Shot, Gravity Well | everything recharges faster |

Head, back and belt powers are picked on the wheel, for either button of a hand. A new set is a line in `gear/GearSet.java`, its gear in `ModContent` with
`.in(GearSet.MY_SET)`, and its name and bonus in the language file.

## Super Suits

Make a Super Suit at the bench, then open the bench's **Suits** page and put it in. Merge gear into it piece by piece or all
at once with "Merge what I'm wearing", name it, and choose a skin: a built-in one, one of your own files, or a player's by
name. Wear it like any gear. **U** or the wheel suits you up and down.

Your own skins are 64x64 PNG files in `config/herovr/skins`. The server keeps the ones in use in `(world)/herovr_skins`.
Suits' looks and names are in `suit/` and `client/suit/`; a new built-in skin is a picture in `textures/suit/`, its name in
`SuitSkins.BUILT_IN` and a line in the language file.

## Adding a gadget

1. **Ability:** make a class that extends `Ability` and register it in `ability/Abilities.java`. Override `start`, `hold`, `release` or `toggled`. If it moves the player, give it a client half in `client/ClientAbilities.java`.
2. **Item:** one line in `gear/ModContent.java`: `new GearItem(props, GearSlot.Type.WRIST, new GearColors(main, trim, glow), Abilities.MY_ABILITY, Abilities.MY_SECOND)`. The first two are what a wrist's two buttons do by themselves.
3. **Looks:** `textures/ability/<ability>.png` (wheel icon), `models/item/<item>.json` (inventory) and `models/worn/<item>.json` (on the body), plus names in `lang/en_us.json`. Parts with tint 1, 2 and 3 get the item's colors; `tools/gen_assets.py` shows how.
4. **Recipe:** a file in `data/herovr/recipe/bench/`, type `herovr:hero_bench`.
5. **Animation** (for flat screens): an entry in `client/anim/Anims.java`. Without one it gets a plain raise and push.

A new **spell** is one line in `magic/Spells.java` (its pattern, cooldown, effect and what kind it is, for merging) plus its name, description and two name parts. The tome draws its page by itself.

The slots, wheel, saving, syncing, HUD and VR buttons pick it up by themselves. A new slot is one line at the end of
`gear/GearSlot.java`, plus a place on the gear screen in `GearMenu`.

## VR code

While Vivecraft draws a frame, it moves the player up to the eye it's drawing for. So anything placed in the world while drawing
uses `VRClient.feet`, not the player's position. Leaning and flipping (`client/swing/Tumble`) turn everything Vivecraft tracks,
through one small mixin per version (`mixin/vive`).

The mod only ever asks `vr/VR.java` and `client/VRClient.java` about VR. Behind them are two bridges: one for Vivecraft 1.3+
and its API (`ModernBridge`, `ModernClientBridge`), and one for 1.1.14, which has no API (`src/legacy`). Test both after
changing either: **Actions > client-check > Run workflow** plays the mod flat, on the new and on the old Vivecraft.

## Building

`./gradlew build` puts the NeoForge jar in `build/libs`, `./gradlew -p fabric build` the Fabric one in `fabric/build/libs`. Every push also builds it on GitHub: open the run under **Actions** and
download it from **Artifacts**. `./gradlew runClient -PwithVivecraft=1.21.1-1.1.14-b2-neoforge` starts a test game with Vivecraft in it.
`tools/gen_assets.py` draws the textures and models.

### Fabric

`src` is written for NeoForge. The Fabric build (`fabric/`) compiles the same files with every `net.neoforged.` turned into
`dev.herovr.neo.`: small stand-ins for the parts of NeoForge the mod uses. `dev.herovr.fabric` (events and mixins) makes them
work. So new gadgets need nothing extra. If the shared code starts to use another part of NeoForge, the Fabric build stops at it
by name: add it to the stand-ins, or to the word list in `fabric/build.gradle`. Listeners have to name their event:
`bus.addListener(SomeEvent.class, e -> ...)`. The tests run on both, and on the packed Fabric jar.

### Together with ChaosSuper

`dev.herovr.fabric.ChaosSuper` keeps the two from adding up. In every client tick ours runs last, and while one of our powers
moves you, what ChaosSuper did to your speed is undone. **client-check** with mode `chaos` (loader `fabric`) swings with both
installed and writes down the speed of every tick; `chaos-off` does the same without the override.
