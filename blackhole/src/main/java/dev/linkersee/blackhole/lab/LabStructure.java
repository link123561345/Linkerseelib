package dev.linkersee.blackhole.lab;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Places the laboratory underground, with its hatch in the corner block that /locate reports plus 8. */
public final class LabStructure extends Structure {
    private static final MapCodec<LabStructure> CODEC = simpleCodec(LabStructure::new);
    private static final StructureType<LabStructure> TYPE = () -> CODEC;
    private static final StructurePieceType.ContextlessType PIECE = Piece::new;

    private LabStructure(StructureSettings settings) {
        super(settings);
    }

    static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, LabBlocks.id("lab"), TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, LabBlocks.id("lab"), PIECE);
    }

    /** How deep below ground the floor goes, staying inside the world. */
    public static int floorFor(int surface, int minY) {
        return Math.max(minY + 4, surface - 26);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX() + 8;
        int z = context.chunkPos().getMinBlockZ() + 8;
        int surface = context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        // Dry land only: a hatch on the sea bed would flood the whole laboratory.
        if (surface < context.chunkGenerator().getSeaLevel()) return Optional.empty();
        BlockPos origin = new BlockPos(x, floorFor(surface, context.heightAccessor().getMinY()), z);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new Piece(origin, surface))));
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    private static final class Piece extends StructurePiece {
        private final BlockPos origin;
        private final int surface;

        private Piece(BlockPos origin, int surface) {
            super(PIECE, 0, LabBuilder.bounds(origin, surface));
            this.origin = origin;
            this.surface = surface;
        }

        private Piece(CompoundTag tag) {
            super(PIECE, tag);
            this.origin = new BlockPos(tag.getIntOr("ox", 0), tag.getIntOr("oy", 0), tag.getIntOr("oz", 0));
            this.surface = tag.getIntOr("surface", 0);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putInt("ox", origin.getX());
            tag.putInt("oy", origin.getY());
            tag.putInt("oz", origin.getZ());
            tag.putInt("surface", surface);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            LabBuilder.build(level, box, origin, surface);
        }
    }
}
