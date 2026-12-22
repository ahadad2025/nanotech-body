package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import nanotechbody.client.bloom.BloomMusic;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** (1.32.1) The Bloom's music changes with the time of day (see BloomMusic). */
@Mixin(Minecraft.class)
public abstract class BloomMusicMixin {
	@ModifyReturnValue(method = "getSituationalMusic", at = @At("RETURN"))
	private @Nullable Music nanotech$bloomMusic(final @Nullable Music music) {
		return BloomMusic.at((Minecraft) (Object) this, music);
	}
}
