package dev.linkersee.blackhole;

import dev.linkersee.blackhole.lab.Echo;
import dev.linkersee.blackhole.lab.LabMobs;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

final class EchoRenderer extends MobRenderer<Echo, EchoState, EchoModel> {
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("blackhole", "echo"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("blackhole", "textures/entity/echo.png");

    private EchoRenderer(EntityRendererProvider.Context context) {
        super(context, new EchoModel(context.bakeLayer(LAYER)), 0.3f);
    }

    static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, EchoModel::layer);
        EntityRendererRegistry.register(LabMobs.ECHO, EchoRenderer::new);
    }

    @Override
    public EchoState createRenderState() {
        return new EchoState();
    }

    @Override
    public void extractRenderState(Echo mob, EchoState state, float partial) {
        super.extractRenderState(mob, state, partial);
        state.watched = mob.watched();
    }

    @Override
    public Identifier getTextureLocation(EchoState state) {
        return TEXTURE;
    }
}
