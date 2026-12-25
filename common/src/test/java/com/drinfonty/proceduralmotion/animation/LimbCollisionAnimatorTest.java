package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LimbCollisionAnimatorTest {

	@Test
	void openAirLeavesLimbsAndRootCompletelyUntouched() {
		LimbCollisionAnimator solver = new LimbCollisionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		// Default clearances are all 1.0f (open air)
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		pose.rightLeg.xRot = -0.85f;
		pose.leftLeg.xRot = 0.85f;
		pose.rightArm.xRot = -0.75f;
		pose.rightArm.zRot = 0.25f;
		pose.leftArm.zRot = -0.25f;
		pose.rootPitch = 0.18f;
		pose.rootRoll = 0.12f;
		pose.rootYOffset = 0.08f;

		solver.tickAndApply(input, mask, 0.05f, true, pose);

		assertEquals(-0.85f, pose.rightLeg.xRot, 1e-5f);
		assertEquals(0.85f, pose.leftLeg.xRot, 1e-5f);
		assertEquals(0.0f, pose.rightLeg.x, 1e-5f);
		assertEquals(0.0f, pose.leftLeg.x, 1e-5f);
		assertEquals(-0.75f, pose.rightArm.xRot, 1e-5f);
		assertEquals(0.25f, pose.rightArm.zRot, 1e-5f);
		assertEquals(-0.25f, pose.leftArm.zRot, 1e-5f);
		assertEquals(0.0f, pose.rightArmAdditive.x, 1e-5f);
		assertEquals(0.0f, pose.leftArmAdditive.x, 1e-5f);
		assertEquals(0.18f, pose.rootPitch, 1e-5f);
		assertEquals(0.12f, pose.rootRoll, 1e-5f);
		assertEquals(0.08f, pose.rootYOffset, 1e-5f);
	}

	@Test
	void frontWallRestrictsForwardLimbSwingAndForwardLean() {
		LimbCollisionAnimator solver = new LimbCollisionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.frontWallClearance = 0.30f; // Pressed against wall in front
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 8; i++) {
			pose.zero();
			pose.rightLeg.xRot = -0.95f;
			pose.rightArm.xRot = -0.95f;
			pose.rootPitch = 0.25f;
			solver.tickAndApply(input, mask, 0.05f, true, pose);
		}

		assertTrue(pose.rightLeg.xRot > -0.35f, "Front wall should prevent leg from swinging forward into block");
		assertTrue(pose.rightArm.xRot > -0.35f, "Front wall should prevent arm from swinging forward into block");
		assertTrue(pose.rootPitch < 0.08f, "Front wall should prevent leaning face-first into block");
	}

	@Test
	void sideWallTucksArmAndLegInwardAndCancelsOutwardFlare() {
		LimbCollisionAnimator solver = new LimbCollisionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.rightWallClearance = 0.30f; // Pressed against wall on right
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 8; i++) {
			pose.zero();
			pose.rightArm.zRot = 0.45f; // Outward flare toward right wall
			pose.rightLeg.zRot = 0.30f;
			pose.rootRoll = 0.20f;
			solver.tickAndApply(input, mask, 0.05f, true, pose);
		}

		assertTrue(pose.rightArm.zRot < 0.08f, "Right wall should cancel outward right-arm flare");
		assertTrue(pose.rightArmAdditive.x > 0.8f, "Right wall should tuck right arm inward (+X toward torso)");
		assertTrue(pose.rightLeg.zRot < 0.08f, "Right wall should prevent right leg from swinging outward into block");
		assertTrue(pose.rootRoll < 0.06f, "Right wall should suppress banking right into wall");
	}

	@Test
	void lowCeilingClampsUpwardBounceAndOverheadArms() {
		LimbCollisionAnimator solver = new LimbCollisionAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.ceilingClearance = 0.10f; // Low 2-block ceiling right above head
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 8; i++) {
			pose.zero();
			pose.rootYOffset = 0.15f;
			pose.rightArm.xRot = -2.80f;
			pose.leftArm.xRot = -2.80f;
			solver.tickAndApply(input, mask, 0.05f, true, pose);
		}

		assertTrue(pose.rootYOffset <= 0.08f, "Low ceiling should clamp upward root bounce");
		assertTrue(pose.rightArm.xRot > -1.75f && pose.leftArm.xRot > -1.75f,
				"Low ceiling should prevent arms from raising straight into ceiling blocks");
	}
}
