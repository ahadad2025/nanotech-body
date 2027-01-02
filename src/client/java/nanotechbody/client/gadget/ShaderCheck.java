package nanotechbody.client.gadget;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.lang.reflect.Method;

/** Is a shader pack on (Iris)? Shader packs light the world their own way, so the mod's own light tints stay off. */
public final class ShaderCheck {
	private ShaderCheck() {
	}

	private static boolean looked;
	private static Object api;
	private static Method inUse;

	public static boolean shadersOn() {
		if (!looked) {
			looked = true;
			try {
				final Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				api = type.getMethod("getInstance").invoke(null);
				inUse = type.getMethod("isShaderPackInUse");
			} catch (ReflectiveOperationException | LinkageError missing) {
				api = null;
			}
		}
		if (api == null) {
			return false;
		}
		try {
			return (Boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException failure) {
			return false;
		}
	}

	/**
	 * (1.33.9) With a shader pack on, Iris draws only what it has a program for, and the mod's own light was none of it:
	 * jets, domes and the nanites' glow were gone. It's told they're what glows on creatures, like a spider's eyes: every
	 * pack leaves those their own color and strength. (Lightning a pack may draw in the weather's color and always at full
	 * strength, which made a white sheet of a platform's faint shine.)
	 */
	public static RenderPipeline asEyes(final RenderPipeline ours) {
		try {
			final Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			try {
				// (what Iris does itself behind its way in for mods: that one guesses, and took this for something it hides)
				final Class<?> key = Class.forName("net.irisshaders.iris.pipeline.programs.ShaderKey");
				Class.forName("net.irisshaders.iris.pipeline.IrisPipelines").getMethod("assignPipeline", RenderPipeline.class, key).invoke(null, ours, named(key, "ENTITIES_EYES"));
			} catch (ReflectiveOperationException | LinkageError | RuntimeException changed) {
				final Class<?> program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
				type.getMethod("assignPipeline", RenderPipeline.class, program).invoke(type.getMethod("getInstance").invoke(null), ours, named(program, "EMISSIVE_ENTITIES"));
			}
		} catch (ClassNotFoundException none) {
			return ours; // (no Iris)
		} catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
			nanotechbody.NanotechBody.LOG.warn("With a shader pack on, some of the nanites' light won't show: {}", failure.toString());
		}
		return ours;
	}

	private static Object named(final Class<?> type, final String name) throws NoSuchFieldException {
		for (Object one : type.getEnumConstants()) {
			if (((Enum<?>) one).name().equals(name)) {
				return one;
			}
		}
		throw new NoSuchFieldException(name);
	}

	/** The mod's own kinds of light, made while the game starts, so Iris knows them before it gets a shader pack ready. */
	public static void tellIris() {
		try {
			Class.forName("net.irisshaders.iris.api.v0.IrisApi", false, ShaderCheck.class.getClassLoader());
		} catch (ClassNotFoundException | LinkageError none) {
			return;
		}
		nanotechbody.client.look.SoftLight.bright(false);
		nanotechbody.client.look.SoftLight.bright(true);
	}
}
