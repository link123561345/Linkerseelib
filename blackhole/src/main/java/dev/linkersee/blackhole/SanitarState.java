package dev.linkersee.blackhole;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

final class SanitarState extends HumanoidRenderState {
    boolean aggressive;
    boolean burner;
    boolean spraying;
    boolean scientist;
    /** Keeps two of them from moving in step. */
    float offset;
}
