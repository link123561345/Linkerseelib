package dev.linkersee.blackhole;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws the holes with one post chain over the finished world. Post chain uniforms cannot change at run time,
 * so everything that does is written, bit for bit, into a one-pixel-high texture the shader reads.
 */
public final class HoleRenderer {
    /** Filled by the mixin with the projection used for this frame. */
    public static final Matrix4f PROJECTION = new Matrix4f();

    private static final Identifier CHAIN = Identifier.fromNamespaceAndPath("blackhole", "hole");
    private static final Identifier DATA = Identifier.fromNamespaceAndPath("blackhole", "textures/effect/data.png");
    private static final int WIDTH = 96;
    private static final int HOLES_AT = 36;
    private static final int PER_HOLE = 14;
    private static final int MAX_HOLES = 4;

    private static final float[] VALUES = new float[WIDTH];
    private static DynamicTexture data;

    private HoleRenderer() {
    }

    /**
     * Has to happen before anything loads the post chain: a chain keeps the texture object it found under this
     * name at load time.
     */
    static void createTexture(Minecraft minecraft) {
        data = new DynamicTexture(() -> "blackhole data", WIDTH, 1, true);
        minecraft.getTextureManager().register(DATA, data);
    }

    public static void render(GameRenderer renderer, GraphicsResourceAllocator pool) {
        if (BlackHoleClient.holes().isEmpty()) return;
        var minecraft = Minecraft.getInstance();
        var state = renderer.gameRenderState().levelRenderState;
        var camera = state.cameraRenderState;
        float partial = state.worldPartialTicks;

        var viewProjection = new Matrix4f(PROJECTION).mul(camera.viewRotationMatrix);
        new Matrix4f(viewProjection).invert().get(VALUES, 0);
        viewProjection.get(VALUES, 16);

        var holes = new ArrayList<>(BlackHoleClient.holes());
        // Far to near, so that the nearer one is laid over the farther.
        holes.sort(Comparator.comparingDouble((HoleView h) -> -h.pos.distanceToSqr(camera.pos)));
        int count = Math.min(holes.size(), MAX_HOLES);
        float flash = 0;
        for (int i = 0; i < count; i++) {
            HoleView hole = holes.get(holes.size() - count + i);
            HoleView.Look look = hole.look(partial);
            Vec3 at = hole.pos.subtract(camera.pos);
            int base = HOLES_AT + i * PER_HOLE;
            put(base, (float) at.x, (float) at.y, (float) at.z, look.horizon(), look.outer(), look.brightness(),
                    look.heat(), look.spin(), look.jet(), look.flare(), look.wave(), look.burst(), hole.radius, hole.seed);

            float near = 1 - (float) Math.min(1, at.length() / (hole.radius * 30));
            float since = (hole.age + partial) / 20 - HoleView.IGNITION;
            if (since >= 0 && since < 1 && !hole.burst()) flash = Math.max(flash, 0.35f * near * (float) Math.exp(-since * 7));
            if (look.burst() >= 0) flash = Math.max(flash, 0.9f * near * (float) Math.exp(-look.burst() * 4.5));
        }
        float scale = minecraft.options.screenEffectScale().get().floatValue();
        put(32, (float) ((minecraft.level.getGameTime() % 24000 + partial) / 20),
                RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1 : 0, count, flash * scale);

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
