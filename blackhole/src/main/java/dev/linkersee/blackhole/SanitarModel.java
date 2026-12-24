package dev.linkersee.blackhole;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * A person in a hazard suit: hood, visor, respirator with two filters and an air tank. It breathes, its head
 * jerks now and then, it lurches as it walks, and each kind has its own way of attacking.
 */
final class SanitarModel extends HumanoidModel<SanitarState> {
    private final ModelPart respirator;
    private final ModelPart tank;

    SanitarModel(ModelPart root) {
        super(root);
        this.respirator = head.getChild("respirator");
        this.tank = body.getChild("tank");
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition head = mesh.getRoot().getChild("head");
        head.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(0, 32).addBox(-3f, -6f, -4.8f, 6f, 4f, 1f), PartPose.ZERO);
        PartDefinition mask = head.addOrReplaceChild("respirator",
                CubeListBuilder.create().texOffs(16, 32).addBox(-2f, -2.4f, -5.6f, 4f, 3f, 2f), PartPose.ZERO);
        mask.addOrReplaceChild("filter_left", CubeListBuilder.create().texOffs(30, 32).addBox(2f, -1.6f, -5.4f, 2f, 2f, 2f), PartPose.ZERO);
        mask.addOrReplaceChild("filter_right", CubeListBuilder.create().texOffs(30, 32).addBox(-4f, -1.6f, -5.4f, 2f, 2f, 2f), PartPose.ZERO);
        PartDefinition body = mesh.getRoot().getChild("body");
        body.addOrReplaceChild("tank", CubeListBuilder.create().texOffs(0, 40).addBox(-3f, 1f, 2.2f, 6f, 9f, 3f), PartPose.ZERO);
        body.addOrReplaceChild("valve", CubeListBuilder.create().texOffs(20, 40).addBox(-1f, -0.5f, 2.8f, 2f, 2f, 2f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(SanitarState state) {
        super.setupAnim(state);
        float time = state.ageInTicks;
        float breath = Mth.sin(time * 0.11f);
        respirator.zScale = 1 + 0.12f * Math.max(0, breath);
        tank.yScale = 1 + 0.015f * breath;
        // A sudden shudder of the head, a few times a minute.
        if (Mth.sin(time * 0.043f) > 0.965f) head.zRot += Mth.sin(time * 2.6f) * 0.22f;

        float stride = Math.min(1, state.walkAnimationSpeed);
        float step = Mth.sin(state.walkAnimationPos * 0.6662f);
        body.zRot = step * 0.09f * stride;
        head.zRot -= step * 0.06f * stride;
        rightLeg.xRot *= 0.75f;

        if (state.burner) {
            if (state.aggressive) {
                // Weapon levelled with both hands, shaking with the pressure.
                float shake = Mth.sin(time * 3.1f) * 0.035f;
                rightArm.xRot = -1.45f + head.xRot + shake;
                rightArm.yRot = -0.12f;
                leftArm.xRot = -1.35f + head.xRot - shake;
                leftArm.yRot = 0.62f;
            } else {
                rightArm.xRot = -0.55f + step * 0.1f * stride;
                leftArm.xRot = -0.7f - step * 0.1f * stride;
                leftArm.yRot = 0.6f;
            }
        } else if (state.aggressive) {
            // Both fists up, then down together.
            float strike = Mth.sin(Mth.sqrt(Math.max(0, state.swingAnimation)) * Mth.PI);
            float sway = Mth.sin(time * 0.3f) * 0.08f;
            rightArm.xRot = -2.1f + strike * 1.6f + sway;
            leftArm.xRot = -2.1f + strike * 1.6f - sway;
            rightArm.yRot = -0.2f;
            leftArm.yRot = 0.2f;
            body.xRot = strike * 0.3f;
        }
    }
}
