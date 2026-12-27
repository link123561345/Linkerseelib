package dev.linkersee.blackhole;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Too tall and too thin, with arms to the knees. */
final class EchoModel extends EntityModel<EchoState> {
    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    EchoModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // The ground is at y = 24; hips at 7, shoulders at -5.
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3f, -8f, -3f, 6f, 8f, 6f),
                PartPose.offset(0, -6, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-3f, 0f, -1.5f, 6f, 13f, 3f),
                PartPose.offset(0, -6, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(24, 0).addBox(-2f, -1f, -1f, 2f, 22f, 2f),
                PartPose.offset(-3, -4, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 0).addBox(0f, -1f, -1f, 2f, 22f, 2f),
                PartPose.offset(3, -4, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(40, 0).addBox(-1f, 0f, -1f, 2f, 17f, 2f),
                PartPose.offset(-1.8f, 7, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(48, 0).addBox(-1f, 0f, -1f, 2f, 17f, 2f),
                PartPose.offset(1.8f, 7, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(EchoState state) {
        super.setupAnim(state);
        float walk = state.walkAnimationPos * 0.6662f;
        float stride = state.walkAnimationSpeed;
        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        rightLeg.xRot = Mth.cos(walk) * 1.1f * stride;
        leftLeg.xRot = -rightLeg.xRot;
        // Reaching as it comes; hanging dead while held by a look.
        float reach = Math.min(1, stride * 2);
        rightArm.xRot = -1.3f * reach + Mth.cos(walk) * 0.3f * stride;
        leftArm.xRot = -1.3f * reach - Mth.cos(walk) * 0.3f * stride;
        rightArm.zRot = 0.08f;
        leftArm.zRot = -0.08f;
        body.xRot = 0.18f * reach;
        if (state.watched) {
            // Caught: the head stays cocked to one side.
            head.zRot = 0.5f;
        } else {
            float time = state.ageInTicks;
            head.zRot = Mth.sin(time * 1.9f) * (Mth.sin(time * 0.23f) > 0.6f ? 0.45f : 0.04f);
            rightArm.zRot += Mth.sin(time * 0.11f) * 0.05f;
            leftArm.zRot -= Mth.sin(time * 0.13f) * 0.05f;
        }
    }
}
