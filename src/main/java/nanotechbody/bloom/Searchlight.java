package nanotechbody.bloom;

import net.minecraft.world.phys.Vec3;

public interface Searchlight {
	int alarmed();

	boolean storm();

	boolean tame();

	Vec3 lensWay(final float var1);
}
