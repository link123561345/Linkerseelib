package dev.linkersee.blackhole;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * A person in a hazard suit, with elbows and knees: hood, visor, respirator and air tank. Standing, it shifts
 * its weight, looks over its shoulder and fusses with its mask; walking, its knees bend and its elbows swing;
 * each kind has its own way of attacking.
 */
final class SanitarModel extends HumanoidModel<SanitarState> {
    private final ModelPart respirator;
    private final ModelPart tank;
    private final ModelPart rightForearm;
    private final ModelPart leftForearm;
    private final ModelPart rightShin;
    private final ModelPart leftShin;

    SanitarModel(ModelPart root) {
        super(root);
        this.respirator = head.getChild("respirator");
        this.tank = body.getChild("tank");
        this.rightForearm = rightArm.getChild("forearm");
        this.leftForearm = leftArm.getChild("forearm");
        this.rightShin = rightLeg.getChild("shin");
        this.leftShin = leftLeg.getChild("shin");
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(0, 32).addBox(-3f, -6f, -4.8f, 6f, 4f, 1f), PartPose.ZERO);
        PartDefinition mask = head.addOrReplaceChild("respirator",
                CubeListBuilder.create().texOffs(16, 32).addBox(-2f, -2.4f, -5.6f, 4f, 3f, 2f), PartPose.ZERO);
        mask.addOrReplaceChild("filter_left", CubeListBuilder.create().texOffs(30, 32).addBox(2f, -1.6f, -5.4f, 2f, 2f, 2f), PartPose.ZERO);
        mask.addOrReplaceChild("filter_right", CubeListBuilder.create().texOffs(30, 32).addBox(-4f, -1.6f, -5.4f, 2f, 2f, 2f), PartPose.ZERO);
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("tank", CubeListBuilder.create().texOffs(0, 40).addBox(-3f, 1f, 2.2f, 6f, 9f, 3f), PartPose.ZERO);
        body.addOrReplaceChild("valve", CubeListBuilder.create().texOffs(20, 40).addBox(-1f, -0.5f, 2.8f, 2f, 2f, 2f), PartPose.ZERO);

        // Each limb in two halves; the lower one hangs from the joint.
        CubeDeformation tucked = new CubeDeformation(-0.02f);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3f, -2f, -2f, 4f, 6f, 4f),
                PartPose.offset(-5, 2, 0)).addOrReplaceChild("forearm",
                CubeListBuilder.create().texOffs(40, 22).addBox(-2f, 0f, -2f, 4f, 6f, 4f, tucked), PartPose.offset(-1, 4, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1f, -2f, -2f, 4f, 6f, 4f),
                PartPose.offset(5, 2, 0)).addOrReplaceChild("forearm",
                CubeListBuilder.create().texOffs(40, 22).mirror().addBox(-2f, 0f, -2f, 4f, 6f, 4f, tucked), PartPose.offset(1, 4, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 6f, 4f),
                PartPose.offset(-1.9f, 12, 0)).addOrReplaceChild("shin",
                CubeListBuilder.create().texOffs(0, 22).addBox(-2f, 0f, -2f, 4f, 6f, 4f, tucked), PartPose.offset(0, 6, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2f, 0f, -2f, 4f, 6f, 4f),
                PartPose.offset(1.9f, 12, 0)).addOrReplaceChild("shin",
                CubeListBuilder.create().texOffs(0, 22).mirror().addBox(-2f, 0f, -2f, 4f, 6f, 4f, tucked), PartPose.offset(0, 6, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** The item sits in the hand, which is at the end of the forearm. */
    @Override
    public void translateToHand(HumanoidRenderState state, HumanoidArm arm, PoseStack pose) {
        super.translateToHand(state, arm, pose);
        ModelPart forearm = arm == HumanoidArm.LEFT ? leftForearm : rightForearm;
        float x = forearm.x;
        float y = forearm.y;
        forearm.translateAndRotate(pose);
        pose.translate(-x / 16, -y / 16, 0);
    }

    /** 0 outside the window of the cycle, rising smoothly to 1 inside it. */
    private static float gesture(float time, float period, float from, float length) {
        float t = (time % period - from) / length;
        if (t <= 0 || t >= 1) return 0;
        float edge = Math.min(1, Math.min(t, 1 - t) * 3.5f);
        return edge * edge * (3 - 2 * edge);
    }

    @Override
    public void setupAnim(SanitarState state) {
        super.setupAnim(state);
        float time = state.ageInTicks + state.offset;
        float breath = Mth.sin(time * 0.11f);
        respirator.zScale = 1 + 0.14f * Math.max(0, breath);
        tank.yScale = 1 + 0.015f * breath;
        float stride = Math.min(1, state.walkAnimationSpeed * 1.4f);
        float still = 1 - stride;
        float phase = state.walkAnimationPos * 0.6662f;
        float swing = Mth.cos(phase);
        float lift = Mth.sin(phase);

        // Walking: legs stride, the knee folds as the foot comes forward, the torso twists against the hips.
        rightLeg.xRot = swing * 0.75f * stride;
        leftLeg.xRot = -swing * 0.75f * stride;
        rightShin.xRot = (Math.max(0, lift) * 1.05f + 0.12f) * stride;
        leftShin.xRot = (Math.max(0, -lift) * 1.05f + 0.12f) * stride;
        rightArm.xRot = -swing * 0.6f * stride;
        leftArm.xRot = swing * 0.6f * stride;
        rightForearm.xRot = -(0.3f + Math.max(0, swing) * 0.5f) * stride - 0.12f;
        leftForearm.xRot = -(0.3f + Math.max(0, -swing) * 0.5f) * stride - 0.12f;
        body.yRot = swing * 0.11f * stride;
        body.zRot = lift * 0.04f * stride;
        body.xRot = 0.08f * stride;

        // Standing: weight from one foot to the other, one knee easing.
        float shift = Mth.sin(time * 0.031f) * still;
        body.zRot += shift * 0.035f;
        rightShin.xRot += Math.max(0, shift) * 0.16f;
        leftShin.xRot += Math.max(0, -shift) * 0.16f;
        rightLeg.xRot -= Math.max(0, shift) * 0.08f;
        leftLeg.xRot -= Math.max(0, -shift) * 0.08f;
        rightArm.zRot += 0.04f + 0.025f * breath;
        leftArm.zRot -= 0.04f + 0.025f * breath;

        // A glance over each shoulder, and a sudden shudder of the head.
        head.yRot += (gesture(time, 260, 40, 55) - gesture(time, 260, 150, 45)) * 0.9f * still;
        head.zRot += Mth.sin(time * 0.02f) * 0.06f;
        if (Mth.sin(time * 0.043f) > 0.975f) head.zRot += Mth.sin(time * 2.6f) * 0.2f;

        if (state.scientist) scientist(state, time, still);
        else if (state.burner) burner(state, time, stride, swing);
        else orderly(state, time, still);

        if (state.hasRedOverlay) {
            // Struck: the body snaps back.
            body.xRot -= 0.18f;
            head.xRot -= 0.3f;
        }
    }

    private void burner(SanitarState state, float time, float stride, float swing) {
        if (state.aggressive) {
            // Stock at the hip, elbows bent, leaning into the recoil.
            float shake = state.spraying ? Mth.sin(time * 3.1f) * 0.04f : 0;
            float aim = head.xRot;
            body.xRot = state.spraying ? 0.04f : 0.14f;
            body.yRot = -0.22f;
            if (state.spraying) {
                // Sweeping the fire from side to side, shoulders pumping against the kick, eye down the barrel.
                float sweep = Mth.sin(time * 0.17f) * 0.14f;
                body.yRot += sweep;
                head.yRot -= sweep * 0.5f;
                head.zRot -= 0.14f;
                head.xRot += 0.08f;
                body.zRot += Mth.sin(time * 1.3f) * 0.018f;
            }
            rightArm.xRot = -0.55f + aim + shake;
            rightArm.yRot = 0.1f;
            rightForearm.xRot = -0.95f;
            leftArm.xRot = -1.1f + aim - shake;
            leftArm.yRot = 0.55f;
            leftForearm.xRot = -0.45f;
            rightLeg.xRot -= 0.22f * (1 - stride);
            leftLeg.xRot += 0.28f * (1 - stride);
            rightShin.xRot += 0.18f;
        } else {
            // Carried low across the body; now and then lifted to read the gauge.
            float check = gesture(time, 210, 100, 60) * (1 - stride);
            rightArm.xRot = -0.25f + swing * 0.08f * stride - 0.35f * check;
            rightForearm.xRot = -0.9f - 0.45f * check;
            leftArm.xRot = -0.55f - swing * 0.08f * stride - 0.4f * check;
            leftArm.yRot = 0.55f;
            leftForearm.xRot = -0.7f - 0.3f * check;
            head.xRot += 0.45f * check;
            head.yRot -= 0.3f * check;
        }
    }

    /**
     * The head scientist no longer quite stands on the floor. Calm, he keeps his hands behind his back and tilts
     * his head; roused, he rises, spreads his arms and his head snaps from side to side.
     */
    private void scientist(SanitarState state, float time, float still) {
        float hover = Mth.sin(time * 0.07f);
        float rise = state.aggressive ? 3.2f : 1.2f;
        root().y -= rise + hover * 0.9f;
        // Feet hang rather than walk.
        rightLeg.xRot = rightLeg.xRot * 0.2f + 0.06f + Mth.sin(time * 0.05f) * 0.05f;
        leftLeg.xRot = leftLeg.xRot * 0.2f - 0.04f - Mth.sin(time * 0.05f) * 0.05f;
        rightShin.xRot = 0.25f + hover * 0.08f;
        leftShin.xRot = 0.4f - hover * 0.08f;
        if (state.aggressive) {
            float strike = Mth.sin(Mth.sqrt(Math.max(0, state.swingAnimation)) * Mth.PI);
            float tremor = Mth.sin(time * 1.9f) * 0.05f;
            body.xRot = 0.1f + strike * 0.3f;
            head.xRot += 0.1f;
            head.zRot += Math.signum(Mth.sin(time * 0.23f)) * 0.16f + tremor;
            rightArm.xRot = -0.45f - strike * 1.5f + hover * 0.12f;
            leftArm.xRot = -0.45f - strike * 1.5f - hover * 0.12f;
            rightArm.zRot = 1.05f - strike * 0.8f + tremor;
            leftArm.zRot = -1.05f + strike * 0.8f - tremor;
            rightForearm.xRot = -0.7f + Mth.sin(time * 0.4f) * 0.25f + strike * 0.5f;
            leftForearm.xRot = -0.7f + Mth.cos(time * 0.4f) * 0.25f + strike * 0.5f;
        } else {
            rightArm.xRot = 0.42f;
            leftArm.xRot = 0.42f;
            rightArm.zRot = -0.12f;
            leftArm.zRot = 0.12f;
            rightForearm.xRot = -0.55f;
            leftForearm.xRot = -0.55f;
            rightForearm.zRot = -0.5f;
            leftForearm.zRot = 0.5f;
            float tilt = gesture(time, 190, 60, 90) * still;
            head.zRot += tilt * 0.45f;
            float look = gesture(time, 330, 200, 90) * still;
            head.xRot -= look * 0.55f;
        }
    }

    private void orderly(SanitarState state, float time, float still) {
        if (state.aggressive) {
            // A boxer's guard; blows come one hand after the other.
            float strike = Mth.sin(Mth.sqrt(Math.max(0, state.swingAnimation)) * Mth.PI);
            boolean other = ((int) (time / 20)) % 2 == 0;
            // The fist is drawn back before it goes out, and the whole body follows it.
            float wind = Mth.sin(Mth.clamp(state.swingAnimation * 3.5f, 0, 1) * Mth.PI);
            head.xRot += strike * 0.14f - wind * 0.1f;
            rightLeg.xRot -= strike * 0.3f;
            leftLeg.xRot += strike * 0.22f;
            rightShin.xRot += strike * 0.2f;
            float bounce = Mth.sin(time * 0.35f) * 0.06f;
            body.xRot = 0.16f + strike * 0.14f;
            body.yRot = (other ? -1 : 1) * strike * 0.45f;
            float rightBlow = other ? 0 : strike;
            float leftBlow = other ? strike : 0;
            rightArm.xRot = -0.75f - rightBlow * 0.95f + bounce;
            leftArm.xRot = -0.75f - leftBlow * 0.95f - bounce;
            (other ? leftArm : rightArm).xRot += wind * 0.55f;
            rightArm.yRot = -0.3f;
            leftArm.yRot = 0.3f;
            rightForearm.xRot = -1.5f + rightBlow * 1.45f;
            leftForearm.xRot = -1.5f + leftBlow * 1.45f;
        } else {
            // Adjusting the mask, or looking at a wrist that has no watch.
            float mask = gesture(time, 230, 90, 50) * still;
            rightArm.xRot -= 1.0f * mask;
            rightArm.yRot -= 0.35f * mask;
            rightForearm.xRot -= 1.6f * mask;
            head.xRot += 0.12f * mask;
            float wrist = gesture(time, 310, 220, 55) * still;
            leftArm.xRot -= 0.6f * wrist;
            leftArm.yRot += 0.45f * wrist;
            leftForearm.xRot -= 1.2f * wrist;
            head.xRot += 0.4f * wrist;
        }
    }
}
