package dev.linkersee.blackhole.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Lays out the laboratory around its entrance shaft. World generation calls this once for every chunk it
 * touches, so every choice depends only on the position.
 */
public final class LabBuilder {
    /** Inner floor areas as {x0, x1, z0, z1} relative to the shaft. */
    private static final int[][] ROOMS = {
            {-3, 3, -3, 3},       // airlock
            {-1, 1, 4, 5},
            {-8, 8, 6, 20},       // main hall
            {-19, -10, 8, 17},    // archive
            {-9, -9, 11, 13},
            {10, 19, 8, 17},      // containment
            {9, 9, 11, 13},
            {-1, 1, 21, 34},      // the long corridor
            {-8, 8, 35, 47},      // data centre
    };

    private final LevelAccessor level;
    private final BoundingBox clip;
    private final int x;
    private final int y;
    private final int z;

    private LabBuilder(LevelAccessor level, BoundingBox clip, BlockPos origin) {
        this.level = level;
        this.clip = clip;
        this.x = origin.getX();
        this.y = origin.getY();
        this.z = origin.getZ();
    }

    static BoundingBox bounds(BlockPos origin, int surface) {
        return new BoundingBox(origin.getX() - 20, origin.getY(), origin.getZ() - 4,
                origin.getX() + 20, Math.max(surface + 1, origin.getY() + 6), origin.getZ() + 48);
    }

    /** {@code origin} is the floor under the shaft; {@code surface} the first free block above the ground. */
    public static void build(LevelAccessor level, BoundingBox clip, BlockPos origin, int surface) {
        var lab = new LabBuilder(level, clip, origin);
        lab.shell();
        lab.furnish();
        lab.shaft(surface);
    }

    private static boolean inside(int dx, int dz) {
        for (int[] r : ROOMS) {
            if (dx >= r[0] && dx <= r[1] && dz >= r[2] && dz <= r[3]) return true;
        }
        return false;
    }

    private static boolean wall(int dx, int dz) {
        if (inside(dx, dz)) return false;
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                if (inside(dx + i, dz + k)) return true;
            }
        }
        return false;
    }

    private static int roll(int dx, int dy, int dz) {
        int h = dx * 73428767 ^ dy * 912931 ^ dz * 42317861;
        h = (h ^ (h >>> 13)) * 0x5bd1e995;
        return Math.floorMod(h ^ (h >>> 15), 100);
    }

    private void set(int dx, int dy, int dz, BlockState state) {
        var pos = new BlockPos(x + dx, y + dy, z + dz);
        if (clip == null || clip.isInside(pos)) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private void set(int dx, int dy, int dz, Block block) {
        set(dx, dy, dz, block.defaultBlockState());
    }

    private void facing(int dx, int dy, int dz, Block block, Direction direction) {
        set(dx, dy, dz, block.defaultBlockState().setValue(FacingBlock.FACING, direction));
    }

    private Block wallBlock(int dx, int dy, int dz) {
        if (dy == 4) return LabBlocks.RUSTY;
        if (dy == 1 && dz >= 21) return LabBlocks.HAZARD;
        int roll = roll(dx, dy, dz);
        return roll < 20 ? LabBlocks.CRACKED : roll < 26 ? LabBlocks.RUSTY : LabBlocks.WALL;
    }

    private void shell() {
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -4; dz <= 48; dz++) {
                if (wall(dx, dz)) {
                    for (int dy = 0; dy <= 5; dy++) set(dx, dy, dz, wallBlock(dx, dy, dz));
                } else if (inside(dx, dz)) {
                    set(dx, 0, dz, roll(dx, 0, dz) < 8 ? LabBlocks.RUSTY : LabBlocks.FLOOR);
                    for (int dy = 1; dy <= 4; dy++) set(dx, dy, dz, Blocks.AIR);
                    boolean lampSpot = Math.floorMod(dx, 4) == 0 && Math.floorMod(dz, 4) == 2;
                    int roll = roll(dx, 5, dz);
                    set(dx, 5, dz, lampSpot ? roll < 55 ? LabBlocks.LAMP : LabBlocks.BROKEN_LAMP : LabBlocks.WALL);
                    scatter(dx, dz);
                }
            }
        }
    }

    private void scatter(int dx, int dz) {
        if (dx == 0 && dz >= -1 && dz <= 0) return;
        Direction turn = Direction.from2DDataValue(roll(dx, 9, dz) % 4);
        int floor = roll(dx, 1, dz);
        if (floor < 5) facing(dx, 1, dz, LabBlocks.CABLE, turn);
        else if (floor < 10) facing(dx, 1, dz, LabBlocks.PAPERS, turn);
        if (roll(dx, 4, dz) < 5) set(dx, 4, dz, LabBlocks.HANGING);

        // Posters hang on whatever wall the cell touches.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!wall(dx + side.getStepX(), dz + side.getStepZ())) continue;
            int roll = roll(dx, 2, dz);
            if (roll < 16) {
                set(dx, 2, dz, LabBlocks.POSTER.defaultBlockState()
                        .setValue(FacingBlock.FACING, side.getOpposite())
                        .setValue(PosterBlock.VARIANT, roll % 4));
            }
            break;
        }
    }

    private void furnish() {
        // Main hall: the terminal on its dais, consoles along both long walls.
        for (int dx = -2; dx <= 2; dx++) set(dx, 0, 18, LabBlocks.HAZARD);
        facing(0, 1, 19, LabBlocks.TERMINAL, Direction.NORTH);
        for (int dx = -1; dx <= 1; dx += 2) {
            facing(dx, 1, 19, LabBlocks.CONSOLE, Direction.NORTH);
            facing(dx * 2, 1, 19, LabBlocks.CONSOLE, Direction.NORTH);
        }
        for (int dz = 8; dz <= 18; dz += 2) {
            if (dz >= 10 && dz <= 14) continue;
            facing(-8, 1, dz, LabBlocks.CONSOLE, Direction.EAST);
            facing(8, 1, dz, LabBlocks.CONSOLE, Direction.WEST);
        }
        for (int dx : new int[] {-5, 5}) {
            for (int dz : new int[] {10, 16}) {
                facing(dx, 1, dz, LabBlocks.DESK, Direction.NORTH);
                facing(dx + 1, 1, dz, LabBlocks.DESK, Direction.NORTH);
            }
        }
        // Archive: rows of desks.
        for (int dx = -17; dx <= -12; dx += 1) {
            facing(dx, 1, 10, LabBlocks.DESK, Direction.SOUTH);
            facing(dx, 1, 15, LabBlocks.DESK, Direction.NORTH);
        }
        // Containment: a ring of tanks around an empty socket.
        for (int[] at : new int[][] {{12, 10}, {17, 10}, {12, 15}, {17, 15}}) {
            set(at[0], 1, at[1], LabBlocks.TANK);
            set(at[0], 2, at[1], LabBlocks.TANK);
        }
        for (int dx = 13; dx <= 16; dx++) {
            for (int dz = 11; dz <= 14; dz++) set(dx, 0, dz, LabBlocks.HAZARD);
        }
        // Data centre: two double banks of racks.
        for (int dz : new int[] {39, 43}) {
            for (int dx = 3; dx <= 6; dx++) {
                for (int dy = 1; dy <= 2; dy++) {
                    facing(-dx, dy, dz, LabBlocks.SERVER, Direction.NORTH);
                    facing(dx, dy, dz, LabBlocks.SERVER, Direction.NORTH);
                }
            }
        }
    }

    /** A ladder up to a hatch in the ground. */
    private void shaft(int surface) {
        int top = surface - 1 - y;
        if (top <= 5) return;
        for (int dy = 1; dy <= top; dy++) {
            set(0, dy, -1, LabBlocks.WALL);
            if (dy >= 5) {
                set(-1, dy, 0, LabBlocks.WALL);
                set(1, dy, 0, LabBlocks.WALL);
                set(0, dy, 1, LabBlocks.WALL);
            }
            set(0, dy, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx != 0 || dz != 0) set(dx, top, dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? LabBlocks.HAZARD : LabBlocks.WALL);
                if (dx != 0 || dz != 0) set(dx, top + 1, dz, Blocks.AIR);
            }
        }
    }
}
