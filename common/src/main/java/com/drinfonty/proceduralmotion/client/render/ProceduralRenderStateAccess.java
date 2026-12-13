package com.drinfonty.proceduralmotion.client.render;

import com.drinfonty.proceduralmotion.animation.ProceduralPose;

/**
 * Duck interface mixed onto {@code AvatarRenderState} so the interpolated {@link ProceduralPose}
 * travels cleanly from {@code AvatarRenderer.extractRenderState} to {@code AvatarRenderer.setupRotations}
 * and {@code HumanoidModel.setupAnim} (for both the player model and worn armor models).
 */
public interface ProceduralRenderStateAccess {
	ProceduralPose proceduralmotion$getPose();

	boolean proceduralmotion$isActive();

	void proceduralmotion$setActive(boolean active);
}
