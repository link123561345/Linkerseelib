package dev.linkersee.blackhole;

import dev.linkersee.blackhole.lab.LabMobs;
import dev.linkersee.blackhole.lab.Sanitar;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

final class SanitarRenderer extends HumanoidMobRenderer<Sanitar, SanitarState, SanitarModel> {
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("blackhole", "sanitar"), "main");

    private final Identifier texture;

    private SanitarRenderer(EntityRendererProvider.Context context, String name) {
        super(context, new SanitarModel(context.bakeLayer(LAYER)), 0.5f);
        this.texture = Identifier.fromNamespaceAndPath("blackhole", "textures/entity/" + name + ".png");
    }

    static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, SanitarModel::layer);
        EntityRendererRegistry.register(LabMobs.SANITAR, context -> new SanitarRenderer(context, "sanitar"));
        EntityRendererRegistry.register(LabMobs.BURNER, context -> new SanitarRenderer(context, "sanitar_burner"));
        EntityRendererRegistry.register(LabMobs.SCIENTIST, context -> new SanitarRenderer(context, "head_scientist"));
    }

    @Override
    public SanitarState createRenderState() {
        return new SanitarState();
    }

    @Override
    public void extractRenderState(Sanitar mob, SanitarState state, float partial) {
        super.extractRenderState(mob, state, partial);
        state.aggressive = mob.isAggressive();
        state.burner = mob.burner();
        state.scientist = mob.boss();
        state.spraying = mob.isUsingItem();
        state.offset = (mob.getId() % 64) * 17.3f;
    }

    @Override
    public Identifier getTextureLocation(SanitarState state) {
        return texture;
    }
}
