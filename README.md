# Nanotech Body

A Minecraft Java Edition mod for **Fabric** on **Minecraft 26.4** (and 26.4.1), 26.3, 1.21.11, 1.21.1 and 1.20.1, for **NeoForge** on 26.3 and 1.21.1, and for **Forge** on 1.20.1. Your body becomes a cloud of tiny cubes, one for every pixel of your skin, and they reshape into whatever you need: wings, jets, a ball, a wall, a bridge, armor, a copy of a mob or a block, and more. And with **Seed Nanites**, the blocks and water around you can be nanite too: lift them, carry them, throw them, walk through your own walls and across your own ponds. It's inspired by the "nanotech body" edits on TikTok.

- **Download:** [Nanotech Body on CurseForge](https://www.curseforge.com/minecraft/mc-mods/nanotech-body), or [the latest release here on GitHub](https://github.com/ahadad2025/nanotech-body/releases/latest). Pick the file for your Minecraft version and loader (Fabric for 26.4, 26.3, 1.21.11, 1.21.1 or 1.20.1, NeoForge for 26.3 or 1.21.1, or Forge for 1.20.1) and put it in your `mods` folder.
- **Needs:** for Minecraft 26.4, Fabric Loader 0.20.1 or newer and Fabric API 0.169.2 or newer; for 26.3, Fabric Loader 0.19.3 or newer and Fabric API 0.166.2 or newer; for 1.21.11, Fabric Loader 0.17.3 or newer and Fabric API 0.139.4 or newer; for 1.21.1, Fabric Loader 0.19.3 or newer and Fabric API 0.116.0 or newer; for 1.20.1, Fabric Loader 0.15.11 or newer and Fabric API 0.92.0 or newer; on NeoForge, NeoForge 26.3.0.119 or newer for 26.3, or 21.1.268 or newer for 1.21.1 (no Fabric API); on Forge for 1.20.1, Forge 47.1.3 or newer (no Fabric API either). The game brings its own Java (25, 21 for 1.21.11 and 1.21.1, 17 for 1.20.1)
- **On 1.21.11** it's the same mod with everything in it, except what that version of the game doesn't have: sulfur cubes, cushions and poplar wood, for example
- **On 1.21.1** it is too, and that version has no spears (and Lunge), copper tools and armor, creakings, happy ghasts, copper golems and nautiluses either
- **On 1.20.1** it is too, and that version has no maces, copper bulbs, armadillos, bogged and breezes either
- **Install it on:** the computer you play on, and on the server too if you play on one (the powers are worked out by the world: on a server without the mod you get the cube look but no powers)
- **Optional:** Mod Menu on Fabric (its Configure button opens the powers screen; on NeoForge, the Config button in the Mods list does)
- **Languages:** English, Spanish, Portuguese, German, French, Russian and Simplified Chinese (it follows the game's language setting)

## Getting started
1. Get a **Nanites** item: in survival, craft one (below); in creative it's in the Tools tab, and you're given one the first time you join a world. Right-click with it to absorb it: your body turns into cubes.
2. **One press for each power** (from 1.16.0): **jump in the air** opens the glider, **jump twice quickly** lights the thrusters, and the main powers have their own keys: **B** ball, **Y** scout swarm, **M** copy what you're looking at (a block, a mob or a player), **V** scan, **N** suit, **Z** (hold) shield wall, **H** decoy, **J** giant. Press the same key again to go back. Change any of them in Controls, under Nanotech Body.
   **Hold Left Alt** for the **power wheel**: everything you can do right now, a page at a time (Move, Body, Fight, World, what's inside you, and your suit's enchantments), in a ring around your crosshair. Point at one and let go; scroll (or press Tab) for the next page. Pointing at one shows what it does, and its key. A quick tap of Left Alt uses the last one you picked again. Clicking a switch, an upgrade or something inside you leaves it open for the next one.
3. **Press I** for the **powers screen**, in four tabs like the game's own Create World screen (from 1.19.0): **Powers** (every power with an on/off switch and a line on how to use it, in the power wheel's groups), **Nanites** (taking them out, keeping what's inside them, what they pick up, leave and eat, your upgrades and markers), **Controls** (Classic or Simple, the gesture switches, the wheel's switches, every power's key) and **Look** (**Your look**, how everyone sees you, your suit's colors, and the look settings). Ctrl + Tab goes to the next tab. (Also in the pause menu, top-left, and in Mod Menu.)
4. `/nano help` lists the main powers in chat (`/nano help all` for every one).
5. **On a trackpad?** Pick **Simple** controls at the top of the powers screen's Controls tab (see Simple controls below).
6. **The first time your nanites go in** (from 1.11.0), a short checklist in the top-left corner walks you through the five things to try first (a scan, thrusters, a glide, a superhero landing and the power wheel), and the **Nanotech Body advancements tab** (press L) maps out the rest: every step from your first copper to every gadget, and challenges to show off with.
7. Cheat sheets to keep open (updated for 1.33.1): [controls](media/reference/controls.png), [energy costs](media/reference/energy.png), [commands](media/reference/commands.png) and [every recipe](media/reference/all-recipes.png).

**Crafting nanites:** iron block, diamond, iron block / gold nugget, redstone, gold nugget / iron nugget, redstone repeater, iron nugget. **Taking them out again:** "Take nanites out" on the power wheel, the button on the powers screen, or `/nano expel`. You get back the same Nanites item that went in (its name too), carrying your suit's enchantments and any kinetic charge. With them out it's plain Minecraft (none of the mod's keys or gestures do anything), and putting them back in gives nothing for free: your energy is as you left it, and nanites taken out while chilled keep thawing, just far more slowly out of you (fastest in your hand), then carry on at the usual speed once they're back in.

## The powers
| Power | How | What it does |
|---|---|---|
| Glider | Jump in the air | Wings of cubes: glide where you look (dive by looking down; sprint twice for a steady glide). It opens on your first press of jump in the air, wherever there's room under you to glide. With an elytra inside you, it flies like an elytra: jump twice to open it, the way you open a worn one, and sprint to boost (see What's inside you). From 1.16.1 a worn elytra boosts on sprint too, and in creative, switching off flying up in the air with an elytra opens it |
| Soft landing | By itself | Your cubes soak up a fall of more than 3 blocks: you dip and keep going, unhurt |
| Boat | By itself, at the top of water | A boat with oars. Press jump to get out and swim as yourself (a quick tap of jump gets you back in), or crouch to dive. A friend can right-click you to ride in the back while you steer |
| Bare-hand tools | Dig or hit with an empty hand | Your arm becomes the right tool, or a blade, and works in the air and in most forms. Your other hand snatches what you dig straight into your inventory |
| Wall climber | Jump at a tall wall holding forward, or at a ceiling while you look up at it | Climb up, down and along walls, and (from 1.34.0) along ceilings, any way you like: hold one key and you go round every corner, up the wall, along under the ceiling, round a beam and out onto the roof. Crouch lets go, jump leaps off |
| Squeeze | Crouch-walk into a low gap | A small cube that fits through one-block gaps |
| Ball | Press B | A fast rolling ball you can steer; hold jump and every bounce goes higher (over 20 blocks) |
| Block disguise | Press M at a block | Become a copy of that block (tap crouch to lock to the grid); M again changes you back |
| Copy a player | Press M at a player | Take on their skin (and name, if you like); M looking away gives you yours back |
| Copy a mob | Press M at a mob | Become a copy of it; mobs of that kind leave you alone. M at another mob becomes that one; M looking away changes you back |
| Scout swarm | Press Y | A flying cloud of cubes that fits through tiny gaps; sprint to boost; Y again pulls you back together; from 1.27.0, jump while you touch Lattice to ride along it at 30 blocks a second (crouch to drop out) |
| Thrusters | Jump twice quickly (three times in creative; with an elytra worn or inside you, two jumps open the elytra, and a third lights them, from 1.33.7 from flat ground, too; from 1.30.0, while the rain holds you, two jumps light them even with an elytra inside) | Fly where you look; sprint boosts, sprint twice cruises (you fly on by yourself, steering by looking), let go to hover |
| Grapple arm | Look where you want to go and hold right-click with an empty hand; double-click a mob to pull it to you | From 1.34.0, **you travel where you look.** The strand finds itself a hold, a wall beside you, a cliff, a treetop, and you swing straight on through the valley or down the street, whichever side it's on. Keep the forward key down and one swing follows the next; look up to go higher, down to go lower and faster; let go of the button and you fly on with your speed. Without the forward key you hang there and swing to and fro. With a wall right in front of you it takes you up that; looking steeply up at something, or with jump held in the air, it pulls you straight to what you look at (up to 160 blocks, or whatever the world's operator sets). Hold jump to pull yourself all the way in, crouch to let yourself down; a flying mob carries you along. Four small corners show the next hold, four points mean it pulls you there. With nothing to hold on to, the arm comes back in and leaves you where you are. It works underwater too. A double-click: the mob is pulled to you and let go of, or, with the second click held, it stays in your grip as you turn and walk. That locks on to a hostile mob near your aim and squeezes it the whole time (a little damage); an iron golem or a warden is too heavy, and bosses and other players' pets can't be pulled |
| Shield wall | Hold Z | A 3 by 2 wall that stops arrows, mobs and players. You stand inside it: hits on it cost energy instead of health, and walking forward pushes it on. From 1.33.8 a blast can't knock it over |
| Bridge | Crouch at an edge and keep pushing forward | A bridge out the way you look, up to 28 blocks: across a gap or water, or a ramp up or down. You ride it as the crest of a wave, and it rolls up behind you (jump to hop off). It stays up while a friend is still on it (from 1.33.3) |
| Scan | Press V | Ores and creatures nearby light up through walls (only you see it), lava glows orange, underground the caves get sketched, and home shows on your screen (see Caves and getting around below) |
| Suit | Press N | Armor in your empty armor slots, a mask with air and night vision, and a heads-up display (up in the air, its sky view; from 1.21.0 a zoom: hold K; from 1.22.0 arrows to creatures after you; from 1.23.0 a clock: see below). Hold an enchanted book and press N to soak it into your nanites (see Suit enchantments below). Pick its colors on the powers screen (from 1.23.0, any of 216 colors besides the dyes), and its style and mask on the Your look page |
| Say it big | `/nano say GG` (Say it again is on the power wheel) | Your body spells it out in giant letters, like a drone show, and your view floats out in front so you can read them (`/nano emote heart` for a picture) |
| Chameleon | Crouch and hold still | You take on the colors behind you and nearly vanish |
| Superhero landing | Hold crouch as you land a big fall | Land on one knee with a shockwave that throws mobs back |
| Kinetic charge | Take hits, then crouch and punch (or pick it on the power wheel) | Hits you soak up come back out as a blast |
| Decoy | Press H | A running copy of you that monsters chase instead |
| Giant and tiny | Press J (crouch + J for tiny) | A see-through giant two and a half times as tall, or a mini you |
| Flow over rough ground | By itself | Walk up a block without jumping, and pour up a ledge two blocks high by walking straight at it (from 1.33.0; running or jumping at it does too): forests and mountains go like plains |
| Keep your speed | By itself | From 1.33.3. Off a swing into the wings, the thrusters or the scout swarm, out of a dive, off the boosters into the wings: your speed comes along. Down on your feet, you run it out |
| Slip through | Walk into bars, a fence, leaves or any gap | Your cubes stream through to the other side: bars, fences, leaves, doors with holes, and any gap a block leaves (a slab or a stair you can see past, the sliver round a chest, a cauldron's legs) |
| Swarm shot | Punch a far mob with an empty hand (from 1.33.3, crouching too) | A ball of your nanites flies up to 192 blocks (from 1.33.0; it was 32), locks on, stings it for a second as a tiny swarm (2 hearts in all) and flies back to you, bringing anything lying there. No cooldown: up to 5 out at once. From 1.33.0 a punch sends it at end crystals too, between the bars of their cages, and it shoots down shulker bullets and turns fireballs round. Past 32 blocks only what's right under your crosshair counts |
| Step back | ` (the key above Tab) or the power wheel, once you've beaten the Echo | From 1.33.0. Back to where you were four seconds ago: the place, and the fall you were in, not your health. 30 energy, then 8 seconds of rest (see The Lost Signal) |
| Arrows pass through | By itself | An arrow opens a hole in your cubes, flies on through and out the other side, and the hole closes behind it (suit on or off; not as a ball or a disguise). Tridents, Tracker Arrows and Nanite Arrows still hit |
| Seed Nanites | Use the item on a block or on water | Lift, carry, set down, pour and throw what you put them in, or grow a crop (see below) |
| Take things in | Hold crouch and press N with a tool, a weapon, a shield, a shulker box, an elytra or a lightning rod in your hand (or pick Take it in on the power wheel) | It goes into your nanites, and your empty hand uses it (see What's inside you below) |
| Riptide: rain and water | Riptide in your nanites: Left Control + Space in the rain, U to gather water | The rain holds you like water (swim, rise, dive, or sink slowly), swim much faster underwater, and gather rain or the sea into water you shape, stand on and throw (see Riptide below) |
| Building platform | On the power wheel (or give it a key) | From 1.33.3 everyone on it comes along: friends, pets, animals and villagers. Your legs spread into a 3 by 3 pad under your feet that stays put in the air: build from it. Hold jump to raise it and crouch to lower it, a block a second; tap a direction twice to slide it a block. Its edges hold you, friends can stand on it, and jumping twice takes it in with a soft landing |
| Drops come to you | By itself | Anything lying within 3 blocks that you can see and have room for comes to you along a thread of cubes (not something a player just threw, and not what you've told them to leave alone) |
| Long reach | By itself | You reach blocks 2 farther than usual (6.5 instead of 4.5) to dig, build and use them; past your usual reach the block is outlined in cyan and a strand of cubes flicks out to it. Not for hitting |
| Take a whole vein | Crouch and dig an ore or a tree's log with your bare hand | The rest of the vein (up to 16 blocks) or the rest of the tree (up to 32 logs) comes out after it, each dug as if you dug it |
| Listen for villages | On the power wheel (or give it a key) | Stand still a moment: an echo comes back from the nearest villages (up to 3 within 256 blocks), and they show on your screen where they are |
| Markers | On the power wheel (or give it a key) | Leave a named marker in a block up to 32 blocks away; your markers show where they are, through walls, while a scan's lights last and while the power wheel is open (up to 8) |
| Eat junk | By itself, once switched on (it starts off) | You keep one stack of each kind of junk; what you pick up past that is eaten instead (cobblestone, dirt, gravel and such; you choose what's eaten in What your nanites pick up) |
| Nanite cocoon | By itself, when you die with nanites in you | Everything you carried waits for you in a glowing cocoon where you died, that only you (or your team) can open (see Hard times below) |
| Lava shell | By itself, when you fall into lava | Your cubes harden into a glowing shell for up to 2 seconds: no burning, and it pushes you back out onto the bank (see Hard times below) |
| Draw lightning | A lightning rod inside you, out in a thunderstorm | Lightning that would strike within 48 blocks of you strikes you instead: it doesn't hurt you, and it overcharges you (see Growing stronger below) |

**One press for each power** (from 1.16.0): every power starts from its own key, the jump key, or one pick on the power wheel. The two-key moves from before (double-tap crouch to copy, crouch + jump for the swarm, sprint + crouch for the ball) start switched off: switch them back on under Gestures on the powers screen. Every other gesture can be switched off there too, and any power can have its own key in Controls. A power's key with that power switched off says so. Powers stack with forms where it makes sense: tools on thrusters or a wall, a decoy from a glide, a giant ball, and so on.

**Form to form** (from 1.9.0): press another form's key, do its move, or pick it on the power wheel, and you switch straight to it, without stopping as yourself in between. Disguised as a block, press M at a cow to become the cow, Y to scatter into a swarm, or jump twice to light your thrusters.
- In the air, you can go straight to the forms that work in the air (thrusters, the glider, the swarm, the ball, the wall climber and the grapple arm); copies, the shield wall and the bridge wait until you land.
- The shield wall and the bridge come in first: from the wall you can go to anything but the bridge, and from the bridge to anything but the wall. Someone standing on your bridge keeps it up under them until they step off. A boat stays a boat until you climb out of the water.
- A form's own controls win: on thrusters, jump and crouch still go up and down, and the ball's double-tap doesn't copy anything.
- The power wheel shows every form you can switch to, and greys out the rest with the reason ("Land first: it needs the ground", "Pull the wall in first"...).

**Your powers leave the village alone** (from 1.19.5): the swarm shot never goes for villagers, wandering traders, golems, allays or anyone's pets, and aimed at an animal with a monster close to where you aim, it goes for the monster (so in a raid, aiming past a villager gets the pillager). The kinetic blast, the landing and the elytra's fireworks don't hurt or throw them, and the mace smash spares them. One that's after you isn't spared. Your own hands and weapons still hit whatever you hit.

**When a power doesn't go, it says why** (from 1.9.0): "Nothing close enough to blast" (the blast keeps its charge), "Not charged enough yet", "Too far to grab: 64 blocks at most", "No room to climb up here", and so on. From 1.33.3, every key and every item of the mod does, in one short line. With an empty hand, a mob a swarm shot would hit gets a thin cyan frame (grey with the distance from 32 to 64 blocks).

## The visor's sky view
From 1.20.0: up in the air in the suit, at least 12 blocks above whatever is under you (flying, gliding, on thrusters, falling), the visor shows you what's below. "SKY VIEW" fades in at the top left.
- **Creatures out in the open** get a mark: red for anything that would hurt you, small green ones for the rest, gold for players, and a cyan ring round a nanite mob's. The nearest few monsters get their name and how far. Creatures bunched together share a mark with a count
- **How far it sees** grows with your height: twice as far as you are high, from 24 blocks up to 96 (where powers cost energy, 64 at most). A faint ring on the land shows where it stops. It only marks what's under the open sky: never into caves, houses or anything with a roof
- **Places:** villages (found by their bells), your markers, Nanite Beacons and the Nanite Bloom get a label with how far away they are, or a pin on the compass when they're off to the side
- **GND** shows your height above the ground under you, under ALT, and the visor's text gets a soft dark edge so it reads against a bright sky
- **Gliding or falling,** a small marker shows exactly where you're heading, and an amber ring on the land where that path meets the ground, with the seconds and blocks left
- **Scanning up there,** the ring of nanites pours down from you and spreads out over the land, lighting up creatures out in the open as far as the sky view sees (underground, the scan is as before)
- Switch it off on the powers screen's Look tab ("Sky view")

## The visor's zoom
From 1.21.0: hold **K** in the suit and your view closes in, 4 times by default. While you hold it, the mouse wheel picks 2, 4 or 8 times, and the mouse turns you slower to match.
- A **reticle** shows in the middle, with the zoom over it
- The **rangefinder** beside it names what's in the middle (a creature, or a block) and tells how far away it is, up to 512 blocks
- First person only, like a spyglass, and free like one. Up in the sky view, the hints offer it ("Hold K: visor zoom")
- K is the key's default: change it under Options > Controls > Key Binds > Nanotech Body ("Visor zoom")

## The visor's threat arrows
From 1.22.0: in the suit, a red arrow on a ring round your crosshair points to each creature within 24 blocks that's after you and that you can't see, with how far it is.
- The ring is a map from above, turned with you: an arrow at the top is in front of you, at the bottom behind you, at the sides to your sides
- Only creatures that really are after you get one (up to 8, the nearest first), not every monster about. One you can see gets none
- Nearer, the arrow is bigger. It flashes when one is within 5 blocks, or a creeper is about to blow
- Switch it off on the powers screen's Look tab ("Threat arrows"), or with `/nano threats off`
- From 1.23.0, an arrow coming up pings softly (higher when the creature is within 8 blocks; at most one ping in 1.2 seconds): switch the ping off on the Look tab ("Threat ping"), or with `/nano threatping off`

## The visor's clock
From 1.23.0: in the suit, the visor shows the time of day under ARM (TIME 14:20: a 24-hour clock that starts the day at 6:00, like the game's), where there is a day (not in the Nether or the End). When you come into a new biome, its name shows under the compass for a few seconds, and so does where you are when the suit comes on.
- Switch it off on the powers screen's Look tab ("Visor clock"), or with `/nano visorclock off`

## Simple controls
From 1.9.0, a **Controls: Classic / Simple** switch at the top of the powers screen's Controls tab. Classic (the default) is your keys and the gesture switches as you set them. Simple is for a trackpad and one hand on the keys:
- The two-key moves stay off whatever their switches say (from 1.16.0 they start off anyway: copying, the swarm and the ball have their own keys, M, Y and B), and a quick tap of the wheel key repeats the last power.
- N takes what's in your hand in without crouching, and with empty hands opens the power wheel on what's inside you. The suit is on the power wheel (an enchanted book still soaks in with N).
- Falls of 8 blocks or more land as superhero landings by themselves.
- Crouch and sprint become taps (the game's own Toggle settings, put back the way you had them when you go back to Classic).
- Jumping twice for thrusters stays, since it's one key.

## What's inside you
From 1.8.0, your nanites can take things in.
- **How:** hold the crouch key and press the suit key (N) with it in your hand. It works by the key itself, so toggle sneak, swimming, thrusters and the ball all work too. An enchanted book is soaked in the usual way.
- **What fits:** one each of pickaxe, axe, shovel, hoe, shears, sword, mace, spear, trident, bow, crossbow, shield, shulker box, elytra and lightning rod. A second of a kind swaps: the one inside comes out into your hand.
- **Armor** you wear counts as taken in while you wear it (take it off in your inventory to take it out). Those slots get a small cyan mark in the corner.
- **What's inside you, on the power wheel** (crouch + N with an empty hand opens it there): everything inside with its wear, and taking one out (from 1.18.0, on one Inside you page, or on Tools, Weapons and Gear pages when there's a lot inside). The **Nanites** page has what the empty hand's right-click does, eating junk and the "Keep items with nanites" switch, and the **Upgrades** page feeds your nanites (see Growing stronger).
- **Wear:** things wear inside as you use them, but never past their last use. Mending Nanites used with your other hand empty mends everything inside and worn at once, and Mending on things inside works with experience.
- **Taking your nanites out:** what's inside comes out into your inventory, or stays on the Nanites item if "Keep items with nanites" is on. Not enough room? A warning screen asks: drop the extras, keep them with your nanites, or don't take them out. A Nanites item carrying things never stacks, shows one wear bar, lists what it carries, spills it all if it's destroyed, and can't go into a shulker box or a bundle.
- **Dying** (from 1.13.0): the tools inside stay inside you and come back with you, each worn by a tenth of its full durability (never past its last use). Ones with Curse of Vanishing are gone, and the shulker box goes into your nanite cocoon (see Hard times below). With keep inventory on, everything stays as it was.

**Using what's inside**
- **Tools and the blade:** the empty hand digs and fights with what's inside (its speed, its damage, its enchantments), and the wear goes on it.
- **Bow, crossbow or shield:** pick one for the empty hand's right-click on the power wheel's Nanites page (the grapple is the usual). The game draws, loads, fires and blocks with it as if it were in your hand, with the nanites' better enchantments on top. Others see it in your hand while you use it.
- **Axe:** when the empty hand hits someone who's blocking, the axe inside takes over that hit, so their shield goes down.
- **Mace:** the superhero landing becomes a real smash. The mace's own damage for the fall at the middle, less toward the edge, over an area that grows with the fall (3 blocks across plus a quarter block for every block fallen, up to 12). It spares pets, villagers, traders, golems (a village's own iron golem too, from 1.19.5), allays and happy ghasts (players only where players can hurt each other). Soft ground gives way into a crater, some of it thrown out in a ring; stone, crops and anything holding items stay. It respects spawn protection, adventure mode and land claim mods, and `/nanoworld craters off` keeps the ground whole. While you fall, your fist turns into the mace head and grows with the fall.
- **Spear:** the empty hand's left-click at a mob or the air is the game's own spear jab (its reach, through everything in a line); a click at a block still digs. The right-click can hold the spear out for a charge. The left-click can go back to the blade on the power wheel's Nanites page.
- **Elytra:** the glider flies like an elytra (and the elytra wears as you fly). Jump twice in the air to open it, the way you open a worn one (from 1.16.0; jump again while gliding for the thrusters). **Sprint** while gliding is a boost, whatever's in your hand, and so is the empty hand's right-click, whatever the right-click is picked for (hold a real bow to shoot as you fly); real rockets in your hand work too: 10 energy for a rocket's push, and a burst behind you that hurts what's near it (never you or your pets; players only where they can hurt each other). The burst is a digital firework: a stream of your cubes bursts into a picture (pick it on the Your look page), then streams back to you. The glider's wings are the elytra in cubes. From 1.16.1 an elytra you wear boosts the same way (sprint, or the empty hand's right-click), on nanite energy.
- **Trident:** pick it for the empty hand's right-click: hold to ready it, let go to throw. It always comes back, as fast as Loyalty III, straight into your nanites (not your inventory), and its wear goes onto the one inside. Right-click again while it's out to call it straight back. Nobody else can pick it up; if it's lost (you change dimensions or leave), the thrown one is simply gone and the real one is still inside. It flies with the nanites' better enchantments on top. With Riptide on, in water or rain, the right-click is the game's own Riptide launch instead.
- **Shulker box:** a pocket you carry. A button in your inventory (and "Open the pocket" next to the box on the power wheel) opens the box inside as the game's own shulker box screen. No box inside a box.
- **Lightning rod** (from 1.14.0): draws a thunderstorm's lightning to you and grounds it through your cubes, overcharging you (see Growing stronger below).

**Enchantments both ways**
- What's inside lends the nanites its enchantments (a bow's Power for the kinetic blast, a pickaxe's Efficiency for every tool the hand makes), and the nanites lend theirs to what's inside and to the armor you wear. Lent ones show in lilac on the power wheel.
- **Slow upgrades:** once a minute of play, something inside or worn may grow one of its enchantments a level, up to the nanites' own level (never past the game's most), and the nanites may grow one of their own toward what's inside. Each thing's chance wanders through hot and cold spells. Things that can still grow sparkle on your body, quicker when their luck runs hot. When one grows, everyone nearby sees it lift out above you with a ring of light and its new level.

**Watching it happen:** taking a thing in, it lifts off your palm as its own pixel picture, spirals up your arm and snaps into you; taking it out, cubes pour down your arm and print it in your hand, handle first. Everyone nearby sees it. What's inside also shows on your body (crossed on your back, on your forearms, at your waist), or however you pick on the Your look page.

## Riptide: rain and water
From 1.9.0. Soak Riptide into your nanites from a book, or take in a trident that has it. It can't be on together with Channeling (switch between them on the power wheel's Blast page). While your nanites are chilled, none of this works. Like every power, the water powers have a switch on the powers screen (or `/nano power water off`), and ops can switch them off for everyone with `/nanoworld water off`.
- **Swim through the rain** (from 1.16.1 the rain holds you like water): with rain falling on you, press **Left Control + Space** (sprint-jumping works too). **W** swims where you look, about 7 blocks a second; **Space** rises and **crouch** dives; with nothing held you sink slowly instead of falling. Land, or leave the rain, to let go. No fall damage while it holds you. Soaking a Riptide book in says all this in chat.
- **Underwater:** you swim much faster (about 10 blocks a second instead of 3.6), and swimming fast at the surface and looking up, you leap out like a dolphin.
- **Gather water:** on the power wheel ("Gather rain" out in the rain, or "Gather the sea" in water or looking at water up to 6 blocks away), or with the "Gather water" key (U). It floats where you look; scrolling (the mouse wheel, or two fingers on a trackpad) brings it nearer or pushes it farther (2 to 8 blocks).
  - **Shapes:** ball, floor, wall or pillar. The wheel's Shape choice goes to the next one, and so does pressing the water key again. Crouch and scroll to stretch or squash it.
  - **Set it** (right-click): solid water you can stand on, in the empty spaces it covers. Rain water can hang in mid-air while it rains, and splashes down when the rain stops; sea water has to rest on something, and lasts about a minute.
  - **Throw it** (left-click): it bursts where it hits, putting out burning creatures, fire and campfires, knocking back what's near, and hurting blazes and endermen. It spares what the mace smash spares.
  - **Let it go:** crouch and left-click; it splashes down and is gone.
  - It's never real water: no source blocks, no floods. It can't be gathered where water boils away (the Nether).
- **Rain wave:** with Riptide on and rain falling on you, the bridge's wave is rolling rain water, and you ride it at 12 blocks a second instead of 9.
- **Rain curtain:** the shield wall, raised in the rain with Riptide on, is a curtain of rain: whatever is up against it is put out (blazes and endermen are hurt a little), and fireballs flying at it fizzle out before they reach it.

## Cold
A snowball, a Stray's arrow or powder snow (and on 26.4, a Frostbite's ice ball or freezing touch) chills your nanites for a moment: 2.5 seconds, less if it happens again right away. While you're chilled, the big reshaping powers stop until you warm up: slipping, arrows passing through, size, the ball, the swarm, the bridge, disguises and copies, the chameleon, the shield wall, thrusters, the grapple, the decoy, the swarm shot and climbing. You keep the suit, the glider, your tools and stepping up blocks, and soft landings take in half a fall. Frost shows on your cubes, and a snowflake with a small bar under the energy bar shows how long is left; trying a stopped power says "Too cold to reshape!" Medical Nanites, a kinetic blast, lava, fire or a fall of 8 blocks warms you up at once, and water cuts it short. Just being somewhere snowy does nothing. Mobs know it: zombies, skeletons, illagers and piglins throw snowballs at you while your nanite body is on, from 2 to 14 blocks away, most of all when you're reshaped. Every nanite one does, and about one in four plain ones (half as often). Snowballs stack to 64, and `/nanoworld chill off` turns cold off for a world. (From 1.30.1, The Unbound's spear shakes your nanites loose for 2.5 seconds, which stops the same powers; it isn't the cold, so it shows as cubes flying apart instead of frost, and it comes whatever the world's chill setting.)

## Nanite mobs and the Nanite Swarm
Many mobs come into the world partly made of nanites: loose cubes with cyan glints, and a name that says so ("Nanite Cow"). From 1.19.5: a third of the animals out in the open, a fifth of everything else (monsters out in the open, mobs in caves, the Nether and the End), a quarter in the deep dark, and seven in ten in the Nanite Bloom (never bosses, wardens, or the Bloom's own creatures, which are nanites already). Each kind has an ability that's what that animal or monster already does, made better by its nanites.

**When one dies** (from 1.19.0), a third of the time (an animal's, one time in five) its nanites leave its body and fly in a little stream of cubes into another mob nearby (the nearest within 8 blocks that could be one: never someone's pet, a boss or the warden), and that one's a nanite mob from then on. With nothing near enough, they scatter.

**Farm animals**
- **Cow and mooshroom:** milk one for **Nanite Milk**, which takes away only bad effects (your good ones stay)
- **Sheep:** its wool is the color of the ground right under its hooves (from 1.18.0: read pixel by pixel as it walks, and mixed the way eyes see color, so it never turns muddy; dye it and it keeps your color; shearing it gives the dye closest to its color), and grows back in about 20 seconds, no grass needed. Hurt, or seeing trouble coming (from 1.19.0: a wolf hunting it, or a player coming at it with a weapon out or a bow in hand), it reacts, and not always the same way: about half the time it bolts, and the other half it **hides**: it holds still with its head down as if grazing, its wool takes on the most common color around it, and mobs more than 4 blocks away lose track of it (you can still spot it if you look). Hit it while it hides and it bolts. With nothing after it, it never hides
- **Pig:** roots up potatoes, carrots, seeds, iron and gold nuggets, flint, bones, and once in a while an emerald, from grass and dirt; it steps up whole blocks (ride one and it climbs them)
- **Chicken:** hurt, it flies up as high as a roof instead of just running; one egg in four is an iron nugget instead
- **Horse, donkey, mule, camel and llama:** jumps higher, and neither it nor its rider takes fall damage
- **Rabbit:** hurt, it dives into the ground and pops up 8 to 12 blocks away
- **Goat:** climbs straight up walls, and its ram throws you twice as far
- **Llama:** its spit coats you in nanites and slows you

**Pets and helpers**
- **Wolf:** pounces at what it's after from up to 8 blocks away; a tame one slowly heals itself
- **Cat and ocelot:** nine lives. Killed, it bursts into cubes and pulls back together (8 times)
- **Parrot:** monsters going for anyone near it light up
- **Bat:** its squeaks light up the monsters around it, through walls
- **Fox:** attacked, it leaves a cube copy of itself running one way while it slips off unseen the other way
- **Bee:** doesn't die after stinging, and grows crops near it while it carries pollen
- **Iron golem:** mends itself between fights, and throws what it hits higher still
- **Snow golem:** its snowballs slow and freeze what they hit
- **Axolotl:** its thanks for your help is Regeneration II
- **Dolphin:** swim near it for Water Breathing and a stronger Dolphin's Grace
- **Turtle:** arrows bounce off its shell, and it sheds a scute now and then
- **Armadillo:** sheds scutes twice as often
- **Frog:** a magma cube it eats gives two froglights
- **Squid:** hit, its ink blinds anyone near and whatever was after it loses track; a **glow squid's** ink makes everything around it glow
- **Polar bear:** water freezes under its paws (and melts back), and its swipe chills you
- **Strider:** whoever rides it can't burn
- **Allay and happy ghast:** fly half again as fast

**Monsters**
- **Zombies** (husks, drowned, zombie villagers and zombified piglins too) sink into the ground when they're badly hurt (or burning in the sun), heal down there, and climb back out near whoever they were after. Hit one while it sinks or climbs out. It only comes up somewhere it could have walked to, so never inside a closed room, and never inside blocks put over its hole. And it **won't stay down**: the first time one is killed, it pulls back together with half its health (not if fire got it)
- **Skeletons, strays and bogged** shoot Nanite Arrows (about every other arrow), and their arrows curve a little toward you
- **Creepers:** sitting still, one fades to a faint shimmer (it shows again as you get close); its blast throws up nanite goo that drifts down and eats what it lands on (only where mobs may break blocks)
- **Spiders** shoot a strand of cubes and reel you in. Hit the spider, or hold a shield up to it, and the strand breaks
- **Slimes and magma cubes** swallow things lying on the ground, and you can see them inside (kill one and you get them all back, on Peaceful too); and its little ones crawl back together into a bigger one if you don't finish them
- **Endermen** throw the block they're carrying at you (without one, a Naniteball), and if you climb out of reach on a pillar, they teleport you down next to them
- **Witches'** potions split into three on the way
- **Phantoms** can't be seen until they come down at you
- **Pillagers'** bolts pin you in place for a moment; **vindicators** are faster; **evokers** call nanite swarms instead of vexes
- **Guardians'** beams pull you in while they charge
- **Blazes'** rods block arrows from in front; **ghasts'** fireballs split into three
- **Piglins** give more for your gold; **brutes** are tougher; **hoglins and zoglins** hit harder
- **Wither skeletons** wear your armor out faster; **shulkers** fire three bullets at a time
- A **nanite drowned's** trident leaves nanites in what it hits
- **Nanite villagers** sell a nanite thing at each level: Seed Nanites, Naniteballs, Nanite Arrows, Tracker Darts, and at master level the Nanites item. **Nanite wandering traders** sell two of the first four
- Nanite mobs with hands throw snowballs at you, to chill you (see Cold above)

**Making them yourself**
- Use **Seed Nanites** on a mob (right-click it) to make it a nanite mob (not bosses or wardens)
- **Nanite spawn eggs** for every mob are in the Spawn Eggs tab, after the plain ones
- Two nanite parents always have a nanite baby (one nanite parent: half the time)

A nanite monster may drop Seed Nanites (more often with Looting); a nanite animal mostly drops iron nuggets, and Seed Nanites now and then. `/nanoworld nanitemobs off`, `on`, or a percent sets how common they are.

The **Nanite Swarm** is a mob of its own: a loose cloud of grey cubes, deep in caves (below y 0) and in the deep dark. It comes at you and picks at you, half a heart every half second. It has 5 hearts. Swing anywhere at the cloud on you and you hit it (an iron sword takes two hits); fire burns it twice as fast; water breaks it apart (a splash water bottle takes off 3 hearts, and water or rain keeps hurting it); arrows mostly go through it (half damage). A swarm with nothing to chase may sink into a plain mob nearby and make it a nanite mob. It drops a Seed Nanite or two. Only a few turn up at a time (no more than one within 48 blocks in the deep dark), and none on Peaceful.

Nanite things turn up in chests too, now and then: Seed Nanites, Naniteballs, Nanite Arrows and more, in mineshafts, dungeons, strongholds, nether fortresses, bastions, ancient cities and end cities.

## Seed Nanites
A second kind of nanites, made to go into things instead of into you. **Crafting:** iron nugget, redstone, iron nugget / redstone, copper ingot, redstone / iron nugget, redstone, iron nugget makes 8. The recipe shows up in the recipe book once you have any copper (raw copper too), or kill a nanite mob.
- **Put them in:** use one on a block (one for each block; blocks side by side are one piece) or on water (one spreads through the whole pond, up to 256 blocks of it). Anyone can put them in. A shimmer of nanite light shows where they are.
- **Move them:** only you can move what you put them in, and only with nanites in you too. With an empty hand, look at it (up to 24 blocks away) and right-click: it lifts out of the world and floats where you look. Then:
  - **right-click** sets it down where you look, keeping its shape (water pours in);
  - **left-click** throws it: blocks knock mobs back and hurt them, water puts out fires;
  - **crouch + left-click** sends it back where it came from;
  - **the mouse wheel** (or two-finger scrolling on a trackpad) moves it nearer or farther. Looking at your water, it picks how much of it to lift.
- **Your own walls open for you:** walk into blocks you put them in and they slide aside to let you through, then close behind you. Crouch and hold still on them to sink through; jump into them overhead to go up. Anyone else's stay solid.
- **Your own water holds you up:** walk and run across it; crouch to sink in. (A big fall still plunges in.)
- **Not in:** chests and other blocks that store things, doors, beds, tall plants, pistons, or anything unbreakable. Break a block they're in and the Seed Nanite drops out with it (not in creative).
- **They stay in when it moves:** sand, gravel and concrete powder keep their nanites when they fall (concrete powder that lands in water turns to concrete with them still in it), and a piston carries them along with the block. One that breaks as it lands drops its Seed Nanite.
- **Taking them out: the Nanite Magnet.** Use it on a block or water with your nanites in it and they stream out into your hand. They don't come back as Seed Nanites: a little of what they were made of drops out instead. One Seed Nanite is an eighth of a craft (half an iron nugget, half a redstone and an eighth of a copper ingot), so a pull usually gives an iron nugget or a redstone (now and then both); the copper core mostly burns up, so a copper nugget turns up only now and then and the whole copper ingot rarely; and once in a long while you get nothing at all. Over many pulls you get back a little less than you put in: nearly all the iron and redstone, hardly any of the copper. **Crafting:** redstone, nothing, redstone / iron ingot, nothing, iron ingot / three iron ingots. It wears down a little with each pull (iron ingots mend it at an anvil), and only works on nanites you put in (anyone's, in creative).
- **Costs in survival:** 1 energy to lift (plus 1 for every 10 blocks of it) and 1 to throw. Carrying is free.
- **On a crop** (from 1.15.0): one on wheat, carrots, potatoes, beetroot, a melon or pumpkin stem, a sweet berry bush or a sapling that's still growing brings it on a stage (a sapling, its next step toward a tree), and the 3 by 3 around it comes along too, a stage each over the next 10 seconds, with a cyan shimmer. A fully grown crop is treated like any other block. It works without nanites in you; bone meal is still the cheap way.

The control hints in the top-left corner show these keys while you're looking at your own nanite blocks or water, or carrying some.

## Suit enchantments
Hold an enchanted book and press N: your nanites soak it up. Every enchantment goes on the part of you that does the job of the thing it was made for:

| Part | Enchantments | What they do there |
|---|---|---|
| **Armor** (while the suit is on) | Protection, Fire Protection, Blast Protection, Projectile Protection, Thorns, Respiration, Aqua Affinity, Swift Sneak, Feather Falling, Depth Strider, Frost Walker, Soul Speed | What they do on armor, on every nanite piece they fit (Respiration on the helmet, Feather Falling on the boots and so on). From 1.31.0 they work on the shield wall too: Projectile Protection and Blast Protection make a shot or a blast cost it 15% less a level, and Thorns hurts what hits it up close (3 times in 10 a level) |
| **Hands** (your empty hand) | Efficiency, Fortune, Silk Touch | Your hand digs faster; ores and crops drop more; blocks drop themselves (stone stays stone, glass comes out whole) |
| | Sharpness, Smite, Bane of Arthropods, Impaling, Fire Aspect, Knockback, Looting, Sweeping Edge | The blade hits harder (Smite against the undead, Bane against bugs, Impaling against sea creatures), sets things on fire, throws them back, makes mobs drop more, and sweeps into the mobs beside the one you hit |
| | Unbreaking, Mending | Where tools have to be earned, the tools and swords your hand copies wear out slower, and experience mends them. From 1.31.0, with Mending, while your energy isn't full, up to half the experience left after mending tops it up (2 energy a point) |
| **Landing** (the superhero landing) | Density, Breach, Wind Burst | Like a mace: it hits harder the farther you fell, goes through armor, and when it hits something, bounces you back up into the air |
| **Blast** (the kinetic blast, the swarm shot and blocks you throw) | Power, Punch, Flame, Channeling, Quick Charge, Multishot, Piercing, Loyalty | The kinetic blast hits harder, throws things farther, sets them on fire, calls lightning down in a thunderstorm (or whenever you're overcharged, all 8 bolts at once), charges up faster, spreads wider, or reaches farther. From 1.31.0 the **swarm shot** takes them too: Power makes each sting half again as hard a level (Power V: 14 in all, not 4), Punch knocks its mob back, Flame sets it on fire, Channeling calls lightning down on it in a thunderstorm (out under the sky), Multishot sends two more swarms at two more monsters near your aim (for one throw's energy), Piercing sends it on to one more monster near the last a level (from 1.32.0 neither ever goes for an animal, or a neutral mob that isn't after you), Quick Charge makes it fly and sting faster, and Loyalty brings it back faster, from farther round, with what it picks up straight into your inventory. And **blocks you throw** (Seed Nanites): Power hits a quarter harder a level (and a quarter more), Punch knocks back farther, Flame sets on fire, and Piercing knocks a raised shield aside (1.5 seconds a level, like an axe) |
| | Riptide | Rain and water: swimming through the rain, faster swimming, and gathering water (see Riptide: rain and water above) |

**What your tools bring** has a switch, too (from 1.33.4): the Hands page also lists what the tools inside your nanites lend your hand, and the Silk Touch and Fortune of a tool you carry, which your hand copies.

**Switching them:** the suit keeps every one you give it, even ones the game won't put on the same item: Sharpness and Smite, Fortune and Silk Touch, Protection and Fire Protection, Multishot and Piercing, Channeling and Riptide. Those can't both be on at once, so the one you had first stays on and the new one waits, switched off. Hold the power wheel key and scroll (or press Tab, or click the pictures along the top) to the **Armor**, **Hands**, **Landing** and **Blast** pages: point at one and let go to switch it on or off (switching one on switches off whatever it clashes with), or click them one after another. On ones glint and have a light in the corner.

It works the anvil's way: a book with the level your suit already has raises it by one, and a higher level replaces a lower. Infinity soaks into the blast (the swarm shot and thrown blocks cost no energy, and a bow inside doesn't use up arrows), and Lunge onto the hands (for a spear inside). A few have nothing to work on, so they stay on the book: Lure and Luck of the Sea (the suit doesn't fish) and the curses. (Loyalty stayed on the book too until 1.31.0; now it goes on the blast, for the swarm shot.) Impaling on the hands also makes the swarm shot's stings hit sea creatures harder (from 1.31.0). The enchantments stay with your nanites, through death too. Real armor you wear keeps its own and gets the suit's armor ones on top, and an elytra or a carved pumpkin doesn't get in the way. Enchanted armor pieces shimmer violet; with Flame, the blast burns orange.

You can also enchant the Nanites item itself, one at a time: at an anvil, at an enchanting table, or on a crafting table with enchanted books (each book comes back with whatever didn't fit). Absorb it and it's all in your suit. Taking your nanites out puts the suit's enchantments back on the item (which ones were off too), and its tooltip lists them by part.

## Nanite gadgets
Things made with Seed Nanites, for anyone (no nanites in you needed). Their recipes show in the recipe book once you have Seed Nanites.
- **Naniteball** (eight snowballs round Seed Nanites make 8): throw it and its nanites eat at what it hits. A creature takes a bite (half a heart) every half second for 2 seconds; a block is slowly eaten away (harder blocks take longer, and nothing an iron pickaxe can't break is eaten). It flies through water, and under water it spreads to the creatures and blocks around it. Fire burns the nanites off a creature, lava at once.
- **Nanite Arrow** (eight arrows round a Naniteball make 8): shoot it from a bow or a crossbow, and its nanites eat at the creature it hits, like a Naniteball's. Nanite skeletons shoot them too.
- **Nanite Foam** (Seed Nanites, a slime ball and gunpowder make 3): throw it and it swells into a lump of hard foam about three blocks across where it lands. It fills empty space, water and lava (it plugs a pool from the top, and it puts out fire), but never a block, a plant or anyone standing there: throw it at a mob and the mob ends up in a shell of foam, not inside it. Stand on it, build off it, dig through it in a moment (it gives nothing back); after about a minute it crumbles away on its own. Dispensers fire it too.
- **Mending Nanites** (Seed Nanites, a diamond, an amethyst shard and a glass bottle): hold the flask in one hand and something worn out in the other (a tool, a weapon, armor, a shield, an elytra) and hold right-click. A stream of nanites crawls over it and knits it back together, 100 points of wear a second. A flask mends 1500 points, about one diamond tool's worth, and is used up as it goes.
- **Medical Nanites** (Seed Nanites, a glistering melon slice and sugar make 2): swallow a capsule any time, hungry or not. It clears every harmful effect (poison, wither, hunger, slowness, weakness, nausea, blindness and the like, but not the good ones), heals 2 hearts at once and 2 more over the next 10 seconds.
- **Glow Nanites** (Seed Nanites and glowstone dust, or a glow ink sac, make 4): a patch of glowing nanites, like an LED panel, for any face of a block: a wall, a floor, a ceiling, underwater too. As bright as light gets (a little brighter than a torch), and its light is a cool white instead of a torch's warm yellow. Right-click a patch with an empty hand to dim it: bright, medium, dim, off, and back. (The cool color shows without a shader pack; shader packs light the world their own way.)
- **Nanite Digger** (six iron ingots, an iron pickaxe, Seed Nanites and redstone): place it facing the way it should dig (it faces the way you look, like an observer). Fill it with Seed Nanites: each one digs a tunnel 3 wide and 3 tall, 3 blocks further, up to 16 (a tunnel 48 long; crouch to put in all you're holding). Right-click it with an empty hand, or give it a redstone signal, and its nanites pour into the blocks ahead in a wave, nearest first: each block turns into nanites, then dissolves into the air and drops what it was made of, as if dug with iron tools (ores give their experience too). Water, lava, bedrock, obsidian and anything harder, and anything that holds things (chests, furnaces, spawners) are left alone. It's yours to use again and again.
- **Trackers:** a creature (or a player) you tag shows through walls with a cyan outline, only on your screen.
  - **Tracker Dart** (Seed Nanites, a feather and an iron nugget make 4): throw it, and whatever it hits shows for 3 minutes. Dispensers fire them too.
  - **Tracker Arrow** (four arrows round Seed Nanites make 4): shoot it from a bow or a crossbow, and whatever it hits shows for 3 minutes.
  - **Nanite Tag** (a lead, a copper ingot and Seed Nanites): put it on a pet, or any creature, and it shows for good (from 1.31.0 it goes on first, like a Name Tag: a tamed dog used to sit down instead, and a cat, a parrot, a horse or a villager took the click too) (and never wanders off for good: it won't despawn). Crouch and right-click it with an empty hand to take your tag back.
- **Nanite Brush** (a brush and Seed Nanites): with a dye in your other hand, hold right-click on wool, carpet, concrete (or its powder), terracotta, glass, glass panes, candles, or wool and concrete stairs and slabs. The nanites repaint a 3 by 3 patch on that face in the dye's color, spreading out from the middle; keep holding and sweep across to paint more. A dye paints a patch, and the brush wears a little each time. From 1.25.0 it brushes a Bloomback too, as a plain brush does.
- **Recall Tonic** (Seed Nanites, an ender pearl and a glass bottle): drink it and stand still for 3 seconds, and the nanites take you apart and put you back together at your bed (or wherever you'd wake up), from anywhere, the Nether too. **No bed** (you never slept in one, or it's broken or blocked)? From 1.19.0 it takes you to **your base** instead: as near its middle as there's room, on the ground (in your house there rather than on its roof), and with more than one base, the biggest in the world you're in (else the Overworld's). No bed and no base: the world's spawn. One use; moving stops it and keeps the tonic.
- **Recall Vial and Hub** (an eye of ender, a recovery compass, two Seed Nanites and a glass bottle): right-click any block with it (your bed, a crafting table, a flower...) and some of your nanites stream out of you into it. That block is your hub, and the item becomes a **Recall Vial**. Right-click with the vial anywhere and you're at your hub at once, from any dimension. For 10 seconds after, right-click again to go back where you were; once you've gone back, the vial needs 30 seconds before it works again. Crouch and right-click a block to move the hub. Your hub glints now and then (only for you).
- **Swarm Compass** (from 1.33.1; a compass, two Seed Nanites and two Shardling Crystals, or from about one Bloom Heart chest in four): the wild nanites behind its glass always pull towards their own. Its needle points to the nearest **Hive**, where The Unbound waits, and in the End to the nearest **Lost Signal**, where the Echo rises. Right-click, and a pinch of nanites flies off that way, up or down too, while it tells you how far it is and how deep ("The Unbound: 312 blocks north-east, and 52 down"). Crouch and right-click, and it looks for another one. Beat the boss, and it goes on to the next by itself. It feels about 6,000 blocks round you, and nothing in the Nether.
- **Cube Cache** (from 1.26.0; a chest, 4 iron and Seed Nanites): a 27-slot store your tamed Tumblers call home. Crouch and right-click it with an empty hand to call your tamed Tumblers within 16 blocks to it. From then on they gather whatever's lying within 24 blocks of it, not of you, and bring it home when they're full or after a minute (a full cache, they wait). Hoppers and comparators work with it; break it and they come back to you.

## Advancements and challenges
From 1.11.0. A **Nanotech Body** tab in the advancements screen (L) shows up once you have copper or Seed Nanites, or meet a nanite mob. Its main line is the way to your nanites (Something in the copper, Seeded, The real thing, Part of you now), with a branch for each gadget (Lights on, Hold back the lava, Home in one sip, Let it dig, Tagged, A trader in the know) and Up and away for the first steps. From 1.14.0, Feeding time (your first upgrade) and Someone else's notes (reading the notes in an abandoned nanite camp) are on it too. From 1.25.0 there are seven for the Nanite Bloom: Into the Bloom, The Heart of It, Jar of Light, Not Moss (bitten by a Lurker), Light Feet (sneaking right past one), Garden Party (brushing a Bloomback) and Green Thumb (breeding two), from 1.26.0 Garden Path (riding a Bloomback at night), from 1.27.0 Caught Lightning and Road of Light (riding the Lattice), from 1.28.0 The Bloom Beneath (finding the Deep Bloom), from 1.29.0 The Hive (finding one), Scattered (beating The Unbound, a challenge frame) and Off the charts (an upgrade at level IV), and from 1.30.0 Pass It On (sharing 100 energy with friends) and Birds of a Feather (flying together for 10 seconds). Everything in it gives a little experience, never items.

**Challenges:** Three-point landing (a superhero landing from 50 blocks or more), Frequent flyer (1,000 blocks on thrusters and the glider without touching the ground), Diamond sense (mine diamond ore within 10 seconds of scanning it), Bridge over troubled water (cross 12 blocks of water on your own bridge), Moo (disguise yourself as a cow), Just a block (a hostile mob passes within 3 blocks while you're a block), Full charge (a kinetic blast at full charge), Hold the line (stop 20 damage with one shield wall), Night watch (defend a village through a night), Struck (get struck by lightning with a lightning rod inside you, from 1.14.0) and All of it (every other one). Three-point landing earns **silver** suit lights, Frequent flyer **gold**, Struck **electric** (flickering blue and white), and All of it a slow **rainbow shimmer**; **copper** lights are there for everyone.

**The Nanotech Handbook** (a book and Seed Nanites): right-click to read about every gadget and power, filled in as you find them (what you haven't found yet is "???" with a hint where to look). Its chapters are tabs along the top (from 1.19.0): Gadgets, Nanites, Powers and Inside you.

## Nanite Base Protection
From 1.10.0. Craft it from a Nether Star in the middle, Seed Nanites on the four sides and Glow Nanites in the corners. It's a set of 4 **nanite rods**: put them down around what you want to keep safe, and when the 4th goes down, a dome of nanites rises over everything between them.
- **Its shape** follows the rods: their outline from above, from 50 blocks below the lowest rod to 100 above the highest, with a rounded roof. A rod inside the others doesn't shape it. The dome stays up while 3 rods stand, and comes down with fewer; put a rod back and it rises again.
- **The rods** glow, can't be pushed or blown up, and only you (or an operator in creative) can break them. A broken one drops as a single rod of its set.
- **Inside a dome that's on:** no hostile mobs spawn (phantoms, patrols and sieges included), the ones outside are pushed back at the walls and roof, and endermen can't teleport in or take blocks. Shots from outside stop at it (yours and those of the players you let in pass), and nothing inside is hurt by a hostile mob or an explosion outside. Explosions, fire, lava, water, pistons, dispensers, hoppers and the wither can't change blocks inside.
- **Other players** can't break, build, open or use anything inside, or hurt the animals, villagers and pets there, unless you let them in.
- **The Base screen:** right-click one of your rods, or pick "Base" on the power wheel. Switch the dome on or off, pick the sky inside (the real sky, always day or sunset: only how it looks) and how lit up it is, and let in the players near you (or take them out again).
- **Touching domes merge** (from 1.16.1): put a dome right next to another of yours and they become one dome over both, with no wall between them. Its sky, light and switch change together from either set's rods.
- **The rules:** a dome is at most 256 blocks across; your domes that touch are one base, at most 512 by 512; your bases are 1,000 blocks apart; and no dome within 50 blocks of someone else's base unless they've let you in. Operators can change these with `/nanoworld base`.

**The Nanite Beacon:** use Seed Nanites on a beacon (with its pyramid). From 1.19.5 it's a block of its own, made in a little show: the nanites pour over the beacon, it comes apart into cubes, and the pieces whirl together and click into a Nanite Beacon, with a turning crystal core and a beam that twists up in two glowing strands (inside a dome, its light splashes on the roof and runs out through the dome in veins).
- **Its screen** (right-click it) works like a beacon's: put an iron, gold, emerald, diamond or netherite ingot in its slot, pick a power and confirm. Each power is paid for once, and it gives all of them at once: Speed and Haste from a 1-level pyramid, Resistance and Jump Boost from 2, Strength from 3, Regeneration on a full one, all at level II on a full pyramid. The picture beside each power shows the pyramid it needs
- **A custom effect:** on a full pyramid, put a potion in its potion slot and an ingot in its slot, and confirm: it sends that potion's effects too (up to level II; good, lasting effects only). A new one replaces the one before, which is gone. It can only be set at the beacon
- **Its signal:** every 4 seconds it sends its powers to the players it's for (only you, you and your friends, or everyone: click to change), like a signal to their nanites: with nanites in them they get them anywhere in the world, in the Nether and the End too, even when it's far off and not loaded (a little signal icon by the energy bar shows it coming in). Without nanites, they only get them near it, 10 blocks further than a beacon reaches
- **Moving it:** break it and it drops as a Nanite Beacon that keeps its powers and custom effect. It needs a pyramid under it and the sky above it, like a beacon
- Each Nanite Beacon within 100 blocks of a dome's rods makes the dome 25 blocks higher

## Defending a village
From 1.10.0. At night, hostile mobs you kill within 48 blocks of a village's bell count as defending it (not ones from spawners). Five in one night (or winning a raid there), and at dawn the bell rings by itself and the village remembers you for three days: its trades are 10% cheaper for you, its villagers turn to look at you, and the villager nearest the bell brings you a gift (bread, emeralds or something they trade; once a week for each village).

## Caves and getting around
From 1.12.0, your nanites help you find your way, underground and over the land.

- **The scan, underground:** besides ores and creatures, lava within 12 blocks glows orange through the ground and water underground shows faint blue. Faint dotted lines trace where the cave floors meet the walls, so you see the shape of the caves around you through the rock; tunnels you've already been through are fainter than new ones
- **Home on your screen:** with every scan, home shows where it is with how far: the hub of a Recall Vial you carry, otherwise your bed (or respawn anchor) when it's in this world, otherwise, with no bed at all, your base when there's one in this world (from 1.19.0: where a Recall Tonic would take you), otherwise the world spawn. In the Nether it's the portal you came in through, and in the End the way out
- **The lava warning:** always on with nanites in you, scan or no scan. Start digging a block with lava right behind it (or beside it) and that edge of your screen flashes orange, with a quiet sizzle and a note. Only the blocks touching the one you're digging, never further
- **Take a whole vein:** crouch and dig an ore with the bare nanite hand. The touching blocks of the same ore light up for a moment and come out one after another, up to 16 (the deepslate kind counts as the same ore). A tree's log brings down the rest of the tree, up to 32 logs; only a real tree, with its own leaves on it, so a log cabin's walls stay standing. Each block is dug as if you dug it yourself, with the same tool, drops, wear and protection rules, and it stops if something's in your hand, the tool wears out, energy runs out, or you walk away
- **Drops come to you:** anything lying within 3 blocks that you can see and have room for comes in along a thread of cubes, over a block or up out of a little pit. Never something a player threw in the last few seconds (yours or a friend's), never through a wall, not while disguised as a block or a mob, and never what you've told them to leave alone (below)
- **Listen for villages:** stand still a moment and an echo comes back from the nearest villages (up to 3 within 256 blocks, twice as far in creative). They show on your screen with a bell and how far, for 20 seconds. Moving spoils it (nothing paid), and afterwards your ears ring for a minute
- **Markers:** look at a block up to 32 blocks away and leave a marker in it, with a name. Your markers show where they are, through walls, with how far, while a scan's lights last and while the power wheel is open, up to 512 blocks away. Up to 8, each holding 2 of your energy while it's out (the end of your energy bar is striped). Up close, a marked block has a faint pattern of cyan dots on it. Use the power on a marked block again to take it back, or take them back from the list on the powers screen. If the block is dug or blown up, its nanites come home and you're told. With **Share markers** on (under your markers on the powers screen), teammates on the same team (`/team`) see yours along with theirs
- **Eat junk** (starts off; switch it on on the powers screen or the power wheel's Nanites page): you keep one stack of each kind of junk, and whatever you pick up past that is eaten instead, with a crunch. Junk is cobblestone, cobbled deepslate, dirt, gravel, andesite, diorite, granite, tuff and netherrack to begin with: change it in What your nanites pick up (paint kinds Eat), which also shows what's been eaten today. Never anything named or enchanted, or anything a player threw
- **What your nanites pick up** (from 1.19.5; on the powers screen's Nanites tab, or "What they pick up" on the power wheel's Nanites page): every item in the game, laid out like the creative inventory, in the game's own tabs and in Valuables, Junk, Mob drops, What you're carrying and Not picked up, with a search. Pick a brush (Pick up, Leave or Eat) and click an item to paint it, drag across several, shift-click for everything between, right-click to flip one, or alt-click (or middle-click) to take its brush; Paint all and Flip all do everything shown. Your nanites never draw in what you leave alone (the Drops come to you power, the swarm shot, a Tumbler of yours). Walking right over it still picks it up, the usual way, unless you switch that off on the same screen. What's painted Eat is eaten past one stack while Eat junk is on. Reset all (click twice) goes back to picking everything up, with the usual junk eaten
- **Long reach** (from 1.19.5): with nanites in you, you reach blocks 2 farther than usual (6.5 instead of 4.5), to dig, build and use them. Past your usual reach, the block you're looking at is outlined in cyan, and a thin strand of cubes flicks out from your hand to it as you dig it or use it. Not for hitting things, and not as a block, a mob, a boat, the ball or the swarm. Its own switch on the powers screen

## Hard times
From 1.13.0, your nanites look after you when things go wrong.

- **The nanite cocoon:** die with nanites in you (in a world that doesn't keep inventories) and everything you'd have dropped, your inventory, your armor and the shulker box inside you, waits for you in a **Nanite Cocoon**: a lump of your cubes, glowing and slowly pulsing, where you died. In lava it forms on the nearest solid ground beside the pool; if you fell out of the world (or died in mid-air), where you last stood; underwater is fine
  - **Only you can open it,** or a teammate on your team (`/team`): right-click it and everything jumps back into your inventory (what doesn't fit lands at your feet). Nothing can break it or move it (lava, fire, explosions, withers, pistons), and it never goes away by itself
  - **Finding it:** a faint beam of light in your suit's light colour rises from it when you're within 64 blocks, a scan shows it with how far from anywhere in that world, and home points to it until you open it
  - **The cost:** while it's out there, part of you is in it: it holds 30 of your energy (the end of your energy bar is striped) until you open it. Up to 2 at a time; a third death with two out drops everything the old way. Your experience drops as usual
  - The tools inside your nanites stay with you (see What's inside you), so you come back able to dig and fight
  - Its own switch on the powers screen (on to begin with), and `/nanoworld cocoon off` turns it off for everyone
- **The lava shell:** step or fall into lava with nanites in you and at least 15 energy, and your cubes harden into a glowing orange shell for up to 2 seconds. Inside it, lava and fire can't hurt you, and it throws you up and back onto the bank you came from (or the nearest one), out of a pit too. Keep walking at the lava, and it holds you off for as long as it's up; stand still on firm ground, and it comes down. Then your nanites smother the flames. The corner of your screen says "Your nanites took the heat"
  - 15 energy a second while it's up; if your energy runs out it cracks, with a sharp sound, and lava hurts as usual. Energy doesn't refill while you're in lava
  - Then it needs 30 seconds before it can come back: it saves you from a slip, not a swim. Not with Fire Resistance (you don't need it), and not in creative
  - Its own switch on the powers screen (on to begin with)

## Growing stronger
From 1.14.0, your nanites grow with what you feed them, and with the sun and the storm.

**Feeding your nanites:** hold the food and crouch + the suit key (N), or pick a track on the power wheel's Upgrades page or the powers screen's Nanites tab (it takes the food from anywhere in your inventory). Each level eats its food all at once, and every track has three levels (and from 1.29.0 a fourth, from a Swarm Heart):

| Track | Food (for levels I, II, III) | What it does (as it is, then at I, II, III) | Level IV (a Swarm Heart) |
|---|---|---|---|
| Capacity | Diamonds: 2, 4, 8 | Your energy pool: 100, then 125, 150, 175 (the bar grows longer to match) | 200 |
| Refill | Gold blocks: 1, 2, 4 | Energy a second, standing: 20, then 24, 28, 32; gliding: 5, then 6, 7, 8 | 36 standing, 9 gliding |
| Scan | Amethyst shards: 8, 16, 32 | Ores light up from 16 blocks, then 20, 24, 28; the rare ones from 8, then 10, 12, 14; creatures from 24, then 28, 32, 36 | ores 32, the rare ones 16, creatures 40 |
| Thrust | Blaze rods: 4, 8, 16 | The thrusters' boost costs 2.5 a second, then 2.2, 1.9, 1.6 | 1.3 a second |
| Toughness | Netherite scrap: 1, 2, 4 | Soft landings and hits on your shield wall cost 0.5 energy a point of damage, then 0.4, 0.3, 0.25 | 0.2 a point |

- Upgrades stay with your nanites when you die, go with the Nanites item when you take them out (its tooltip lists them), and come back when you take it in again
- They count where powers cost energy (survival and adventure, with costs on). In creative, feeding takes nothing
- **Level IV** (from 1.29.0): a **Swarm Heart**, which The Unbound leaves each time it's beaten, takes one track from III to IV. Hold it and crouch + N (with just one track at III; with more, pick the one on the Upgrades page), or pick the track on the Upgrades page with the heart anywhere in your inventory. Food takes a track no further than III. Taking one to IV is the advancement Off the charts
- Holding something your nanites can eat, a hint in the corner says so (for a while, once for each kind). The Handbook lists every track, and the first upgrade is the advancement Feeding time

**The sun:** out under open sky, by day, with no rain, your energy refills 2 a second faster standing and 1 faster gliding.

**Drawing lightning:** take a lightning rod in, like a tool. In a thunderstorm, out under the sky, lightning that would strike within 48 blocks of you strikes you instead. The rod grounds it through your cubes: it doesn't hurt you or set you alight, and no fire starts where you stand (it still lights fires around you, and hits anyone near you).
- **Overcharged:** your energy goes 50 past its most (a crackling white-blue part on the end of the bar) and drains back down over 30 seconds if you don't spend it, your kinetic charge fills up, and sparks run over you
- With **Channeling** on your suit, a kinetic blast while you're overcharged calls down all 8 of its bolts, storm or not
- **Draw lightning** has its own switch on the powers screen, and on the power wheel next to the rod while a rod is inside you (on to begin with). Off, the rod only grounds lightning that happens to hit you
- The challenge **Struck** (getting struck with a rod inside you) earns electric suit lights

## Abandoned nanite camps
From 1.14.0. Somebody found the cubes before you did. About one in every thousand blocks of forest, taiga, plains, meadow or cherry grove (a bit more often from 1.19.5), there's what's left of their camp: a collapsed white tent with a workbench and a chest under it, a lectern out front, a cold campfire, and a cracked copper tank with a few cubes still drifting in the water.
- **The chest:** Seed Nanites, copper, sometimes Glow Nanites, and supplies
- **The Field notes** on the lectern: five short pages from whoever was here first, one of them sketching how the Nanites go together. Reading them (on the lectern or in your hand) is the advancement Someone else's notes
- **One in six is a bunker** (one in ten before 1.19.5) deep in the rock instead: a small deepslate room with the same notes and tank, a better chest, and two nanite zombies who stayed behind

## The Nanite Bloom
From 1.19.5. The nanites that got away from the camps kept building, and in place of some of the plains and forests of cool, temperate and warm lands, they've made a **Nanite Bloom** (the nearest is usually a few hundred blocks away, and nearly always within 1,000): a biome of **Bloom Moss** (tiny cubes with glints of light) under trees of glowing **Lattice** with leaves of little cubes (**Glimleaf**), with **Cube Blooms**, floating clusters of cubes, and dark spires ringed with lattice. At night the whole Bloom lights up. `/locate biome nanotechbody:nanite_bloom` finds the nearest.
- **Glimmers:** little lights that drift over the moss and flock at dusk (cyan, now and then gold, rarely rose). Catch one with a glass bottle for a **Glimmer Jar** of its color, a lantern (hanging or standing); use the jar with an empty hand to let it out again. A broken jar keeps its color too
- **Tumblers:** frames of dark cubes with a glowing core, rolling over their own edges after anything lying about. Tame one with iron nuggets (a third of the time) and it follows you and gathers what's lying near, carrying it turning inside its frame, and leaving alone what your nanites leave alone. Crouch with an empty hand to take what it carries; an empty hand without crouching sits it down or stands it up. Seed Nanites breed them. From 1.26.0 you can give them a home: a **Cube Cache** (see Nanite gadgets)
- **Bloombacks** (from 1.24.0): gentle, blocky grazers with a garden of moss and glowing Cube Blooms on their backs, in small herds. Brush one's back for a **Glow Nanite** (its garden grows back in five minutes, or at once fed a Cube Bloom); Cube Blooms lead and breed them, and now and then one takes root where a Bloomback stands. From 1.26.0 you can ride a grown one: a saddle on it, climb on with an empty hand, and steer with a **Cube Bloom on a Stick** (a fishing rod and a Cube Bloom), as you steer a pig; right-click the stick for a trot. Two can ride. At night its garden lights the way round you, and Lurkers stay asleep as you pass at a walk (a trot wakes them)
- **Shardlings** (hostile): a dark core in a star of violet crystal shards. One circles you about 8 blocks off, then stops, swings its shards round into a bundle with a thin red line aimed at you for a second, and fires all five at once. Then it hangs bare for 3 seconds while they grow back, taking double damage: that's the time to hit it. From 1.26.0, killed by a player, they now and then drop a **Shardling Crystal** (two of them go into a Swarm Compass, see Nanite gadgets): four glass round it make 4 **Shard Glass** (violet glass that glows softly, light 6; six make 16 panes), and four arrows round it make 4 **Shard Arrows**, which burst into five shards on whatever they hit (2 damage each; dispensers shoot them too)
- **Sentries** (hostile, but they never attack): floating searchlights of three turning plates, sweeping the ground with a long cone of light. Step into the light and it sounds the alarm: you glow for 10 seconds and every Shardling within 32 blocks comes for you. It can't see you invisible, blending in, disguised or as a swarm, and a decoy draws its light. From 1.25.0, killed by a player, they now and then drop a **Sentry Lens**
- **Lurkers** (hostile, from 1.24.0): a Lurker waits as a block of Bloom Moss (it looks just like one; you can stand on it) until someone walks within 4 blocks of it in the dark. Then its lid flips open on a mouth of teeth, it stands up on four legs and comes for you. Sneak past and it won't wake; hit it while it sleeps for half again the damage. By day it stays shut unless hit, and it settles back down as moss after 10 seconds with no one to chase. From 1.25.0 a sleeping one passes for moss to your suit's senses too: the sky view doesn't mark it, the grapple arm's and swarm shot's aim don't lock on to it (aimed right at it, they still find it), the rangefinder calls it Bloom Moss, and it doesn't keep you from your bed. Lurkers killed by a player now and then drop a **Lurker Jaw**
- **At night** the Bloom's own monsters come: Shardlings and Sentries, a few at a time, and Lurkers that settle on the moss round you, about one every hundred blocks (from 1.32.0 the Bloom sees to that itself; before, hardly any of them came). **The Bloom's glow doesn't keep monsters away,** but a block of it you placed yourself does, like a torch, and so does a Glimmer Jar. `/nanoworld bloomlight` changes that (see World rules). Blocks placed before 1.32.0 count as grown there: take them up and place them again
- **The Moss Trap and the Sentry Eye** (from 1.25.0): a Lurker Jaw and a block of Bloom Moss make a **Moss Trap**. It looks like Bloom Moss until something steps on it without sneaking: then it snaps open (2 hearts, and it holds them nearly still for 2 seconds), gives a redstone signal while it's open, and settles back down 3 seconds later. A Sentry Lens over iron, redstone and iron makes a **Sentry Eye**: it watches 8 blocks out the way its lens faces (not through walls) and gives a redstone signal while it sees something. Right-click it to pick what it watches for: monsters, players or any creature
- **Its own sounds** (from 1.25.0): Bloombacks and Lurkers have their own voices, with subtitles in every language, and out in a Bloom you'll now and then hear soft chimes and stirring moss
- **Storms** (from 1.27.0): lightning near the Bloom's Lattice **charges** it, and all the Lattice joined to it, for a minute: it blazes (light 12), crackles, gives a full redstone signal all round, and feeds 10 energy a second to anyone with nanites in them standing beside it. A Sentry struck by lightning becomes a **Storm Sentry**: when it catches you, a small bolt of its own comes down where you stood a second before (sparks on the ground warn you: keep moving). Lightning doesn't hurt a Bloomback: it bursts into **storm bloom**, and brushed then it gives three Glow Nanites. Out in a Bloom while it thunders, the nanites in you crackle and refill a third faster
- **The Bloom Heart:** at the middle of most Blooms, a sunken court of lattice and dark pylons with Glimmer Jars, around the **Bloom Core** on its pedestal, with a chest, the **Bloom notes** on a lectern (short pages on what became of the nanites that got away; from 1.25.0 one on its creatures, from 1.27.0 two more, on storms and on riding the Lattice, and from 1.29.0 two more, on the Hive and on cold), and Sentries and Shardlings on guard. The Bloom Core turns the grass around it into Bloom Moss, with Cube Blooms. `/locate structure nanotechbody:bloom_heart` finds the nearest
- **The blocks:** Bloom Moss (silk touch keeps it; otherwise dirt), Lattice, Glimleaf (shears or silk touch; now and then a **Lattice Seedling**, which grows a lattice tree), Cube Bloom (a flower), Glimmer Jar and Bloom Core, all in the creative tabs with spawn eggs for the six creatures. From 1.24.0 the Bloom's creatures are solid, blocky models like the game's own

## The Deep Bloom
From 1.28.0. Under and around the Nanite Bloom, its caves: floors of Bloom Moss with Cube Blooms on them, ceilings of **Bloomstone** (stone shot through with tiny glowing cubes) hung with glowing **Glimroots**, columns of Lattice, and Nanite Pools in the floor, in a blue-green haze. Lurkers lie in wait on its floors, Nanite Swarms make their home there and Glimmers drift through it, and it holds more redstone and more large copper veins than other caves. On the surface, a lattice tree whose roots of Lattice reach all the way down marks one, as an azalea tree marks lush caves (as a swarm, you can ride those roots down). `/locate biome nanotechbody:deep_bloom` finds the nearest.
- **Nanite Pools:** knee-deep pools of loose, glowing nanites. You wade through them slower; standing in one, the nanites in you refill twice as fast, and the Bloom's creatures and nanite mobs mend in them. Scoop one up with an empty bucket (a **Bucket of Nanites**) and pour it out wherever you like. From 1.33.0 they run when they're poured out: three blocks far, thick and slow like honey, over the nearest edge and down. It's all out of one bucket, so only where you poured it can you scoop it up again
- **Nightbloom,** a music disc (its label: CLDE — Nightbloom): an original, slow and moody track (2:24), made for the Bloom: strings, piano, a slow beat and the Bloom's own chimes (see Music)

## The Burnt Bloom
From 1.33.0, in the Nether: nanites that got too hot. A biome of black **slagcrust** with glowing cracks, burnt spires and floating lumps of slag.
- **Cinders** (hostile) look like one of those lumps until you come within five blocks (two if you sneak). Then they spring open and throw slag that sticks and burns. Something cold (a snowball, water) cracks them: for three seconds they can't throw
- **Hot Slag:** throw it, or burn it in a furnace, as good as coal
- **Kiln Tumblers:** the Tumblers down there have become furnaces. Tame one with iron nuggets, and it smelts what it carries as it goes
- **The Broken Smelter,** its chimneys still smoking, with the **Heat Coil** in its chest. Take the coil into your nanites, and what your bare hand digs comes out smelted, as a furnace would make it: iron from iron ore, stone from cobblestone, glass from sand. Each costs a little energy. With Silk Touch, the coil goes first (from 1.33.4): an ore gives everything it has, smelted, and what the coil can't smelt still drops itself. There's a switch for it on the power wheel

![The Burnt Bloom in the Nether: burnt spires and slag with glowing cracks](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/burnt-bloom.jpg)

![A lump of slag springs open: a Cinder, and it throws](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/cinder.gif)

## The Lost Signal
From 1.33.0, far out on the End's islands: a pale plate over the void where something keeps building a house and losing it again. Step onto it, and an **Echo** rises. A **Swarm Compass** points to the nearest one (from 1.33.1).
- It stands across the middle from you and does what you did **four seconds ago**: your steps, your blows, your shots
- It has 60 hearts, and no blow (nor half a second of them) takes more than a tenth of its life. At two thirds of its life a second Echo comes, two seconds behind you. At one third comes a third, and that one does what you do as you do it. Each stands in its own quarter, and while a new one gathers, nothing hurts them
- It drops a **Stray Memory.** Take it into your nanites, and you can **step back** to where you were four seconds ago

![An Echo rises across the middle of the Lost Signal](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/echo-rises.gif)

![Off the edge of the plate, and four seconds back again](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/step-back.gif)

## Somebody was here before you
From 1.33.0. Whoever left the abandoned camps followed the nanites, and left four **torn pages** behind:
1. **Mended Portals** (Overworld and Nether): ruined portals with lattice where the obsidian is missing. Charge it, by lightning on its rod or with a lever, and the portal works for as long as there's a signal
2. **Burnt Camps** in the Nether
3. **Strongholds:** every second one has nanites in its walls and in its locks. Wires of lattice run through it, its iron doors open when you step on the light before them, there are more eyes in the portal's frame, its spawners make nanite mobs, and a burnt-out Sentry stands in the portal room
4. **The Last Camp,** on the End's islands. Reading its page is the end of the trail, and an advancement

![Lightning charges a Mended Portal, and it opens](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/mended-portal.gif)

![The Last Camp on the End's islands, with the page on its lectern](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/last-camp.jpg)

## Lattice as redstone
From 1.33.0:
- **One line:** up to 256 pieces of Lattice that touch carry a redstone signal and lose nothing on it, up and down too. Dye them, and they only join their own color, so lines can run side by side
- **Parts go inside:** right-click Lattice with a repeater, comparator, redstone torch, observer or copper bulb. Your nanites take it apart and draw it in, and it works from inside
- **Gates without a piston:** Lattice with a signal opens every block with Seed Nanites in it that it touches, and the blocks that touch those: up to 512 blocks, in any shape, for everybody
- **Strands:** two lightning rods on Lattice that point at each other, up to 24 blocks apart, are joined by a strand of nanites that carries the signal. Whoever walks through it cuts it
- **Portals:** with a signal on it, Lattice stands in for missing obsidian in a Nether portal
- **Charge and look:** the kinetic blast let go at Lattice charges its line, up to a minute. A scan at Lattice shows its whole line through walls, with the signal on it
- **Gadgets take part:** the Sentry Eye's signal is stronger the nearer something is (8 blocks), a signal puts a Moss Trap to sleep, calls Tumblers home to their Cube Cache, and starts and stops a Nanite Digger
- **A Sentry of your own:** burnt-out Sentries lie in the Burnt Bloom and in burnt camps, wired strongholds and some chests. Set one on Lattice with a signal, and after a while it wakes and belongs to the first one it sees. Right-click it, walk its round, right-click it again. It tells you who comes into its light and where, and its Lattice gives a signal meanwhile. **Through your Sentry** on the power wheel looks through its lens from anywhere, and goes from one of yours to the next

![A lever on lattice opens a whole gate of blocks](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/lattice-gate.gif)

![Lattice takes a repeater apart and draws it in](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/lattice-takes-in.gif)

![Your own Sentry sees a zombie, and the lamps on its lattice light up](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/own-sentry.gif)

## Music
From 1.32.1. Five original songs, all of them made for this mod.

- **In the Nanite Bloom:** *Daybloom* plays while the sun is up, *Nightbloom* after dark (they open with the same four notes), and *Deep Bloom* in the caves underneath. They come every ten to twenty minutes, as the game's own music does, and follow your Music slider
- **Five music discs:** *Nightbloom* (one Bloom Heart chest in five, or the Hive's vault), *Daybloom* (one Bloom Heart chest in five), *Bloomback* (brush a Bloomback's garden: about one in 24 has it, one in eight in storm bloom), *Deep Bloom* (one of the Hive's chests in five) and *Overcharge* (the Hive's vault). A comparator next to the jukebox reads 9, 8, 10, 11 and 15

## The Hive
From 1.29.0. In about one Deep Bloom in four, the nanites have built their own nest deep in the rock, about 50 blocks down: **halls of cells like a honeycomb**, their seams lit by Lattice, round a **domed arena** with four Nanite Pools at its edge and a Glimmer Jar on a pedestal by each. Nanite Swarms and Sentries keep its halls, and from 1.32.0 new guards keep coming, out of your sight, for as long as the four jars stand: Shardlings, Nanite Swarms, Sentries, and nanite zombies, skeletons and spiders. Two chests wait in the halls, and three tunnels run out through the rock. `/locate structure nanotechbody:hive` finds the nearest. So does a **Swarm Compass**, without a command (from 1.33.1).
- **The Unbound** (a boss): walk into the arena while the four jars stand, and their light pours into the pools and The Unbound rises out of them: a huge cloud of cubes round a glowing core, with 400 health (300 before 1.30.1) and a boss bar
  - it circles the arena, sends streams of cubes at you (a shield stops them) and now and then dives through the middle at you
  - **its spear** (from 1.30.1): every 6 to 9 seconds it pulls its cubes in tight round its core and aims a spear of them at you. A line of light shows where it will strike: thin while it follows you (a second), bright once it locks (half a second), then it strikes. Like the Warden's sonic boom, armor, Protection and a shield don't stop it (Resistance does): 12 damage on Normal. **Step aside once the line locks,** or put a block in its way. If it hits a nanite body, the nanites are **shaken loose** for 2.5 seconds: the same powers stop as when you're chilled (the shield wall comes down, thrusters cut out to the glider, the swarm and the ball end), whatever the world's settings, and only time ends it
  - **it unbinds nanites** (from 1.31.0): shaken loose, the suit's plates scatter too, so there's no suit armor (and none of its armor enchantments) and no healing at all until it passes; a dive into a nanite body shakes it loose for 1.5 seconds first, so it lands with no suit armor to take it (10 damage on Normal, where a dive into armor is 20); and anywhere within 24 blocks of it while it's up, a nanite body heals at a quarter of the speed (food, Regeneration, Saturation). Players without nanites in aren't touched by any of this
  - from 1.30.1 it hits much harder: a dive 20 (it was 8), each cube 3 (it was 2), a piece's bite 6 (it was 3), seeping through to you 8 (it was 4); Hard is half again as much, as always. And the more hurt it is, the sooner each attack comes round again (up to 40% sooner near the end, the spear up to 25%)
  - hurt, it pours itself into one of the pools to mend. **Cold stops nanites:** a snowball or a bucket of powder snow freezes a pool for 30 seconds, and a pool that freezes while it's in it throws it out, stunned and hurt (a snowball thrown at it while it pours freezes the pool under it)
  - like the Nanite Swarm, fire hurts it twice as much, a splash water bottle breaks a big piece off it (12 health), and arrows partly go through it (its armor is 6, from 1.30.1)
  - at half its health it **splits in three**: the pieces circle you, darting in to bite, and every so often try to join up again. Beat each one before it gets back: joined up, it can mend again, and splits again a while later
  - hide behind blocks and it seeps through to you, picking apart the blocks round you as it comes (where mobs can break blocks; not inside a dome that's on)
  - **it calls for help** (from 1.32.0): at three quarters, at half and at a quarter of its health, a mob climbs out of each pool that isn't frozen (two of the pools on Easy, three on Normal, all four on Hard): nanite zombies, skeletons and spiders, Shardlings and Nanite Swarms. So freeze the pools before you hurt it that far, and nothing comes. It and they never hurt each other, and once it's beaten they fall apart with it. After that the Hive is quiet, until four new jars stand on the pedestals
- **The Swarm Heart:** The Unbound leaves one every time it's beaten. Feed it to your nanites to take one upgrade from III to IV (see Growing stronger)
- **The Hive Vault:** in the Hive's biggest cell. It opens once for each player who was there when The Unbound was beaten (no one can break it), and from 1.30.0 it gives, every time:
  - Seed Nanites and Glow Nanites
  - one level's worth of one upgrade's food (diamonds, gold blocks, amethyst shards, blaze rods or netherite scrap)
  - one or two of the mod's own gadgets (Mending Nanites, Recall Tonics, Nanite Foam, Shard Arrows, a Glimmer Jar, a Nanite Digger or a Cube Cache)
  - a treasure: an enchanted book your suit can soak, an enchanted diamond chestplate or pickaxe, golden apples or emeralds
  - and one special reward: the **Hive Armor Trim** (about half the time), one of the music discs Nightbloom and Overcharge, or an enchanted golden apple
- **The Hive Armor Trim** (from 1.30.0): a smithing template, as the game's own trims are, from the Hive Vault (and now and then the Hive's chests). At a smithing table it puts a honeycomb of cells on your armor, with The Unbound's glowing core on the chest, in whatever trim material you use. Copy it with 7 diamonds and a Bloomstone
- **Calling it again:** set four Glimmer Jars on the pedestals by the pools, the way the End's crystals bring back the dragon, and walk into the arena. Each time it's beaten it leaves another Swarm Heart, so five fights take every track to IV
![A snowball freezes the pool The Unbound mends in, and throws it out](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/unbound-frozen-pool.jpg)

![The Hive Armor Trim in gold on diamond armor](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/hive-trim.jpg)

- **Frozen pools** anywhere, not just in the Hive: a frozen pool mends no one and refills no one, and can't be scooped up until it thaws

## Playing with friends (suit to suit)
From 1.30.0.
- **Share energy:** with empty hands, look at a friend who has nanites in them (up to 8 blocks away) and press **crouch + N**. A stream of your cubes, in your light color, flows from your chest into theirs: **10 energy a second out of your bar, 8 into theirs** (a fifth is lost on the way, so passing it back and forth only ever loses some). Press it again to stop. It stops by itself when their bar is full, yours is down to 10, you move more than 8 blocks apart, or you're out of each other's sight for a second and a half. While you give, your own bar doesn't refill; afterwards it refills as usual, from your food. In creative, or a world with costs off, energy is free, so there's nothing to share. Sharing 100 in all earns **Pass It On**.
- **Flying together:** on thrusters or as the swarm, within 6 blocks of a teammate who's flying too (thrusters, the swarm, the glider or an elytra), flying costs **a quarter less**, the way birds save their strength flying in a V. A teammate is someone on your scoreboard team (`/team`), or, if neither of you is on a team, anyone. Ten seconds of it earns **Birds of a Feather**.
- **Team colors:** on Your look's Lights & wings page, switch on **Team colors**, and while you're on a team that has a color, your suit's lights shine in it (the nearest of the suit's lights to the team's color), so friends know each other at a glance. Off a team, your own lights.
- **Shared markers** (from 1.12.0: Share markers, under your markers) now show on your teammates' visors in **your light color**.

![Sharing energy: a stream of cubes from one suit to a friend](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/share-stream.jpg)

## Energy (survival)
In survival (and adventure), the powers run on **nanite energy**: a bar above your hunger, 100 at most (up to 175 with the Capacity upgrade, and 200 at level IV: see Growing stronger). Creative is free, and so is any world where an op has typed `/nanoworld costs off`.

- **It refills fast** by itself once you stop using powers: 20 a second (empty to full in five seconds), starting half a second after you last spent any, while you're standing on something; gliding (the glider or an elytra), 5 a second. The Refill upgrade makes both faster, and out in the sun it's 2 a second faster (1 gliding). It uses a little food, the way sprinting does (a full bar costs about a quarter of a food point). Hungry (6 food or less) it refills at half the speed; starving, not at all.
- **Quick powers take a small lump:** decoy 8, scan 8, listening for villages 30, each block of a whole vein after the first 1, grapple 1 a shot, swarm shot 4, an arrow passing through you 4, bridge 1 for every 4 blocks, tiny 1, lifting nanite blocks 1 (plus 1 for every 10 blocks), throwing them 1, an elytra boost 10, gathering water 2, setting it 0.2 a block, throwing it 2. In the shield wall, a hit on the wall costs half an energy point for each point of damage, less with the Toughness upgrade (out of energy, it caves in).
- **Powers you stay in take a little to start and a trickle every second,** and nothing refills while one is running: thrusters 1 then 1 a second (2.5 on the boosters, less with the Thrust upgrade; 1.75 cruising), scout swarm 1 then 1 every 2 seconds (1.5 a second boosting), shield wall 1 then 1 every 4 seconds, mob copy 2 then 1 every 20 seconds, giant 4 then 1 every 5 seconds, swimming through the rain half a point a second, the building platform 1 then 0.3 a second, the lava shell 15 a second (it needs at least 15 to come up).
- **Markers and cocoons hold energy:** each marker you have out holds 2 of the 100 while it's out, and each nanite cocoon 30 until you open it (the end of the bar is striped); take it back (or open it) and it's yours again.
- **Soft landings cost energy:** a soft landing, a ball's bounce and a superhero landing take 1 energy for each heart of fall damage they save (less with the Toughness upgrade). Without enough, the rest of the fall hurts.
- **Overcharged** (from 1.14.0): struck by lightning with a lightning rod inside you, your energy goes 50 past its most and drains back down over 30 seconds.
- **The Bloom's storms** (from 1.27.0): beside charged Lattice your nanites take in 10 energy a second, even while a power runs, and out in a Bloom while it thunders they refill a third faster. Getting onto the Lattice to ride it takes 1. From 1.28.0, standing in a Nanite Pool, they refill twice as fast.
- **Running out ends what you're in, safely:** thrusters and the swarm turn into the glider if you're up in the air, swimming through the rain stops (you fall), the wall drops, a mob copy or a giant turns back into you, and the building platform comes in (a soft landing catches you).
- **Free:** drops coming to you, eating junk, long reach, the glider, the boat, the wall climber, squeezing, slipping through, flowing over rough ground, the ball itself, block disguises, copying a player, the chameleon, saying things, the kinetic blast (it runs on the hits you've taken), the suit, and walking through or across your own nanite blocks and water.
- **Tools and the suit are fair too:** your bare-hand tools use the one inside you if there is one, or else copy the best tool (or sword) you carry, enchantments and all, and that tool wears down as if you'd used it (never its last use). With none, they work like stone tools. The suit's armor is as strong as gold (iron in creative), and its mask makes your air last twice as long (forever in creative). The scan finds ores within 16 blocks, and diamonds, emeralds and ancient debris only within 8 (farther with the Scan upgrade).

The power wheel shows what each power costs, and greys out what you can't afford right now. Flying on thrusters or as the swarm, the number by the energy bar is about how many seconds of flight you have left at what you're spending (it beeps at 10 and 5).

## For servers and worlds
Ops (or anyone with cheats on, in single player) can set these for everyone in the world. The world remembers them.
- `/nanoworld` lists what's set
- `/nanoworld <power> off` (or `on`) switches a power off for everyone (`all` for every power). `/nanoworld cocoon off`, for instance, makes deaths drop things the usual way
- `/nanoworld costs off` makes every power free for everyone, as in creative (`on` brings energy back)
- `/nanoworld starter off` stops new players in creative getting a free Nanites item on their first join (in survival nobody gets one: they craft it)
- `/nanoworld chill off` stops cold (snowballs, powder snow...) chilling nanites (`on` brings it back)
- `/nanoworld nanitemobs off`, `on` or a percent sets how common nanite mobs are (100 is the usual); `/nanoworld nanite <mobs> on` (or `off`) makes those mobs nanite mobs (or plain ones)
- `/nanoworld max [players]` (from 1.20.0) gives a maxed-out Nanites item: every enchantment the suit can hold at its highest level (where two can't both be on, the second comes in switched off), every upgrade at its top (level IV from 1.29.0), a full kinetic charge, and one maxed item of each kind inside, with a shulker box of maxed netherite armor and the mod's own items. Right-click it with no nanites in you to take it in. It works in a command block too
- `/nanoworld grapple <blocks>` sets how far the grapple arm reaches (8 to 512; 160 is usual), and `/nanoworld grapple` shows it
- `/nanoworld bloomlight placed`, `always` or `never` (from 1.32.0) sets when the glow of the Nanite Bloom's own blocks keeps monsters away: in the Bloom only where someone placed them (the usual; outside it they count like any light), always, or never, wherever they are
- `/nanoworld craters off` keeps the ground whole when a mace inside makes the superhero landing a smash (`on` brings craters back)
- Abandoned nanite camps (and their bunkers) are the structure set `nanotechbody:nanite_camp`, and Bloom Hearts `nanotechbody:bloom_heart`: a data pack can take them out or space them differently. The Nanite Bloom is the biome `nanotechbody:nanite_bloom`, and its caves (from 1.28.0) `nanotechbody:deep_bloom`
- `/nanoworld base` shows the rules for Nanite Base Protection; `/nanoworld base across <blocks>` (a dome's widest, 256), `size <blocks>` (a base's widest, 512), `spacing <blocks>` (between one player's bases, 1,000) and `clearance <blocks>` (from other players' bases, 50) change them, and `/nanoworld base off` stops new rods going down and switches every dome off (`on` brings them back)

## Look and settings
Everything is on the powers screen's Look tab (I).
- **Your look** (everyone sees it), with a preview of you that turns: where things inside show on your body (sheathed, on the shoulders, as spikes, etched into your back, orbiting you, or hidden), the suit's style (Sleek: plates that fit close; Heavy: thick plates and broad pauldrons; Scales: overlapping rows; Symbiote: glossy black all over; armor you take in lies close over you), the suit at rest (from 1.19.0: its cubes, the usual, or the smooth plates 1.17.0 closed them into), the mask (shown, hidden but still working, or just the eye slits), the suit's night vision, armor you wear in its own colors or the suit's, and the nanites' shape (cubes, rounded cubes, tiles or beads). Its second page, **Lights & wings** (from 1.20.0), has the chest light (the usual core, a ring, a triangle, a star, a bar, or none), the mask's eyes (slits, big, a band, angry, or a T-visor), the glider's wings (swept, a bat's, a bird's or a jet's; with an elytra inside you, swept takes the elytra's own wings, and from 1.23.0 the others win over them; the preview shows them from above, and the firework's picture, in its corners), the glide trail (wisps, ribbons of light in your suit's light color, sparks, or nothing), the firework's picture, and (from 1.22.0) a **pattern** of the suit's light across its plates: circuits (traces that step across them, like a circuit board's), stripes (bands round the suit) or chevrons (Vs pointing down), a little fainter than its own lines and breathing slowly. Its third page, **Extras** (from 1.22.0), has the **cape** (from 1.21.0) of the suit's cubes down your back, edged with its lights: short (to the hips), long (to the calves) or split (long, in two tails). The cape forms with the suit, hangs and streams like a cape, takes the place of a cape you already have, and steps aside for an elytra. And a **companion** (from 1.22.0): a little cluster of the suit's cubes floating by your right shoulder, an orb (a light on each side), a ring of cubes circling a light, or a cube spinning on its corner. It comes out of your shoulder once the suit has formed, bobs as it hovers, turns where you look and glows at night; it's only a look. The preview shows the cape and companion you pick even when you aren't suited up. And (from 1.23.0) **footsteps**: suited up, walking or running on the ground, each step leaves glowing prints of the suit's light that fade after a few seconds, kicks up a few sparks of it, or sends a ripple of it across the ground like a step on water. Crouch and you leave nothing; everyone sees them. The nanites' light follows the game's Glint Speed, Glint Strength and Hide Lightning Flashes settings.
- **Suit colors** (everyone sees them): the plates and the lights, each the suit's own, one of the 16 dyes, or (from 1.23.0) any of 216 more colors: the "Any plate color..." and "Any light color..." buttons under them open a grid of them (18 hues, each soft, rich and full, dark to bright), and the suit takes the one you click at once
- **Suited up, your forms are made of the suit** (from 1.19.0): a shield wall, a ball, a swarm, the glider and the rest wear the suit's plate color instead of your skin's (a block or a mob you copy still looks like it). From 1.20.0 they have its lights too, in its light color: the shield wall a frame of light and a seam at every block, the bridge lit edges and a beam every 2 blocks, the ball a band and a ring that roll with it. Every hit on the shield wall sends a ring of light out across it from where the blow, shot or blast came from. From 1.21.0 the swarm has the suit's lights too (about one cube in eight, pulsing as a slow wave runs through the cloud, and the end of its tail glows as it flies), a suited superhero landing sends a ring of the suit's light racing out across the ground, the suit's lights all come up together once it has formed, with a wave of light running out over it from the chest, and sparks are in the suit's light color while you're suited.
- **The look settings** only change what you see: the cube body, form names, shimmer, glow, close-up detail, the climbing view, the bridge wave view, the flight time left, the swarm shot's aiming mark, the ball's trail, the sky view, the threat arrows and their ping, the visor's clock, cube hands, cube armor, cube size, quality (Lowest, Low, Normal or High: fewer cubes on slower computers) and cube mannequins. "Tap the wheel key" switches off the quick tap that repeats your last power. "Wheel keeps your pick" (from 1.16.1, off unless you switch it on) keeps the last power you pointed at picked when the pointer leaves it. Control hints in the top-left corner (or the right one: On, Left, Right or Off (from 1.33.3), and by themselves while a minimap is in the left) list what your keys do in the form you're in.

## Bedrock Edition
Nanotech Body is on Bedrock too (26.70 or newer), with the same powers, creatures and places, as a file of its own: on [its own CurseForge page](https://www.curseforge.com/minecraft-bedrock/addons/nanotech-body), or as the `.mcaddon` under [Releases](https://github.com/ahadad2025/nanotech-body/releases) here. Its files are in the branch [`bedrock`](https://github.com/ahadad2025/nanotech-body/tree/bedrock).

## Coming later
More **older Java versions**.

## Compatibility
- **Shader packs** look right from 1.33.9 on (tried with Complementary Unbound r5.10.1 and BSL 10.1.10; before, a good part of the nanites' light was missing)
- Tested with Sodium, Iris and Mod Menu, on both of the graphics modes 26.4 and 26.3 have (OpenGL and Vulkan): on 26.4, Sodium 0.9.4, Iris 1.12.3 and Mod Menu 22.0.0 (a release candidate), all out the same week as 26.4; on 26.3, Sodium 0.9.4, Iris 1.12.3 and Mod Menu 21.0.2; on 1.21.11, Sodium 0.8.15, Iris 1.10.8 and Mod Menu 17.0.1; on 1.21.1, Sodium 0.6.13 and 0.8.15 with Iris 1.8.8 and 1.8.14; on 1.20.1, Sodium 0.5.13, Iris 1.7.6 and Mod Menu 7.2.2
- **On NeoForge** with Sodium and Iris too: on 26.3, Sodium 0.9.4 and Iris 1.12.3; on 1.21.1, Sodium 0.8.15 and Iris 1.8.14 (this needs 1.33.1 or newer: before, the game didn't start with them)
- **1.33.3 next to about 90 of the most downloaded mods** of each version, some 45 at a time (with Not Enough Animations, 3D Skin Layers, Entity Model Features, Xaero's maps, Jade, JEI, Simple Voice Chat and so on): every file starts and plays
- **NeoForge:** there's a file for Minecraft 26.3 (tested with NeoForge 26.3.0.119) and one for 1.21.1 (tested with NeoForge 21.1.268), with the same powers
- **Forge:** there's a file for Minecraft 1.20.1 (tested with Forge 47.1.3, 47.2.0, 47.3.0 and 47.4.32, and with NeoForge 47.1.106), next to Embeddium 0.3.31, Oculus 1.8.0 and ModernFix 5.29.2 too
- If one of its keys is also another mod's key (a voice chat or map mod, say), the first world you join says so in chat (once), with a link to change keys
- On a server, the server and everyone who joins need the mod (it adds an item and a block). Everyone sees everyone's cubes and forms

## Won't start?
- **Pick the file for your game:** `+mc26.4` for Minecraft 26.4 with Fabric, `+mc26.3` for 26.3 with Fabric, `+mc26.3-neoforge` for 26.3 with NeoForge, `+mc1.21.11` for 1.21.11 with Fabric, `+mc1.21.1` for 1.21.1 with Fabric, `+mc1.21.1-neoforge` for 1.21.1 with NeoForge, `+mc1.20.1` for 1.20.1 with Fabric, `+mc1.20.1-forge` for 1.20.1 with Forge. 1.21.1 and 1.21.11 are two different versions, so look twice. A file for another Minecraft version or loader won't load
- **On Fabric, add Fabric API** (the version for your Minecraft) to the `mods` folder too. On NeoForge and Forge, don't: it needs NeoForge itself (26.3.0.119 or newer for 26.3, 21.1.268 or newer for 1.21.1) or Forge itself (47.1.3 or newer), and nothing else
- **Only one Nanotech Body file** in the `mods` folder: take out older versions
- **Java:** the game's own launcher already uses the right one; if you use another launcher, set it to Java 25 (Java 21 for Minecraft 1.21.11 and 1.21.1, Java 17 for 1.20.1)
- Still stuck? Open an issue here with the file `logs/latest.log` (or the crash report from `crash-reports`), and which files are in your `mods` folder

## Commands (`/nano`, only on your screen)
- `/nano`: the look settings; `/nano menu`: the powers screen; `/nano help`: the main powers in chat (`/nano help all`: every one); `/nano keys`: the key settings; `/nano keys free` (from 1.33.3): leaves every key that another mod uses too to the other one
- `/nano on` / `off`: the cube look
- `/nano shimmer|glow|detail|hands|armor|mannequins|climbview|waveview|trail|labels|hints|skyview|threats|threatping|visorclock on|off`, `/nano hints left|right` (from 1.33.3), `/nano fill 0.5-1`, `/nano quality lowest|low|normal|high`
- `/nano power <name> on|off`: switch one of your powers
- `/nano say <text>`, `/nano emote <heart|smile|star|face>`
- `/nano expel`: take your nanites out (so do "Take nanites out" on the power wheel and the button on the powers screen)
- `/nano max` (operators only, from 1.20.0): a maxed-out Nanites item (see `/nanoworld max`)

## Finding things (`/locate`)
From 1.19.5, for everyone:
- `/locate base`: where your bases are, with how far, or which world they're in (click the coordinates to put them in chat)
- `/locate beacon`: where your Nanite Beacons are, with the pyramid under each

The two bosses need no command: a **Swarm Compass** points to the nearest one (see Nanite gadgets).

And for operators, as before, the game's own `/locate structure`, `/locate biome` and `/locate poi`, now with a structure's height too (and a stronghold's end portal room), and:
- `/locate bases`: every base in the world and whose it is
- `/locate base <player>`: one player's bases
- `/locate beacons`: every Nanite Beacon and whose it is

## Building it yourself
You need Java 25. In this folder, run `./gradlew build` (on Windows, `gradlew build`). The mod ends up in `build/libs/`.

## Translations
Every word the mod shows lives in `src/main/resources/assets/nanotechbody/lang/`, one file per language (`en_us.json` is the English). If a line reads wrong in your language, open an issue with the "A translation reads wrong" form, or send a pull request that fixes the file.

## License
Nanotech Body is open source under the MIT license (see the LICENSE file): you're free to use, change and share the code, as long as the copyright notice and license stay with it. Its pictures, sounds and music were all made for this mod. The songs' orchestra (strings, winds, piano, harp, choir, and one drum kit) is played by the FluidR3_GM sound font, by Frank Wen, under the MIT license; the guitars, organ, voices, beats and bells are made in code.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.

## How it was made
The idea and design are the author's own. The code, pictures, sounds and music were made with the help of Claude, an AI assistant (Claude composed the songs: CLDE on their labels is Claude). The sound effects are mixed from recordings in the public domain (CC0).

## Version history
### 1.34.2: The Unbound goes home
- **Fixed: the game could stop (a crash)** when The Unbound had been led out of its arena and there was nobody left near it to hunt
- **It really goes home now** when you lead it out. Before, it kept following you, straight through walls

### 1.34.1: the grapple arm and flying go together again
- **With the thrusters on, the arm takes hold of exactly what you look at,** the ground and hillsides, too. In 1.34.0 it often found nothing there
- **A mob you pull keeps up with you while you fly,** and the second of two clicks at it may come a little later
- **Gliding, the arm takes you down to what you look at** when there's no better hold for a swing
- **You fly on:** let go of the strand in the air, and the thrusters or the wings you came with are back by themselves. Hold crouch as you let go, and you drop instead

### 1.34.0: the grapple arm takes you where you look, and the wall climber goes along ceilings
- **You travel where you look.** Look down a street or along a valley and hold right-click with an empty hand: the strand finds itself a hold (a wall beside you, a cliff, a treetop), and you swing straight on, whichever side it's on. Before, you had to aim at something, and swung towards that
- **Keep the forward key down and it goes on and on:** at the top of a swing it lets go by itself, and the next strand takes over, on the other side if there's something there. Look up to go higher, down to go lower and faster; the left and right keys turn you a little off your view, back slows you down. Let go of the button and you fly on with your speed
- **It goes round what's in your way,** keeps your feet off the ground and sweeps you through the treetops
- **Without the forward key you hang there** and swing to and fro, the way a rope does. Press it, and on you go
- **The aim is much smoother:** the four corners that show your next hold are drawn anew for every picture and glide along, instead of jumping ten times a second. It finds narrow towers and single trees, too
- **Nothing to hold on to? It doesn't pull you.** The arm goes out, comes back in, and you stay where you are; the ground you could walk over to, or a gentle hillside, no longer drags you along
- **One exact spot:** look steeply up at it, or hold jump in the air, and it pulls you straight there. A wall you look at takes you to it, however far off (up to the reach of 160 blocks); with a wall right in front of you it takes you up that
- **The wall climber climbs ceilings.** Hold one key and you go round every corner: up the wall, along under the ceiling, down a beam and up its other side, out under an overhang, up its edge and onto the roof. Let go of the keys and you hang there; the next one counts from where you look
- **Jump at a ceiling while you look up at it** and you hold on to it; reeling yourself all the way up to one with the grapple arm works, too

### 1.33.9: creatures that move like the real ones, and shader packs
- **What you turn into moves like the real thing.** As a cod, a salmon or a tropical fish you lay on your side in the water; now you swim upright. Bats, parrots and chickens beat their wings, rabbits hop, frogs leap, slimes squash as they land, and dolphins, turtles, axolotls and squid swim the way they do
- **Iron golems, wardens, hoglins and creakings strike when you punch.** Endermen have their purple sparks and blazes their smoke, so nothing gives you away
- **With a shader pack on (Iris, or Oculus on Forge), the suit stands free again.** It stood behind a screen of bright dots
- **The nanites' light is back:** the thrusters' jets, a base's dome, grapple strands, Sentries, nanite creatures, the beam of a Nanite Beacon and the ring of a superhero landing. Iris leaves out light it doesn't know, so the mod tells it now what its own is
- **You see through walls again:** the scan's ores and caves, the vein your pickaxe is about to take, and a lava shell down in the lava
- **Upgrades say "2× Diamond"** instead of "2 Diamond", on the power wheel, on the powers screen and in the chat
- **Through your Sentry's eye** (NeoForge 26.3 and Forge) the hearts, the armor and the hotbar are out of the picture, as in the other versions

### 1.33.8: every power on every kind of ground
- **The building platform and the shield wall come wherever you stand:** on a path, farmland, soul sand, mud, chests, slabs, daylight detectors, trapdoors, deep snow and carpets, in tall grass, ferns and flowers, and next to torches and candles. What stood there comes back, and paths and farmland under them stay what they are
- **The shield wall stands through a blast, with you in it.** A Creeper, TNT or a Ghast's fireball threw you out, and the wall was gone after the first one. If the blast takes the ground away, the wall comes down
- **Friends and animals on your building platform come up with you at once.** They sank into it for a moment every time it rose a block
- **Feather Falling, Protection and Resistance count first, and your nanites only pay for the rest of a fall:** 4.4 energy instead of 8.5 for 20 blocks with Feather Falling IV
- **The lava shell takes you to the nearest bank when the ground you stood on is gone** (dug away under you, over a lava lake). It carried you back to a spot that wasn't there any more
- **The Thrust upgrade counts for cruising, too.** From level III on, cruising cost more energy than the faster boost
- **The world's own rules:** where falls or fire harm nobody, your nanites don't pay for them either, and foam and gathered water only go where you may build

### 1.33.7: everything you wear and carry fits
- **Through a fence, a door or bars, everything on you comes apart with you:** the shield and the weapons on your back, the thing in your hand, the suit's cape and your companion. They used to go through in one piece
- **Real armor lies cleanly over the suit, in every style.** Single cubes of your clothes and of the suit came out through it, and in the scales and the symbiote it was half a chestplate. Under a real helmet your whole head is plated
- **The light on the suit's belt** no longer comes and goes, and the suit's light no longer shines through a pumpkin or a mob's head you wear
- **Weapons on your back lie on a chestplate and on the heavy suit** instead of sinking in, and the shield stays under the cape
- **In the water the cape streams along your back** instead of standing straight up
- **With an elytra inside you, three quick jumps put you on the thrusters,** from flat ground, too: the second opens the wings, the third lights the jets
- There is no 1.33.6 for Java: that one was for Bedrock only

### 1.33.5: small fixes, and a much lighter Bedrock version
- **Your swarm goes at piglin brutes by itself.** A brute always attacks, but the swarm took it for a piglin that minds its own business.
- **A shulker is too heavy to pull, and your hand says so at once.** Before, the nanites tugged at it for nothing: the game never moves a shulker.
- On Bedrock, worlds open much faster with this version and need about half a gigabyte less memory.

### 1.33.4: the Heat Coil on NeoForge, and a switch for what your tools bring
- **On NeoForge (26.3 and 1.21.1), the Heat Coil works.** Until now it never smelted anything there, and what you dug with your bare hand fell on the ground instead of flying to you
- **The Heat Coil and Silk Touch get along.** With both, the coil goes first: an ore gives everything it has, smelted, and stone comes out as stone. What the coil can't smelt (glass, grass, ice) still drops itself. Before, an ore gave a single piece
- **A switch for what your tools bring to your hand:** the power wheel's Hands page shows the Silk Touch, Fortune and so on of the tools inside your nanites, and the Silk Touch and Fortune of a tool you carry, which your hand copies. Pick one to switch it off or on. Before, taking the pickaxe out of your nanites didn't stop its Silk Touch, since your hand still copied it from your inventory
- **On 26.3 and 26.4, your view stays clear** while you walk through stairs or slabs. Before, the whole screen went dark for a moment
- **A very quick tap of jump** in the air opens the wings, too
- On 1.21.1 and 1.20.1, the game starts without this mod's harmless red lines in its log

### 1.33.3: it does what you mean
I went through every power, key and item again and tried it in every shape, to find what gets in your way while you just play.
- **Your speed comes along** from one power into the next: off a swing into the wings, the thrusters or the scout swarm, out of a dive, off the boosters into the wings. Down on your feet you run it out instead of stopping dead
- **The building platform takes everyone on it along:** friends, pets, animals, villagers. It catches you out of any speed, and pushes a monster off its spot instead of staying in
- **Your bridge** stays up while a friend is still on it, and crouching to an edge to look down no longer sends it out right away: keep pushing for half a second
- **Leave the game on your platform, on a bridge or on a wall, and you're still at it when you come back**
- **Crouch lets go of a wall,** and you stay off it for as long as you hold it. Running and jumping through a doorway takes you in, not up the wall
- **Thrusters lit in a fall** catch you after a few blocks instead of up to 17, and hopping along no longer switches them on and off
- **In water one block deep you stand** while you stand or work there. Walk on and you're a boat
- **Crouched, a punch at an enemy far off throws a swarm shot, too,** and a double-click pulls a monster from right where your fist ends
- **Holding a power's key down works once,** like a tap. Before, it went on and off for as long as you held it
- **A disguise fools the visor, too:** the suit's display, the zoom and the sky view say what a friend passes for ("Cow, 10/10 HP") instead of giving their name away. Jade's box and Xaero's radar leave them out, and a sleeping Lurker as well. A scan still finds everybody
- **Next to other mods:** with a map in the top left corner (Xaero's Minimap), the list of controls goes into the right one, or pick the side yourself (Look > Control hints, or `/nano hints left`). With Jade, WTHIT or The One Probe, the suit's compass goes below their box instead of through it. With First-person Model you no longer see your ball or your swarm from the inside, and with Epic Fight (NeoForge 1.21.1, Forge 1.20.1) your cubes, your suit and every shape show
- **Keys that another mod uses, too:** the note in the chat has a second link that leaves them all to the others (`/nano keys free` does the same). Those powers are on the power wheel as well. On Fabric 1.21.1 and 1.20.1 such a key works for both now; before, only one of the two got it
- **A key or an item that can't do anything right now says why,** in one short line. A burnt-out Sentry says what it needs to wake up, and taking the nanites in says how to get them out again
- **On the screen,** the suit's numbers, the list of controls, a boss bar and your crosshair stay out of each other's way, and long lines go on two rows
- **On Minecraft 1.20.1 and on NeoForge 1.21.1,** a scan shows the ores through the stone, as in the other versions. Until now their boxes didn't show there
- **On Forge 1.20.1,** the suit's display, the list of controls, the first steps and the marks from a scan are on your screen now. In 1.33.1 and 1.33.2 none of them showed
- **On Minecraft 26.4,** the boat slides up the shore by itself again (before, it lay stuck at every bank until you jumped)
- **On Minecraft 1.20.1,** the boat is as fast as in the other versions again, and you're still in the boat or on the wall when you come back into the game
- **On Forge and NeoForge,** another mod's pretend player (a bot, or a machine that stands in the world as a player) can't stop the game any more

### 1.33.2: Minecraft 1.21.11 and 1.20.1, and a round of fixes
- **New: files for Minecraft 1.21.11,** for Fabric, **and for 1.20.1,** for Fabric and for Forge: the same mod with everything in it, except what those versions of the game don't have
- **The lava shell gets you out.** It pushed you straight up without slowing down, let go over the edge, and you could fall back in without it. Now it throws you in an arc onto the bank, holds you off if you keep walking at the lava, and lifts you out of a pit too
- **Listening for villages** hears them everywhere. Until now, only within about 500 blocks of the middle of the world
- **Your own walls open cleanly:** no thin slit at the edge of the opening, and the blocks stay as dark as the rest of the wall
- **The swarm shot leaves your own decoy alone,** and "Your look" shows you at your usual size while you're giant or tiny
- **On Minecraft 1.21.1, you can see the Nanite Digger, the Nanite Beacon, the Cube Cache and the cocoon.** They did everything they should, but once placed, they were invisible
- **On Minecraft 1.21.1,** an elytra you wear is made of cubes like the rest of you, the Echo has its colors (it was white all over), and an enchanting table takes the Nanites item
- **On Minecraft 1.21.1,** you see the line of light along the foot of a base's walls and the ring that shows how far your sky view reaches, a redstone torch in Lattice glows red (it was yellow), and the Handbook is sharp up to its edges

### 1.33.1: the Swarm Compass
- **New: the Swarm Compass,** an item that finds the bosses. It points to the nearest Hive (The Unbound), and in the End to the nearest Lost Signal (the Echo). Right-click for how far and how deep, crouch and right-click for another one
- **On Minecraft 1.21.1 with NeoForge, the game starts next to Sodium and Iris now.** With one of them installed, it didn't start at all
- **A Sentry's light** doesn't cut holes into what's behind it any more: the water and glass there vanished (on 1.21.1 the creatures and chests too), and its wide light had thin dark strips
- **Riding a Lattice line,** all your cubes follow it round its bends
- **Copied, lifted and crumbling grass and leaves** have the color of the biome they're in, not of the first one you saw them in
- **A gate of blocks** that shuts doesn't look open again for a blink any more

### 1.33.0: the Nether, the End, and Lattice as redstone
- **New: the Burnt Bloom,** a biome in the Nether, with Cinders, Kiln Tumblers, Hot Slag, and the Broken Smelter with the Heat Coil
- **New: the Lost Signal,** out on the End's islands, and the Echo that does what you did four seconds ago. Beat it, and you can **step back** four seconds yourself
- **New: four torn pages to follow,** through Mended Portals, Burnt Camps and strongholds with nanites in their walls, to a last camp in the End
- **New: Lattice is redstone.** Pieces that touch are one line, in 16 colors. Repeaters, comparators, redstone torches, observers and copper bulbs go inside it, it opens walls of your blocks without a piston, lightning rods on it join by a strand, and it stands in for missing obsidian in a portal
- **New: a Sentry of your own,** woken on charged Lattice, with a round you show it and a lens you can look through
- **The swarm shot** reaches 192 blocks (it was 32) and flies faster on long ways. A punch sends it at end crystals too, even in their cages, and it shoots down shulker bullets and turns fireballs round
- **Gathered water** comes to you drop by drop, the more the longer you hold. Pull it into any shape; there's a new one, the beam
- **The grapple arm** stays out of the way: with a chest, a door, a villager or a boat in reach, right-click is always for that. Four small corners show the hold before you press
- **The climber** goes round corners and round ledges over your head, and no second press of jump kicks you off any more
- **Your cubes pour up ledges two blocks high** when you walk at them, and crawl into gaps up to two blocks up
- **Nanite Pools run** when they're poured out, and tamed **Tumblers take any dye**
- **Copied blocks are lit like real ones,** corner by corner, in their biome's own color, and copies of nanite mobs look like nanite mobs
- **Every sound is new,** mixed from real recordings
- Fixed: the suit's mask, gauntlets and lights went missing while your cubes were loose; The Unbound could be led out of its arena; camps and Bloom Hearts could stand in water; what you'd thrown away yourself came right back; on NeoForge 1.21.1 the energy bar was never drawn
- Ten new advancements, and everything in all the languages

### 1.32.3
- **Choosing what your nanites pick up works with the mouse again** (Nanites tab, What your nanites pick up...): click or drag with a brush to leave things alone or turn them into energy, right-click to change one back. Since 1.19.5 those clicks did nothing
- **Files for Minecraft 1.21.1,** on Fabric and on NeoForge: the same mod with everything in it, except what that version of the game doesn't have (spears, copper tools and armor, creakings, happy ghasts, copper golems and nautiluses)

### 1.32.2
- **The nanites always fly in now.** When you take nanites in, their cubes stream out of your hand and over your body. That was often skipped, and you were cubes at once
- `/nano emote face` shows your own face with a helmet on, too

### 1.32.1: the music update
- **Four new music discs:** *Bloomback* (brush a Bloomback's garden to find it), *Overcharge* (the Hive's vault), *Daybloom* (Bloom Heart chests) and *Deep Bloom* (the Hive's chests)
- **The Nanite Bloom has its own music:** *Daybloom* by day, *Nightbloom* after dark, and *Deep Bloom* in the caves underneath

### 1.32.0: the grapple arm holds on: swing, hang and pull yourself in; the Bloom's nights; more in the Hive
![Swinging from a cherry grove out over an autumn forest on the grapple arm](https://raw.githubusercontent.com/ahadad2025/nanotech-body/main/media/swinging.gif)

- **One click moves you, a double-click moves the mob**
- **Hold right-click at a block or a mob and it holds on** until you let go of the button: nothing makes it let go by itself any more (the old zip, which pulled you there and let go, is gone)
- **Swing like Spider-Man:** hold on to something up above you and you swing from it, the way you look. From the ground it lifts you off your feet into the swing. The strand takes itself in and pays itself out so your feet stay about a block off the ground (over houses and hillsides too), so ordinary trees and houses are tall enough, and past a tree off to the side you swing straight on instead of round into it
- **Let go early in the upswing to go fast, later to go high.** You fly on with the speed you have until you land, or grab the next spot
- **Something about level with you?** Holding on pulls you along to it, until you're near enough to swing from it
- **Hold jump to pull yourself all the way in, crouch to let out more strand;** all the way in under a ceiling you hang there, and at a wall the wall climber takes over (if it's on). Something low in the way, and you're lifted over it. Let go of the movement keys and you settle down and hang still
- **No fall damage while it holds** (a fall counts from where you let go)
- **Mobs hold you too:** swing from an iron golem, pull yourself up to a ghast, or let a flying mob carry you along (bosses, and the happy ghast a friend is flying, too)
- **Double-click a mob to pull it to you,** the way one click used to: it locks on to a hostile one near your aim and squeezes it on the way. Keep holding after the second click and it stays in your grip as you turn and walk
- **It reaches 160 blocks** (it was 64; `/nanoworld grapple` still sets anything from 8 to 512)
- **Aimed at open sky in the air,** it tries the swing out on what's ahead and grabs the spot that gives you the best one, and a few glints show where. Keep the button held and it grabs the next thing as soon as there's one
- **Underwater too:** it grabs blocks there now, not just mobs
- **In third person** the view follows the way you came as you swing, instead of jumping into your back at every hill and tree trunk
- **Quick Charge** makes the arm shoot out sooner and pull faster, and **Riptide** makes it pull faster in water and in the rain
- **From the power wheel,** or with your inventory open while you hang there, it holds on by itself until you right-click
- **Survival:** a grab still costs 1 energy (a double-click pays once); pulling yourself in, being pulled along or keeping a mob in your grip costs a little as it goes; hanging and swinging are free
- **The Nanite Bloom's own monsters really come at night:** Lurkers settle on the moss round you, about one every hundred blocks, and Shardlings and Sentries (Nanite Swarms in the Deep Bloom) keep coming, a few at a time. Hardly any did before: the game spreads its monsters over everything within 128 blocks of you
- **The Bloom's glow doesn't keep monsters away,** unless it's from a block someone placed; `/nanoworld bloomlight placed|always|never` sets it. Nothing looks any different
- **The Hive's halls keep getting new guards** while its four jars stand, and **The Unbound calls for help** out of the pools that aren't frozen at three quarters, half and a quarter of its health. A mineshaft can't cut into a new Hive any more
- **In the Deep Bloom,** Glimmers and Nanite Swarms come at last (something kept them out), and seven in ten of its other mobs are nanite mobs, as up in the Bloom
- **Fixed: a swarm shot with Multishot or Piercing stung animals you never aimed at.** What a swarm picks for itself is only ever a monster, or a mob that's after you
- New tests for all of it: how dark the Bloom counts as, what comes in three minutes of night and what someone walking there meets, the light rule for each block grown and placed, the Hive's guards and The Unbound's calls, and what swarms pick; swinging from tree to tree and through real forests, villages and hills, holding on, from the ground, letting go early and late, hanging under a ceiling, letting out, underwater, aiming at the sky, one click and two at cows, husks, golems, a pet, a happy ghast and the Ender Dragon, the grip, the power wheel, an open inventory, the enchantments, the energy it costs, and 150 blocks away. Every new thing is in all 17 languages

### 1.31.0: enchantments that do more, The Unbound unbinds nanites, and tags on pets
- **The swarm shot takes the bow's enchantments:** Power, Punch, Flame, Channeling, Multishot, Piercing, Quick Charge and Loyalty (now soaked into the blast), and the hands' Impaling
- **Blocks you throw** take Power, Punch, Flame and Piercing; the **shield wall** takes Projectile Protection, Blast Protection and Thorns; **Mending** tops up your energy
- **The Unbound unbinds nanites:** shaken loose, no suit armor and no healing; its dives shake you loose too; near it, a nanite body heals at a quarter of the speed
- **Fixed:** a Nanite Tag couldn't go on a pet (a tamed dog sat down instead)

### 1.30.1: The Unbound fights back
- **Its spear:** every 6 to 9 seconds a line of light shows where it will strike; armor, Protection and shields don't stop it, and it shakes a nanite body loose for 2.5 seconds. Step aside once it locks
- **Harder hits:** dives 20, cubes 3, the pieces' bites 6, seeping 8; 400 health and armor 6; its attacks come quicker as it weakens
- **Fixed:** the grapple arm wouldn't grab a mob while you were in water (a squid, say)

### 1.30.0: suit to suit, and a richer Hive Vault
- **Share energy with a friend:** crouch + N with empty hands, looking at them: your cubes stream across, 10 energy a second out, 8 in
- **Flying together:** a quarter less for the thrusters and the swarm, with a teammate flying close by
- **Team colors:** your suit's lights in your team's color; markers you share show in your color
- **The Hive Vault** now gives much more, and every opening has one special reward; the new **Hive Armor Trim** is the rarest of them
- **The Hive's boss is named The Unbound,** and the music disc's label is now CLDE — Nightbloom
- **Fixed:** jumping twice while the rain held you did nothing with an elytra inside; holding sprint on thrusters flicked cruise on and off
- Two new advancements: Pass It On and Birds of a Feather

### 1.29.0: the Hive and its swarm
- **The Hive:** in about one Deep Bloom in four, the nanites' own nest: honeycomb halls lit by Lattice round a domed arena with four Nanite Pools, guarded by Nanite Swarms and Sentries
- **The Unbound,** a boss with 300 health: it rises out of the pools, circles, streams cubes and dives; mends in the pools; splits in three at half its health; seeps through blocks to find you
- **Cold stops nanites:** a snowball or powder snow freezes a Nanite Pool for 30 seconds
- **The Swarm Heart:** The Unbound leaves one every time; it takes one upgrade to a fourth level (Capacity IV: 200 energy)
- **The Hive Vault** opens once for each player who beat The Unbound; four Glimmer Jars call it again
- Two new pages in the Bloom notes, and three new advancements: The Hive, Scattered, Off the charts

### 1.28.0: the Deep Bloom
- **A new biome, the Deep Bloom:** the Bloom's caves, with Bloomstone ceilings hung with glowing Glimroots, moss floors and Lattice columns
- **Nanite Pools:** wade through them, refill twice as fast in them, scoop them up in a bucket
- **Nightbloom,** a music disc made for the Bloom, in one Bloom Heart chest in four
- A new advancement: The Bloom Beneath

### 1.27.0: storms over the Bloom, and riding the Lattice
- **Charged Lattice:** lightning near it charges a whole line for a minute: light, a redstone signal, and energy for you beside it
- **Storm Sentries:** a Sentry that drank a bolt calls down small ones of its own where you stood (sparks warn you)
- **Storm bloom:** lightning makes a Bloomback bloom brighter; brushed then, three Glow Nanites
- **Ride the Lattice** as a swarm: jump while you touch it, 30 blocks a second along any joined line
- Two new advancements: Caught Lightning and Road of Light

### 1.26.0: Shard Glass and Shard Arrows, the Cube Cache, and riding a Bloomback
- **The Shardling Crystal:** Shard Glass (glows, light 6) and its pane, and Shard Arrows that burst into five shards
- **The Cube Cache:** a home for your tamed Tumblers; they gather round it and bring it what they find
- **Ride a Bloomback:** a saddle, and a Cube Bloom on a Stick to steer it; two can ride; its garden lights the way at night
- A new advancement: Garden Path

### 1.25.0: the Moss Trap and the Sentry Eye, the Bloom's own sounds, and seven advancements
- **The Moss Trap:** a Lurker Jaw and Bloom Moss; it bites whatever steps on it without sneaking, and gives a redstone signal while open
- **The Sentry Eye:** a Sentry Lens, iron and redstone; a redstone signal while it sees monsters, players or any creature
- **The Bloom's own sounds,** with subtitles, and **seven advancements** for the Bloom
- **A sleeping Lurker passes for moss** to the sky view, the grapple arm and swarm shot's aim, the rangefinder and your bed
- **Fixes:** the Bloom's own creatures no longer come as nanite versions of themselves; a sleeping Lurker moved off its block squares up on the new one (or gets up if it can't pass for moss there); Bloombacks plant Cube Blooms only with mob griefing on; Seed Nanites in blocks and water are remembered when the game or a server starts again

### 1.24.0: the Nanite Bloom comes alive
- **The Bloomback** (passive): a blocky grazer with a garden on its back; brush it for a Glow Nanite, feed it Cube Blooms
- **The Lurker** (hostile): waits as a block of Bloom Moss, springs open when you walk near in the dark; sneak past it
- **Monsters come to the Bloom at night** (its glow kept them all away before), and Bloom Hearts are about three times as common
- **The Bloom's mobs are solid and blocky,** like the game's own, not see-through
- New tests for all of it. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.23.0: any color for your suit, footsteps of light, and the visor's clock
- **Any color for your suit:** 216 colors beyond the dyes for the plates and the lights, picked from a grid on the Look tab
- **Footsteps of light** on Your look's Extras page: suited, each step leaves glowing prints, sparks or a ripple of the suit's light (not while you crouch); everyone sees them
- **The visor's clock:** the time of day under ARM, and the name of a biome you come into under the compass
- **A ping for threats:** a soft ping when a threat arrow comes up
- **Fixes:** the glider's wing styles show even with an elytra inside you; Etched really shows on your back; the grapple arm locks on to monsters near your aim again; a Nanite Tag shows the mod's own creatures through walls, and a renamed one names its creature; Your look's preview shows example things inside you (when there's nothing in you), the wings from above and the firework's picture
- New tests for all of it. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.22.0: the nanite companion, the suit's patterns, and the visor's threat arrows
- **The nanite companion** on Your look's new Extras page: an orb, a ring or a cube of the suit's cubes floating by your shoulder, turning where you look and glowing at night; everyone sees it
- **The suit's patterns** on the Lights & wings page: circuits, stripes or chevrons of the suit's light across its plates
- **The visor's threat arrows:** a red arrow round your crosshair to each creature that's after you and out of view, with how far it is
- **Your look** has a third page, Extras, where the cape now lives with the companion, and its preview shows the cape and companion you pick even when you aren't suited up
- New tests for all of it. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.21.0: the nanite cape, the visor's zoom, and the suit's light in big moments
- **The nanite cape** on Your look's Lights & wings page (on its Extras page from 1.22.0): short, long or split, made of the suit's cubes and edged with its lights; it forms with the suit, hangs and streams like a cape, and everyone sees it
- **The visor's zoom:** hold K in the suit to zoom in 4 times (the wheel picks 2, 4 or 8), with a reticle and a rangefinder that names what's in the middle and how far it is
- **The suit's light in big moments:** its lights come up together once it has formed, with a wave of light over it; a suited superhero landing sends a ring of light across the ground; the swarm carries the suit's lights, its tail glowing as it flies; sparks in the suit's light color
- New tests for all of it. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.20.0: the sky view, the suit's light in every form, and more of your own look
- **The visor's sky view:** up in the air, marks on creatures out in the open (red for danger, the nearest monsters named), a range that grows with your height (24 to 96 blocks, 64 in survival) shown by a ring on the land, villages, markers, Nanite Beacons and the Bloom labeled or pinned on the compass, GND (your height over the ground), and where a glide or a fall will come down
- **Scanning from up high:** the ring pours down and spreads over the land, as far as the sky view sees
- **Your forms are made of the suit, lights and all:** the shield wall's frame and seams, the bridge's lit edges and beams, the ball's band and ring, all in your suit's light color
- **Every hit on the shield wall** sends a ring of light across it from where it came (before, only arrows that stuck)
- **Lights & wings,** a second page on Your look: the chest light, the eyes, the glider's wings (swept, bat, bird, jet) and the glide trail
- **`/nano max` and `/nanoworld max`:** a maxed-out Nanites item, for operators
- New tests for all of it. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.19.5: the Nanite Beacon, what your nanites pick up, and the Nanite Bloom
- **The Nanite Beacon is a block of its own,** made in a little show (the nanites pour over a beacon, it comes apart into cubes, and the pieces click together into a Nanite Beacon). Broken, it drops as a Nanite Beacon that keeps its powers
- **Its signal reaches you anywhere:** every 4 seconds it sends its powers to the nanites in the players it's for, anywhere in the world, the Nether and the End too, even when it isn't loaded (a signal icon by the energy bar shows it). Without nanites, only near it
- **Its screen works like a beacon's:** a real ingot in its slot pays for each power, with the pyramid each needs beside it, and who it's for is a click
- **A custom effect:** on a full pyramid, a potion and an ingot add that potion's effect (good, lasting ones); a new one replaces the old
- **It looks like a film:** a turning crystal core in rings of light, a beam twisting up in two strands, and inside a dome a splash of light on the roof that runs out through the dome in veins. Its own sounds
- **What your nanites pick up:** a screen like the creative inventory with every item in the game: paint each one Pick up, Leave or Eat (click, drag, shift-click, right-click to flip), by the game's tabs or Valuables, Junk, Mob drops, What you're carrying and Not picked up, with a search. Walking over something still picks it up unless you switch that off. It replaces "What counts as junk"
- **Long reach:** blocks 2 farther with nanites in you, with a cyan outline and a strand of cubes past your usual reach
- **/locate base and /locate beacon** for everyone; `/locate bases`, `/locate base <player>` and `/locate beacons` for operators; structures told exactly (a stronghold's end portal room too)
- **Abandoned nanite camps** are a bit more common, and one in six is a bunker
- **The Nanite Bloom,** a new biome where the nanites that got away kept building: Bloom Moss, lattice trees, floating cubes and dark spires, lit up at night
- **New creatures:** Glimmers (catch one in a bottle), Tumblers (tame them with iron nuggets to gather for you), Shardlings (they aim and fire five shards, then hang bare) and Sentries (searchlights that raise the alarm)
- **The Bloom Heart** at the middle of some Blooms: the Bloom Core, a chest, the Bloom notes, and guards
- **Other languages:** a switch on the powers screen whose name is too long for its button is cut short (…), with the whole name in its tooltip, instead of scrolling.
- New tests for all of it (the Bloom in a normal world, by day and at night). Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.19.0: the powers screen in tabs, suited forms, and the suit's cubes back
- **The powers screen is in tabs,** the way the game's own Create World screen is: **Powers**, **Nanites**, **Controls** and **Look** (Ctrl + Tab, or Ctrl + 1 to 4, to go between them). It used to be one long list: on a small screen, like a MacBook's, you saw about five rows at a time
- **The powers are in the power wheel's groups:** Move, Body, Fight, World, Water and weather, then the ones that work by themselves
- **The Nanites tab:** taking your nanites out, keeping what's inside them, the junk they eat, your markers, and **your upgrades**: each one's level, what it does now and next, and a button that feeds it from your inventory
- **The Handbook's chapters are tabs** along the top (Gadgets, Nanites, Powers, Inside you), and the page is as big as your screen allows
- **Every screen fits a small screen:** Your look, the Base screen and the Nanite Beacon screen used to run off the edge or overlap on a laptop at a big GUI scale. On a short screen the Base screen puts its lists beside its switches
- **The suit is cubes again at rest.** Once it has formed, the suit stays a grid of nanite cubes catching the light, the way it was before 1.17.0. 1.17.0's smooth plates are a choice on the Your look screen ("Suit at rest")
- **Suited up, your forms are made of the suit:** a shield wall, a ball, a swarm, the glider and the rest wear the suit's plate color instead of your skin's (a block or a mob you copy still looks like it)
- **Nanite sheep see trouble coming:** a wolf hunting one, or a player coming at it with a weapon out or a bow in hand (noticed farther off if you run, only close up if you creep up crouched). It reacts before the hit, and not always the same way: about half the time it hides, the other half it bolts. With nothing after it, it never hides
- **No bed? The Recall Tonic takes you to your base:** when you've never slept in a bed, or yours is broken or blocked, it puts you back together at your base, as near its middle as there's room, on the ground (the biggest base, if you have more than one, in the world you're in first). From the Nether too. No bed and no base: the world's spawn, as before, and the tonic says which. The scan's home points at your base then too
- **Nanites jump:** when a nanite mob dies, a third of the time its nanites leave its body and fly into another mob within 8 blocks (never someone's pet), which is a nanite mob from then on
- **Fixed:** the Handbook and two power descriptions still sent you to the Inside you page for upgrades and junk (they've had their own pages since 1.18.0)
- **Coming later:** older Java versions (planned for 2.0.0)
- New tests: every screen at three screen sizes, the forms suited and not, the sheep seeing trouble coming, the Recall Tonic with and without a bed or base (from the Nether too), and nanites jumping between mobs. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.18.0: a clearer power wheel, a soft glow, and sheep that hide
- **The power wheel is rebuilt.** Everything used to sit on one big ring (21 powers, or 31 things inside you, with their labels piling up). Now each page holds at most 8, grouped by what they're for: **Move**, **Body**, **Fight**, **World** (and **Water** while you hold some), then what's inside you (one page, or **Tools**, **Weapons** and **Gear** when there's a lot), **Nanites** (your switches) and **Upgrades**, then the suit's enchantments. Each thing keeps its spot: Stand up sits where Ball was, Thrusters off where Thrusters were
- **It looks and works like the game's own menus:** the game mode switcher's slots, with a gold frame round the one you point at; the pages along the top in a row like the hotbar (click one, scroll, or press Tab or the arrow keys); what something does in a tooltip beside it, on the outside of the ring so it never covers the others; and in the middle, its name, whether it's on, or why it can't be used right now
- **It fits any screen** and stays clear of your hotbar, hearts and armor (on smaller screens, like a MacBook's, it used to run into them)
- **Clicks that leave it open:** clicking a switch, an upgrade or something inside you leaves the wheel open, so you can do a few in a row (a power still closes it, and so does letting go of Left Alt)
- **The suit's lights glow:** a soft, round glow round the chest light, the eyes, the wrist bands and the lines of light, best at night. It never hides what's behind it (1.17.0 tried one, and it showed as see-through boxes)
- **The Symbiote is rounded:** each of its faces swells out a little toward the middle, like muscle under a skin, while its edges stay put, so nothing of you shows at the corners (1.17.0's try rounded the edges off instead, and you showed through there)
- **Nanite sheep** wear the ground under their hooves: read pixel by pixel as they walk, and mixed the way eyes see color, so green and yellow make a clean yellow-green instead of mud (brown ground still gives brown wool). Shearing gives the closest dye. Hurt, one sometimes dashes off and **hides**: it holds still with its head down, its wool takes on the most common color around it, and mobs more than 4 blocks away lose track of it. Hit it again and it bolts
- **The powers screen's notes** read as one paragraph (a two-line note looked like two with a line missing between them)
- New tests: the wheel at three screen sizes, the suit's glow at night, the nanite sheep's wool and hiding. Every new thing is translated into German, Spanish, French, Portuguese, Russian and Chinese

### 1.17.0: the new look
- **The suit closes up into plates.** The cubes still fly in as you suit up, but once the suit has formed they close up and hold still: Sleek and Symbiote become one smooth surface, Heavy and Scales keep their own edges, and the lines of light always sit on top
- **Each style has its own shape:** Heavy's sleeves flare into broad pauldrons, Scales lie in overlapping rows, a Symbiote is one smooth black skin, and Sleek stays close and clean
- **Armor fits:** armor taken into the suit lies close over you instead of puffing out into a shell of cubes, and each piece still laps over the one below it
- **Things inside you sit flush**, sheathed closer and smaller on your back and hips, with the shield flat
- **Held water looks like water:** one rippling, see-through surface with a moving sheen, drops and a glint of nanites
- **The dome is softer** (an even shell with a slow shimmer, a gentler line where it meets the ground), and **the corner tips** are lighter and fade back a little once they've said the same thing for a few seconds

### 1.16.1: the rain's hold, merged domes and a longer grapple
- **Fixed: the dome's "Always day" sky.** It flashed and the moon bobbed, because the sky kept overshooting noon. It now slides to noon in about a second and stays there
- **Fixed: water vanished behind a dome's wall**, from inside or outside. The wall no longer hides anything behind it
- **The rain holds you like water:** with Riptide in your suit, **Left Control + Space** in the rain (no W needed). W swims, Space rises, crouch dives, and letting go floats you down slowly instead of dropping you out of the sky. Named **Riptide: rain and water** everywhere now, with its keys spelled out, and soaking the book says how it works
- **Bases:** two of your domes side by side become one dome; a dome can be 256 blocks across and a base 512 by 512 (they were 100 and 250); and a rod that can't go down stays in your hand instead of vanishing
- **The grapple arm reaches 64 blocks** (it was 32), and operators can set 8 to 512 with `/nanoworld grapple <blocks>`
- **A worn elytra boosts on sprint too**, on nanite energy, and in creative, switching off flying in the air with an elytra opens it
- **Power wheel:** a power that's switched on no longer looks picked, and a new setting, **Wheel keeps your pick**, keeps the last power you pointed at picked (off by default)

### 1.16.0: one press for each power
- **Fixed: the elytra inside you.** Jumping twice in the air opens it now, the way you open a worn elytra (it used to light the thrusters instead), and **sprint** is its boost, whatever's in your hand. The empty hand's right-click still boosts, and real rockets in your hand work too
- **Fixed: the glider opens on your first press of jump in the air**, wherever there's room under you to glide. You used to have to fall more than a block first: a press too soon did nothing, and a second one lit the thrusters
- **New: one key for each main power.** **B** the ball, **Y** the scout swarm, **M** copies what you're looking at (a block, a mob or a player; again to change back). The two-key moves (double-tap crouch, crouch + jump, sprint + crouch) start switched off, and switch back on on the powers screen. The emote's key (B) is unset now: Say it again is on the power wheel
- **Your keys move over by themselves:** the first world you join moves any of these keys you never changed to the new ones (never onto a key something else already uses), switches the two-key moves off if you'd never touched them, and says what moved in chat, once
- **The one-press way, shown first:** the corner hints, the power wheel, the powers screen and the Handbook show each power's key first, and the flying hints are one key a line (tiny is on the power wheel). A power's key with that power switched off says so instead of doing nothing, and so does a form you can't switch to from where you are. When you hold something your nanites can take, the power wheel has **Take it in** (or **Feed it to your nanites**)
- **Fixed:** the power wheel said the thrusters need the second jump held (two quick presses have worked since 1.2.0)
- **Tested with real key presses:** the checks for flying, boosting and every new key now press the keys the way a finger does, instead of telling the game what happened

### 1.15.0: small touches
- **New: Seed Nanites grow crops.** One on a growing crop or sapling brings it on a stage, and the patch around it follows over the next few seconds
- **New: a friend in your boat.** While you're the boat, another player can right-click you to sit in the back while you steer
- **New: the ball's trail,** a short stream of its cubes behind a fast ball (switch it off in the look settings)

### 1.14.0: growing stronger
- **New: feed your nanites.** Diamonds, gold blocks, amethyst, blaze rods and netherite scrap make them stronger: a bigger energy pool, faster refills, a longer scan, cheaper boosts and tougher landings
- **New: the sun** tops up your energy a little faster
- **New: draw lightning.** With a lightning rod inside you, a storm's lightning strikes you, doesn't hurt you, and overcharges you. New challenge: Struck (electric suit lights)
- **New: abandoned nanite camps,** with a researcher's notes on the lectern, and now and then a bunker deep in the rock
- See Growing stronger and Abandoned nanite camps above

### 1.13.0: hard times
- **New: the nanite cocoon.** Die with nanites in you and your things wait for you where you died, in a cocoon only you (or your team) can open. A beam, the scan and home lead you back to it; it holds 30 of your energy until you open it
- **New: what's inside stays with you.** The tools inside your nanites come back with you when you die, a little worn
- **New: the lava shell.** Fall into lava and your cubes harden around you for up to 2 seconds and push you back out
- **Fixed:** a nanite guardian's beam now pulls you in while it charges
- See Hard times above

### 1.12.0: caves and getting around
- **New: drops come to you,** along a thread of cubes, from up to 3 blocks away
- **New: take a whole vein.** Crouch and dig an ore with your bare nanite hand and the rest of the vein follows; a tree's log brings down the rest of the tree
- **New: listen for villages,** and see where the nearest ones are
- **New: markers,** named and seen from up to 512 blocks away; each holds a little of your energy
- **New: eat junk,** for the cobblestone you can't carry any more of (it starts off)
- **The scan does more:** lava and underground water through the ground, a sketch of the caves around you, and home on your screen. Digging a block with lava right behind it warns you
- See Caves and getting around above

### 1.11.0: advancements, challenges, the big moment and the Handbook
- **New: a Nanotech Body advancements tab** that maps out the mod, from your first copper to every gadget. See Advancements and challenges above
- **New: challenges** to show off with; three earn new suit lights (silver, gold and a rainbow shimmer), and copper lights are there for everyone
- **New: the big moment.** The first time your nanites go in, the screen's edges glow cyan, a hum rises, the title comes up and your energy bar slides in, then a first-steps checklist walks you through a scan, thrusters, a glide, a superhero landing and the power wheel
- **New: the Nanotech Handbook,** every gadget and power, filled in as you find them
- **Clearer:** a ticked Getting started ladder on the powers screen before you have nanites, a goal in the corner ("Your goal: craft Nanites"), nanite mobs in cyan on the scan (and a few cubes scattering off them when hit, and a faint click), and a little nanite cube on a nanite trader's screen

### 1.10.0: Nanite Base Protection, the Nanite Beacon, villages, and the building platform
- **New: Nanite Base Protection.** A set of 4 nanite rods (a Nether Star, Seed Nanites and Glow Nanites): put them down around what you want to keep safe, and a dome of nanites rises over everything between them. Inside it no hostile mobs spawn or get in, shots and explosions from outside stop at it, and other players can't break, build, open or hurt anything unless you let them in. See Nanite Base Protection above
- **New: the Base screen.** Right-click a rod (or pick "Base" on the power wheel) to switch the dome on or off, pick the sky inside and how lit up it is, and let other players in
- **New: the Nanite Beacon.** Seed Nanites on a beacon: pay an ingot for each power and it gives all of them at once, reaches 10 blocks further, and raises a nearby dome by 25 blocks
- **New: defending a village counts.** Five hostile mobs killed near a village's bell in one night (or a raid won there), and at dawn the bell rings, its trades are 10% cheaper for you for three days, and a villager brings you a gift. See Defending a village above
- **New: the building platform.** Your legs spread into a 3 by 3 pad under your feet that stays put in the air: build from it, raise it, lower it and slide it a block at a time, and take it in with a soft landing. 1 energy, then 0.3 a second
- **New: `/nanoworld base`** for operators: the size and spacing rules for bases, or bases off

### 1.9.0: form to form, the trident, and water
- **New: form to form.** Press another form's key, do its move, or pick it on the power wheel, and you switch straight to it, without stopping as yourself in between: from a block or mob disguise straight to the scout swarm, another mob or thrusters, from thrusters straight to the swarm or the ball, and so on. In the air you go straight to the forms that work in the air; the shield wall and the bridge come in first (a bridge stays up under anyone standing on it until they step off). The power wheel shows every form you can go to, and greys out the rest with the reason. See Form to form above
- **New: the trident inside.** Pick it for the empty hand's right-click: hold to ready it, let go to throw. It always comes back, straight into your nanites, and another right-click calls it back sooner. See What's inside you above
- **New: Riptide works.** Soak it from a book, or take in a trident that has it. In the rain, sprint in mid-air to swim through the rain; underwater you swim much faster and leap out like a dolphin. See Riptide: water powers above
- **New: gather water.** With Riptide, gather the rain falling on you or the sea you look at into water you hold (the U key, or the power wheel). Shape it into a ball, a floor, a wall or a pillar, set it as solid water you can stand on, or throw it to put out fires and hurt blazes and endermen
- **New: the rain wave and the rain curtain.** With Riptide in the rain, the bridge's wave is rain water and goes faster, and the shield wall is a curtain of rain that puts out fire and stops fireballs
- **New: cruise and boost.** On thrusters, sprint twice and you fly on by yourself at about 19 blocks a second for 1.75 energy a second, steering by looking (tap sprint or press back to stop). On the glider, sprint twice for a steady glide. As the scout swarm, sprint while going forward to boost: about 12 blocks a second for 1.5 energy a second (sprinting used to go 10 for nothing extra)
- **New: flight time left.** Flying on thrusters or as the swarm, the number by the energy bar is about how many seconds you can keep going; at 10 seconds the bar blinks amber with a soft beep, at 5 with a sharper one. A switch on the powers screen brings back the plain number
- **New: Simple controls,** for a trackpad and one hand on the keys. See Simple controls above
- **New: tap the wheel key** (Left Alt) quickly and it uses the last power you picked on the wheel again; its icon shows small above the energy bar. A switch on the powers screen turns it off
- **New: a power that doesn't go says why** ("Nothing close enough to blast", "Not charged enough yet", "Too far to grab", "No room to climb up here"...), and the energy bar blinks along with "Not enough energy". The kinetic blast keeps its charge when there's nothing to hit
- **New: the swarm shot's aiming mark.** With an empty hand, a mob a swarm shot would hit gets a thin cyan frame; from 32 to 64 blocks it's grey, with the distance
- **Getting started is clearer:** holding the Nanites item says to right-click; the powers screen says how to craft nanites and Seed Nanites before you have any (its switches say "needs nanites"); your first copper says what it makes, and your first Seed Nanites what they're for; the Seed Nanites recipe shows up for any copper and when you kill a nanite mob; nanite mobs' drops sparkle as they fall; the first scan explains its colours, and looking straight at a box shows its ore; and in creative, where jumping twice is the game's own flying, jumping three times lights the thrusters
- **Quieter:** `/nano help` is short (`/nano help all` lists everything), the key-clash message shows once for each set of shared keys, the "take it in" hint shows for 10 seconds the first time you hold each kind of thing (and never above a form's own controls), the nanite blade says once that it wears down a sword you carry, and the power wheel hides the chat while it's open
- **Clearer controls:** hints in the corner for the water powers and the elytra boost, a key for gathering water (U), labels on the Inside you page's switches (and Keep items with nanites on the powers screen too), scrolling that behaves on a trackpad (a step for each notch's worth), and a power wheel that only uses what's under the pointer. The bridge's wave view is now off unless you switch it on
- **Fixed:** riding the bridge's wave in first person, the cubes in front of your eyes washed the screen cyan (they fade out near your view now); the grapple arm could grab a mob already within your reach, like a villager you meant to trade with; the elytra boost only worked with the empty hand's right-click set to the grapple arm; and carrying Seed Nanites' blocks (or holding water), a click could also fire a swarm shot or let out a kinetic charge

### 1.8.0: taking things in, you are the shape, and your look
- **New: take things into your nanites.** Hold the crouch key and press the suit key (N) with a tool, a weapon, a shield, a shulker box or an elytra in your hand. One of each kind fits; a second of a kind swaps. Your empty hand then digs, chops and fights with what's inside, and armor you wear counts as taken in. See What's inside you above
- **New: use what's inside.** The empty hand's right-click can draw the bow, load the crossbow or raise the shield inside. A mace inside makes the superhero landing a real smash with a crater, a spear inside turns your jab into a spear's, an axe inside knocks shields down, an elytra inside turns the glider into elytra flight with a boost that bursts into a digital firework, and a shulker box inside is a pocket you carry
- **New: enchantments both ways.** What's inside lends the nanites its enchantments, and the nanites lend theirs to what's inside and to the armor you wear. Now and then one of them grows a level by itself
- **New: you are the shape.** Ride the bridge as the crest of a wave, stand inside your shield wall, and say it big as a drone show you can read
- **New: the Your look page,** with a turning preview of you: where things inside show on your body, the suit's style, the mask, night vision, armor colors, the nanites' shape and the firework's picture
- **New: watch it happen.** Taking things in and out, an enchantment growing, and the mace head growing as you fall all have their own animations that everyone nearby sees
- **New: nanite shots hit what an arrow would:** end crystals, shulker bullets, fireballs, wind charges, targets and bells
- **New: Lowest quality** for slower computers
- **Fixed:** see-through blocks turned solid when you walked through them as Seed Nanites, and the chameleon showed sky-blue patches in tall grass
- Support for running alongside Skin Deep has been taken out, because of compatibility issues

### 1.7.0: every nanite mob has an ability, and shield wall fixes
- **New: an ability for every nanite mob.** Each kind does what that animal or monster already does, made better by its nanites: chameleon wool, a pig that roots up nuggets, a cat's nine lives, an enderman that throws its block and pulls you off your pillar, a zombie that won't stay down, potions and fireballs that split in three, and more. See Nanite mobs above
- **New: make nanite mobs yourself.** Use Seed Nanites on a mob; nanite spawn eggs for every mob in the Spawn Eggs tab; two nanite parents have a nanite baby
- **New: Nanite Milk** from a nanite cow: takes away only bad effects
- **New: take your nanites out from the power wheel or the powers screen.** "Take nanites out" on the wheel, or the button on the powers screen (click it twice). You get back the same Nanites item that went in, its name too, carrying your suit's enchantments and any kinetic charge. Right-click it to take them in again (`/nano expel` still works too). With them out, it's plain Minecraft: none of the mod's keys or gestures do anything, and your energy stays as it was. Taking them out and back in gives nothing for free: your energy is as you left it, and nanites taken out while chilled keep thawing, just far more slowly out of you (a whole chill would take about 10 minutes in your hand, 30 loose in your inventory, 50 in a bundle or shulker box there, an hour in a chest). Put back in, they carry on at the usual speed from wherever they got to
- **Changed: no free nanites in survival.** A new survival world doesn't start you with a Nanites item any more: craft one. In creative you still get one the first time you join (`/nanoworld starter off` stops that too)
- **Fixed: the shield wall in first person.** Raised again soon after somewhere else, it showed up back where the last one stood (smaller, and off to one side)
- **Fixed: the shield wall had holes.** Raised while walking, your body reached into the next block and the wall left a gap there (you slid into it). A mob standing in front, or even an arrow lying there, left a gap too. Now it goes up past your body, a mob in the way is shoved out behind it, and arrows and drops don't count

### 1.6.0: nanite mobs, arrows through you, the cold, and Minecraft 26.4
- **New: nanite mobs, and the Nanite Swarm.** Mobs partly made of nanites, each kind with a trick of its own (and a way to beat it), and a new mob: a cloud of grey cubes in deep caves. Nanite things turn up in chests too. See Nanite mobs above
- **New: arrows pass through you.** An arrow that reaches you opens a hole in your cubes, flies on through and out the other side, and the hole closes behind it (suit on or off; not as a ball or a disguise). 4 energy an arrow. Tridents, Tracker Arrows and Nanite Arrows still hit
- **New: the swarm shot.** Punch a far mob with an empty hand: a ball of your nanites locks on, follows it, stings it for a second as a tiny swarm (2 hearts in all) and flies back into you, bringing anything lying there. No cooldown: 4 energy a throw, up to 5 out at once
- **New: cold.** Snowballs, a Stray's arrows and powder snow (and on 26.4, a Frostbite's ice balls and freezing touch) chill your nanites for a moment, and the big reshaping powers stop until you warm up. Frost on your cubes and a snowflake bar show it. Mobs with hands throw snowballs at a nanite body: every nanite one, and about one in four plain ones. Snowballs stack to 64, and `/nanoworld chill off` turns cold off for a world. See Cold above
- **New: Naniteball and Nanite Arrow.** Their nanites eat at what they hit (see Nanite gadgets)
- **New: slip through any gap** a block leaves: a slab or a stair turned so you can see past it, the sliver round a chest, a cauldron's legs
- **New: the grapple arm grabs mobs.** Right-click a far mob with an empty hand and your arm shoots out, grabs it and reels it in to just in front of you (up to 32 blocks away). Big, heavy mobs like iron golems and wardens don't budge, and it leaves bosses, other players' pets and mobs on a lead alone
- **The grapple arm squeezes:** a hostile mob it holds takes a little damage the whole time
- **New: death messages** for the mod's own kinds of damage: "was eaten by Alex's nanites", "was stung to death by Alex's nanite swarm", "was crushed in Alex's grapple arm", "was blasted apart by Alex's kinetic charge", "was flattened by Alex's landing" and more
- **New: Minecraft 26.4 ("Deep Freeze"), and NeoForge.** 1.6.0 comes as three files with the same powers: Fabric for 26.4, Fabric for 26.3, and NeoForge for 26.3 (the Frostbite's ice balls and freezing touch are 26.4 only: it's a 26.4 mob)
- **Fixed:** a few key names in Controls were too long and ran into the key buttons (in some languages, several of them); they're shorter now, in every language
- **Skin Deep:** the 26.3 file still works with Skin Deep 0.7.0 as before, and if another version of Skin Deep is installed, the first world you join says so in chat (there's no Skin Deep for 26.4 yet)

### 1.5.0: works with Skin Deep
- **New: Nanotech Body and Skin Deep (sh4de0's mod) can be installed together.** One body at a time: while Skin Deep's swarm is on, it's in charge of your body (our cubes step aside and our powers wait), and while you're in a Nanotech form, its swarm waits. Its swarm also works properly now with our cube look on
- **Nanites unlock Skin Deep's big powers.** Without nanites you get its basics (the swarm, the cube, squeezing through gaps, soft landings). Mob forms, the boat, wings, blocks and water, transfer, carrying and the rest need nanites. Open in creative, or for everyone with `/nanoworld skindeep open`. If it's nanites a power needs, the game says so
- With Skin Deep installed, four keys move off its letters: scan pulse K, size U, emote Y, decoy M. The powers screen has a short "With Skin Deep" part
- Without Skin Deep, nothing changes
- Made for Skin Deep 0.7.0 (Minecraft 26.3) only; Nanotech Body isn't affiliated with Skin Deep
- Includes everything in 1.4.0

### 1.4.0: suit colors
- **New: pick your suit's colors.** On the powers screen, under Suit colors: one color for the plates (the armor pieces, the mask and the gauntlets) and one for the lights (the light lines, the eye slits, the glow and the heads-up display). Each can be the suit's own (graphite plates, nanite-cyan lights) or any of the 16 dye colors. Everyone sees your colors, on any server with the mod, and your game remembers them
- Suited up, the light between your cubes takes the lights' color too
- Includes everything in 1.3.0

### 1.3.0: in six more languages
- **New: the mod speaks Spanish, Portuguese, German, French, Russian and Simplified Chinese.** Every word it shows (the power wheel, the powers screen, the control hints, `/nano help`, item names and tooltips, chat messages and subtitles) follows the game's own language setting. Spanish is used for every Spanish the game offers, Portuguese for Brazil and Portugal, German for Germany, Austria and Switzerland, and French for France and Canada. Any other language still shows English
- The translations were made with the help of Claude, an AI assistant. The names of blocks, mobs, enchantments and keys were matched to the game's own words in each language, and every screen was checked in the game for words that don't fit. If something reads wrong in your language, please say so on GitHub (Issues): corrections are welcome
- `/nano help` keeps two short powers on one line only when they really fit across the chat
- Includes everything in 1.2.1

### 1.2.1: the mod's own pictures
- The Tracker Arrow (in your hand and in flight), the Nanite Brush, the suit's pieces in the armor slots and the nano tool in the hotbar have new pictures, drawn from scratch for this mod. They used to be the game's own pictures, recolored
### 1.2.0: everything is made of nanites
- **New: five more nanite gadgets.** Glow Nanites (patches of nanite light like LED panels, with a cool white light unlike a torch's, and dimmable), the Nanite Digger (fill it with Seed Nanites and it digs a 3 by 3 tunnel, the blocks turning into nanites and dissolving in a wave), trackers (a dart, an arrow and a tag that make a creature show through walls, only to you, the tag for good), the Nanite Brush (repaints wool, concrete, glass and the like in the dye in your other hand) and the recall vials (a one-use tonic that takes you home to your bed, and a vial that takes you to a hub you choose at once, with 10 seconds to go back). See Nanite gadgets above
- **New: three nanite gadgets.** Nanite Foam (throw it and it swells into a lump of hard foam that plugs water and lava, traps a mob in a shell and crumbles after a minute), Mending Nanites (hold the flask and hold right-click to knit a worn tool or piece of armor in your other hand back together) and Medical Nanites (capsules that clear harmful effects and heal). See Nanite gadgets above
- **New: jump switches the boat.** The boat still comes by itself at the top of water, but now pressing jump gets you out of it to swim as yourself, and it stays out of the way for the rest of that swim. A quick tap of jump brings it back (holding jump to swim up doesn't), and once you're out of the water it's back to coming by itself
- **Fixed: the boat not coming when you swim up to the top.** Coming up from under the water (or treading water), the boat started low in the water, the game took that as you diving, and it turned straight back into you, again and again, so it seemed to stop working. A new boat now floats up to the top first; only crouching (or being held under the water) makes you swim
- **Fixed: the boat not showing up after you died.** Coming back after dying (or from the End), the boat could stop showing up for as long as you'd played before, and the chameleon and the automatic bridge could stay off until you right-clicked a block. Everything works straight away now
- **Fixed: thrown blocks and water hanging in the air.** What you throw with Seed Nanites stopped short of whatever it hit, so after a fast fall it was often left a block or two up in the air (a wide, flat piece hung highest). Now blocks land right where they hit: on the ground, or against a wall where they hit it. Water pours down to the ground, and a flower or a torch where a block lands pops off
- **Fixed: Seed Nanites from in the water or in leaves.** In the water, they went into the water instead of the block you were looking at, and you couldn't lift your own blocks from there; inside leaves, the leaves around your head were all you could aim at. Now it's the block you look at, and lifting and setting down work from there too. (From the shore, aiming at a pond's bottom still puts them in the pond)
- **Fixed: thrusters that wouldn't light.** Two quick taps of jump now light them, wherever you are in the jump (before, the second press had to be held a moment, so a quick double tap did nothing). Only right above the ground, about to land, does the second press still have to be held, so hopping along never lights them by accident
- **Fixed: the grapple arm grabs leaves again.** Since you can slip through leaves, the arm reached straight through them to the trunk; now it grabs the leaves and pulls you up onto the canopy. You can still stand on leaves and crouch to sink through
- **Fixed: a seeded flower dropping and coming back.** Lifting seeded dirt with a seeded flower on it (or a seeded torch on the side of a seeded block) knocked the flower off as an item even though it was lifted too, and it came back when the mass was set down: a copy. Lifted and set-down blocks now all go at once, so nothing that's lifted drops. And a seeded flower (or torch, or anything that needs something under or behind it) won't go down where it can't stay, like a flower on stone: you keep holding it and it says so, instead of it floating there until something knocks it off
- **New: your other hand grabs what you dig.** Break a block with your bare hand and your other arm darts out as a chain of cubes, catches the drop in mid-air and pulls it in, straight into your inventory, along with the Seed Nanites that drop out of a seeded block and anything that comes off with it, like a torch on its side (with a full inventory it drops the usual way). Digging is exactly as fast as before: the item is yours the moment the block breaks, and the arm is only the look of it, so it goes straight on to the next drop when you dig fast
- **New: the Nanite Magnet** pulls Seed Nanites back out of a block or a pond, and a little of what they were made of drops out (see Seed Nanites above)
- **Seeded sand, gravel and concrete powder keep their nanites when they fall,** whether you set them down in the air, throw them or dig out what's under them, and a piston carries them along with the block
- **The third-person camera no longer ends up inside your head or jumps around** when you slip through bars, a door or a hedge: it looks past what you're slipping through, and glides in and out instead of jumping
- **The sparkles and streams on seeded blocks run on the game's clock:** they pause with the game, and old sparkles no longer pop up again out of nowhere now and then
- **New: suit enchantments.** Hold an enchanted book and press N: your nanites soak it up, and every enchantment works on the part of you that does that job: armor ones on the suit, tool and sword ones on your empty hand (Efficiency, Fortune, Silk Touch, Sharpness, Fire Aspect, Looting, Sweeping Edge...), mace ones on the superhero landing, bow and crossbow ones on the kinetic blast (see Suit enchantments above). Ones that clash (Sharpness and Smite) are all kept, and the power wheel's new pages switch which one is on. You can enchant the Nanites item too, at an anvil, an enchanting table or on a crafting table with books, and it all goes in when you absorb it
- **You can see your nanites doing the work.** Walk up a step and your legs pour up its face, front foot first; walk off an edge and your feet reach down to the ground below. Hills, stairs and caves all show it, and no part of you ever shows inside a block
- **Slipping through is real.** At iron bars, fences, gates, grates and doors with holes, your cubes squeeze through the gaps (and over the top) and fill back out on the other side. The scout swarm funnels through holes and bars the same way, and thrusters can stream through bars too
- **Seed Nanites are as small as the body's.** A lifted block breaks up into grains of its own colors that swarm where you look, settle back grain by grain when you set it down, and splat when you throw it. Water goes up as drops and pours down in a stream. Your own walls part like a curtain to let you through, and your own water ripples under every step
- **Every power is made of nanites, not light.** The glider sheds wisps and ripples, the boat bobs and leaves a wake of foam, the grapple arm is a chain of cubes with a claw, the kinetic blast is a cone of nanites that flies back into your fist, thrusters spray them, the shield wall breathes and dents where arrows hit, the ball's skin ripples, squeezing is a crawling blob, the scan is a ring of nanites that races out and comes back, and dying ends with your last nanites drifting off instead of a puff of smoke
- **The world reacts.** Your bare hand breaks blocks into their own grains, and running, landing and pushing through leaves kick up bits of the real ground and leaves
- **Less glare:** the glow is softer, a hit knocks off a chip of cubes instead of half your body, and the light trails and rings are gone
- Includes everything in 1.1.0

### 1.1.0: smoother moves, and Seed Nanites
- **New: Seed Nanites.** A second nanite item that goes into blocks and water instead of into you (see Seed Nanites above). Lift what you put them in with an empty hand and right-click: it floats where you look as a mass of cubes made of those blocks. Set it down (it glides into place and turns square), pour water into a hole, throw it at mobs, or send it home. Your own nanite walls open to let you through and close behind you, and your own nanite water holds you up. Only the one who put them in can move them, and only with nanites in them too
- **Energy barely runs down now.** Every cost is a small fraction of what it was (thrusters 1 a second instead of 4, a decoy 8 instead of 25), and the bar refills four times as fast: empty to full in five seconds, half a second after you stop
- **Changing form blends.** No more burst of loose cubes: your cubes flow straight into the new shape in about a fifth of a second, and the form sounds are quieter
- **Forests and mountains go like plains.** You flow up a block as you walk, without jumping, and up two when you run (or push into a ledge for a moment), and a jump at a two-block ledge pours you up over its edge. The ball rolls up steps too. The wall climber only grabs walls too tall to flow up, and the glider only opens over a real drop, so neither goes off while you're running over rough ground. Crouch for ordinary steps
- **Slip through:** walk into iron bars, chains, fences, gates, copper grates, leaves, or a door or trapdoor with holes in it, and your cubes stream through the gaps to the other side. Crouch still on a trapdoor or leaves to sink through. Solid doors still stop you
- **A soft landing instead of the cushion's puddle.** A big fall is soaked up in a quick dip with a ripple of cubes, and you keep going: no more stopping to pull back together
- **The bridge goes where you look:** up to 28 blocks (it was 10), over water and lava, and as a ramp up or down to the spot you're looking at. Grass and flowers it covers come back after. It waits while other players are on it, and its key (if you set one) pulls it in again
- **The ball is faster and easier to steer,** even in the air, and holding jump makes every bounce higher than the last, up to over 20 blocks
- **Thrusters wait for a held second jump,** so jumping around doesn't light them by accident (one press still lights them from a glide), and the jets catch you the moment they light
- **Form names** for the everyday forms (gliding, climbing, the ball, thrusters and back to your body) show the first couple of times, then stay out of the way
- Includes everything in 1.0.0

### 1.0.0: the full release
- **Energy in survival.** Powers now run on nanite energy in survival, with the costs above, a bar over your hunger, and the power wheel showing costs. Creative (and `/nanoworld costs off`) keeps everything free
- **Fair tools and suit in survival.** Bare-hand tools copy the best tool or sword you carry (enchantments and all) and wear it down; with none, they're stone-level. The suit is gold-level armor and doubles your air in survival
- **World rules:** `/nanoworld costs on|off` and `/nanoworld starter on|off`, alongside the power switches
- **The recipe** uses a diamond and a redstone repeater instead of a netherite ingot and a comparator, so you can make nanites before the Nether
- **"Out of energy"** says so when a power ends that way, with its own sound; "not enough energy" says how much it takes
- **Shared keys:** the first world you join says which keys another mod uses too, with a link to change them (`/nano keys`)
- **Mod Menu:** its Configure button opens the powers screen
- **The superhero landing's view dip** follows the game's View Bobbing setting
- **Open source** under the MIT license, plus a new icon, a real description, and the right version ranges for Fabric Loader and Fabric API
- Includes everything in the test builds below

### Test build 0.31.0: moves that flow, and world rules for servers
- **Glide into a wall and catch it.** Gliding into a tall wall while holding forward grabs it with the wall climber, so you can glide, grab and climb in one go (without holding forward you slide down it, the way you used to). Leap off with jump, and jump again to glide away
- **Bowling.** A ball that's charged up (it soaks up hits like any form) and rolls hard into a mob lets the kinetic blast out into it, aimed at what it hit. Roll into a crowd of zombies at night
- **World rules for servers.** Whoever runs a world (an op) can switch powers off for everyone there: `/nanoworld decoy off` (or `all`), and `on` to allow them again; `/nanoworld` on its own lists what's off. Handy on a server with friends (no decoys in a PvP arena, say). The powers screen shows those switches marked "(world)" and you can't flip them, and the power wheel leaves them out
- **New to the powers?** Until you've opened the power wheel once, your own body's corner shows where to find everything: I for the powers screen and Left Alt for the wheel
- Includes everything in 0.30.0

### Test build 0.30.0: the power wheel
With this many powers, players of ability mods keep the ones they use on a wheel instead of learning a key for each. The wheel mods don't work on 26.3 yet (it changed how keys and the mouse work), so Nanotech Body has its own:
- **Hold Left Alt** and everything you can do right now sits in a ring around your crosshair: the forms you can change into from where you are, and the powers that work on top of the form you're in. Point at one and let go of Left Alt to use it. Or tap Left Alt, and the wheel stays open until you click one
- **What won't work right now is greyed out**, and pointing at it says why ("Jump first: it opens in the air", "Face a tall wall, right up close", "Take some hits first to charge up")
- **It teaches the quick way.** Pointing at one also shows how to do it without the wheel (its gesture, or its key), so you can pick up the shortcuts as you go
- **It follows your form.** As a ball it offers standing up, a decoy and giant or tiny; on a wall, letting go and the grapple arm; looking at a cow, copying it (with the cow's spawn egg as the picture)
- **You keep moving while it's open.** Only the camera holds still, so you can pick thrusters mid-run
- A few things are easier from the wheel: tiny without holding crouch, and a shield wall that stays up until you pick it again (or press Z), which is handy with a controller
- The control hints end with a reminder of the wheel's key, and so do /nano help and the message when you absorb the nanites
- **The shield wall soaks up shots.** Arrows and other shots that hit your wall now add to your kinetic charge, as if they'd hit you. Block a volley, pull the wall in and blast back
- Includes everything in 0.29.0

### Test build 0.29.0: your keys, your way
Reading up on how people play with ability mods kept turning up the same two complaints: gestures that go off by accident (like double-tap-W sprinting, which the game itself now lets you switch off), and running out of keys. So:
- **Every gesture can be switched off.** On the powers screen (I), under Gestures: double-tap crouch (copy or disguise), sprint + crouch (ball), crouch + jump (swarm), jump twice in the air (thrusters), jump while falling (glider), crouch + punch (kinetic blast), crouch at an edge (bridge) and jump at a wall (wall climber). Switched off, that power only starts from its own key. Getting back out works the same as always (a double tap to change back, a tap of crouch to stand up from the ball, and so on)
- **Every power has its own key now.** Eight new keys in Controls, under Nanotech Body: copy or disguise, ball, scout swarm, thrusters, glider, kinetic blast, bridge and wall climber. They start out unset so they don't clash with anything: set the ones you want. "Keys for every power..." on the powers screen takes you there. Handy with a gesture switched off, or with a controller mod
- From a key, a few powers work in more places: the ball rolls up from standing still (no sprint first), the glider opens the moment you're in the air (no fall first), thrusters from the ground give you a hop and light up, the kinetic blast needs no crouch, and the wall climber grabs the wall from the ground
- The control hints show a power's key instead of its gesture when the gesture is switched off
- Includes everything in 0.28.0

### Test build 0.28.0: powers on top of forms
Powers now stack with forms wherever it makes sense: a power works in a form unless the form takes away what the power needs (your hands for the tools, a body for the decoy, a free crouch key for the blast).
- **Bare-hand tools** work squeezed into a gap (dig on ahead) and as a mob copy too, on top of a wall, thrusters and the grapple like before. In first person you now see your tool arm while you dig in any of them
- **Decoy**: send one out while gliding, on thrusters, on a wall, on the grapple, as a ball or squeezed. It drops to the ground and runs (nanites land softly, so the fall doesn't tear it apart). It needs room for a whole you where you are, or you'll see "No room for a decoy here"
- **Giant and tiny**: press J while gliding or on thrusters. A giant who rolls up is a boulder (and a tiny you is a marble). A giant's glider, ball and wall climber are now drawn giant too (before, only the hitbox was). J brings you back to your own size from any form. (On a wall a bigger you won't fit, so J does nothing there)
- **Chameleon**: hold still on a wall for a moment and you blend into it
- **Kinetic charge**: every form soaks up hits now (a ball, a climber, a glider, a mob copy). Let it out with crouch + punch on thrusters or gliding too, not just on the ground
- **Superhero landing**: come down out of the sky on thrusters or the glider holding crouch. The drop over your last 3 seconds of flight sets how hard it hits, the way a fall's height does
- **Control hints**: while you're in a form, the top-left corner lists what your keys do in it right now, including the powers that work on top of it. In your own body it only shows up when something's worth knowing (your decoy is out, you're a giant, you're charged up). Switch it off with Control hints on the powers screen, or `/nano hints off`
- Includes everything in 0.27.0

### Test build 0.27.0: a powers screen, and fixes from a big test pass
- **New: the Nanotech Body screen.** Press **I**, or press Esc and click **Nanotech Body** in the top-left corner of the pause menu (or type `/nano menu`). Every power has an on/off switch, and pointing at one shows how to start it and what it does. The look settings are there too: cube body, form names, shimmer, glow, close-up detail, climbing view, cube hands, cube armor, cube size, quality and mannequins. Everything still works through `/nano` as well
- **The shield wall key is now Z** (it was G). In 26.x, G is the game's own Quick Actions key, so G did two things at once; R was the other choice, but the Iris shader mod reloads shaders on R. If you've already played, your key stays G until you press Reset next to it in Controls (under Nanotech Body)
- **Crouch spam does nothing now.** Tapping crouch over and over at a friend (the Minecraft hello) used to copy their skin, or turn you into the block behind them. Only a clean double tap counts now, so a double tap takes effect a moment after the second tap (about a third of a second)
- **Stopping at an edge stops you.** Sprinting up to a drop and crouching to stop at the edge used to roll you up into a ball and off the edge. Now, at a drop of 2 blocks or more (or lava), crouching just stops you the way it always has. On open ground, crouching while sprinting still makes the ball
- **The chameleon waits while you build.** Crouching while you place blocks no longer blends you in and out between blocks (with its sound every time). It waits until 3 seconds after you last placed a block
- **No name popping up for every fall.** The cushion catches every fall of more than 3 blocks, and it used to show "Cushion" and then "Cube form" each time. Now it just happens
- **Giant and tiny last through more.** The glider, the cushion, the wall climber, thrusters and the grapple arm all keep your size now (before, they brought you back to your own size)
- **Absorbing the nanites tells you which key opens the powers screen**
- Fixed: raising a shield wall or a bridge while your decoy was out made the decoy vanish without a trace. Now it keeps running
- Fixed: the boat could form under water (when you dived in). Now it only forms floating at the top, and crouching or diving turns you back to swim down
- Fixed: a giant's decoy was your normal size; now a giant sends out a giant and a tiny you sends out a tiny one. The decoy also keeps up with you when you're faster or slower than usual (speed effects)
- Checked in this pass, all working as cubes: sleeping in a bed, riding a horse, a boat and a minecart, swimming, crawling, an elytra, a shield, a bow, eating, a ladder; dying with everything going at once (a giant with the decoy out and a charge built up) comes back clean; spectator mode; going to the Nether as a giant with the decoy out; switching powers off while they're in use
- Includes everything in 0.26.0

### Test build 0.26.0: giant and tiny
- **Press J to spread your cubes out into a giant, two and a half times as tall.** Your cubes stay their own size and spread apart, so you're see-through. A giant takes longer strides, steps straight up a block without jumping, jumps higher, reaches 2 blocks farther, lands bigger falls safely (up to 8 blocks) and hits harder (half again as hard, with more knockback). The camera pulls back to fit you
- **Crouch and press J to pack them into a mini you,** not half as tall and a quarter slower. You fit through holes a block high
- **Press J again to go back to your own size.** Changing takes a little over half a second. Growing needs room: under a low ceiling you'll see "No room to grow here"
- Giant and tiny are for your own body shape: changing into any other form brings you back to your own size first. Your size is kept when you log out, and dying brings you back to your own size
- Sounds: a deep swell as you spread out, and a falling tone with a snap as you pack in. A label shows your size
- The key is in Controls, under Nanotech Body. `/nano power size off` switches it off. It's in `/nano help`
- Includes everything in 0.25.0

### Test build 0.25.0: the decoy
- **Press H and half your cubes step off as a copy of you that runs off the way you're looking.** It has your skin (or the one you've copied), your name over its head, and copies of what you're wearing and holding. It sprints, jumps up steps, and turns away from walls, big drops, water and lava
- **Monsters go after it instead of you:** the ones already after you, any others near you when it sets off, and the ones it runs past. While it's out, mobs more than 4 blocks away can't make you out (one right next to you still can)
- **You're see-through until it comes back:** half your cubes are gone (your skin's outer layer goes too), and your name tag moves over to it. In first person your arm is see-through too
- **It comes back after 12 seconds, when you press H again, or when it's torn apart** (it has 10 hearts). It falls to pieces where it is and its cubes stream back to you through the air, so whatever was chasing it is left over there. Changing form doesn't bring it back, so you can climb or roll away while it keeps them busy
- What it holds is only a copy, for show: it never drops anything, and nothing of it is saved with the world
- Sounds: a rattle of cubes pulling apart as it sets off, and a rush of cubes as they fly back. A label shows when it goes and when it's back
- The key is in Controls, under Nanotech Body. `/nano power decoy off` switches it off. It's in `/nano help`
- Includes everything in 0.24.0

### Test build 0.24.0: the kinetic charge
- **Hits you take charge your cubes:** hits from mobs and players, arrows, explosions and falls all count (burning, drowning, starving and cactus don't). About 10 hearts' worth of hits fills it. A "Charge" label shows how full it is after each hit
- **Your light shows it:** the glow between your cubes turns from cyan to violet and gets brighter as it fills. Once it's full it pulses and cubes all over you flicker violet. You keep the charge until you let it out (it doesn't fade), but dying loses it
- **Crouch and punch (at a mob or at the air) to let it out as a blast in front of you,** in a wide cone about 100 degrees across, out to 3 blocks with a little charge and 8 blocks when full. Anything right up against you gets it too, even off to the side. Mobs are thrown back and up: at full charge the ones in front fly about 15 blocks. Monsters are hurt too, more the fuller the charge and the closer they are (up to 8 hearts at point blank when full). Animals, villagers and pets are only pushed, and other players only get hit where players can hurt each other. Anything behind you isn't touched
- It takes at least a tenth of a charge to let out. Punching a block while you crouch doesn't let it out, so you can still dig while crouching. Your body flashes violet as it goes, with shock rings and violet dust out in front
- Sounds: a hum that climbs higher with each hit as it charges, a bright chime when it's full, and a deep boom for the blast
- `/nano power kinetic off` switches it off. It's in `/nano help`
- Includes everything in 0.23.0

### Test build 0.23.0: the superhero landing
- **Hold crouch as you land a fall of more than 4 blocks and you slam down:** you drop onto one knee with your fist on the ground, your legs burst out across the ground as a ring of cubes, and stream back into you a moment later. You hold the pose, look up, and stand. No fall damage
- **The shockwave throws everything near you back and up off the ground,** out to 3 to 7 blocks depending on how far you fell (14 blocks reaches about 5 and a half). Monsters are hurt too, more the closer they are (up to 4 hearts from a big fall). Animals, villagers and pets are only pushed, and other players only get hit where players can hurt each other
- In first person your view drops as you land. Walking off cuts the pose short. A heavy thud and the rush of cubes going out across the ground
- Without crouch, a big fall is the same cushion splash as before. A short fall with crouch is just a fall
- `/nano power landing off` switches it off. It's in `/nano help`
- Includes everything in 0.22.0

### Test build 0.22.0: the chameleon
- **Crouch and hold still for a moment (about a second and a half) and you fade into whatever is behind you,** from your feet up. Every cube takes on the part of the world right behind it: in front of a brick wall your cubes show the bricks, lined up with the real ones; against grass they show grass; against the sky they show the sky. Up close the cubes wear the real block pictures, shaded like the real wall (darker where it meets the ground); things farther off are matched by color and haze
- **It works from every side at once:** each person looking at you works it out from where they stand, so walking around you doesn't give you away. Your shadow, name tag, glow and anything you hold or wear go too, and it works in a copied skin as well. What gives you away: the edges where two different blocks meet behind you, a mob or player standing behind you (you show the wall, not them), and the moment you fade in or out
- **Mobs more than 4 blocks away lose you,** even ones already coming for you (a zombie chasing you from 20 blocks stops and wanders off). One closer than that still makes you out, and if it hits you, you're back in view
- **Moving, jumping, standing up, swinging, using an item or getting hurt ends it:** you come back into view from your head down in a blink. Crouching while you build doesn't set it off (every swing starts the count again)
- Sounds: a soft shimmer as you fade in, a quick one as you come back. A "Chameleon" label shows when it starts
- `/nano power chameleon off` switches it off. It's in `/nano help`
- Includes everything in 0.21.0

### Test build 0.21.0: mob copy
- **Become a copy of a mob: look at one up to 16 blocks away and double-tap crouch.** Your body bursts and flows into a copy of it made of your own cubes, and once every cube is in place it simply *is* that mob (no cubes, no light, no name tag over your head). Its kind, its size and its look all come along: a cold cow is shaggy and orange, a pink sheep is pink, a librarian keeps their job, a baby stays small, and a named mob keeps its name (shown when someone looks right at you, like a real one)
- **Mobs of that kind take you for one of their own:** copy a zombie and zombies walk right past you; copy a creeper and creepers don't blow up next to you. Two exceptions: one you hit knows it's you (and fights back), and one that was already after you and watched you change still knows. Other kinds aren't fooled (a skeleton still shoots a zombie)
- **You have its size:** a chicken walks through a gap one block high and sees from a chicken's height; a spider won't fit in a corridor one block wide ("No room to become that here"). Anything up to the size of an iron golem can be copied (not ghasts, ravagers or bosses)
- **It sounds like it:** getting hurt makes that mob's hurt sound, and now and then it makes its own noises, like the real thing (not while you sneak)
- **You're still you:** you move, fight, dig and use items as usual. What you hold and wear shows on mobs that have hands (a zombie copy with your sword and helmet). Your armor still protects you, and the cushion still saves you from falls (without the splash). While you're a mob, the other shape-changing powers don't start, and water doesn't turn you into a boat
- **Change back: double-tap crouch while looking away from any mob.** Double-tap at another mob to become that one instead. In first person you have no arm (the mob has none to show)
- `/nano power mobcopy off` switches it off
- Includes everything in 0.20.1

### Test build 0.20.1: no more getting stuck in walls
- **Changing shape next to a wall no longer gets you stuck in it (or suffocates you).** A few shapes are wider than you are: the ball, the block disguise and, most of all, the boat. The game doesn't push a player out of a wall when they get wider (it does for mobs), so changing right next to one left you partly inside it, and a ball pressed into a wall couldn't get out at all. Now the body steps aside a little (never more than about half a block, and never through anything) to where the new shape fits before it changes
- **No room for the new shape close by: it doesn't happen.** A block disguise or a ball in a spot too tight says "No room to change shape here"; dropping into a water channel one block wide just has you swim, instead of jamming a boat into its sides
- **Changing back under a low ceiling:** you come back crouching straight away, instead of standing up into the ceiling for a moment first
- Includes everything in 0.20.0

### Test build 0.20.0: the grapple arm, and fixes from play-testing
- **The grapple arm: right-click a far block with an empty hand.** Your arm shoots out as a strand of its own cubes (thinner the farther it reaches, with your hand still a hand at the end), grabs the spot with a clank, and reels you in at up to 20 blocks a second, easing off at the end. It reaches 32 blocks
- **Where it takes you depends on what it grabbed:** the top of a cliff or a ledge pulls you up and over the edge onto it; the middle of a wall pulls you up against it and the wall climber takes hold; the top of a block puts you on it. Jump to let go (you keep flying with the speed you had), crouch to just let go. Nothing pulls you down while it holds you, so no fall damage from it. Right-click another block while it pulls to grab that instead
- It only fires when a right-click wouldn't do anything else: a shield, food or a bow in your other hand works as always. First person shows the strand running out from the corner of the screen; the strand has a soft light, and the hand flashes when it grabs
- **Nano tools hit much harder:** the blade now hits like a netherite sword (8) with no wait between full-strength hits (it was a diamond sword's 7 with a long wait, so clicking fast barely hurt). A zombie goes down in three hits
- **The tool stays when you pick things up:** while your empty hand is a tool, things you walk over go into other slots (if your hand's slot is the only one free, they stay on the ground). The hotbar shows the tool in that slot
- **Nano tools stack with other powers:** they work on thrusters, on the wall climber and on the grapple arm, and dig at full speed in mid-air (the game normally digs five times slower off the ground)
- **The suit shows in your inventory:** the armor slots it fills show the nanite pieces (real armor you put in replaces them as always)
- **Disguises are perfect copies now (think Mystique):** once a block disguise has formed, it's the real block (no gaps, shimmer or light); once a skin copy has run all the way down, you're a normal player in their skin, no cubes. The cubes only show while you change. **Copying someone copies their name tag too** (`/nano power copyname off` keeps your own)
- **The wall climber doesn't grab on by accident:** only walls taller than you can jump (not hill steps or cave ledges), only when you face the wall, and only once you've pushed into it for a moment
- Includes everything in 0.19.0

### Test build 0.19.0: mimic
- **Look at another player (or a mannequin) and double-tap crouch: your cubes copy their skin.** The change runs down your body from head to toe as a band of light, with every cube above it already in their colors. Their arm shape comes along too (slim or wide), so the copy fits
- **Your name tag stays your own,** so nobody is fooled for long: it's for pranks, not for pretending to be someone. Your cape stays yours too, and the player list still shows everyone as they really are. Like chat, it shows in the server's log ("Player copied the skin of ...")
- **Everyone sees it,** and so do you: in first person your own arm is in their colors. The forms use the copied colors too (a glider or a ball in their skin)
- **To change back,** look away from them and double-tap crouch again: the change runs back up from your feet to your head. Dying puts you back in your own skin too
- Copying someone who's copying someone else copies what they look like right now. You can be up to 16 blocks away, the same as a block disguise, but they have to be in plain sight
- New sounds: a shimmer of tiny pings running down for copying, and back up for changing back. `/nano help` now has one Disguise line for both (at a block, or at a player). Switch it off with `/nano power mimic off`
- Includes everything in 0.18.0

### Test build 0.18.0: the suit, built around your armor
- **Your idea: the suit now uses real armor.** Press N and every armor slot you've left empty gets a nanite piece: a helmet, chestplate, leggings or boots in the same shapes as the game's own armor, in dark graphite plates with lines of cyan light (a glowing core in the chest, a light down each leg, lit boot soles). Whatever real armor you wear stays exactly as it is, and the nanites build the rest around it
- **What real armor leaves open, the nanites fill:** a mask over your face (a dark faceplate with two glowing eye slits, showing through any helmet's open face) and gauntlets from the elbows down, with a band of light at each wrist
- **It still ripples out from your chest:** each nanite piece grows into place a cube at a time with a flash of light, and lets go the same way when you take it off
- **Protection like iron, only where you need it:** each nanite piece protects like an iron one (helmet 2, chestplate 6, leggings 5, boots 2, so 15 for a full set), and real pieces count for themselves. Full diamond plus the suit is still just diamond. (Before, the suit added a flat +8 armor and +2 toughness on top of everything.) An elytra or a carved pumpkin doesn't count as armor, so the nanites still build a chestplate or helmet under it
- Air under water, night vision and the heads-up display come from the mask, so they always work
- **In the other forms,** the nanite armor's cubes go into the shape along with your body's, the same as real armor does (a suited ball is flecked with graphite and cyan)
- With the cube look off (`/nano off`), the nanite pieces show as plain armor
- Includes everything in 0.17.0

### Test build 0.17.0: thrusters
- **Jump twice quickly and jets of light fire from your palms and the soles of your feet: you fly.** Your palms and soles open up into nozzles (the middle cubes step aside), and each jet has a white-hot core, a flickering cyan plume and a ring of light at the nozzle
- **Fly where you look:** forward flies the way you're facing (up and down too), back drifts backward, left and right slide sideways, jump climbs and crouch sinks. Let go of everything and you hover in place, bobbing a little. Speed builds up and fades over about a second, so it feels like something with weight
- **Sprint fires the boosters:** 12 blocks a second cruising, 24 on the boosters, where the jets stretch out and show bright knots, like the shock diamonds in a rocket's exhaust. The view widens a little as you speed up
- **Your body leans into the flight:** upright with arms down and out while hovering (the jets fire at the ground), tipping over flat with the arms drawn back along the body as you speed up (the jets stream out behind), with the head still looking where you look
- **Land to stop:** sink down with crouch and touch the ground. Or jump twice again to cut the jets mid-air and fall (the cushion catches you). Gliding? Press jump once and the thrusters take over
- No fall damage while flying. In creative, jumping twice is the game's own flying, so light the thrusters from a glide instead. An elytra still wins if you wear one
- **In the suit,** the display adds a thrust gauge (it turns amber on the boosters) and warns PULL UP if you're flying fast at the ground
- New sounds: the jets lighting, their roar (louder and higher the faster you go, and everyone nearby hears it follow you), and cutting out. Switch it off with `/nano power thrust off`. It's in `/nano help`, on the scout swarm line
- On servers that don't allow flying, thrusters and the scout swarm no longer get you kicked for flying
- Includes everything in 0.16.0

### Test build 0.16.0: suit up
- **Press N and your cubes lock into armor plating.** The change ripples out from your chest: each cube flips into a metal plate in a cooler, steel version of its own color, and the outer layers of your skin (hat, jacket, sleeves, trouser legs) fold away into the plates
- **A helmet closes over your face:** a dark faceplate with two glowing eye slits. A small light glows in the middle of your chest, and the edges of every part glow faintly, like seams
- **What it does:** +8 armor and +2 armor toughness (about a full set of iron armor, on top of whatever you wear), you never run out of air under water, and you can see in the dark
- **A heads-up display** fades in on your screen once the helmet is closed: a compass along the top, height, speed and armor on the left, and on the right whatever you're looking at (a creature's name and health, or a block, and how far away it is). It warns you with PULL UP if you're gliding fast at the ground, and LOW HEALTH when you're nearly out
- **Press N again** and the plates let go the same way, back to skin. Dying takes it off too. New sounds for both
- In first person, your arm plates up too. The plating shows on your normal shape; in the other forms your cubes look as usual, but the armor, air and night vision stay on
- You can change the key in Controls, under Nanotech Body. Switch it off with `/nano power suit off`. It's in `/nano help`, on the shield wall line
- Includes everything in 0.15.0

### Test build 0.15.0: the scan pulse
- **Press V and every cube in your body pings at once, like sonar.** Your body flashes, a ring of light sweeps out from you, and as it passes, everything within 24 blocks lights up through walls for 8 seconds
- **Ores** get a glowing box in their own color: diamond cyan, emerald green, gold yellow, iron tan, redstone red, lapis blue, copper orange, coal gray, quartz white, ancient debris brown (other mods' ores show up white)
- **Creatures** get a glowing outline: red if they'd hurt you, green if not, gold for other players
- Things farther away light up a moment later (when the ring reaches them), and it all fades out over the last two seconds. You can scan again after 2.5 seconds
- It's only on your screen, and it works in any form (try it as a block disguise). New sound: the sonar ping
- You can change the key in Controls, under Nanotech Body. Switch it off with `/nano power scan off`
- Includes everything in 0.14.0

### Test build 0.14.0: body text and emotes
- **`/nano say GG` and your whole body flows up into giant pixel letters above you** for about three seconds, then pours back down into you. Up to 16 letters, numbers and marks (! ? . , and so on); longer text goes onto two lines, and `<3` makes a heart
- **The letters are made of you:** each letter pixel is a little square of your own cubes, high on your body to high in the letters, so they come out striped in your colors (hair along the top, shoes along the bottom). They have some thickness, sway a little like a banner, and a shine runs across them now and then
- **Everyone can read it:** the letters turn to face whoever is looking. In your own first-person view they stand in front of you instead, where you were looking
- **`/nano emote heart`** (or smile, star, or **face**: your own face from your skin, made huge) shows a picture in its own colors
- **Press B to say your last one again** (a heart until you've said something). You can change the key in Controls, under Nanotech Body
- You stand still while it's up; move, jump or crouch and it pours back early, and so does getting hit. What people spell out shows in the server's log, like chat
- Switch it off with `/nano power say off`. It's the last line of `/nano help` (the glider and the ball now share a line, so it all still fits)
- Includes everything in 0.13.0

### Test build 0.13.0: nano tools
- **Dig with an empty hand and your arm becomes the tool for the job:** a pickaxe for stone and ores, an axe for wood, a shovel for dirt and sand, a hoe for leaves and hay. Hit a mob and it becomes a blade
- **It works like a real diamond tool:** stone breaks in about a third of a second, and you get the drops (cobblestone, ores, logs) as if you'd used the proper tool. The blade hits like a diamond sword (7 damage), with a sword's speed
- **You see it happen:** your arm thins to a wrist and the rest of its cubes stream out into the tool's shape, read straight off the game's own diamond tool pictures (so a resource pack's tools change the shape too). It's held the way the game holds a tool, and in first person it stands up out of your fist. A second after you stop, it flows back into a hand
- **Only with an empty hand:** hold anything and your hand stays a hand (a stick won't dig stone any faster)
- Switch it off with `/nano power tools off`. It's also in `/nano help`, on the "By itself" line
- Includes everything in 0.12.1

### Test build 0.12.1: labels and `/nano help`
- **Changing form shows its name for a moment,** above the hotbar ("Ball form", "Scout swarm", "Bridge"...), and changing back to your normal body says "Cube form", just like the TikTok. A block disguise keeps its own "Disguised: Grass Block" message. `/nano labels off` turns the names off
- **`/nano help` lists every form and how to get into it,** one short line each so it all fits in chat. Open chat and point at a line for more (how it ends, extra tips)
- Right after you absorb the nanites, chat tells you about `/nano help`
- **No surprise bridges while building:** for a second after you right-click a block (placing blocks at an edge, say), leaning over the edge doesn't start a bridge
- Includes everything in 0.12.0

### Test build 0.12.0: the bridge
- **Crouch at the edge of a drop and keep pushing forward for half a second:** if there's ground to reach on the other side (up to 10 blocks across, at the same height), your body stretches across the gap as a bridge
- **Walk across it.** Anyone else can too, mobs included. Wherever you are on it, the walkway swells up under you a little: that's you, flowing across yourself. Reach the far side and it pulls in after you, and you're you again
- **It holds while you stand at your end,** so friends can cross first. Walk back off your end, or fall off the side, and it pulls back in
- It looks like a real bridge: a grated walkway of your cubes with a rail along each side, held up by two arches that rise from the cliff walls. Your head's cubes reach the far side first, your feet's stay at your end, and light runs along it now and then
- Nothing to reach (too far, or something in the way)? You get a message instead of a bridge
- **You can see your own shield wall and bridge in first person now** (in 0.11.0 your own wall was invisible to you). Only your cubes are drawn; your view stays where your eyes are
- Switch it off with `/nano power bridge off`
- Includes everything in 0.11.0

### Test build 0.11.0: the shield wall
- **Hold G and your body spreads flat into a wall** standing in the blocks right in front of you: 3 wide and 2 tall, facing the way you look. Let go of G and it pulls back into you. (You can change the key in Controls, under Nanotech Body)
- **Nothing gets through:** arrows stick in it, and mobs and players can't walk through it. Behind it you can look around, but you can't walk or jump until you let go
- **It's your body pressed flat,** like a picture of you: your hair along the top, your face and shirt in the middle, your legs along the bottom. It ripples a little, and where an arrow hits, a ring of light runs out across it
- It only fills empty spaces (it won't replace blocks or plants), and it needs room for at least 2 of its 6 squares
- It comes down by itself if you get pushed away from it, and it never leaves blocks behind, even if the game closes while it's up
- New sounds: the wall locking into place, and a metal tick when something hits it
- Switch it off with `/nano power wall off`
- Includes everything in 0.10.0

### Test build 0.10.0: the scout swarm
- **Hold crouch and press jump, and your body comes apart into a buzzing cloud of its own cubes.** Do it again to pull back together (if there's room to stand)
- **It flies where you look:** forward goes the way you're facing, up and down too; left and right strafe, jump rises, crouch sinks, and sprint goes faster (about 6.5 blocks a second, 10 with sprint). Let go of the keys and it slows to a hover. It never falls
- **It fits through one-block holes:** the cloud squeezes into tight spaces instead of poking through walls, and when you fly it streams out behind you like a comet's tail
- **Scouting:** mobs can't pick out a swarm. Whatever was chasing you loses track the moment you come apart, and nothing new comes after you while you're a cloud. No name tag or shadow either
- **No hands:** as a swarm you can't hit, break, place or use anything. Pull back together first
- **All your own cubes:** each one loops around the middle on its own tilted path, some one way and some the other, so it churns like a swarm of bees; now and then one catches the nanite light and sparkles
- New sounds: a scatter as you come apart, a soft buzz while you fly (louder and higher the faster you go), and a gather as you pull back together
- Water still turns you into the boat. Switch it off with `/nano power swarm off`
- Includes everything in 0.9.1

### Test build 0.9.1: the climbing camera, redone
- Climbing in first person stays first person now: no more pulling back into a view of your body. Your eyes just slide back a little from the wall (about a third of a block, straight out from it, whichever way you look), the way you'd stand on a ladder. Nothing of you is drawn, so it looks like climbing invisible vines
- It never slides into a block behind you, and it slides back in when you let go. `/nano climbview off` turns it off
- Includes everything in 0.9.0

### Test build 0.9.0: the bouncing ball, and a camera for climbing
- **Sprint, then crouch, and you roll up into a ball.** Crouch again to stand back up (if there's room; a ball fits through gaps one block high). Crouching while standing or walking does nothing new
- **Your body is the ball:** every cube you can see on you gets a spot in it, packed in layers like an onion. Your head's cubes end up on top, your feet at the bottom, and the front of you on the front of the ball, so as it rolls you can watch your skin's colors turn over
- **It rolls like a ball:** it builds speed slowly, tops out at about 8 blocks a second (half again as fast as sprinting), keeps going when you let go, and turns wide. On ice it hardly grips. It rolls straight up one-block steps without jumping
- **It bounces:** off the ground when it drops (a little under half as high each time), off walls when it hits them fast, and off ceilings. Jump hops higher than normal, and holding jump makes every landing push off again, so the bounces grow to about 3 blocks. Bouncing never hurts
- **Crouch is the brake:** holding it stops the bouncing and keeps you from rolling off edges
- It squashes flat when it lands or hits a wall and springs back, and stretches a little when it flies fast
- New sounds: a springy thump for each bounce, and a rolling rumble that gets louder and higher the faster you go (footsteps are off while you're a ball)
- In first person you roll along low to the ground, and the view widens a little with your speed
- Water still turns you into the boat. You can't open the glider while you're a ball; stand up first
- Switch it off with `/nano power ball off`

Also in 0.9.0, a camera for climbing (redone in 0.9.1, below).

### Test build 0.8.0: the wall climber, rebuilt from your own cubes
- **Your body becomes the climber:** jump at a wall while holding forward and your whole body flows onto it as a mound of living goo. Nothing is added: your head and chest become the mound, your arms stretch into the two limbs reaching up, your legs into the two reaching down, and your hands and feet end up as the pads that grip
- **It crawls:** the limbs move in diagonal pairs (left arm with right leg, then the other two). When a pair falls too far behind, it lets go, lifts off the wall and slaps down ahead, farther the faster you go. A few cubes on the mound's edge curl out as short feelers, and the whole thing slowly breathes and churns while you hang still
- **Same controls as before:** forward climbs, back climbs down, left and right move along the wall, crouch lets go, jump leaps off, and climbing past the top pulls you over and back into your body
- The old strands are gone: they were cubes added on top of the body, which no other form does
- Held items are hidden while climbing, like in the other forms

### Test build 0.7.0: far-away players cost far less to draw
- **Half the cubes, same look:** cubes nobody could see (the empty parts of a skin's or armor's outer layer) are left out. A player goes from 2,224 cubes to about 1,156, and drawing one takes about half the time
- **Fewer, bigger cubes far away:** past 24 blocks each cube covers 2x2 skin pixels (about 214 cubes per player), past 64 blocks 4x4 (about 27). At that distance a player is only a few dozen pixels tall, so it looks the same, and drawing one costs about a tenth as much
- **Zooming in brings every cube back:** the distances go by how big a player looks on screen, so a spyglass or a zoom mod shows them in full detail
- **Cleaner from a distance:** far away, the gaps between cubes used to flicker as thin lines and tint the body. Now they close up past about 12 blocks, and the light that showed through them is spread evenly over the body instead
- `/nano quality high|normal|low`: high never merges cubes; low merges them sooner (past 12 and 32 blocks). Normal is the default, and it's saved like the other settings
- Forms and changes (boat, glider and so on) still use every visible cube

### Test build 0.6.0: the wall climber, sounds, and the recipe
- **Wall climber:** jump at a wall while holding forward and the nanites grab it. Strands of cubes reach from your hands, feet and shoulders to the wall and spread into little splats where they hold on, with light pulsing down them, like a symbiote. As you climb, a strand left too far behind lets go and grabs a new spot
  - Forward climbs up, back climbs down, left and right move along the wall
  - Crouch lets go, jump leaps off the wall
  - At the top you pull yourself up over the edge
  - Holding on never hurts, however far you fell before grabbing
- **Sounds:** the nanites have their own sounds, made from scratch for this mod: changing form, the glider opening, the strands grabbing (and each strand re-gripping, quietly), hits, wall splats, absorbing (with a boot-up hum), letting the nanites out, and powering down when you die. They show in subtitles too
- **Crafting recipe:** top row iron block, netherite ingot, iron block; middle row gold nugget, redstone, gold nugget; bottom row iron nugget, comparator, iron nugget. You still get one free the first time you join
- **Settings are saved:** whatever you set with `/nano` stays set after a restart (in `config/nanotechbody-client.json`)
- **Death, cleaned up:** the burst cubes no longer turn red (the game's hurt tint); they go dark as the nanites power down. The dark insides of the body no longer hang in the air for a moment after the burst
- **Fixed:** a change that happened while a player was out of view (or while you were in first person) used to start playing only once you looked; now it's already done
- `/nano power climb on|off` switches the climber

### Test build 0.5.0: the new look
- **Machined cubes:** up close, every cube has a lit top edge and shaded sides, like a tiny metal block. Far away it fades back to plain pixels, so nothing flickers. Armor gets it too
- **Nanite light:** a soft cyan light glows between the cubes and slowly breathes, and every few seconds a band of light sweeps up the body. It shows best at night
- **Booting up:** right after you absorb the nanites, a bright band climbs from your feet to your head and the light comes on behind it
- **Hits:** the cubes that get knocked off glow, sparks fly where you were hit, and you can see the light inside through the hole until the cubes come back
- **Changing form:** a ring of light and a few sparks, then a band of light sweeps over the new shape as it finishes
- **Glider:** the front edges glow, with a pulse running out to the wing tips, and the tips leave faint trails
- **Boat:** a ring on the water when you change, and a faint wake behind you
- **Cushion:** a shockwave ring on the ground
- **Wall crash:** shockwave rings spread across the wall and sparks spray out, bigger the faster you hit
- **Death:** one last flash and a ring on the ground, then the light goes out
- **Block disguise:** stays exactly as before (no light, no bevels), because a glowing block would give you away. Invisible players don't glow either
- `/nano glow on|off` and `/nano detail on|off` switch the light and the machined look (only on your screen)

### Test build 0.4.0: nanites to absorb, and wall crashes
- **Nanites item:** the powers and the cube look now come from absorbing nanites. You get one Nanites item the first time you join a world (it's also in the creative Tools tab). Hold it and right-click (use): the nanites burst out of your hand as little cyan cubes, swirl around you, and sink in, and you turn into cubes. Until then you look and play like normal
- **Taking them out:** `/nano expel` turns you back to normal and gives you the Nanites item back (you need room to stand if you're in a form)
- **Wall crashes are cushioned:** flying into a wall while gliding (or with an elytra) doesn't hurt. Instead your cubes splat against the wall and fly back into place. The faster you hit, the more cubes come off and the farther they fly: a gentle glide knocks a handful loose, a steep dive blows most of your body apart for a second
- **Mannequins:** `/nano mannequins on|off` gives mannequins the cube look too (off by default; it's mostly for testing)
- In a world without the mod you still get the cube look without absorbing anything (powers stay off), same as before

### Test build 0.3.0: a real glider, hits and death
- **Glider, rebuilt:** it used the elytra's physics, which turn a fall into a dive. Now the wing catches the air: your fall slows to a gentle sink within about half a second, and you sail forward where you look (about 11 blocks per second, dropping about 1 block for every 4 or 5 forward). Look down to dive faster, look up to float slower. From a 24-block tower you land about 85 blocks away instead of 4. The wing leans into turns
- **Getting hit:** cubes chip off the side that got hit, scatter on the ground (they stay where they land even if you're knocked back), then fly back into place. Works in every form
- **Death:** your body bursts and falls apart into a pile of cubes, which shrinks away
- **Fixed:** the block disguise's shadow wasn't actually hidden before; now it is (and dying bodies have none either)

### Test build 0.2.0: the five forms
Every form bursts your cubes outward, recolors them in mid-air where needed, and snaps them into the new shape in about half a second. Changing back plays it in reverse.

| Form | How it starts | How it ends | What it does |
|---|---|---|---|
| Block disguise | Double-tap crouch while looking at a full block (up to 16 blocks away) | Double-tap crouch again | You become an exact copy of that block. A quick single tap locks you onto the block grid. No name tag or shadow. Mobs that didn't see you change ignore you, until they spot you moving |
| Boat | Fall into water | 8 ticks on dry land | You float on top and move fast. Armor colors become the boat (helmet = rim, chestplate = sides, leggings = floor), with oars that row while you move |
| Glider | Jump while falling (no elytra needed; a real elytra wins) | Landing | The wing catches the air and you sail forward where you look (rebuilt in 0.3.0) |
| Cushion | Landing a fall of more than 3 blocks | About 1 second later | No fall damage. You splash into a puddle of cubes and pull back together |
| Squeeze | Crouch-walk into a gap too low to crouch through | Stop crouching once there's room | You become a half-block cube that fits through 1-block-high gaps |
| Wall climber (0.6.0, rebuilt in 0.8.0) | Jump at a wall while holding forward | Crouch (let go), jump (leap off), or climb over the top | Your body becomes a mound of goo on the wall, its arms and legs gripping as limbs; climb up, down and sideways |
| Ball (0.9.0) | Crouch while sprinting | Crouch again (needs room to stand) | Your body rolls up into a ball that keeps its speed, rolls up one-block steps and bounces; hold jump to bounce higher, hold crouch to brake |
| Scout swarm (0.10.0) | Hold crouch and press jump | The same again (needs room to stand) | Your body becomes a flying cloud of its cubes: it flies where you look, fits through one-block holes, and mobs can't target you; no hitting or using items |
| Shield wall (0.11.0) | Hold Z (G before 0.27.0) | Let go of Z | Your body spreads into a 3 by 2 wall in front of you that stops arrows, mobs and players; you can look around but not move |
| Bridge (0.12.0) | Crouch at the edge of a drop and keep pushing forward | Reach the far side, or walk back off your end | Your body stretches across a gap of up to 10 blocks as a bridge anyone can walk on; it pulls in after you |

Other changes:
- While you're in a form, held items, capes, wings and heads aren't drawn (they'd float in mid-air)
- Your first-person arm is hidden while you're in a form
- Forms are synced, so friends with the mod see yours. In a world without the mod you still get the cube look, but powers stay off

## Building
Needs Java 25. `./gradlew build` makes the jar in `build/libs`; `./gradlew runClient` starts a test game.
`./gradlew runClientGameTest` absorbs the nanites, plays through every form, the glider course, wall crashes, the climber, the ball course, the swarm, the shield wall, the bridge, hits and death, and saves pictures to `build/run/clientGameTest/screenshots`.
