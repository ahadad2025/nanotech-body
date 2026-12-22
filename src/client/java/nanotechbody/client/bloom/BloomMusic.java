package nanotechbody.client.bloom;

import nanotechbody.NanoSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.Music;
import org.jspecify.annotations.Nullable;

/** (1.32.1) The Nanite Bloom's music goes by the time of day: Daybloom while the sun's up, Nightbloom after dark. */
public final class BloomMusic {
	/** Ten to twenty minutes between songs, as in the game's own biomes. */
	private static final Music NIGHT = new Music(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(NanoSounds.MUSIC_BLOOM_NIGHT), 12000, 24000, false);

	private BloomMusic() {
	}

	/** What to play instead of the music the game picked for where you are (its own choice, everywhere but in the Bloom at night). */
	public static @Nullable Music at(final Minecraft minecraft, final @Nullable Music picked) {
		return picked != null && minecraft.level != null && picked.sound().value() == NanoSounds.MUSIC_BLOOM && minecraft.level.isDarkOutside() ? NIGHT : picked;
	}
}
