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

/**
 * Places the laboratory underground, with its hatch in the corner block that /locate reports plus 8. Each room
 * is its own piece, so a chunk only builds what reaches into it.
 */
public final class LabStructure extends Structure {
    private static final MapCodec<LabStructure> CODEC = simpleCodec(LabStructure::new);
    private static final StructureType<LabStructure> TYPE = () -> CODEC;
    private static final StructurePieceType.ContextlessType PIECE = Piece::new;
    // Parts are placed in this order: rooms, then what cuts through them, then the terminal's wiring.
    private static final int ROOM = 0;
    private static final int STAIRS = 1;
    private static final int SHAFT = 2;
    private static final int LINK = 3;

    private LabStructure(StructureSettings settings) {
        super(settings);
    }

    static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, LabBlocks.id("lab"), TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, LabBlocks.id("lab_part"), PIECE);
    }

    /** How deep below ground the upper floor goes, leaving room for the lower one. */
    public static int floorFor(int surface, int minY) {
        return Math.max(minY - LabLayout.LOWER + 4, surface - 26);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX() + 8;
        int z = context.chunkPos().getMinBlockZ() + 8;
        int surface = height(context, x, z);
        // Dry land only: a hatch on the sea bed would flood the whole laboratory.
        if (surface < context.chunkGenerator().getSeaLevel()) return Optional.empty();
        // The roof must stay under the lowest ground anywhere above the complex.
        int lowest = surface - 16;
        for (int dx = -80; dx <= 80; dx += 40) {
            for (int dz = -60; dz <= 100; dz += 40) lowest = Math.min(lowest, height(context, x + dx, z + dz));
        }
        int floor = floorFor(Math.min(surface, lowest + 16), context.heightAccessor().getMinY());
        BlockPos origin = new BlockPos(x, floor, z);
        long seed = context.seed() * 31 + context.chunkPos().pack();
        return Optional.of(new GenerationStub(origin, builder -> {
            LabLayout layout = LabLayout.cached(seed);
            for (int i = 0; i < layout.rooms().size(); i++) builder.addPiece(new Piece(ROOM, i, origin, surface, seed));
            for (int i = 0; i < layout.rooms().size(); i++) {
                LabLayout.Room room = layout.rooms().get(i);
                if (room.type() == LabLayout.Type.STAIRS && room.y() == 0) builder.addPiece(new Piece(STAIRS, i, origin, surface, seed));
            }
            builder.addPiece(new Piece(SHAFT, 0, origin, surface, seed));
            builder.addPiece(new Piece(LINK, 0, origin, surface, seed));
        }));
    }

    private static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    private static BoundingBox box(int part, int index, BlockPos origin, int surface, long seed) {
        if (part == SHAFT) {
            return new BoundingBox(origin.getX() - 2, origin.getY(), origin.getZ() - 2, origin.getX() + 2,
                    Math.max(surface + 1, origin.getY() + 6), origin.getZ() + 2);
        }
        LabLayout layout = LabLayout.cached(seed);
        if (part == LINK) return new BoundingBox(layout.terminal(origin));
        BlockPos centre = layout.rooms().get(index).centre(origin);
        int bottom = part == STAIRS ? centre.getY() + LabLayout.LOWER : centre.getY();
        return new BoundingBox(centre.getX() - 10, bottom, centre.getZ() - 10,
                centre.getX() + 18, centre.getY() + 6, centre.getZ() + 18);
    }

    private static final class Piece extends StructurePiece {
        private final int part;
        private final int index;
        private final BlockPos origin;
        private final int surface;
        private final long seed;

        private Piece(int part, int index, BlockPos origin, int surface, long seed) {
            super(PIECE, 0, box(part, index, origin, surface, seed));
            this.part = part;
            this.index = index;
            this.origin = origin;
            this.surface = surface;
            this.seed = seed;
        }

        private Piece(CompoundTag tag) {
            super(PIECE, tag);
            this.part = tag.getIntOr("part", 0);
            this.index = tag.getIntOr("index", 0);
            this.origin = new BlockPos(tag.getIntOr("ox", 0), tag.getIntOr("oy", 0), tag.getIntOr("oz", 0));
            this.surface = tag.getIntOr("surface", 0);
            this.seed = tag.getLongOr("seed", 0);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putInt("part", part);
            tag.putInt("index", index);
            tag.putInt("ox", origin.getX());
            tag.putInt("oy", origin.getY());
            tag.putInt("oz", origin.getZ());
            tag.putInt("surface", surface);
            tag.putLong("seed", seed);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            LabLayout layout = LabLayout.cached(seed);
            switch (part) {
                case ROOM -> LabBuilder.room(level, box, origin, layout, layout.rooms().get(index));
                case STAIRS -> LabBuilder.stairs(level, box, origin, layout, layout.rooms().get(index));
                case SHAFT -> LabBuilder.shaft(level, box, origin, surface);
                default -> LabBuilder.link(level, box, origin, layout);
            }
        }
    }
}
