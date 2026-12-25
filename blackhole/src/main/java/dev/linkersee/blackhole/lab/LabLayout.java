package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.dungeon.Canvas;
import dev.linkersee.lib.dungeon.GridPlan;
import dev.linkersee.lib.dungeon.GridPlan.Cell;
import dev.linkersee.lib.dungeon.GridPlan.Side;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;

/**
 * Which laboratory a seed stands for: its kind, its rooms and how they join. Offsets are from the entrance, on
 * the upper floor.
 */
public final class LabLayout {
    public static final int PITCH = 20;
    public static final int LOWER = -12;
    private static final int SIZE = 9;
    private static final Cell ENTRANCE = new Cell(4, 3, 0);
    private static final Cell HALL = new Cell(4, 4, 0);

    public enum Style {
        SEALED, BURNT, CONSUMED
    }

    public enum Type {
        ENTRANCE(5), HALL(8), STAIRS(8), DATACENTRE(8), POST(5), JUNCTION(5), QUARTERS(6), CANTEEN(7), SHOWERS(5),
        ARCHIVE(7), CONTAINMENT(8), MEDBAY(6), REACTOR(8), STORAGE(6), GREENHOUSE(7), COLLAPSED(6), FLOODED(6), OFFICE(5);

        final int half;

        Type(int half) {
            this.half = half;
        }
    }

    /** A room: its centre from the entrance, its kind, half its inner width and how its contents are turned. */
    public record Room(int x, int y, int z, Type type, int half, int turns, boolean[] doorways, boolean[] doors) {
        public BlockPos centre(BlockPos origin) {
            return origin.offset(x, y, z);
        }
    }

    public final Style style;
    private final long seed;
    private final List<Room> rooms = new ArrayList<>();

    public List<Room> rooms() {
        return rooms;
    }

    public List<Room> rooms(Type type) {
        return rooms.stream().filter(r -> r.type == type).toList();
    }

    public static Style styleOf(long seed) {
        return Style.values()[Math.floorMod(new Random(seed * 31 + 7).nextInt(), 3)];
    }

    public LabLayout(long seed) {
        this(seed, styleOf(seed));
    }

    LabLayout(long seed, Style style) {
        this.style = style;
        this.seed = seed;
        var plan = new GridPlan(SIZE, seed);
        Random random = plan.random();
        plan.link(ENTRANCE, Side.SOUTH);
        plan.link(HALL, Side.SOUTH);
        plan.grow(0, 40);
        plan.loops(0, 0.18f);

        var types = new LinkedHashMap<Cell, Type>();
        types.put(ENTRANCE, Type.ENTRANCE);
        types.put(HALL, Type.HALL);
        // Two stairwells down, well away from the way in and from each other.
        var far = new ArrayList<>(plan.cells(0));
        far.removeIf(types::containsKey);
        var depth = plan.distances(ENTRANCE);
        far.sort(Comparator.comparingInt((Cell c) -> -depth.get(c)));
        Cell first = far.getFirst();
        Cell second = far.stream().max(Comparator.comparingInt(c -> apart(c, first) * 2 + depth.get(c))).orElseThrow();
        var stairs = List.of(first, second);
        for (Cell cell : stairs) {
            types.put(cell, Type.STAIRS);
            plan.add(new Cell(cell.x(), cell.z(), 1));
            types.put(new Cell(cell.x(), cell.z(), 1), Type.STAIRS);
        }
        plan.grow(1, 30);
        plan.loops(1, 0.12f);

        // The data centre is split into halls, each as far down and as far apart as the plan allows.
        var down = new ArrayList<>(plan.cells(1));
        down.removeIf(types::containsKey);
        Cell from = new Cell(first.x(), first.z(), 1);
        var lower = plan.distances(from);
        Cell other = new Cell(second.x(), second.z(), 1);
        var lowerOther = plan.distances(other);
        int halls = 2 + random.nextInt(3);
        var data = new ArrayList<Cell>();
        while (data.size() < halls && !down.isEmpty()) {
            Cell best = down.stream().max(Comparator.comparingInt(c -> {
                int walk = Math.min(lower.getOrDefault(c, 99), lowerOther.getOrDefault(c, 99));
                int spread = data.stream().mapToInt(d -> apart(c, d)).min().orElse(4);
                return walk + spread * 3;
            })).orElseThrow();
            data.add(best);
            down.remove(best);
            types.put(best, Type.DATACENTRE);
        }

        // Every other kind of room appears at least once, then they repeat at random.
        var bag = new ArrayList<Type>();
        for (Type type : Type.values()) {
            if (type.ordinal() >= Type.POST.ordinal()) bag.add(type);
        }
        java.util.Collections.shuffle(bag, random);
        var rest = new ArrayList<>(plan.cells());
        rest.removeIf(types::containsKey);
        java.util.Collections.shuffle(rest, random);
        Type[] extra = {Type.JUNCTION, Type.QUARTERS, Type.ARCHIVE, Type.CONTAINMENT, Type.STORAGE, Type.OFFICE,
                Type.COLLAPSED, Type.REACTOR, Type.SHOWERS, Type.MEDBAY, Type.CANTEEN, Type.POST};
        for (int i = 0; i < rest.size(); i++) {
            types.put(rest.get(i), i < bag.size() ? bag.get(i) : extra[random.nextInt(extra.length)]);
        }

        for (Cell cell : plan.cells()) {
            Type type = types.get(cell);
            boolean fixed = type == Type.ENTRANCE || type == Type.HALL || type == Type.STAIRS;
            boolean[] ways = new boolean[4];
            boolean[] doors = new boolean[4];
            for (Side side : Side.values()) {
                ways[side.ordinal()] = plan.linked(cell, side);
                // One leaf of a pair of doorways carries the door.
                doors[side.ordinal()] = ways[side.ordinal()] && (side == Side.EAST || side == Side.SOUTH) && random.nextInt(3) == 0;
            }
            rooms.add(new Room((cell.x() - ENTRANCE.x()) * PITCH, cell.level() == 0 ? 0 : LOWER,
                    (cell.z() - ENTRANCE.z()) * PITCH, type, type.half, fixed ? 0 : random.nextInt(4), ways, doors));
        }
    }

    public enum Prop {
        BLUE_CARD, YELLOW_CARD, SUIT, NOTE, TAPE
    }

    /** Something put in a room on purpose. {@code spot} tells two things in one room apart. */
    public record Placed(Room room, int spot, Prop prop, int number) {
    }

    /** What seals a room: upper stairwells want the blue card, each data hall a key of its own. */
    public BulkheadBlock.Lock lock(Room room) {
        if (room.type == Type.STAIRS && room.y == 0) return BulkheadBlock.Lock.BLUE;
        if (room.type != Type.DATACENTRE) return null;
        BulkheadBlock.Lock[] order = {BulkheadBlock.Lock.RED, BulkheadBlock.Lock.CODE, BulkheadBlock.Lock.YELLOW,
                BulkheadBlock.Lock.CODE};
        return order[rooms(Type.DATACENTRE).indexOf(room)];
    }

    /** The code of a room's lock. */
    public int code(Room room) {
        return 1000 + Math.floorMod(new Random(seed * 17 + rooms(Type.DATACENTRE).indexOf(room)).nextInt(), 9000);
    }

    /** The rooms that can be walked to from these without passing through a sealed one. */
    public List<Room> reach(List<Room> from) {
        var seen = new java.util.ArrayList<>(from);
        for (int i = 0; i < seen.size(); i++) {
            Room room = seen.get(i);
            for (Side side : Side.values()) {
                if (!room.doorways[side.ordinal()]) continue;
                for (Room other : rooms) {
                    if (other.y == room.y && other.x == room.x + side.dx * PITCH && other.z == room.z + side.dz * PITCH
                            && lock(other) == null && !seen.contains(other)) {
                        seen.add(other);
                    }
                }
            }
        }
        return seen;
    }

    /**
     * Keys, notes and tapes. Everything that opens a door lies where it can be reached without that door: the blue
     * card upstairs before any stairwell, the yellow card and the codes outside the data halls.
     */
    public List<Placed> props() {
        var random = new Random(seed * 13 + 5);
        var upper = reach(rooms(Type.ENTRANCE));
        var lower = reach(rooms(Type.STAIRS).stream().filter(r -> r.y != 0).toList());
        var placed = new ArrayList<Placed>();
        var used = new java.util.HashMap<Room, Integer>();
        place(placed, used, random, upper, Type.POST, Prop.BLUE_CARD, 0);
        place(placed, used, random, lower, Type.ARCHIVE, Prop.YELLOW_CARD, 0);
        place(placed, used, random, upper, Type.MEDBAY, Prop.SUIT, 0);
        var halls = rooms(Type.DATACENTRE);
        for (int i = 0; i < halls.size(); i++) {
            // Notes 4 and 5 carry the codes of the second and fourth halls.
            if (lock(halls.get(i)) == BulkheadBlock.Lock.CODE) {
                place(placed, used, random, lower, i == 1 ? Type.OFFICE : Type.QUARTERS, Prop.NOTE, i == 1 ? 4 : 5);
            }
        }
        place(placed, used, random, upper, Type.POST, Prop.NOTE, 0);
        place(placed, used, random, upper, Type.CANTEEN, Prop.NOTE, 1);
        place(placed, used, random, lower, Type.MEDBAY, Prop.NOTE, 2);
        place(placed, used, random, lower, Type.CONTAINMENT, Prop.NOTE, 3);
        place(placed, used, random, upper, Type.OFFICE, Prop.TAPE, 0);
        place(placed, used, random, lower, Type.QUARTERS, Prop.TAPE, 1);
        place(placed, used, random, lower, Type.REACTOR, Prop.TAPE, 2);
        return placed;
    }

    /** In a room of the wished kind if one can be reached, otherwise in any that can. */
    private void place(List<Placed> placed, Map<Room, Integer> used, Random random, List<Room> reachable, Type wished,
            Prop prop, int number) {
        var free = reachable.stream().filter(r -> used.getOrDefault(r, 0) < 2 && r.type != Type.HALL).toList();
        if (free.isEmpty()) free = reachable;
        var best = free.stream().filter(r -> r.type == wished).toList();
        var from = best.isEmpty() ? free : best;
        Room room = from.get(random.nextInt(from.size()));
        int spot = used.merge(room, 1, Integer::sum) - 1;
        placed.add(new Placed(room, spot, prop, number));
    }

    private static int apart(Cell a, Cell b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z());
    }

    /** Half the inner width of the room beyond a doorway. */
    int neighbourHalf(Room room, Side side) {
        for (Room other : rooms) {
            if (other.y == room.y && other.x == room.x + side.dx * PITCH && other.z == room.z + side.dz * PITCH) return other.half;
        }
        return room.half;
    }

    public BlockPos terminal(BlockPos origin) {
        return origin.offset(0, 1, PITCH + 6);
    }

    /** Every server rack of every hall, in the world. */
    List<BlockPos> racks(BlockPos origin) {
        var racks = new ArrayList<BlockPos>();
        for (Room room : rooms(Type.DATACENTRE)) {
            for (int dz : new int[] {-4, 4}) {
                for (int dx : new int[] {-4, -3, 3, 4}) {
                    for (int dy = 1; dy <= 2; dy++) racks.add(Canvas.at(room.centre(origin), room.turns, dx, dy, dz));
                }
            }
        }
        return racks;
    }

    /** The floor plates above which holes are able to form. The one in the main hall comes first. */
    List<BlockPos> emitters(BlockPos origin) {
        var plates = new ArrayList<BlockPos>();
        plates.add(origin.offset(0, 0, PITCH - 4));
        for (Room room : rooms) {
            if (room.type == Type.CONTAINMENT || room.type == Type.REACTOR) plates.add(room.centre(origin));
        }
        return plates;
    }

    private static final Map<Long, LabLayout> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    static LabLayout cached(long seed) {
        if (CACHE.size() > 64) CACHE.clear();
        return CACHE.computeIfAbsent(seed, LabLayout::new);
    }
}
