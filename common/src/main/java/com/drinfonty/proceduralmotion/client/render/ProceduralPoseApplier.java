package com.drinfonty.proceduralmotion.client.render;

import com.drinfonty.proceduralmotion.animation.AnimMath;
import com.drinfonty.proceduralmotion.animation.PartTransform;
import com.drinfonty.proceduralmotion.animation.ProceduralPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Applies an interpolated {@link ProceduralPose} to Minecraft's {@code PoseStack} (root lean/bank/squash)
 * and {@code HumanoidModel} parts (player model + worn armor models).
 */
public final class ProceduralPoseApplier {
	private ProceduralPoseApplier() {
	}

	public static void applyRootTransform(ProceduralPose pose, PoseStack poseStack) {
		if (Math.abs(pose.rootYOffset) > 1e-4f) {
			poseStack.translate(0.0f, pose.rootYOffset, 0.0f);
		}
		if (Math.abs(pose.rootPitch) > 1e-4f) {
			// In AvatarRenderer.setupRotations, negative Axis.XP pitches the player forward (matches elytra/swimming).
			poseStack.mulPose(Axis.XP.rotation(-pose.rootPitch));
		}
		if (Math.abs(pose.rootRoll) > 1e-4f) {
			// Positive rootRoll = bank right around feet pivot.
			poseStack.mulPose(Axis.ZP.rotation(pose.rootRoll));
		}
	}

	public static void applyToHumanoidModel(HumanoidModel<?> model, ProceduralPose pose) {
		// Head and body are additive on top of vanilla look/crouch baseline.
		applyAdditive(model.head, pose.head);
		applyAdditive(model.body, pose.body);

		// Legs blend cleanly from vanilla stride to directional procedural stride.
		applyBlended(model.rightLeg, pose.rightLeg, pose.legOverrideWeight);
		applyBlended(model.leftLeg, pose.leftLeg, pose.legOverrideWeight);

		// Arms blend override (locomotion / combat swings) and then layer subtle additives (idle, recoil, offhand balance).
		applyBlended(model.rightArm, pose.rightArm, pose.rightArmOverrideWeight);
		applyBlended(model.leftArm, pose.leftArm, pose.leftArmOverrideWeight);
		applyAdditive(model.rightArm, pose.rightArmAdditive);
		applyAdditive(model.leftArm, pose.leftArmAdditive);
	}

	private static void applyAdditive(ModelPart part, PartTransform delta) {
		part.x += delta.x;
		part.y += delta.y;
		part.z += delta.z;
		part.xRot += delta.xRot;
		part.yRot += delta.yRot;
		part.zRot += delta.zRot;
	}

	private static void applyBlended(ModelPart part, PartTransform target, float overrideWeight) {
		float w = AnimMath.clamp(overrideWeight, 0.0f, 1.0f);
		if (w > 1e-4f) {
			part.xRot = AnimMath.lerp(part.xRot, target.xRot, w);
			part.yRot = AnimMath.lerp(part.yRot, target.yRot, w);
			part.zRot = AnimMath.lerp(part.zRot, target.zRot, w);
			part.x += target.x * w;
			part.y += target.y * w;
			part.z += target.z * w;
		} else {
			// Still allow tiny additive adjustments (e.g., landing/hurt leg brace when stationary).
			part.xRot += target.xRot;
			part.yRot += target.yRot;
			part.zRot += target.zRot;
			part.x += target.x;
			part.y += target.y;
			part.z += target.z;
		}
	}
}
