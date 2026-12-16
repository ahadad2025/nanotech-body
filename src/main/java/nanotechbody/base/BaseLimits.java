package nanotechbody.base;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;

/**
 * How big bases can be and how far apart, for a world (ops change them with /nanoworld base ...):
 * - across: one dome at most this far between its rods (256; 100 before 1.16.1);
 * - size: a base (one owner's touching domes) at most this many blocks each way (512; 250 before 1.16.1);
 * - spacing: one owner's bases at least this far apart, edge to edge, in each dimension (1,000);
 * - clearance: no dome this near someone else's base unless they've let you in (50);
 * - on: whether domes work at all here.
 */
public record BaseLimits(int across, int size, int spacing, int clearance, boolean on) {
	public static final BaseLimits DEFAULT = new BaseLimits(256, 512, 1000, 50, true);
	public static final Codec<BaseLimits> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("across", DEFAULT.across).forGetter(BaseLimits::across),
		Codec.INT.optionalFieldOf("size", DEFAULT.size).forGetter(BaseLimits::size),
		Codec.INT.optionalFieldOf("spacing", DEFAULT.spacing).forGetter(BaseLimits::spacing),
		Codec.INT.optionalFieldOf("clearance", DEFAULT.clearance).forGetter(BaseLimits::clearance),
		Codec.BOOL.optionalFieldOf("on", true).forGetter(BaseLimits::on)
	).apply(instance, BaseLimits::new));

	/** The same, with these changed (-1 or null: as it is). */
	public BaseLimits with(final int newAcross, final int newSize, final int newSpacing, final int newClearance, final Boolean newOn) {
		return new BaseLimits(newAcross < 0 ? across : newAcross, newSize < 0 ? size : newSize, newSpacing < 0 ? spacing : newSpacing,
			newClearance < 0 ? clearance : newClearance, newOn == null ? on : newOn);
	}

	/** The running world's (read once it starts; see Bases). */
	static volatile BaseLimits current = DEFAULT;

	public static BaseLimits of(final MinecraftServer server) {
		final BaseLimits saved = server.overworld().getAttached(nanotechbody.form.NanoAttachments.BASE_LIMITS);
		return saved != null ? saved : DEFAULT;
	}

	public static void set(final MinecraftServer server, final BaseLimits limits) {
		server.overworld().setAttached(nanotechbody.form.NanoAttachments.BASE_LIMITS, limits);
		final boolean switched = current.on() != limits.on();
		current = limits;
		if (switched) {
			// every dome switches with it
			for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
				Bases.get(level).changed();
			}
		}
	}
}
