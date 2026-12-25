package com.drinfonty.proceduralmotion.client.render;

import com.drinfonty.proceduralmotion.animation.AnimMath;
import com.drinfonty.proceduralmotion.animation.ExternalPoseBlender;
import com.drinfonty.proceduralmotion.animation.FirstPersonCameraAligner;
import com.drinfonty.proceduralmotion.animation.PartTransform;
import com.drinfonty.proceduralmotion.animation.ProceduralPose;
import com.drinfonty.proceduralmotion.client.compat.RealCameraCompat;
import com.drinfonty.proceduralmotion.client.compat.TouchMotionCompat;
import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.UUID;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Applies an interpolated {@link ProceduralPose} to Minecraft's {@code PoseStack} (root lean/bank/squash),
 * held items (flat blade slash &amp; arm-aligned combat hold), and {@code HumanoidModel} parts
 * (player model + worn armor models).
 */
public final class ProceduralPoseApplier {
	private ProceduralPoseApplier() {
	}

	public static void applyHeldItemTransform(ProceduralPose pose, HumanoidArm arm, PoseStack poseStack) {
		float pitch = (arm == HumanoidArm.RIGHT) ? pose.rightItemPitch : pose.leftItemPitch;
		float roll = (arm == HumanoidArm.RIGHT) ? pose.rightItemRoll : pose.leftItemRoll;
		if (Math.abs(roll) <= 1e-4f && Math.abs(pitch) <= 1e-4f) {
			return;
		}
		// Pivot around the sword hilt grip inside the palm so the handle never drifts out of the fist.
		poseStack.translate(0.0f, -0.10f, 0.03f);
		if (Math.abs(roll) > 1e-4f) {
			poseStack.mulPose(Axis.ZP.rotation(roll));
		}
		if (Math.abs(pitch) > 1e-4f) {
			poseStack.mulPose(Axis.XP.rotation(pitch));
		}
		poseStack.translate(0.0f, 0.10f, -0.03f);
	}

	public static void applyRootTransform(ProceduralPose pose, PoseStack poseStack) {
		if (Math.abs(pose.rootYOffset) > 1e-4f) {
			poseStack.translate(0.0f, pose.rootYOffset, 0.0f);
		}
		if (Math.abs(pose.somersaultAngle) > 1e-4f) {
			// Rotate around the curled ball's center (~0.92 blocks above feet) so head/torso/arms never clip underground.
			poseStack.translate(0.0f, 0.92f, 0.0f);
			poseStack.mulPose(Axis.XP.rotation(-pose.somersaultAngle));
			poseStack.translate(0.0f, -0.92f, 0.0f);
		}
		if (Math.abs(pose.divePitch) > 1e-4f) {
			// Pivot around body center (~0.92 blocks above feet) for a streamlined head-first water dive.
			poseStack.translate(0.0f, 0.92f, 0.0f);
			poseStack.mulPose(Axis.XP.rotation(-pose.divePitch));
			poseStack.translate(0.0f, -0.92f, 0.0f);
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

	private static final ThreadLocal<ExternalPoseBlender.Weights> COMPAT_WEIGHTS =
			ThreadLocal.withInitial(ExternalPoseBlender.Weights::new);
	private static final ThreadLocal<ProceduralPose> COMPAT_BLENDED_POSE =
			ThreadLocal.withInitial(ProceduralPose::new);
	private static final ThreadLocal<ProceduralPose> REAL_CAMERA_POSE =
			ThreadLocal.withInitial(ProceduralPose::new);

	public static void applyToHumanoidModel(HumanoidModel<?> model, ProceduralPose pose) {
		applyToHumanoidModel(model, null, null, pose);
	}

	public static void applyToHumanoidModel(
			HumanoidModel<?> model,
			HumanoidRenderState state,
			UUID playerUuid,
			ProceduralPose pose
	) {
		ProceduralPose activePose = pose;
		if (TouchMotionCompat.isBridgeActive()) {
			ExternalPoseBlender.Weights weights = COMPAT_WEIGHTS.get();
			TouchMotionCompat.sampleExternalWeights(model, state, weights);
			if (weights.isAnyActive()) {
				ProceduralPose blended = COMPAT_BLENDED_POSE.get();
				ExternalPoseBlender.blendPose(pose, weights, blended);
				activePose = blended;
			}
		}

		if (RealCameraCompat.isActiveForLocalPlayer(playerUuid)) {
			ProceduralPose aligned = REAL_CAMERA_POSE.get();
			FirstPersonCameraAligner.alignForRealCamera(
					activePose,
					aligned,
					ProceduralMotionConfig.get().realCameraFollowFace
			);
			activePose = aligned;
		}

		// Head and body are additive on top of vanilla look/crouch baseline.
		applyAdditive(model.head, activePose.head);
		applyAdditive(model.body, activePose.body);

		// Legs blend cleanly from vanilla stride to directional procedural stride.
		applyBlended(model.rightLeg, activePose.rightLeg, activePose.legOverrideWeight);
		applyBlended(model.leftLeg, activePose.leftLeg, activePose.legOverrideWeight);

		// Arms blend override (locomotion / combat swings) and then layer subtle additives (idle, recoil, offhand balance).
		applyBlended(model.rightArm, activePose.rightArm, activePose.rightArmOverrideWeight);
		applyBlended(model.leftArm, activePose.leftArm, activePose.leftArmOverrideWeight);
		applyAdditive(model.rightArm, activePose.rightArmAdditive);
		applyAdditive(model.leftArm, activePose.leftArmAdditive);

		// Layer Touch'n Motion's upper-body/hand/reach/support stages directly on top of vanilla HumanoidModel
		// (skipping Touch'n Motion Foot IK so ProceduralMotion's legs remain clean, no EMF resource pack required).
		if (playerUuid != null && TouchMotionCompat.isDirectStageBridgeActive()) {
			float frameCounter = (state != null) ? state.ageInTicks : 0.0f;
			TouchMotionCompat.applyTouchMotionUpperBody(playerUuid, model, frameCounter);
		}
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
