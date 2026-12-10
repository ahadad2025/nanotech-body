package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import nanotechbody.mob.NaniteMobs;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A nanite mob's name says so: "Nanite Cow" (in death messages, on spawn eggs' tooltips, everywhere it's named). */
@Mixin({Entity.class, net.minecraft.world.entity.npc.villager.Villager.class})
public abstract class NaniteNameMixin {
	@ModifyReturnValue(method = "getTypeName", at = @At("RETURN"))
	private Component nanotech$naniteName(final Component name) {
		return NaniteMobs.is((Entity) (Object) this) ? Component.translatableWithFallback("nanotechbody.nanite_mob.name", "Nanite %s", name) : name;
	}
}
