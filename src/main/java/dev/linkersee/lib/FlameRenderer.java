package dev.linkersee.lib;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Volumetric jets of fire: ray-marched turbulent flame with a hot core, smoke at the tip, shimmering air and
 * light thrown on the surroundings. Mods say where jets are; this draws them.
 */
public final class FlameRenderer {
    /** A burning jet this frame. The id keeps it the same jet from frame to frame. */
    public record Jet(int id, Vec3 origin, Vec3 direction, float length) {
    }

    public interface Source {
        void collect(Minecraft minecraft, float partial, Consumer<Jet> jets);
    }

    /** Filled by the mixin with the projection used for this frame. */
    public static final Matrix4f PROJECTION = new Matrix4f();

    private static final Identifier CHAIN = Identifier.fromNamespaceAndPath("linkerseelib", "flame");
    private static final Identifier DATA = Identifier.fromNamespaceAndPath("linkerseelib", "textures/effect/flame.png");
    private static final int WIDTH = 80;
    private static final int JETS_AT = 20;
    private static final int PER_JET = 9;
    private static final int MAX_JETS = 6;

    private static final List<Source> SOURCES = new ArrayList<>();
    private static final Map<Integer, Burn> BURNS = new LinkedHashMap<>();
    private static final float[] VALUES = new float[WIDTH];
    private static DynamicTexture data;
    private static long last;

    private static final class Burn {
        Jet jet;
        float power;
        boolean fed;
    }

    private FlameRenderer() {
    }

    public static void register(Source source) {
        SOURCES.add(source);
    }

    static void createTexture(Minecraft minecraft) {
        data = new DynamicTexture(() -> "linkerseelib flame data", WIDTH, 1, true);
        minecraft.getTextureManager().register(DATA, data);
    }

    public static void render(GameRenderer renderer, GraphicsResourceAllocator pool) {
        var minecraft = Minecraft.getInstance();
        if (data == null || minecraft.level == null) return;
        var state = renderer.gameRenderState().levelRenderState;
        var camera = state.cameraRenderState;
        float partial = state.worldPartialTicks;

        long now = System.nanoTime();
        float dt = minecraft.isPaused() ? 0 : Math.min(0.1f, (now - last) * 1e-9f);
        last = now;
        BURNS.values().forEach(burn -> burn.fed = false);
        for (Source source : SOURCES) {
            source.collect(minecraft, partial, jet -> {
                if (jet.origin().distanceToSqr(camera.pos) > 80 * 80) return;
                Burn burn = BURNS.computeIfAbsent(jet.id(), id -> new Burn());
                burn.jet = jet;
                burn.fed = true;
            });
        }
        // Fire catches quickly and dies a little slower.
        BURNS.values().forEach(burn -> burn.power = Math.clamp(burn.power + (burn.fed ? dt * 5 : -dt * 3), 0, 1));
        BURNS.values().removeIf(burn -> !burn.fed && burn.power <= 0);
        if (BURNS.isEmpty()) return;

        var viewProjection = new Matrix4f(PROJECTION).mul(camera.viewRotationMatrix);
        viewProjection.invert().get(VALUES, 0);
        int count = 0;
        for (Burn burn : BURNS.values()) {
            if (count == MAX_JETS) break;
            Vec3 at = burn.jet.origin().subtract(camera.pos);
            Vec3 way = burn.jet.direction().normalize();
            int base = JETS_AT + count++ * PER_JET;
            put(base, (float) at.x, (float) at.y, (float) at.z, (float) way.x, (float) way.y, (float) way.z,
                    burn.jet.length() * (0.35f + 0.65f * burn.power), burn.power, (burn.jet.id() & 63) * 1.37f);
        }
        put(16, (float) ((minecraft.level.getGameTime() % 24000 + partial) / 20),
                RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1 : 0, count);

        NativeImage pixels = data.getPixels();
        for (int i = 0; i < WIDTH; i++) {
            // Red, green, blue and alpha carry the four bytes of the float.
            pixels.setPixel(i, 0, Integer.rotateRight(Float.floatToRawIntBits(VALUES[i]), 8));
        }
        data.upload();
        PostChain chain = minecraft.getShaderManager().getPostChain(CHAIN, LevelTargetBundle.MAIN_TARGETS);
        if (chain != null) chain.process(renderer.mainRenderTarget(), pool);
    }

    private static void put(int at, float... values) {
        System.arraycopy(values, 0, VALUES, at, values.length);
    }
}
