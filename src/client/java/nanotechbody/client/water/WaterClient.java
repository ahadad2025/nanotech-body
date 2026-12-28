package nanotechbody.client.water;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.client.NanoInput;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.look.DecoyStream;
import nanotechbody.client.seed.SeedClient;
import nanotechbody.net.NanoPayloads;
import nanotechbody.water.HeldWater;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Your own game's side of gathered water (see water.HeldWater, WaterServer). Holding some, it floats where you look,
 * and the mouse does what it does with lifted Seed Nanites:
 * <ul>
 * <li>right-click: set it (solid water where it floats);</li>
 * <li>left-click: throw it; crouch and left-click: let it go (it splashes down);</li>
 * <li>mouse wheel: nearer or farther; crouching, stretch it or squash it.</li>
 * </ul>
 * Its shape is picked on the power wheel (or the water key, holding some: the next shape). Gathering is on the power
 * wheel too, or the water key (unset at first).
 */
public final class WaterClient {
	private WaterClient() {
	}

	/** Right- or left-click still held from what it last did here: held, it doesn't do the next thing too. */
	private static boolean useHeld;
	private static boolean attackHeld;
	private static final int CUBES = 90;
	private static int since;

	public static void init() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HeldWater.TYPE, HeldWaterRenderer::new);
		HeldWater.letGo = water -> {
			float x = (float)water.getX();
			float y = (float)water.getY();
			float z = (float)water.getZ();
			CloudRegistry.decoyBack(water.ownerId(), x, y, z, false);
			DecoyStream.start(water.ownerId(), x, y, z, false, 90);
	};
	}

	/** The water you hold now (yours, floating where you look), or null. */
	public static @Nullable HeldWater holding(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			return null;
		}
		final List<HeldWater> mine = minecraft.level.getEntitiesOfClass(HeldWater.class, player.getBoundingBox().inflate(14.0),
			water -> water.ownerId() == player.getId() && water.mode() == HeldWater.HELD);
		return mine.isEmpty() ? null : mine.getFirst();
	}

	/** Once a tick: whether the mouse buttons are still held, and the water key. */
	public static void tick(final Minecraft minecraft) {
		if (!minecraft.options.keyUse.isDown()) {
			useHeld = false;
		}
		if (!minecraft.options.keyAttack.isDown()) {
			attackHeld = false;
		}

		HeldWater water = HeldWater.SEEN.isEmpty() ? null : holding(minecraft);
		if (water != null && water.gathering()) {
			if (minecraft.options.keyUse.isDown()) {
				useHeld = true;
			}

			if ((NanoInput.WATER_KEY.isDown() || minecraft.options.keyUse.isDown()) && ++since % 4 == 0) {
				send(69);
			}
		}
		while (NanoInput.WATER_KEY.consumeClick()) {
			if (minecraft.player != null && minecraft.gui.screen() == null) {
				send(NanoPayloads.Action.WATER_GATHER);
			}
		}
	}

	/** A right-click while holding water: set it. True if it did (the game does nothing else with the click). */
	public static boolean use(final Minecraft minecraft) {
		if (holding(minecraft) == null) {
			return false;
		}

		if (!useHeld) {
			if (!holding(minecraft).gathering()) {
				send(38);
			}

			useHeld = true;
		}

		return true;
	}

	/** A left-click while holding water: throw it (crouching: let it go). True if it did. */
	public static boolean attack(final Minecraft minecraft) {
		if (holding(minecraft) == null) {
			return false;
		}
		if (!attackHeld) {
			final boolean crouch = minecraft.player.isShiftKeyDown() || minecraft.options.keyShift.isDown();
			send(crouch ? NanoPayloads.Action.WATER_LET_GO : NanoPayloads.Action.WATER_THROW);
			attackHeld = true;
		}
		return true;
	}

	/** Left-click still held from throwing (or letting go). */
	public static boolean attackHeld() {
		return attackHeld;
	}

	/** The mouse wheel while holding water: nearer or farther (crouching: stretch or squash it). True if it was used here. */
	public static boolean scroll(final Minecraft minecraft, final double amount) {
		if (amount == 0.0 || holding(minecraft) == null) {
			return false;
		}
		final boolean crouch = minecraft.player.isShiftKeyDown() || minecraft.options.keyShift.isDown();
		if (crouch) {
			send(amount > 0 ? NanoPayloads.Action.WATER_STRETCH : NanoPayloads.Action.WATER_SQUASH);
		} else {
			send(amount > 0 ? NanoPayloads.Action.WATER_FARTHER : NanoPayloads.Action.WATER_NEARER);
		}
		return true;
	}

	public static void send(final int action) {
		NanoInput.send(new NanoPayloads.Action(action));
	}

	/** What your keys do with the water you hold, for the control hints in the corner (null: none held). */
	public static nanotechbody.client.seed.SeedClient.@Nullable Hint hint(final Minecraft minecraft) {
		final HeldWater water = holding(minecraft);
		if (water == null) {
			return null;
		} else {
		final String use = minecraft.options.keyUse.getTranslatedKeyMessage().getString();
		final String attack = minecraft.options.keyAttack.getTranslatedKeyMessage().getString();
		final String crouch = minecraft.options.keyShift.getTranslatedKeyMessage().getString();
		final List<String[]> lines = new ArrayList<>();
			if (water.gathering()) {
				lines.add(
					new String[]{
						NanoInput.WATER_KEY.isUnbound() ? use : NanoInput.WATER_KEY.getTranslatedKeyMessage().getString(),
						Txt.s("hint.water.more", "hold it for more", new Object[0])
					}
				);
				return new SeedClient.Hint(
					water.rain()
						? Txt.s("hint.water.gathering_rain", "Gathering the rain", new Object[0])
						: Txt.s("hint.water.gathering_sea", "Gathering the sea", new Object[0]),
					lines
				);
			} else {
		lines.add(new String[] {use, Txt.s("hint.water.set", "set it where it floats")});
		lines.add(new String[] {attack, Txt.s("hint.water.throw", "throw it")});
		lines.add(new String[] {crouch + " + " + attack, Txt.s("hint.water.let_go", "let it go")});
		lines.add(new String[] {Txt.s("hint.seed.mouse_wheel", "Scroll"), Txt.s("hint.seed.nearer_farther", "nearer / farther")});
		lines.add(new String[] {
						crouch
							+ " + "
							+ minecraft.options.keyUp.getTranslatedKeyMessage().getString()
							+ "/"
							+ minecraft.options.keyLeft.getTranslatedKeyMessage().getString()
							+ "/"
							+ minecraft.options.keyDown.getTranslatedKeyMessage().getString()
							+ "/"
							+ minecraft.options.keyRight.getTranslatedKeyMessage().getString(),
						Txt.s("hint.water.pull", "pull it into shape", new Object[0])
					}
				);
				lines.add(
					new String[]{
						crouch + " + " + minecraft.options.keyJump.getTranslatedKeyMessage().getString(), Txt.s("hint.water.tall", "pull it up", new Object[0])
					}
				);
				lines.add(
					new String[]{crouch + " + " + Txt.s("hint.seed.mouse_wheel", "Scroll"), Txt.s("hint.water.stretch", "stretch / squash")});
		final String title = water.rain() ? Txt.s("hint.water.holding_rain", "Holding rain water: %s", water.shape().title())
			: Txt.s("hint.water.holding_sea", "Holding sea water: %s", water.shape().title());
		return new nanotechbody.client.seed.SeedClient.Hint(title, lines);
	}
		}
	}
}
