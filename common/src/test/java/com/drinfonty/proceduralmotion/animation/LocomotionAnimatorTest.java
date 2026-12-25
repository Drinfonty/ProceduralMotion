package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LocomotionAnimatorTest {

	private static PlayerMotionInput groundedInput(float bodyYaw) {
		PlayerMotionInput input = new PlayerMotionInput();
		input.bodyYaw = bodyYaw;
		input.headYaw = bodyYaw;
		input.onGround = true;
		return input;
	}

	@Test
	void forwardWalkSwingsLegsOppositeWithLiftAndTorsoTwist() {
		LocomotionAnimator anim = new LocomotionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = groundedInput(0.0f); // Facing +Z
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		float maxLegX = 0.0f;
		float maxLift = 0.0f;
		float maxTwist = 0.0f;

		for (int i = 0; i < 20; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.22f, 0.05f, true, true, pose);
			maxLegX = Math.max(maxLegX, Math.abs(pose.rightLeg.xRot));
			maxLift = Math.max(maxLift, Math.max(-pose.rightLeg.y, -pose.leftLeg.y));
			maxTwist = Math.max(maxTwist, Math.abs(pose.body.yRot));
			// Opposing legs should have opposite X rotation signs during forward walk
			assertEquals(-pose.rightLeg.xRot, pose.leftLeg.xRot, 1e-4f);
			// Head is a sibling of body and must stay gaze-locked with zero side-to-side yaw shake
			assertEquals(0.0f, pose.head.yRot, 1e-5f);
		}

		assertTrue(maxLegX > 0.35f, "Forward walk should drive substantial leg X swing");
		assertTrue(maxLift > 3.0f, "Swing phase should clearly lift foot off the ground (negative Y)");
		assertTrue(maxTwist > 0.05f, "Walking should produce torso counter-twist");
		assertTrue(pose.legOverrideWeight > 0.8f);
	}

	@Test
	void pureStrafeAlignsLegsLaterallyAndTurnsFeet() {
		LocomotionAnimator anim = new LocomotionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = groundedInput(0.0f); // Facing +Z, right is -X
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		float maxLegZ = 0.0f;
		float maxLegX = 0.0f;
		float lastRightYaw = 0.0f;

		for (int i = 0; i < 20; i++) {
			pose.zero();
			// Move pure right (-X) while facing +Z
			anim.tickAndApply(input, mask, -0.22f, 0.0f, 0.05f, true, true, pose);
			maxLegZ = Math.max(maxLegZ, Math.abs(pose.rightLeg.zRot));
			maxLegX = Math.max(maxLegX, Math.abs(pose.rightLeg.xRot));
			lastRightYaw = pose.rightLeg.yRot;
		}

		assertTrue(maxLegZ > 0.25f, "Pure strafing should drive lateral Z leg swing");
		assertTrue(maxLegZ > maxLegX * 2.0f, "Lateral swing should dominate forward swing when pure strafing");
		assertTrue(lastRightYaw > 0.15f, "Strafing right should turn feet toward the right (+yRot)");
	}

	@Test
	void backwardWalkReversesStrideCleanlyWithoutTwistingFeetBackward() {
		LocomotionAnimator forwardAnim = new LocomotionAnimator();
		LocomotionAnimator backwardAnim = new LocomotionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = groundedInput(0.0f);
		mask.reset(input);

		ProceduralPose fwdPose = new ProceduralPose();
		ProceduralPose bwdPose = new ProceduralPose();

		for (int i = 0; i < 8; i++) {
			fwdPose.zero();
			bwdPose.zero();
			forwardAnim.tickAndApply(input, mask, 0.0f, 0.20f, 0.05f, true, true, fwdPose);
			backwardAnim.tickAndApply(input, mask, 0.0f, -0.20f, 0.05f, true, true, bwdPose);
		}

		// Opposite travel direction produces opposite leg X swing sign
		assertTrue(fwdPose.rightLeg.xRot * bwdPose.rightLeg.xRot < 0.0f,
				"Backward walking should reverse leg X swing relative to forward walking");
		assertTrue(Math.abs(bwdPose.rightLeg.yRot) < 0.2f,
				"Backward walking should not twist feet 180 degrees");
	}

	@Test
	void specialVanillaPoseBlendsLocomotionOut() {
		LocomotionAnimator anim = new LocomotionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = groundedInput(0.0f);
		input.passenger = true;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		anim.tickAndApply(input, mask, 0.0f, 0.25f, 0.05f, true, true, pose);

		assertEquals(0.0f, pose.legOverrideWeight, 1e-5f);
		assertEquals(0.0f, pose.rightLeg.xRot, 1e-5f);
	}

	@Test
	void consecutiveStepsProduceSubtleOrganicVariation() {
		LocomotionAnimator anim = new LocomotionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = groundedInput(0.0f);
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		java.util.List<Float> strideVarsAtStrike = new java.util.ArrayList<>();
		java.util.List<Float> liftVarsAtStrike = new java.util.ArrayList<>();

		for (int i = 0; i < 60; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.22f, 0.05f, true, false, true, pose);
			if (anim.didFootStrike()) {
				strideVarsAtStrike.add(anim.getStrideVariation());
				liftVarsAtStrike.add(anim.getLiftVariation());
			}
		}

		assertTrue(strideVarsAtStrike.size() >= 4, "Should observe multiple foot strikes over 60 ticks");
		boolean foundDifference = false;
		for (int i = 1; i < strideVarsAtStrike.size(); i++) {
			if (Math.abs(strideVarsAtStrike.get(i) - strideVarsAtStrike.get(i - 1)) > 0.005f
					|| Math.abs(liftVarsAtStrike.get(i) - liftVarsAtStrike.get(i - 1)) > 0.005f) {
				foundDifference = true;
			}
			// Must remain within subtle organic bounds
			assertTrue(strideVarsAtStrike.get(i) >= 0.85f && strideVarsAtStrike.get(i) <= 1.15f);
			assertTrue(liftVarsAtStrike.get(i) >= 0.80f && liftVarsAtStrike.get(i) <= 1.20f);
		}
		assertTrue(foundDifference, "Consecutive steps should vary subtly from one another");
	}
}
