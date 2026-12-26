package dev.linkersee.lib;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.slf4j.LoggerFactory;

/**
 * Things drawn over the finished world, before the hand. One hook serves every mod built on the library, and a
 * layer that throws (a renderer replaced by another mod) is switched off instead of taking the game down.
 */
public final class WorldLayers {
    public interface Layer {
        /** @param projection the projection really used for the world this frame */
        void render(GameRenderer renderer, GraphicsResourceAllocator pool, Matrix4f projection);
    }

    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final List<Layer> LAYERS = new ArrayList<>(List.of(FlameRenderer::render));
    private static boolean captured;

    private WorldLayers() {
    }

    /** Layers are drawn in the order registered; the library's fire stays on top. */
    public static void register(Layer layer) {
        LAYERS.add(LAYERS.size() - 1, layer);
    }

    public static void projection(Matrix4f projection) {
        PROJECTION.set(projection);
        captured = true;
    }

    public static void render(GameRenderer renderer, GraphicsResourceAllocator pool) {
        // Without the projection nothing could be placed correctly.
        if (!captured) return;
        for (int i = 0; i < LAYERS.size(); i++) {
            try {
                LAYERS.get(i).render(renderer, pool, PROJECTION);
            } catch (RuntimeException e) {
                LoggerFactory.getLogger("linkerseelib").error("A world layer failed and was switched off", e);
                LAYERS.remove(i--);
            }
        }
    }
}
