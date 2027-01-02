package nanotechbody.client;

import java.util.List;
import java.util.Locale;
import nanotechbody.Txt;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.NanoFeatures;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Every power, in plain words: its name, how you start it, and what it does. The powers screen and
 * {@code /nano help} both read from here, so the two always say the same thing. Keys are filled in with
 * whatever the player has them bound to.
 */
public final class PowerGuide {
	private PowerGuide() {
	}

	/** One power: its switch (a {@link NanoFeatures} bit), its name, how to start it (short), and more about it. */
	public record Power(long bit, String name, String how, String more) {
	}

	private static String key(final net.minecraft.client.KeyMapping key) {
		return NanoInput.keyName(key);
	}

	/** How to use a power with its own key: "press V", or (with no key set) the power wheel. */
	private static String press(final net.minecraft.client.KeyMapping key) {
		return key.isUnbound() ? wheel() : Txt.s("guide.press", "press %s", key(key));
	}

	/**
	 * How to start a power that has a gesture too (1.16.0): its own key first, one press ("press B", or with what to look at),
	 * else its gesture if that's on, else the power wheel.
	 */
	private static String how(final net.minecraft.client.KeyMapping own, final int gesture, final String gestureText, final String withKey) {
		if (!own.isUnbound()) {
			return withKey;
		}
		return NanoSettings.gesture(gesture) ? gestureText : wheel();
	}

	private static String wheel() {
		return Txt.s("guide.pick_on_wheel", "pick it on the power wheel");
	}

	/** How to throw a swarm shot: the punch (if that gesture's on), its key (if set), or the power wheel. */
	private static String swarmShotHow() {
		final boolean punch = NanoSettings.gesture(nanotechbody.form.Gestures.SWARM_SHOT);
		final boolean keySet = !NanoInput.SWARM_SHOT_KEY.isUnbound();
		if (punch && keySet) {
			return Txt.s("power.swarmshot.how_key", "punch a far mob with an empty hand, or press %s", key(NanoInput.SWARM_SHOT_KEY));
		}
		return punch ? Txt.s("power.swarmshot.how", "punch a far mob with an empty hand") : press(NanoInput.SWARM_SHOT_KEY);
	}

	/**
	 * Where powers cost energy (survival; see EnergyRules), what each one takes, added to what it does. Shown unless
	 * you're somewhere they're free (creative, or a world with costs switched off).
	 */
	private static String cost(final String cost) {
		final net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
		if (player != null && !nanotechbody.form.EnergyRules.fair(player)) {
			return "";
		}
		return Txt.s("guide.survival", " Survival: %s", cost);
	}

	private static String amount(final float value) {
		// (to a tenth first: 1 over 0.05 a second comes out a hair over 20 in floats, and "20.0" reads oddly)
		final float tenths = Math.round(value * 10.0F) / 10.0F;
		return tenths == Math.rint(tenths) ? Integer.toString((int) tenths) : String.format(java.util.Locale.ROOT, "%.1f", tenths);
	}

	/**
	 * A cost in plain words, worked out from the real numbers (EnergyRules): "8 energy", "1 energy, then 1 a second",
	 * "1 energy, then 1 every 4 seconds".
	 */
	static String energy(final float start, final float perSecond) {
		if (perSecond <= 0.0F) {
			return Txt.s("guide.energy", "%s energy", amount(start));
		}
		return perSecond >= 1.0F ? Txt.s("guide.energy_then_per_second", "%s energy, then %s a second", amount(start), amount(perSecond))
			: Txt.s("guide.energy_then_every", "%s energy, then 1 every %s seconds", amount(start), amount(1.0F / perSecond));
	}

	/** What cold does to nanites, in a few lines (for the powers screen and /nano help; see ChillRules). */
	public static String cold() {
		return nanotechbody.Versions.FROSTBITE
			? Txt.s("guide.cold", "Cold chills your nanites for a moment (2.5 seconds; less if you're chilled again right away): a snowball,"
				+ " a Frostbite's ice ball or freezing touch, a Stray's arrow, or powder snow while you're in it. Chilled, the big"
				+ " reshaping powers stop until you warm up: slipping and arrows passing through, size, the ball, the swarm, the bridge,"
				+ " disguises and copies, the chameleon, the shield wall, thrusters, the grapple, the decoy, the swarm shot and"
				+ " climbing. You still step up a block, glide, and keep the suit, tools and enchantments; soft landings take in half."
				+ " Medical Nanites, a kinetic blast, lava, fire or a fall of 8 blocks warm you up at once, and water cuts it short."
				+ " Just being somewhere snowy does nothing.")
			: Txt.s("guide.cold_plain", "Cold chills your nanites for a moment (2.5 seconds; less if you're chilled again right away): a snowball,"
				+ " a Stray's arrow, or powder snow while you're in it. Chilled, the big reshaping powers stop until you warm up:"
				+ " slipping and arrows passing through, size, the ball, the swarm, the bridge, disguises and copies, the chameleon,"
				+ " the shield wall, thrusters, the grapple, the decoy, the swarm shot and climbing. You still step up a block, glide,"
				+ " and keep the suit, tools and enchantments; soft landings take in half. Medical Nanites, a kinetic blast, lava,"
				+ " fire or a fall of 8 blocks warm you up at once, and water cuts it short. Just being somewhere snowy does nothing.");
	}

	/** What energy is, in a line (for the powers screen and /nano help). */
	public static String energy() {
		return Txt.s("guide.energy_about", "In survival, powers run on nanite energy (the bar above your hunger): 100 at most. Quick powers take a lump, the"
			+ " ones you stay in take a little every second. It refills when you stop using powers and stand on something, a bit"
			+ " slower when you're hungry, and it uses up food like sprinting does. In creative, or with /nanoworld costs off,"
			+ " everything is free.");
	}

	private static Power power(final long bit, final String id, final String name, final String how, final String more, final String cost) {
		return new Power(bit, Txt.s("power." + id, name), how, Txt.s("power." + id + ".more", more) + (cost != null ? cost(cost) : ""));
	}

	/** The powers, roughly from the ones you'll meet first to the newest. */
	public static List<PowerGuide.Power> powers() {
		float second = 20.0F;
		String wallKey = key(NanoInput.WALL_KEY);
		String emoteKey = key(NanoInput.EMOTE_KEY);
		String suitKey = key(NanoInput.SUIT_KEY);
		String decoyKey = key(NanoInput.DECOY_KEY);
		String sizeKey = key(NanoInput.SIZE_KEY);
		String bridgeKey = key(NanoInput.BRIDGE_KEY);
		return List.of(
			power(
				8L,
				"glider",
				"Glider",
				Txt.s("power.glider.how", "jump in the air", new Object[0]),
				Txt.s(
					"power.glider.more2",
					"A wing of cubes catches the air and you sail where you look. It opens on your first press of jump in the air, with a few blocks of air under you. Look down to dive faster, up to float slower. Landing ends it. With an elytra inside you it flies like one: jumping twice opens it. An elytra you wear wins over the wing, and either way sprint (or right-click with an empty hand) boosts it on nanite energy. In creative, switching off flying up in the air with an elytra opens it.",
					new Object[0]
				),
				null,
				null
			),
			power(
				16L,
				"cushion",
				"Soft landing",
				Txt.s("power.cushion.how", "happens by itself", new Object[0]),
				Txt.s(
						"power.cushion.more",
						"Land a fall of more than 3 blocks and your cubes soak it up: you dip, a ripple runs out across the ground, and you keep going without getting hurt.",
						new Object[0]
					)
					+ Txt.s("power.cushion.chilled", " Chilled, they only soak up half of it.", new Object[0]),
				"",
				Txt.s("power.cushion.cost", "%s; without enough, the rest of the fall hurts.", new Object[]{heartCost()})
			),
			power(
				4L,
				"boat",
				"Boat",
				Txt.s("power.boat.how", "happens by itself in water", new Object[0]),
				"Floating at the top of water, you become a boat with oars and move fast. Press jump to get out and swim as yourself (a quick tap of jump gets you back in), or crouch to dive. It ends on dry land. A friend can right-click you to ride in the back while you steer.",
				null
			),
			power(
				2048L,
				"tools",
				"Bare-hand tools",
				Txt.s("power.tools.how", "dig or hit with an empty hand", new Object[0]),
				"Your arm becomes the right tool for the block (pickaxe, axe, shovel, hoe), or a blade when you hit a mob. Works on a wall, on thrusters, on the grapple, squeezed into a gap and as a mob copy too, and digs as fast in the air as on the ground.",
				Txt.s(
					"power.tools.cost",
					"your arm copies the best tool (or sword) you carry, enchantments and all, and that tool wears down as if you used it (never its last use). Carrying none, it works like stone tools.",
					new Object[0]
				)
			),
			power(
				64L,
				"climb",
				"Wall climber",
				Txt.s("power.climb.how3", "jump at a wall and push against it, or jump at a ceiling while you look up at it", new Object[0]),
				Txt.s(
					"power.climb.more3",
					"Your body grips the wall: climb up, down and sideways, and on along under the ceiling, any way you like. Hold a key and you keep going round every corner: up the wall, along the ceiling, down a beam and up its other side, out under an overhang and up its edge. Let go of the keys and you just hang there, and the next one you press counts from where you look. Crouch lets go, jump leaps off, or climb over the top. Gliding into a wall while holding forward grabs it too.",
					new Object[0]
				),
				"",
				null
			),
			power(
				32L,
				"squeeze",
				"Squeeze",
				Txt.s("power.squeeze.how", "crouch-walk into a gap too low for you", new Object[0]),
				Txt.s(
					"power.squeeze.more2",
					"You become a small cube that fits through 1-block-high gaps. Stop crouching once there's room to stand. You flow up into one in a wall too, up to two blocks up: crouch and push at it.",
					new Object[0]
				),
				"",
				null
			),
			power(
				128L,
				"ball",
				"Ball",
				how(NanoInput.BALL_KEY, 2, Txt.s("power.ball.how", "crouch while sprinting", new Object[0]), press(NanoInput.BALL_KEY)),
				"You roll up into a ball that keeps its speed, steers with the move keys (even in the air), rolls up steps and bounces without getting hurt. Hold jump and every bounce goes higher, up to over 20 blocks; hold crouch to brake, crouch again to stand up. (At the edge of a drop, crouching just stops you the way it always does.)",
				Txt.s("power.ball.cost", "a big bounce takes energy, like a soft landing.", new Object[0])
			),
			power(
				2L,
				"block",
				"Block disguise",
				how(
					NanoInput.COPY_KEY,
					1,
					Txt.s("power.block.how", "double-tap crouch at a block", new Object[0]),
					Txt.s("power.block.how_key", "press %s at a block", new Object[]{key(NanoInput.COPY_KEY)})
				),
				"You become a copy of the full block you're looking at (up to 16 blocks away). A single tap locks you onto the block grid. Mobs that didn't see you change ignore you. Do the same again to change back.",
				null
			),
			power(
				65536L,
				"mimic",
				"Copy a player",
				how(
					NanoInput.COPY_KEY,
					1,
					Txt.s("power.mimic.how", "double-tap crouch at a player", new Object[0]),
					Txt.s("power.mimic.how_key", "press %s at a player", new Object[]{key(NanoInput.COPY_KEY)})
				),
				"Your cubes copy their skin (a mannequin works too). Do the same looking away for your own skin again.",
				null
			),
			power(
				262144L,
				"copyname",
				"Copy their name too",
				Txt.s("power.copyname.how", "goes with copying a player", new Object[0]),
				"When you copy someone, the name over your head becomes theirs as well. Off: your own name stays.",
				null
			),
			power(
				524288L,
				"mobcopy",
				"Copy a mob",
				how(
					NanoInput.COPY_KEY,
					1,
					Txt.s("power.mobcopy.how", "double-tap crouch at a mob", new Object[0]),
					Txt.s("power.mobcopy.how_key", "press %s at a mob", new Object[]{key(NanoInput.COPY_KEY)})
				),
				"You become a copy of it (up to iron golem size): its size, color and sounds too, and mobs of that kind leave you alone, unless you hit one or it saw you change. Do the same looking away to change back.",
				Txt.s("guide.cost_line", "%s.", new Object[]{energy(2.0F, 0.049999997F)})
			),
			power(
				256L,
				"swarm",
				"Scout swarm",
				how(NanoInput.SWARM_KEY, 4, Txt.s("power.swarm.how", "hold crouch and press jump", new Object[0]), press(NanoInput.SWARM_KEY)),
				"Your body becomes a flying cloud of its cubes that fits through one-block holes; mobs can't target you. Jump rises, crouch sinks. The same keys again pull you back together.",
				Txt.s("guide.cost_line", "%s.", new Object[]{energy(1.0F, 0.5F)})
			),
			power(
				32768L,
				"thrust",
				"Thrusters",
				Txt.s("power.thrust.how", "jump twice quickly", new Object[0]),
				Txt.s(
					"power.thrust.more2",
					"Jets of nanites fire from your palms and feet (jump while gliding works too; right above the ground, hold the second jump a moment; in creative, where two jumps are the game's own flying, jump three times; with an elytra worn or inside you, two jumps open the elytra, and a third lights them). Fly where you look; jump climbs, crouch sinks, sprint boosts, sprint twice cruises (you fly on by yourself: steer by looking), let go to hover. Land, jump twice again, or go under water to stop. From a disguise, the swarm or the ball they light straight away.",
					new Object[0]
				),
				"",
				Txt.s(
					"power.thrust.cost2",
					"%s (%s boosting, %s cruising). If it runs out in the air, the glider catches you.",
					new Object[]{energy(1.0F, 1.0F), amount(boost() * 20.0F), amount(1.75F)}
				)
			),
			power(
				131072L,
				"grapple",
				"Grapple arm",
				Txt.s(
					"power.grapple.how4",
					"look where you want to go and hold right-click with an empty hand, or double-click a mob to pull it to you",
					new Object[0]
				),
				Txt.s(
					"power.grapple.more4",
					"You swing where you look. Your arm shoots out as a strand of cubes and finds itself a hold, a wall beside you, a cliff, a treetop, and you go straight on through the valley or down the street, whichever side the strand is on. Keep the forward key down and it goes on and on: at the top of a swing it lets go, and the next strand takes over. Look up to go higher, down to go lower and faster; the left and right keys turn you a little off your view, back slows you down. Let go of the button and you fly on with your speed. A quick click is one swing. Without the forward key you hang there and swing to and fro. With a wall right in front of you it takes you up that; looking steeply up at something, or with jump held in the air, it pulls you straight to what you look at (up to %s blocks). Hold jump to reel yourself in (at a ledge you're pulled up over the edge), crouch to let yourself down. Four small corners show a hold to swing on, four points mean it pulls you there. With nothing to hold on to, the arm comes back in and leaves you where you are. A mob that flies carries you along, and it works underwater too. Double-click a mob to pull it to you instead: it locks on to a hostile one near your aim and squeezes it on the way, and if you keep holding, it stays in your grip. A golem is too heavy for that.",
					new Object[]{(int)GrappleRules.range()}
				),
				null,
				Txt.s(
					"power.grapple.cost2",
					"%s energy a shot, and a little more while it pulls you in or you keep a mob in your grip. Swinging is free.",
					new Object[]{amount(1.0F)}
				)
			),
			power(
				512L,
				"wall",
				"Shield wall",
				NanoInput.WALL_KEY.isUnbound() ? wheel() : Txt.s("power.wall.how", "hold %s", new Object[]{wallKey}),
				"Your body spreads into a 3 by 2 wall right in front of you, and you're in it, seeing out through it. It stops arrows, mobs and players, and hits on it cost energy instead of health (out of energy, it caves in). Walk forward to push it on, shoving mobs ahead. Let go to pull it back.",
				Txt.s("guide.cost_line", "%s.", new Object[]{energy(1.0F, 0.25F)})
			),
			power(
				1024L,
				"bridge",
				"Bridge",
				NanoInput.BRIDGE_KEY.isUnbound()
					? Txt.s("power.bridge.how", "crouch at an edge and keep pushing forward", new Object[0])
					: Txt.s("power.bridge.how_key", "crouch at an edge and keep pushing forward, or press %s", new Object[]{bridgeKey}),
				Txt.s(
						"power.bridge.more",
						"Your body stretches out the way you look as a bridge anyone can walk on, up to %s blocks: across a gap, over water or lava, or as a ramp up or down to the spot you're looking at. You ride along it as its wave (forward and back move you, jump stands you up on it), and it rolls up behind you, waiting where others are standing. Once you're off, it pulls in.",
						new Object[]{28}
					)
					+ (NanoInput.BRIDGE_KEY.isUnbound() ? "" : Txt.s("power.bridge.more_key", " %s again pulls it in.", new Object[]{bridgeKey})),
				"",
				Txt.s("guide.cost_line", "%s.", new Object[]{perBlock(0.25F)})
			),
			power(
				8192L,
				"scan",
				"Scan",
				press(NanoInput.SCAN_KEY),
				Txt.s(
						"power.scan.more",
						"A ring of light sweeps out: ores and creatures within 24 blocks light up through walls for 8 seconds. Only you see it. Outlines: red for monsters, green for other creatures, gold for players. Boxes, by ore: cyan diamond, beige iron, yellow gold, red redstone, blue lapis, green emerald, gray coal, orange copper, white quartz, brown ancient debris. Look straight at a box to see its ore.",
						new Object[0]
					)
					+ Txt.s(
						"power.scan.more_fluids",
						" Lava glows orange through the ground, and water underground faint blue. Underground it sketches the caves around you too: faint dotted lines where the floors meet the walls (fainter where you've already been). And it shows home on your screen, with how far: a Recall Vial's hub you carry, your bed, or the spawn; in the Nether, the portal back. (Even without a scan, your nanites feel lava: start digging a block with lava right behind it and that edge of your screen flashes orange.)",
						new Object[0]
					)
					+ Txt.s("power.scan.lattice", " Scan while you look at lattice, and its whole line shows through walls, with the signal on it.", new Object[0]),
				"",
				Txt.s(
					"power.scan.cost",
					"%s energy, and ores show within 16 blocks (diamonds, emeralds and ancient debris within 8; lava within 12).",
					new Object[]{amount(8.0F)}
				)
			),
			power(
				16384L,
				"suit",
				"Suit",
				press(NanoInput.SUIT_KEY),
				Txt.s(
						"power.suit.more",
						"Your nanites build armor in every armor slot you've left empty (as strong as iron), plus a mask: air under water, night vision and a heads-up display. %s takes it off. Holding an enchanted book, %s soaks its enchantments into your nanites instead, each on the part of you that does that job: armor ones on the suit, tool and sword ones on your empty hand (Efficiency, Fortune, Silk Touch, Sharpness, Fire Aspect, Looting...), mace ones on the superhero landing, bow and crossbow ones on the kinetic blast. So do enchanted Nanites when you absorb them. Ones that can't go together (Sharpness and Smite) are both kept: the power wheel's other pages switch which one is on.",
						new Object[]{
							NanoInput.SUIT_KEY.isUnbound()
								? Txt.s("power.suit.same_again", "The same again", new Object[0])
								: Txt.s("power.suit.key_again", "%s again", new Object[]{suitKey}),
							NanoInput.SUIT_KEY.isUnbound() ? Txt.s("power.suit.same_key", "the same key", new Object[0]) : suitKey
						}
					)
					+ Txt.s("power.suit.colors", " Pick its colors on the powers screen's Look tab.", new Object[0]),
				"",
				Txt.s("power.suit.cost", "the armor is only as strong as gold, and your air lasts twice as long instead of forever.", new Object[0])
			),
			power(
				4096L,
				"say",
				"Say it big",
				NanoInput.EMOTE_KEY.isUnbound() ? "/nano say GG" : Txt.s("power.say.how_key", "/nano say GG, or press %s", new Object[]{emoteKey}),
				Txt.s(
					"power.say.more",
					"Your body takes off like a drone show and spells it out in giant letters above you for a few seconds (<3 makes a heart), then they pour back into you. In first person your view floats out in front so you can read them. %smoving ends it early.",
					new Object[]{NanoInput.EMOTE_KEY.isUnbound() ? "" : Txt.s("power.say.repeat", "%s repeats the last one; ", new Object[]{emoteKey})}
				),
				"",
				null
			),
			power(
				1048576L,
				"chameleon",
				"Chameleon",
				Txt.s("power.chameleon.how", "crouch and hold still, or hold still on a wall", new Object[0]),
				"Your cubes take on the colors of whatever is behind you, so you nearly vanish, and mobs more than 4 blocks away lose you. On a wall you blend into the wall. Moving, standing up, swinging or getting hurt brings you back. (Not while you're placing blocks.)",
				null
			),
			power(
				2097152L,
				"landing",
				"Superhero landing",
				Txt.s("power.landing.how", "hold crouch as you land a big fall", new Object[0]),
				"Fall more than 4 blocks holding crouch, or come down out of the sky on thrusters or the glider holding crouch: you land on one knee with a shockwave that throws back everything near you and hurts monsters. The higher you came from, the harder it hits. No fall damage.",
				Txt.s("power.landing.cost", "soaking the fall takes energy, like a soft landing.", new Object[0])
			),
			power(
				4194304L,
				"kinetic",
				"Kinetic charge",
				Txt.s("power.kinetic.how", "take hits, then crouch and punch", new Object[0]),
				Txt.s(
						"power.kinetic.more",
						"Hits you take charge your cubes, in any form, and so do shots that hit your shield wall (they glow violet as it fills). Crouch and punch to let it all out as a blast in front of you, on the ground, on thrusters or gliding, or roll into something as a ball. The more you stored, the farther and harder it hits.",
						new Object[0]
					)
					+ Txt.s("power.kinetic.lattice", " Let it go at lattice instead, and the whole line of it is charged, up to a minute.", new Object[0]),
				"",
				null
			),
			power(
				268435456L,
				"swarmshot",
				"Swarm shot",
				swarmShotHow(),
				"Throw a ball of your nanites at whatever you're aiming at, up to 192 blocks away. It locks on and follows it, then bursts into a tiny swarm that stings it for a second (half a heart a sting, 2 hearts in all) and flies back into you. Aim at things lying on the ground, or finish a mob off with it, and the swarm brings what's there back to you. No cooldown: up to 5 swarms can be out at once. It hits end crystals, shulkers' bullets, fireballs and wind charges too, and flies between bars.",
				Txt.s("power.swarmshot.cost", "%s energy a throw.", new Object[]{amount(4.0F)})
			),
			power(
				8388608L,
				"decoy",
				"Decoy",
				press(NanoInput.DECOY_KEY),
				Txt.s(
					"power.decoy.more",
					"Half your cubes step off as a running copy of you that monsters chase instead. You're see-through until it comes back (after 12 seconds, when you %s, or when it's torn apart). Works while gliding, flying, climbing or rolling too: it drops to the ground and runs.",
					new Object[]{
						NanoInput.DECOY_KEY.isUnbound()
							? Txt.s("power.decoy.call_back", "call it back", new Object[0])
							: Txt.s("power.decoy.press_again", "press %s again", new Object[]{decoyKey})
					}
				),
				"",
				Txt.s("guide.energy", "%s energy", new Object[]{amount(8.0F)}) + "."
			),
			power(
				16777216L,
				"size",
				"Giant and tiny",
				NanoInput.SIZE_KEY.isUnbound() ? wheel() : Txt.s("power.size.how", "press %1$s (crouch + %1$s for tiny)", new Object[]{sizeKey}),
				"A see-through giant two and a half times as tall: longer strides, step up blocks, reach farther, hit harder. Or a mini you that fits anywhere. Press it again for your own size. Works gliding and on thrusters too, and a giant who rolls up is a boulder.",
				Txt.s("power.size.cost", "a giant takes %s; tiny takes %s.", new Object[]{energy(4.0F, 0.19999999F), amount(1.0F)})
			),
			power(
				33554432L,
				"flow",
				"Flow over rough ground",
				Txt.s("power.flow.how", "happens by itself", new Object[0]),
				Txt.s(
						"power.flow.more2",
						"Your cubes pour up over what's in your way, so forests and mountainsides go as easily as plains: walking you flow up a block without jumping, and up two where you walk straight at them (at a slant, push on a moment); running, up two anywhere; and a jump at a two-block ledge pours you up over its edge. The ball rolls up steps too. Crouching keeps you to ordinary steps.",
						new Object[0]
					)
					+ Txt.s("power.flow.chilled", " Chilled, you only flow up one block.", new Object[0]),
				"",
				null
			),
			power(
				67108864L,
				"slip",
				"Slip through",
				Txt.s("power.slip.how", "walk into bars, a fence, leaves or any gap", new Object[0]),
				"Your cubes stream through the gaps to the other side: iron bars, chains, fences and gates, copper grates, leaves, doors and trapdoors with holes in them, and any gap a block leaves: a slab or a stair turned so you can see past it, the sliver round a chest, a cauldron's legs. Crouch and hold still on a trapdoor or leaves to sink through. Solid blocks and solid doors still stop you.",
				null
			),
			power(
				536870912L,
				"arrows",
				"Arrows pass through",
				Txt.s("power.arrows.how", "happens by itself", new Object[0]),
				"Arrows slip through your cubes the way you slip through bars: a hole opens as one reaches you, it flies on through and out the other side without hurting you, and the hole closes behind it. In your own shape (the suit on or off: it's nanites too), the swarm, the glider, on thrusters, on the grapple or climbing; not as a ball, or disguised as a block or a mob. Tridents still hit, and so do Tracker Arrows and Nanite Arrows (nanites catch hold of nanites). A Stray's arrows are cold: they hit, and chill you.",
				Txt.s("power.arrows.cost", "%s energy an arrow; without enough, arrows hit you.", new Object[]{amount(4.0F)})
			),
			power(
				1073741824L,
				"water",
				"Riptide: rain and water",
				Txt.s(
					"power.water.how2",
					"soak a Riptide book into your suit (%s); in the rain press %s + %s; %s gathers rain or water",
					new Object[]{
						suitKey,
						key(Minecraft.getInstance().options.keySprint),
						key(Minecraft.getInstance().options.keyJump),
						NanoInput.WATER_KEY.isUnbound() ? wheel() : key(NanoInput.WATER_KEY)
					}
				),
				Txt.s(
					"power.water.more2",
					"With Riptide in your nanites (soak a book with %s, or take in a trident that has it), out in the rain press %s + %s and the rain holds you the way water does: %s swims where you look, %s rises, %s dives, and with nothing held you sink slowly. Land, or leave the rain, to let go. Underwater you swim much faster and leap out like a dolphin. %s gathers the rain or the sea into water you hold (%s again: the next shape: ball, floor, wall, pillar); scroll to move it nearer or farther, %s and scroll to stretch it, right-click to set it as solid water you can stand on, left-click to throw it (it puts out fires and hurts blazes and endermen), %s and left-click to let it go. In the rain your bridge's wave is rain water and goes faster, and your shield wall is a curtain of rain that puts out fire and stops fireballs. Never real water: no floods.",
					new Object[]{
						suitKey,
						key(Minecraft.getInstance().options.keySprint),
						key(Minecraft.getInstance().options.keyJump),
						key(Minecraft.getInstance().options.keyUp),
						key(Minecraft.getInstance().options.keyJump),
						key(Minecraft.getInstance().options.keyShift),
						NanoInput.WATER_KEY.isUnbound() ? wheel() : key(NanoInput.WATER_KEY),
						NanoInput.WATER_KEY.isUnbound() ? wheel() : key(NanoInput.WATER_KEY),
						key(Minecraft.getInstance().options.keyShift),
						key(Minecraft.getInstance().options.keyShift)
					}
				),
				null,
				Txt.s(
					"power.water.cost",
					"%s energy to gather water, %s to set it, %s to throw it; swimming through the rain, %s a second.",
					new Object[]{amount(2.0F), perBlock(0.2F), amount(2.0F), amount(0.5F)}
				)
			),
			power(
				2147483648L,
				"platform",
				"Building platform",
				NanoInput.PLATFORM_KEY.isUnbound()
					? Txt.s("power.platform.how", "pick it on the power wheel (or give it a key)", new Object[0])
					: Txt.s("power.platform.how_key", "press %s, or pick it on the power wheel", new Object[]{key(NanoInput.PLATFORM_KEY)}),
				"Your legs and lower body spread into a 3 by 3 pad of cubes under your feet, and it stays put in the air: build from it, place and break blocks as on the ground. Its edges hold you as if you were crouching. Hold jump to raise it and hold crouch to lower it, a block a second; tap a direction twice to slide it a block that way. Friends can stand on it too. Jump twice (or pick it again) to take it in: a soft landing catches you.",
				Txt.s("guide.cost_line", "%s.", new Object[]{energy(1.0F, 0.3F)})
			),
			power(
				134217728L,
				"seeds",
				"Seed Nanites",
				Txt.s("power.seeds.how", "use the Seed Nanites item on a block or on water", new Object[0]),
				Txt.s(
						"power.seeds.more",
						"Put a pinch of nanites into a block (one each; blocks side by side are one piece) or into a pond (one for all of it). Then, with an empty hand, look at it and right-click to lift it: it floats where you look. Right-click to set it down (or pour the water) where you look, left-click to throw it, crouch + left-click to send it back, and the mouse wheel moves it nearer or farther (or, looking at your water, picks how much). Your own nanite walls open to let you through, and your own nanite water holds you up (crouch to sink in). Only you can move what you put them in. Not chests and other blocks that store things, doors, beds or anything unbreakable. Sand and gravel keep them when they fall. A Nanite Magnet takes them back out.",
						new Object[0]
					)
					+ Txt.s(
						"power.seeds.gate",
						" And a wall of them is a gate for everybody: put lattice against it, and while there's a redstone signal on the lattice, the whole wall is open, any size, any shape, without a piston. It shuts again when the signal's gone, and waits while somebody's in the way.",
						new Object[0]
					),
				"",
				Txt.s("power.seeds.cost", "%s energy to lift, plus %s; %s to throw.", new Object[]{amount(1.0F), perBlock(0.1F), amount(1.0F)})
			),
			power(
				17179869184L,
				"marker",
				"Markers",
				NanoInput.MARKER_KEY.isUnbound()
					? wheel()
					: Txt.s("power.marker.how_key", "press %s, or pick it on the power wheel", new Object[]{key(NanoInput.MARKER_KEY)}),
				"Leave a pinch of your nanites in the block you're looking at (up to 32 blocks away) and give it a name. Your markers show where they are, through walls, with how far, while a scan's lights last and while the power wheel is open (up to 512 blocks away), and a faint pattern of cyan dots shows on a marked block near you. Up to 8; use it again on a marked block to take that one back, or take them back here. Break the block and its nanites come home. Share markers (here, under your markers) lets teammates on the same team see yours.",
				Txt.s("power.marker.cost", "each marker out holds %s of your energy (the end of your energy bar).", new Object[]{amount(2.0F)})
			),
			power(
				34359738368L,
				"listen",
				"Listen for villages",
				NanoInput.LISTEN_KEY.isUnbound()
					? wheel()
					: Txt.s("power.listen.how_key", "press %s, or pick it on the power wheel", new Object[]{key(NanoInput.LISTEN_KEY)}),
				"Stand still a moment and your nanites listen to the ground: an echo comes back from the nearest villages (up to 3, within 256 blocks), and they show on your screen where they are, with how far, for 20 seconds. Move and the echo is lost. Then your ears ring for a minute before you can listen again.",
				Txt.s("power.listen.cost", "%s energy.", new Object[]{amount(30.0F)})
			),
			power(
				68719476736L,
				"junk",
				"Eat junk",
				Txt.s("power.junk.how", "happens by itself, once switched on (it starts off)", new Object[0]),
				"You keep one stack of each kind of junk, and whatever you pick up past that your nanites eat instead: it flies into you with a crunch and is gone, so your inventory doesn't fill up with it. Junk is cobblestone, cobbled deepslate, dirt, gravel, andesite, diorite, granite, tuff and netherrack to begin with: change it (paint kinds Eat) in \"What your nanites pick up\" on the powers screen's Nanites tab or the power wheel's Nanites page, which also shows what's been eaten today. Never anything named or enchanted, or anything a player threw.",
				null
			),
			power(
				4294967296L,
				"pull",
				"Drops come to you",
				Txt.s("power.pull.how", "happens by itself", new Object[0]),
				Txt.s(
					"power.pull.more2",
					"Anything lying within 3 blocks that you could pick up comes to you along a thread of cubes, as long as you can see it (over a block, or up out of a little pit) and have room for it. Not something a friend threw in the last few seconds, nor what you threw away yourself until you've gone away from it and come back, and not while you're disguised as a block or a mob. Tell them what to leave alone in \"What your nanites pick up\" (every kind of thing in the game, as in the creative menu): walking over it still picks it up, unless you switch that off there too.",
					new Object[0]
				),
				"",
				null
			),
			power(
				2199023255552L,
				"reach",
				"Long reach",
				Txt.s("power.reach.how", "happens by itself", new Object[0]),
				"Your nanites stretch your arm: you reach blocks 2 farther than usual (6.5 blocks instead of 4.5), to dig, build and use them. Past your usual reach, the block you're looking at is outlined in cyan, and a thin strand of cubes flicks out from your hand to it as you dig it or use it. Not for hitting things.",
				null
			),
			power(
				8589934592L,
				"vein",
				"Take a whole vein",
				Txt.s("power.vein.how", "crouch and dig an ore, or a tree's log, with your bare nanite hand", new Object[0]),
				"The blocks of the same ore touching it come out too, one after another (up to 16; the deepslate kind counts as the same ore), or the rest of the tree's logs (up to 32; only a real tree with its own leaves, never a log wall). Each block is dug as if you dug it yourself: the same tool copied, the same drops, the same wear. It stops if something is in your hand, the tool that gets that ore wears out, or you walk away.",
				Txt.s("power.vein.cost", "%s energy for each block after the first.", new Object[]{amount(1.0F)})
			),
			power(
				4398046511104L,
				"heat",
				"Smelt what I dig",
				Txt.s("power.heat.how", "take a Heat Coil in (crouch + the suit key), then dig with your bare nanite hand", new Object[0]),
				Txt.s(
					"wheel.inside.heat.does",
					"What your bare nanite hand digs comes out smelted, as a furnace would make it: iron from iron ore, stone from cobblestone, glass from sand. Each costs a little energy; without any it comes out raw.",
					new Object[0]
				),
				null,
				Txt.s("power.heat.cost", "%s energy for each thing smelted.", new Object[]{amount(3.0F)})
			),
			power(
				8796093022208L,
				"stepback",
				"Step back",
				NanoInput.STEP_BACK_KEY.isUnbound() ? Txt.s("power.stepback.how_wheel", "take a Stray Memory in (crouch + the suit key), then pick Step back on the power wheel")
					: Txt.s("power.stepback.how", "take a Stray Memory in (crouch + the suit key), then press %s", new Object[]{key(NanoInput.STEP_BACK_KEY)}),
				Txt.s(
					"wheel.step_back.does",
					"Back to where you were four seconds ago: the place, and the fall you were in; not your health, nor what you've done since.",
					new Object[0]
				),
				null,
				Txt.s("power.stepback.cost", "%s energy each time, and %s seconds before the next.", new Object[]{amount(30.0F), 8})
			),
			power(
				549755813888L,
				"cocoon",
				"Nanite cocoon",
				Txt.s("power.cocoon.how", "happens by itself, when you die with nanites in you", new Object[0]),
				"Everything you were carrying (and the shulker box inside you) waits for you in a glowing cocoon of nanites where you died, instead of spilling on the ground. Only you, or a teammate on your team, can open it; nothing can break it or move it, and it never goes away by itself. In lava it forms on the nearest bank, and falling out of the world, where you last stood. A beam of light shows where it is when you're near, a scan shows it from anywhere in that world, and home points to it. Up to 2 at a time. Tools inside you stay inside you, a little worn; your experience drops as usual.",
				Txt.s("power.cocoon.cost", "each cocoon holds %s of your energy (the end of your energy bar) until you open it.", new Object[]{amount(30.0F)})
			),
			power(
				1099511627776L,
				"lightning",
				"Draw lightning",
				Txt.s("power.lightning.how", "take a lightning rod in (crouch + the suit key), then stand out in a thunderstorm", new Object[0]),
				"In a thunderstorm, out under the sky, lightning that would strike within 48 blocks of you strikes you instead. The rod grounds it through your cubes, so it doesn't hurt you or set you alight: it overcharges you instead. Your energy goes 50 past its most (a crackling white-blue part on the end of the bar) and drains back down over 30 seconds if you don't spend it, your kinetic charge fills, and sparks run over you. It's still lightning: it lights fires, and hits anyone near you. With Channeling on your suit, a kinetic blast while you're overcharged calls down all 8 of its bolts, storm or not. Off, the rod only grounds lightning that happens to hit you.",
				null
			),
			power(
				274877906944L,
				"lavashell",
				"Lava shell",
				Txt.s("power.lavashell.how", "happens by itself, when you fall into lava", new Object[0]),
				"Your cubes harden into a glowing shell around you for up to 2 seconds: lava and fire can't hurt you inside it, and it pushes you up and back toward where you last stood. When it comes down your nanites put out the flames. Then it needs 30 seconds before it can come back, so it saves you from a slip, not a swim. It needs at least 15 energy to come up, and cracks if your energy runs out.",
				Txt.s("power.lavashell.cost", "%s energy a second while it's up.", new Object[]{amount(15.0F)})
			)
		);
	}

	/** A power whose "more" is already put together in the player's language (key filled in): the same, without looking it up. */
	private static Power power(final long bit, final String id, final String name, final String how, final String more, final String unused,
		final String cost) {
		return new Power(bit, Txt.s("power." + id, name), how, more + (cost != null ? cost(cost) : ""));
	}

	/** "1 energy for every 4 blocks", or "2 energy a block". */
	private static String perBlock(final float each) {
		return each >= 1.0F ? Txt.s("guide.energy_a_block", "%s energy a block", amount(each))
			: Txt.s("guide.energy_every_blocks", "1 energy for every %s blocks", amount(1.0F / each));
	}

	/** The thrusters' boost a tick, for you (1.14.0: your Thrust upgrade). */
	static float boost() {
		final net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
		return player != null ? nanotechbody.form.EnergyRules.thrustBoost(player) : nanotechbody.form.EnergyRules.THRUST_BOOST;
	}

	/** What a soft landing costs: "1 energy for each heart it saves", or "2 energy for each half heart it saves". */
	private static String heartCost() {
		final net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
		final float perHalfHeart = player != null ? nanotechbody.form.EnergyRules.perDamage(player) : nanotechbody.form.EnergyRules.CUSHION_PER_DAMAGE;
		return perHalfHeart >= 1.0F ? Txt.s("guide.energy_half_heart", "%s energy for each half heart it saves", amount(perHalfHeart))
			: Txt.s("guide.energy_heart", "%s energy for each heart it saves", amount(perHalfHeart * 2.0F));
	}
}
