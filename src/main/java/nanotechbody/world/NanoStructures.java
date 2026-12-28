package nanotechbody.world;

import nanotechbody.NanotechBody;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** The mod's structures (1.14.0): the abandoned nanite camp (design 35; see NaniteCampStructure). */
public final class NanoStructures {
	private NanoStructures() {
	}

	public static final StructureType<NaniteCampStructure> CAMP = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_camp"), () -> NaniteCampStructure.CODEC);

	public static final StructurePieceType CAMP_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_camp"), (StructurePieceType.ContextlessType) NaniteCampPiece::new);

	/** (Touching the class registers them.) */
	public static void init() {
		FieldNotes.init();
		Trail.init();
	}
}
