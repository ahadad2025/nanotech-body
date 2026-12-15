package nanotechbody.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Markers (1.12.0): a pinch of your nanites left in a block you looked at, with a name. They show you where they are
 * (through walls, with how far) while a scan's lights last and while the power wheel is open. Up to {@link #MOST}; each one
 * out holds {@link #HOLDS} of your energy (it's your nanites out there): your energy bar's end is held while they're out.
 * Break the block and that marker's nanites come home. Kept when you log out, and after dying.
 */
public final class Markers {
	private Markers() {
	}

	public static final int MOST = 8;
	/** Energy each marker holds (the bar's top end, out of EnergyRules.MAX). */
	public static final float HOLDS = 2.0F;
	/** How far away a block can be marked (blocks). */
	public static final double REACH = 32.0;
	/** How far away markers show (blocks). */
	public static final double SEEN = 512.0;
	/** The longest name (characters). */
	public static final int NAME = 32;

	public record Marker(ResourceKey<Level> dimension, BlockPos pos, String name) {
		public static final Codec<Marker> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Marker::dimension),
			BlockPos.CODEC.fieldOf("pos").forGetter(Marker::pos),
			Codec.STRING.optionalFieldOf("name", "").forGetter(Marker::name)
		).apply(instance, Marker::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Marker> STREAM_CODEC = StreamCodec.composite(
			ResourceKey.streamCodec(Registries.DIMENSION), Marker::dimension,
			BlockPos.STREAM_CODEC, Marker::pos,
			ByteBufCodecs.STRING_UTF8, Marker::name,
			Marker::new);

		public boolean at(final ResourceKey<Level> where, final BlockPos block) {
			return this.dimension == where && this.pos.equals(block);
		}
	}

	/** This player's markers (none: an empty list). */
	public static List<Marker> of(final Player player) {
		final List<Marker> markers = player.getAttached(NanoAttachments.MARKERS);
		return markers != null ? markers : List.of();
	}

	/** The energy the markers out are holding (0 where powers are free). */
	public static float held(final Player player) {
		return EnergyRules.fair(player) ? of(player).size() * HOLDS : 0.0F;
	}
}
