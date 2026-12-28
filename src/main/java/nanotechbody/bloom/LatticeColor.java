package nanotechbody.bloom;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public enum LatticeColor implements StringRepresentable {
	NONE("none"),
	WHITE("white"),
	ORANGE("orange"),
	MAGENTA("magenta"),
	LIGHT_BLUE("light_blue"),
	YELLOW("yellow"),
	LIME("lime"),
	PINK("pink"),
	GRAY("gray"),
	LIGHT_GRAY("light_gray"),
	CYAN("cyan"),
	PURPLE("purple"),
	BLUE("blue"),
	BROWN("brown"),
	GREEN("green"),
	RED("red"),
	BLACK("black");

	private final String name;
	private static final int[] RGB = new int[]{
		6091496,
		16383998,
		16351261,
		13061821,
		3847130,
		16701501,
		8439583,
		15961002,
		7042168,
		10329495,
		1481884,
		8991416,
		3949738,
		8606770,
		6192150,
		11546150,
		3816002
	};

	LatticeColor(final String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}

	public static int rgb(LatticeColor color) {
		return RGB[color.ordinal()];
	}

	public static @Nullable LatticeColor of(ItemStack stack) {
		String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		if (!stack.isEmpty() && item.startsWith("minecraft:") && item.endsWith("_dye")) {
			for (LatticeColor color : values()) {
				if (item.equals("minecraft:" + color.name + "_dye")) {
					return color;
				}
			}

			return null;
		} else {
			return null;
		}
	}
}
