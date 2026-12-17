package nanotechbody.mixin;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.datafixers.util.Pair;
import java.time.Duration;
import java.util.function.Predicate;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * /locate (1.19.5, see server LocateCommands): open to everyone, for its new parts (your base, your Nanite Beacons); its
 * game's own parts (structure, biome, poi) still only for operators, as before. And a structure is told exactly: its
 * height too, from where its first piece is (and a stronghold's end portal room).
 */
@Mixin(LocateCommand.class)
public abstract class LocateCommandMixin {
	@Redirect(method = "register", at = @At(value = "INVOKE",
		target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;requires(Ljava/util/function/Predicate;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"))
	private static ArgumentBuilder<CommandSourceStack, ?> nanotech$everyone(final LiteralArgumentBuilder<CommandSourceStack> builder,
		final Predicate<CommandSourceStack> requirement) {
		return builder;
	}

	@Redirect(method = "register", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/commands/Commands;literal(Ljava/lang/String;)Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;"))
	@SuppressWarnings("unchecked")
	private static LiteralArgumentBuilder<CommandSourceStack> nanotech$operatorParts(final String name) {
		final LiteralArgumentBuilder<CommandSourceStack> literal = Commands.literal(name);
		return name.equals("locate") ? literal
			: (LiteralArgumentBuilder<CommandSourceStack>) literal.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
	}

	@Inject(method = "showLocateResult(Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/core/BlockPos;Lcom/mojang/datafixers/util/Pair;Ljava/lang/String;ZLjava/lang/String;Ljava/time/Duration;)I",
		at = @At("HEAD"), cancellable = true)
	private static void nanotech$exactly(final CommandSourceStack source, final BlockPos sourcePos, final Pair<BlockPos, ? extends Holder<?>> found,
		final String key, final boolean includeY, final String name, final Duration took, final CallbackInfoReturnable<Integer> cir) {
		if ("commands.locate.structure.success".equals(key) && found.getSecond().value() instanceof Structure structure) {
			final Integer distance = nanotechbody.server.LocateCommands.structure(source, sourcePos, found.getFirst(), structure, name);
			if (distance != null) {
				cir.setReturnValue(distance);
			}
		}
	}
}
