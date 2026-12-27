package dev.linkersee.blackhole.lab;

import dev.linkersee.blackhole.lab.LabLayout.Room;
import dev.linkersee.blackhole.lab.LabLayout.Style;
import dev.linkersee.blackhole.lab.LabLayout.Type;
import dev.linkersee.lib.dungeon.Canvas;
import dev.linkersee.lib.dungeon.GridPlan.Side;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Turns a layout into blocks. World generation calls each part once for every chunk it touches, so every choice
 * depends only on the position. Rooms keep a cross three wide clear between their doorways.
 */
public final class LabBuilder {
    private static final ResourceKey<LootTable> SUPPLIES = ResourceKey.create(Registries.LOOT_TABLE, LabBlocks.id("chests/supplies"));

    private final LabLayout layout;
    private final Room room;
    private final Canvas canvas;
    private final Style style;

    private LabBuilder(LabLayout layout, Room room, Canvas canvas) {
        this.layout = layout;
        this.room = room;
        this.canvas = canvas;
        this.style = layout.style;
    }

    /** Builds a whole laboratory at once, for the command and for tests. */
    public static void build(LevelAccessor level, BlockPos origin, int surface, long seed, Style style) {
        var layout = style == null ? new LabLayout(seed) : new LabLayout(seed, style);
        for (Room room : layout.rooms()) room(level, null, origin, layout, room);
        for (Room room : layout.rooms(Type.STAIRS)) {
            if (room.y() == 0) stairs(level, null, origin, layout, room);
        }
        shaft(level, null, origin, surface);
        link(level, null, origin, layout);
    }

    static void room(LevelAccessor level, BoundingBox clip, BlockPos origin, LabLayout layout, Room room) {
        BlockPos centre = room.centre(origin);
        // The shell is laid unturned: its doorways are fixed by the plan.
        var shell = new LabBuilder(layout, room, new Canvas(level, clip, centre, 0));
        shell.shell();
        shell.corridor(Side.EAST);
        shell.corridor(Side.SOUTH);
        var inside = new LabBuilder(layout, room, new Canvas(level, clip, centre, room.turns()));
        inside.furnish();
        inside.tear();
        inside.props();
        inside.staff();
    }

    private void set(int dx, int dy, int dz, BlockState state) {
        canvas.set(dx, dy, dz, state);
    }

    private void set(int dx, int dy, int dz, Block block) {
        canvas.set(dx, dy, dz, block);
    }

    private void facing(int dx, int dy, int dz, Block block, Direction direction) {
        set(dx, dy, dz, block.defaultBlockState().setValue(FacingBlock.FACING, direction));
    }

    private Block wallBlock(int dx, int dy, int dz) {
        int roll = canvas.roll(dx, dy, dz);
        if (dy == 4) return room.y() < 0 ? LabBlocks.CONCRETE : LabBlocks.RUSTY;
        if (dy == 1 && room.type() == Type.DATACENTRE) return LabBlocks.HAZARD;
        if (dy == 3 && roll >= 93) return LabBlocks.VENT;
        if (style == Style.BURNT && roll < 55) return LabBlocks.SCORCHED_WALL;
        if (style == Style.CONSUMED && roll < 22) return LabBlocks.ANOMALY;
        if (room.type() == Type.SHOWERS || room.type() == Type.MEDBAY) return roll < 10 ? LabBlocks.CRACKED : LabBlocks.TILE;
        if (room.type() == Type.REACTOR) return roll < 12 ? LabBlocks.RUSTY : LabBlocks.CASING;
        if (room.y() < 0) return roll < 12 ? LabBlocks.CRACKED : roll < 30 ? LabBlocks.STAINED : LabBlocks.CONCRETE;
        if (dy == 2 && roll >= 95) return LabBlocks.STENCIL;
        int wear = style == Style.SEALED ? 5 : 14;
        return roll < wear ? LabBlocks.CRACKED : roll < wear + 8 ? LabBlocks.STAINED : LabBlocks.WALL;
    }

    private Block floorBlock(int dx, int dz) {
        int roll = canvas.roll(dx, 0, dz);
        if (style == Style.BURNT && roll < 50) return LabBlocks.SCORCHED_FLOOR;
        if (style == Style.CONSUMED && roll < 14) return LabBlocks.ANOMALY;
        if (room.type() == Type.SHOWERS || room.type() == Type.MEDBAY || room.type() == Type.CANTEEN) return LabBlocks.TILE;
        int wear = style == Style.SEALED ? 4 : 16;
        return roll > 96 ? LabBlocks.GRATE : roll < 4 ? LabBlocks.RUSTY : roll < wear ? LabBlocks.STAINED_FLOOR : LabBlocks.FLOOR;
    }

    private boolean open(Side side) {
        return room.doorways()[side.ordinal()];
    }

    /** Whether a point of the outer wall is part of a doorway. */
    private boolean doorway(int dx, int dz) {
        int h = room.half();
        return dz == -h - 1 && Math.abs(dx) <= 1 && open(Side.NORTH) || dz == h + 1 && Math.abs(dx) <= 1 && open(Side.SOUTH)
                || dx == -h - 1 && Math.abs(dz) <= 1 && open(Side.WEST) || dx == h + 1 && Math.abs(dz) <= 1 && open(Side.EAST);
    }

    private void shell() {
        int h = room.half();
        for (int dx = -h - 1; dx <= h + 1; dx++) {
            for (int dz = -h - 1; dz <= h + 1; dz++) {
                boolean wall = Math.abs(dx) > h || Math.abs(dz) > h;
                if (wall) {
                    boolean gap = doorway(dx, dz);
                    var lock = layout.lock(room);
                    for (int dy = 0; dy <= 5; dy++) {
                        if (gap && lock != null && dy >= 1 && dy <= 3) {
                            set(dx, dy, dz, LabGear.BULKHEAD.defaultBlockState().setValue(BulkheadBlock.LOCK, lock));
                            if (lock == BulkheadBlock.Lock.CODE) code(dx, dy, dz, layout.code(room));
                            continue;
                        }
                        set(dx, dy, dz, gap && dy == 0 ? LabBlocks.FLOOR.defaultBlockState()
                                : gap && dy <= 3 ? Blocks.AIR.defaultBlockState() : wallBlock(dx, dy, dz).defaultBlockState());
                    }
                    continue;
                }
                set(dx, 0, dz, floorBlock(dx, dz));
                for (int dy = 1; dy <= 4; dy++) set(dx, dy, dz, Blocks.AIR);
                boolean lampSpot = Math.floorMod(dx, 4) == 0 && Math.floorMod(dz, 4) == 2;
                int roll = canvas.roll(dx, 5, dz);
                int working = style == Style.SEALED ? 85 : style == Style.BURNT ? 25 : 50;
                set(dx, 5, dz, lampSpot ? roll < working ? LabBlocks.LAMP : LabBlocks.BROKEN_LAMP
                        : room.y() < 0 ? LabBlocks.CONCRETE : LabBlocks.WALL);
                if (!(room.type() == Type.STAIRS && dz <= -3)) scatter(dx, dz);
            }
        }
        for (Side side : new Side[] {Side.EAST, Side.SOUTH}) {
            if (!room.doors()[side.ordinal()] || layout.lock(room) != null) continue;
            // A post and a pair of leaves in the three-wide doorway.
            Direction facing = side == Side.EAST ? Direction.EAST : Direction.SOUTH;
            for (int across = -1; across <= 1; across++) {
                int dx = side == Side.EAST ? h + 1 : across;
                int dz = side == Side.EAST ? across : h + 1;
                if (across == -1) {
                    for (int dy = 1; dy <= 3; dy++) set(dx, dy, dz, LabBlocks.HAZARD);
                    continue;
                }
                var door = LabBlocks.BLAST_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing)
                        .setValue(DoorBlock.HINGE, across == 0
                                ? net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT
                                : net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT);
                set(dx, 1, dz, door);
                set(dx, 2, dz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
                set(dx, 3, dz, LabBlocks.HAZARD);
            }
        }
    }

    /** The passage from this room's wall to the next one's. */
    private void corridor(Side side) {
        if (!open(side)) return;
        int from = room.half() + 2;
        int to = LabLayout.PITCH - layout.neighbourHalf(room, side) - 2;
        for (int along = from; along <= to; along++) {
            for (int across = -2; across <= 2; across++) {
                int dx = side == Side.EAST ? along : across;
                int dz = side == Side.EAST ? across : along;
                boolean wall = Math.abs(across) == 2;
                for (int dy = 0; dy <= 4; dy++) {
                    if (wall || dy == 4) set(dx, dy, dz, wallBlock(dx, dy, dz));
                    else if (dy == 0) set(dx, dy, dz, floorBlock(dx, dz));
                    else set(dx, dy, dz, Blocks.AIR);
                }
                if (across == 0 && along == (from + to) / 2) set(dx, 4, dz, LabBlocks.WARNING_LAMP);
            }
        }
    }

    private void scatter(int dx, int dz) {
        if (room.type() == Type.ENTRANCE && dx == 0 && dz >= -1 && dz <= 0) return;
        int h = room.half();
        Direction turn = Direction.from2DDataValue(canvas.roll(dx, 9, dz) % 4);
        int floor = canvas.roll(dx, 1, dz);
        int litter = style == Style.SEALED ? 1 : 3;
        if (floor < litter) facing(dx, 1, dz, LabBlocks.CABLE, turn);
        else if (floor < litter * 3) facing(dx, 1, dz, LabBlocks.PAPERS, turn);
        else if (floor < litter * 4) facing(dx, 1, dz, LabBlocks.SHARDS, turn);
        if (canvas.roll(dx, 4, dz) < litter + 1) set(dx, 4, dz, LabBlocks.HANGING);
        if (style == Style.CONSUMED && canvas.roll(dx, 3, dz) < 3) set(dx, 3, dz, LabBlocks.ANOMALY);

        // Posters and boxes hang on whatever wall the point touches.
        Direction side = dz == -h ? Direction.NORTH : dz == h ? Direction.SOUTH : dx == -h ? Direction.WEST
                : dx == h ? Direction.EAST : null;
        if (side == null || doorway(dx + side.getStepX(), dz + side.getStepZ())) return;
        int roll = canvas.roll(dx, 2, dz);
        if (roll < 12) {
            set(dx, 3, dz, LabBlocks.POSTER.defaultBlockState()
                    .setValue(FacingBlock.FACING, side.getOpposite()).setValue(PosterBlock.VARIANT, roll % 8));
        } else if (roll < 15) {
            facing(dx, 3, dz, LabBlocks.FUSE_BOX, side.getOpposite());
        } else if (roll < 17) {
            facing(dx, 3, dz, LabBlocks.EXTINGUISHER, side.getOpposite());
        }
    }

    /** Runs a block at this point and at its mirror images in the other three quarters of the room. */
    private void quarters(int dx, int dy, int dz, Block block) {
        set(dx, dy, dz, block);
        set(-dx, dy, dz, block);
        set(dx, dy, -dz, block);
        set(-dx, dy, -dz, block);
    }

    private void chest(int dx, int dy, int dz) {
        set(dx, dy, dz, Blocks.CHEST);
        BlockPos pos = canvas.at(dx, dy, dz);
        if (canvas.owns(pos) && canvas.level().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity box) {
            box.setLootTable(SUPPLIES);
            box.setLootTableSeed(pos.asLong());
        }
    }

    private void furnish() {
        int h = room.half();
        switch (room.type()) {
            case ENTRANCE -> {
                quarters(4, 4, 4, LabBlocks.WARNING_LAMP);
                for (int dy = 1; dy <= 2; dy++) quarters(h, dy, 3, LabBlocks.LOCKER);
            }
            case HALL -> {
                for (int dx = -2; dx <= 2; dx++) set(dx, 0, 5, LabBlocks.HAZARD);
                facing(0, 1, 6, LabBlocks.TERMINAL, Direction.NORTH);
                for (int dx = 1; dx <= 3; dx++) {
                    facing(dx, 1, 6, LabBlocks.CONSOLE, Direction.NORTH);
                    facing(-dx, 1, 6, LabBlocks.CONSOLE, Direction.NORTH);
                }
                for (int dz = -5; dz <= 5; dz += 2) {
                    if (Math.abs(dz) <= 1) continue;
                    facing(-h, 1, dz, LabBlocks.CONSOLE, Direction.EAST);
                    facing(h, 1, dz, LabBlocks.CONSOLE, Direction.WEST);
                    facing(-4, 1, dz, LabBlocks.DESK, Direction.NORTH);
                    facing(4, 1, dz, LabBlocks.DESK, Direction.NORTH);
                }
                quarters(h, 4, h, LabBlocks.WARNING_LAMP);
                set(0, 0, -4, LabBlocks.EMITTER);
                for (int dx = -2; dx <= 2; dx++) facing(dx, 3, h, LabBlocks.BROKEN_SCREEN, Direction.NORTH);
            }
            case STAIRS -> {
                for (int dy = 1; dy <= 2; dy++) quarters(h, dy, 5, LabBlocks.CASING);
                set(h - 1, 1, h - 1, LabBlocks.CRATE);
                set(-h + 1, 1, h - 1, LabBlocks.BARREL);
            }
            case DATACENTRE -> {
                for (int dz : new int[] {-4, 4}) {
                    for (int dx : new int[] {3, 4}) {
                        for (int dy = 1; dy <= 2; dy++) {
                            facing(dx, dy, dz, LabBlocks.SERVER, Direction.NORTH);
                            facing(-dx, dy, dz, LabBlocks.SERVER, Direction.NORTH);
                        }
                    }
                }
                for (int dz = -h; dz <= h; dz++) {
                    for (int dx = -1; dx <= 1; dx++) set(dx, 0, dz, LabBlocks.GRATE);
                }
                for (int dy = 1; dy <= 4; dy++) quarters(h - 1, dy, h - 1, LabBlocks.CASING);
                quarters(h, 4, h, LabBlocks.WARNING_LAMP);
                for (int dx = -5; dx <= -3; dx++) facing(dx, 3, -h, LabBlocks.BROKEN_SCREEN, Direction.SOUTH);
            }
            case POST -> {
                for (int dx = 2; dx <= h - 1; dx++) facing(dx, 1, 2, LabBlocks.DESK, Direction.NORTH);
                facing(3, 1, 3, LabBlocks.CHAIR, Direction.NORTH);
                for (int dx = 2; dx <= h; dx++) facing(dx, 2, h, LabBlocks.BROKEN_SCREEN, Direction.NORTH);
                for (int dz = 2; dz <= h; dz++) {
                    facing(-h, 1, dz, LabBlocks.LOCKER, Direction.EAST);
                    facing(-h, 2, dz, LabBlocks.LOCKER, Direction.EAST);
                }
                set(h - 1, 1, -h + 1, LabBlocks.BARREL);
            }
            case JUNCTION -> {
                for (int dy = 1; dy <= 4; dy++) quarters(3, dy, 3, LabBlocks.CONCRETE);
                quarters(h, 4, h, LabBlocks.WARNING_LAMP);
                for (int dz = -h; dz <= h; dz++) {
                    facing(-2, 4, dz, LabBlocks.PIPE, Direction.NORTH);
                    facing(2, 4, dz, LabBlocks.PIPE, Direction.NORTH);
                }
            }
            case QUARTERS -> {
                for (int dz = 3; dz <= h; dz += 3) {
                    for (int side : new int[] {-1, 1}) {
                        facing(side * h, 1, dz, LabBlocks.BUNK, side < 0 ? Direction.EAST : Direction.WEST);
                        facing(side * (h - 1), 1, dz, LabBlocks.BUNK, side < 0 ? Direction.EAST : Direction.WEST);
                        facing(side * h, 3, dz, LabBlocks.BUNK, side < 0 ? Direction.EAST : Direction.WEST);
                        facing(side * h, 1, -dz, LabBlocks.LOCKER, side < 0 ? Direction.EAST : Direction.WEST);
                        facing(side * h, 2, -dz, LabBlocks.LOCKER, side < 0 ? Direction.EAST : Direction.WEST);
                    }
                }
                set(2, 1, -h, LabBlocks.CRATE);
            }
            case CANTEEN -> {
                for (int dz : new int[] {-5, -3, 3, 5}) {
                    for (int dx = 3; dx <= 5; dx++) {
                        facing(dx, 1, dz, LabBlocks.DESK, Direction.NORTH);
                        facing(-dx, 1, dz, LabBlocks.DESK, Direction.NORTH);
                    }
                }
                for (int dx = -5; dx <= -3; dx++) facing(dx, 1, -h, LabBlocks.SHELF, Direction.SOUTH);
                for (int dx = 3; dx <= 5; dx++) facing(dx, 1, -h, LabBlocks.CONSOLE, Direction.SOUTH);
            }
            case SHOWERS -> {
                for (int dx = 3; dx <= h; dx += 2) {
                    for (int dy = 1; dy <= 3; dy++) {
                        set(dx, dy, h, LabBlocks.TILE);
                        set(dx, dy, h - 1, LabBlocks.TILE);
                        set(-dx, dy, h, LabBlocks.TILE);
                        set(-dx, dy, h - 1, LabBlocks.TILE);
                    }
                }
                for (int dx = 2; dx <= h; dx++) {
                    facing(dx, 4, h - 1, LabBlocks.VALVE, Direction.NORTH);
                    set(dx, 0, h - 1, LabBlocks.GRATE);
                    facing(-dx, 1, -h, LabBlocks.LOCKER, Direction.SOUTH);
                }
                facing(3, 1, -3, LabBlocks.SLUDGE, Direction.EAST);
            }
            case ARCHIVE -> {
                for (int dz : new int[] {-6, -4, 4, 6}) {
                    for (int dx = 2; dx <= h - 1; dx++) {
                        for (int dy = 1; dy <= 3; dy++) {
                            facing(dx, dy, dz, LabBlocks.SHELF, Direction.SOUTH);
                            facing(-dx, dy, dz, LabBlocks.SHELF, Direction.SOUTH);
                        }
                    }
                }
                facing(h - 1, 1, 2, LabBlocks.DESK, Direction.WEST);
                facing(h - 2, 1, 2, LabBlocks.CHAIR, Direction.EAST);
            }
            case CONTAINMENT -> {
                set(0, 0, 0, LabBlocks.EMITTER);
                // A glazed cell around the plate, open along the aisles.
                for (int i = 2; i <= 4; i++) {
                    for (int dy = 1; dy <= 4; dy++) {
                        quarters(4, dy, i, dy == 4 ? LabBlocks.CASING : LabBlocks.GLASS);
                        quarters(i, dy, 4, dy == 4 ? LabBlocks.CASING : LabBlocks.GLASS);
                    }
                }
                for (int dy = 1; dy <= 2; dy++) quarters(h - 1, dy, h - 1, LabBlocks.TANK);
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (Math.abs(dx) == 3 || Math.abs(dz) == 3) set(dx, 0, dz, LabBlocks.HAZARD);
                    }
                }
                facing(h - 2, 1, h, LabBlocks.CONSOLE, Direction.NORTH);
            }
            case MEDBAY -> {
                for (int dz = 2; dz <= h; dz += 2) {
                    facing(h, 1, dz, LabBlocks.BUNK, Direction.WEST);
                    facing(h - 1, 1, dz, LabBlocks.BUNK, Direction.WEST);
                    set(-h, 1, dz, LabBlocks.TANK);
                }
                for (int dy = 1; dy <= 3; dy++) set(2, dy, -h, LabBlocks.GLASS);
                for (int dx = 3; dx <= h; dx++) facing(dx, 1, -h, LabBlocks.SHELF, Direction.SOUTH);
                chest(-h, 1, -h);
            }
            case REACTOR -> {
                set(0, 0, 0, LabBlocks.EMITTER);
                for (int dy = 1; dy <= 4; dy++) {
                    quarters(3, dy, 3, dy == 1 || dy == 4 ? LabBlocks.CASING : LabBlocks.CORE);
                    quarters(6, dy, 6, LabBlocks.CASING);
                }
                for (int i = 4; i <= h; i++) {
                    facing(3, 4, i, LabBlocks.PIPE, Direction.NORTH);
                    facing(-3, 4, -i, LabBlocks.PIPE, Direction.NORTH);
                    facing(i, 4, -3, LabBlocks.PIPE, Direction.EAST);
                    facing(-i, 4, 3, LabBlocks.PIPE, Direction.EAST);
                }
                facing(2, 1, h, LabBlocks.VALVE, Direction.NORTH);
                facing(-h, 1, -2, LabBlocks.CONSOLE, Direction.EAST);
            }
            case STORAGE -> {
                for (int dx = 3; dx <= h; dx++) {
                    for (int dz = 3; dz <= h; dz++) {
                        int roll = canvas.roll(dx, 6, dz);
                        if (roll < 55) set(dx, 1, dz, roll < 40 ? LabBlocks.CRATE : LabBlocks.BARREL);
                        if (roll < 18) set(dx, 2, dz, LabBlocks.CRATE);
                        facing(-dx, 1, dz, dz % 2 == 0 ? LabBlocks.SHELF : LabBlocks.CABLE, Direction.NORTH);
                    }
                }
                chest(h, 1, -h);
                chest(-h, 1, -h);
                for (int dx = 2; dx <= 4; dx++) facing(dx, 1, -h, LabBlocks.DESK, Direction.SOUTH);
            }
            case GREENHOUSE -> {
                for (int dx = 2; dx <= h - 1; dx++) {
                    for (int dz : new int[] {-5, -3, 3, 5}) {
                        for (int side : new int[] {-1, 1}) {
                            set(side * dx, 1, dz, LabBlocks.PLANTER);
                            int roll = canvas.roll(side * dx, 2, dz);
                            if (roll < 20) set(side * dx, 2, dz, Blocks.BROWN_MUSHROOM);
                            else if (roll < 35) set(side * dx, 2, dz, Blocks.DEAD_BUSH);
                            else if (roll < 45) set(side * dx, 2, dz, Blocks.MOSS_CARPET);
                        }
                    }
                }
                quarters(4, 5, 4, LabBlocks.LAMP);
            }
            case COLLAPSED -> {
                for (int dx = -h; dx <= h; dx++) {
                    for (int dz = -h; dz <= h; dz++) {
                        if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) continue;
                        // Rubble heaped towards the corners, and the ceiling come down with it.
                        int height = (Math.abs(dx) + Math.abs(dz)) / 3 - 1 + canvas.roll(dx, 6, dz) % 3 - 1;
                        for (int dy = 1; dy <= Math.min(4, height); dy++) {
                            int roll = canvas.roll(dx, dy + 6, dz);
                            set(dx, dy, dz, roll < 40 ? Blocks.GRAVEL : roll < 70 ? LabBlocks.CONCRETE : roll < 85
                                    ? LabBlocks.CRACKED : Blocks.COBBLESTONE);
                        }
                        if (height >= 4) set(dx, 5, dz, Blocks.COBBLESTONE);
                    }
                }
            }
            case FLOODED -> {
                for (int dx = -h; dx <= h; dx++) {
                    for (int dz = -h; dz <= h; dz++) {
                        int roll = canvas.roll(dx, 6, dz);
                        if (roll < 45) facing(dx, 1, dz, LabBlocks.SLUDGE, Direction.from2DDataValue(roll % 4));
                    }
                }
                quarters(h - 1, 1, h - 1, LabBlocks.BARREL);
                quarters(h - 2, 1, h - 1, LabBlocks.BARREL);
                quarters(h - 1, 2, h - 1, LabBlocks.BARREL);
            }
            case OFFICE -> {
                for (int dx = 2; dx <= 4; dx++) facing(dx, 1, 3, LabBlocks.DESK, Direction.NORTH);
                facing(3, 1, 4, LabBlocks.CHAIR, Direction.NORTH);
                for (int dz = -h; dz <= -2; dz++) {
                    facing(-h, 1, dz, LabBlocks.SHELF, Direction.EAST);
                    facing(-h, 2, dz, LabBlocks.SHELF, Direction.EAST);
                }
                facing(-3, 1, 3, LabBlocks.CONSOLE, Direction.NORTH);
                set(h, 1, -h, LabBlocks.CRATE);
            }
        }
    }

    /** In a consumed laboratory a bite is missing from one corner of most rooms, and what was in it hangs in the air. */
    private void tear() {
        Type type = room.type();
        if (style != Style.CONSUMED || type == Type.ENTRANCE || type == Type.HALL || type == Type.STAIRS
                || type == Type.DATACENTRE) {
            return;
        }
        int centre = room.half() - 3;
        for (int dx = 2; dx <= room.half(); dx++) {
            for (int dz = 2; dz <= room.half(); dz++) {
                int far = (dx - centre) * (dx - centre) + (dz - centre) * (dz - centre);
                if (far > 7) continue;
                set(dx, 0, dz, Blocks.AIR);
                set(dx, -1, dz, LabBlocks.ANOMALY);
                for (int dy = 1; dy <= 4; dy++) set(dx, dy, dz, Blocks.AIR);
                int roll = canvas.roll(dx, 7, dz);
                if (roll < 45) set(dx, 2 + roll % 3, dz, roll < 25 ? LabBlocks.ANOMALY : floorBlock(dx, dz));
            }
        }
    }

    private void code(int dx, int dy, int dz, int code) {
        BlockPos pos = canvas.at(dx, dy, dz);
        if (canvas.owns(pos) && canvas.level().getBlockEntity(pos) instanceof LabData data) data.setCode(code);
    }

    /**
     * What the story leaves lying about, laid last so nothing covers it. The two spots are beside the clear cross,
     * which keeps them in reach in every kind of room.
     */
    private void props() {
        for (var placed : layout.props()) {
            if (!placed.room().equals(room)) continue;
            int dx = placed.spot() == 0 ? 2 : -2;
            int dz = 2;
            set(dx, 0, dz, LabBlocks.HAZARD);
            for (int dy = 1; dy <= 3; dy++) set(dx, dy, dz, Blocks.AIR);
            switch (placed.prop()) {
                case BLUE_CARD -> keep(dx, dz, LabGear.BLUE_CARD);
                case YELLOW_CARD -> keep(dx, dz, LabGear.YELLOW_CARD);
                case SUIT -> keep(dx, dz, LabGear.SUIT, LabGear.GEIGER);
                case NOTE -> {
                    set(dx, 1, dz, LabGear.NOTE.defaultBlockState().setValue(NoteBlock.NUMBER, placed.number()));
                    if (placed.number() >= 4) {
                        var halls = layout.rooms(Type.DATACENTRE);
                        code(dx, 1, dz, layout.code(halls.get(placed.number() == 4 ? 1 : 3)));
                    }
                }
                case TAPE -> set(dx, 1, dz, LabGear.RECORDER.defaultBlockState().setValue(NoteBlock.NUMBER, placed.number()));
            }
        }
        if (room.type() == Type.MEDBAY || room.type() == Type.ENTRANCE) {
            // The decontamination chamber: a lit pad to stand on, behind glass.
            int cz = -room.half() + 1;
            int cx = room.type() == Type.MEDBAY ? -3 : 3;
            for (int ax = 0; ax <= 1; ax++) {
                for (int az = 0; az <= 1; az++) set(cx + ax * Integer.signum(cx), 0, cz + az, LabGear.DECON);
            }
            for (int dy = 1; dy <= 3; dy++) {
                set(cx - Integer.signum(cx), dy, cz, LabBlocks.GLASS);
                set(cx - Integer.signum(cx), dy, cz + 1, LabBlocks.GLASS);
                for (int ax = 0; ax <= 1; ax++) {
                    for (int az = 0; az <= 1; az++) set(cx + ax * Integer.signum(cx), dy, cz + az, Blocks.AIR);
                }
            }
        }
        // A seam of the strange stone by the plates, whatever kind the laboratory is.
        if (room.type() == Type.CONTAINMENT || room.type() == Type.REACTOR) {
            set(room.half(), 1, room.half() - 2, LabBlocks.ANOMALY);
            set(room.half(), 1, room.half() - 3, LabBlocks.ANOMALY);
        }
    }

    private void keep(int dx, int dz, net.minecraft.world.item.Item... items) {
        set(dx, 1, dz, Blocks.CHEST);
        BlockPos pos = canvas.at(dx, 1, dz);
        if (canvas.owns(pos) && canvas.level().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity box) {
            for (int i = 0; i < items.length; i++) box.setItem(13 + i, new net.minecraft.world.item.ItemStack(items[i]));
        }
    }

    private void staff() {
        if (!(canvas.level() instanceof ServerLevelAccessor world)) return;
        boolean burnt = style == Style.BURNT;
        switch (room.type()) {
            case POST -> {
                mob(world, LabMobs.SANITAR, 0, -2);
                mob(world, LabMobs.SANITAR, -2, 0);
            }
            case QUARTERS, CANTEEN, ARCHIVE, MEDBAY, STORAGE ->
                    mob(world, burnt && canvas.roll(0, 9, 0) < 40 ? LabMobs.BURNER : LabMobs.SANITAR, 0, 0);
            case CONTAINMENT, REACTOR -> mob(world, LabMobs.BURNER, 0, -h() + 1);
            case DATACENTRE -> {
                mob(world, LabMobs.BURNER, 0, -2);
                mob(world, LabMobs.BURNER, 0, 2);
            }
            default -> {
            }
        }
    }

    private int h() {
        return room.half();
    }

    private void mob(ServerLevelAccessor world, net.minecraft.world.entity.EntityType<Sanitar> type, int dx, int dz) {
        BlockPos pos = canvas.at(dx, 1, dz);
        // Only the pass over this chunk may place it, or generation would make copies.
        if (canvas.owns(pos)) LabMobs.spawn(world, type, pos);
    }

    /** A straight flight from the lower floor to the upper, walled where it passes between them. */
    static void stairs(LevelAccessor level, BoundingBox clip, BlockPos origin, LabLayout layout, Room upper) {
        var canvas = new Canvas(level, clip, upper.centre(origin).offset(0, LabLayout.LOWER, 0), 0);
        int rise = -LabLayout.LOWER;
        BlockState step = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        for (int i = -1; i <= rise; i++) {
            int dx = -6 + i;
            for (int dz = -8; dz <= -4; dz++) {
                boolean run = dz > -8 && dz < -4 && i >= 0 && i < rise;
                // Between the two floors everything round the flight is solid.
                for (int dy = 5; dy < rise; dy++) {
                    boolean head = run && dy > i + 1 && dy <= i + 5;
                    if (!head) canvas.set(dx, dy, dz, LabBlocks.CONCRETE);
                }
                if (!run) continue;
                for (int dy = 1; dy <= i; dy++) canvas.set(dx, dy, dz, LabBlocks.CONCRETE);
                canvas.set(dx, i + 1, dz, step);
                for (int dy = i + 2; dy <= i + 5; dy++) canvas.set(dx, dy, dz, Blocks.AIR);
            }
        }
        // A rail round the opening upstairs.
        BlockState rail = LabBlocks.GRATE_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);
        for (int dx = 0; dx <= 4; dx++) {
            canvas.set(dx, rise + 1, -4, rail);
            canvas.set(dx, rise + 1, -8, rail);
        }
        BlockState end = LabBlocks.GRATE_FENCE.defaultBlockState().setValue(FenceBlock.NORTH, true).setValue(FenceBlock.SOUTH, true);
        for (int dz = -7; dz <= -5; dz++) canvas.set(0, rise + 1, dz, end);
        // The corners turn.
        canvas.set(0, rise + 1, -4, LabBlocks.GRATE_FENCE.defaultBlockState()
                .setValue(FenceBlock.EAST, true).setValue(FenceBlock.NORTH, true));
        canvas.set(0, rise + 1, -8, LabBlocks.GRATE_FENCE.defaultBlockState()
                .setValue(FenceBlock.EAST, true).setValue(FenceBlock.SOUTH, true));
    }

    /** A ladder up from the entrance to a hatch in the ground. */
    static void shaft(LevelAccessor level, BoundingBox clip, BlockPos origin, int surface) {
        var canvas = new Canvas(level, clip, origin, 0);
        int top = surface - 1 - origin.getY();
        if (top <= 5) return;
        for (int dy = 1; dy <= top; dy++) {
            canvas.set(0, dy, -1, LabBlocks.WALL);
            if (dy >= 5) {
                canvas.set(-1, dy, 0, LabBlocks.WALL);
                canvas.set(1, dy, 0, LabBlocks.WALL);
                canvas.set(0, dy, 1, LabBlocks.WALL);
            }
            canvas.set(0, dy, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                canvas.set(dx, top, dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? LabBlocks.HAZARD : LabBlocks.WALL);
                canvas.set(dx, top + 1, dz, Blocks.AIR);
            }
        }
    }

    /** Tells the terminal what it runs. Must come after the hall has been built. */
    static void link(LevelAccessor level, BoundingBox clip, BlockPos origin, LabLayout layout) {
        BlockPos pos = layout.terminal(origin);
        if ((clip == null || clip.isInside(pos)) && level.getBlockEntity(pos) instanceof TerminalBlockEntity terminal) {
            terminal.link(layout.racks(origin), layout.emitters(origin), origin);
        }
    }
}
