package dev.linkersee.lib.dungeon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The skeleton of a dungeon: rooms on a square grid over several levels, grown at random and always connected.
 * The same seed gives the same plan, so world generation can rebuild it chunk by chunk.
 */
public final class GridPlan {
    public record Cell(int x, int z, int level) {
        public Cell step(Side side) {
            return new Cell(x + side.dx, z + side.dz, level);
        }
    }

    public enum Side {
        NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

        public final int dx;
        public final int dz;

        Side(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        public Side opposite() {
            return values()[(ordinal() + 2) % 4];
        }
    }

    private final int size;
    private final Random random;
    private final Map<Cell, boolean[]> cells = new LinkedHashMap<>();

    public GridPlan(int size, long seed) {
        this.size = size;
        this.random = new Random(seed);
    }

    public Random random() {
        return random;
    }

    public Collection<Cell> cells() {
        return cells.keySet();
    }

    public List<Cell> cells(int level) {
        return cells.keySet().stream().filter(c -> c.level == level).toList();
    }

    public boolean linked(Cell cell, Side side) {
        boolean[] links = cells.get(cell);
        return links != null && links[side.ordinal()];
    }

    public void add(Cell cell) {
        cells.computeIfAbsent(cell, c -> new boolean[4]);
    }

    /** Joins two neighbouring cells, adding either if needed. */
    public void link(Cell from, Side side) {
        Cell to = from.step(side);
        add(from);
        add(to);
        cells.get(from)[side.ordinal()] = true;
        cells.get(to)[side.opposite().ordinal()] = true;
    }

    public boolean inside(Cell cell) {
        return cell.x >= 0 && cell.z >= 0 && cell.x < size && cell.z < size;
    }

    /** Grows branches out of the cells already on a level until it has this many. */
    public void grow(int level, int count) {
        var open = new ArrayList<>(cells(level));
        int have = open.size();
        while (have < count && !open.isEmpty()) {
            // Favouring recent cells gives long wings; any cell now and then gives side branches.
            int pick = random.nextInt(3) == 0 ? random.nextInt(open.size()) : open.size() - 1 - random.nextInt(Math.min(3, open.size()));
            Cell from = open.get(pick);
            var free = new ArrayList<Side>();
            for (Side side : Side.values()) {
                Cell to = from.step(side);
                if (inside(to) && !cells.containsKey(to)) free.add(side);
            }
            if (free.isEmpty()) {
                open.remove(pick);
                continue;
            }
            Side side = free.get(random.nextInt(free.size()));
            link(from, side);
            open.add(from.step(side));
            have++;
        }
    }

    /** Extra doors between neighbours, so there is more than one way round. */
    public void loops(int level, float chance) {
        for (Cell cell : cells(level)) {
            for (Side side : new Side[] {Side.EAST, Side.SOUTH}) {
                if (cells.containsKey(cell.step(side)) && random.nextFloat() < chance) link(cell, side);
            }
        }
    }

    /** Rooms walked through to reach each cell of the same level from the start. */
    public Map<Cell, Integer> distances(Cell start) {
        var distance = new LinkedHashMap<Cell, Integer>();
        var queue = new ArrayDeque<Cell>();
        distance.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            Cell cell = queue.poll();
            for (Side side : Side.values()) {
                if (linked(cell, side) && distance.putIfAbsent(cell.step(side), distance.get(cell) + 1) == null) {
                    queue.add(cell.step(side));
                }
            }
        }
        return distance;
    }
}
