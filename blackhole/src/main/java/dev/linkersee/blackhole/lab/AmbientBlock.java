package dev.linkersee.blackhole.lab;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A block that now and then gives off a particle from around itself. Costs nothing on the server. */
final class AmbientBlock extends Block {
    private final SimpleParticleType particle;
    private final int rarity;
    private final double spread;
    private final double rise;

    private AmbientBlock(Properties properties, SimpleParticleType particle, int rarity, double spread, double rise) {
        super(properties);
        this.particle = particle;
        this.rarity = rarity;
        this.spread = spread;
        this.rise = rise;
    }

    /**
     * @param rarity one call in this many gives a particle
     * @param spread how far from the middle of the block, sideways
     * @param rise   upward speed
     */
    static Function<Properties, Block> of(SimpleParticleType particle, int rarity, double spread, double rise) {
        return properties -> new AmbientBlock(properties, particle, rarity, spread, rise);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(rarity) != 0) return;
        level.addParticle(particle, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 2 * spread,
                pos.getY() + 1.05 + random.nextDouble() * 0.2, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 2 * spread,
                0, rise, 0);
    }
}
