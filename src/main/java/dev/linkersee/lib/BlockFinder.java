package dev.linkersee.lib;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Finds blocks in a box without reading every position: a chunk section whose palette cannot hold a match is
 * skipped whole. Only loaded chunks are searched; none is loaded to answer.
 */
public final class BlockFinder {
    private BlockFinder() {
    }

    public static List<BlockPos> find(ServerLevel level, BlockPos from, BlockPos to, Predicate<BlockState> wanted) {
        var found = new ArrayList<BlockPos>();
        int minY = Math.max(from.getY(), level.getMinY());
        int maxY = Math.min(to.getY(), level.getMaxY());
        for (int cx = from.getX() >> 4; cx <= to.getX() >> 4; cx++) {
            for (int cz = from.getZ() >> 4; cz <= to.getZ() >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    var section = chunk.getSections()[sy - SectionPos.blockToSectionCoord(level.getMinY())];
                    if (section.hasOnlyAir() || !section.maybeHas(wanted)) continue;
                    int x0 = Math.max(from.getX(), cx << 4), x1 = Math.min(to.getX(), (cx << 4) + 15);
                    int y0 = Math.max(minY, sy << 4), y1 = Math.min(maxY, (sy << 4) + 15);
                    int z0 = Math.max(from.getZ(), cz << 4), z1 = Math.min(to.getZ(), (cz << 4) + 15);
                    for (int y = y0; y <= y1; y++) {
                        for (int z = z0; z <= z1; z++) {
                            for (int x = x0; x <= x1; x++) {
                                if (wanted.test(section.getBlockState(x & 15, y & 15, z & 15))) found.add(new BlockPos(x, y, z));
                            }
                        }
                    }
                }
            }
        }
        return found;
    }
}
