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
import org.joml.Vector3f;

/**
 * Draws the holes with one post chain over the finished world. Post chain uniforms cannot change at run time,
 * so everything that does is written, bit for bit, into a one-pixel-high texture the shader reads.
 */
public final class HoleRenderer {
    private static final Identifier CHAIN = Identifier.fromNamespaceAndPath("blackhole", "hole");
    private static final Identifier DATA = Identifier.fromNamespaceAndPath("blackhole", "textures/effect/data.png");
    private static final int WIDTH = 112;
    private static final int HOLES_AT = 36;
    private static final int PER_HOLE = 17;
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

    static void render(GameRenderer renderer, GraphicsResourceAllocator pool, Matrix4f projection) {
        if (data == null || BlackHoleClient.holes().isEmpty()) return;
        var minecraft = Minecraft.getInstance();
        var state = renderer.gameRenderState().levelRenderState;
        var camera = state.cameraRenderState;
        float partial = state.worldPartialTicks;

        var viewProjection = new Matrix4f(projection).mul(camera.viewRotationMatrix);
        new Matrix4f(viewProjection).invert().get(VALUES, 0);
        viewProjection.get(VALUES, 16);

        // A hole wholly behind the camera cannot be seen: the pass is skipped when there is no other.
        var forward = camera.viewRotationMatrix.invert(new Matrix4f()).transformDirection(new Vector3f(0, 0, -1));
        var holes = new ArrayList<HoleView>();
        for (HoleView hole : BlackHoleClient.holes()) {
            Vec3 to = hole.pos.subtract(camera.pos);
            double ahead = to.x * forward.x + to.y * forward.y + to.z * forward.z;
            // The burst lights the whole screen wherever it is looked at from.
            if (ahead > -hole.radius * 10 || hole.burst()) holes.add(hole);
        }
        if (holes.isEmpty()) return;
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
            Vector3f normal = diskNormal(at);
            put(base + 14, normal.x, normal.y, normal.z);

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

    /**
     * The disk leans towards the viewer so that it is always seen from slightly above, which is the view where
     * light from its far side arches over the shadow. High up, it is left level.
     */
    private static Vector3f diskNormal(Vec3 fromCamera) {
        Vec3 back = fromCamera.scale(-1).normalize();
        double elevation = Math.asin(Math.clamp(back.y, -1, 1));
        double knee = Math.toRadians(14);
        double seen = (elevation + Math.sqrt(elevation * elevation + knee * knee)) / 2;
        double tilt = Math.min(seen - elevation, Math.toRadians(24));
        double flat = Math.sqrt(back.x * back.x + back.z * back.z);
        double x = flat < 1.0e-4 ? 0 : back.x / flat;
        double z = flat < 1.0e-4 ? 1 : back.z / flat;
        var normal = new Vector3f((float) (x * Math.sin(tilt)), (float) Math.cos(tilt), (float) (z * Math.sin(tilt)));
        // A slight roll keeps the picture from looking ruled.
        return normal.rotateAxis(0.09f, (float) back.x, (float) back.y, (float) back.z);
    }

    private static void put(int at, float... values) {
        System.arraycopy(values, 0, VALUES, at, values.length);
    }
}
