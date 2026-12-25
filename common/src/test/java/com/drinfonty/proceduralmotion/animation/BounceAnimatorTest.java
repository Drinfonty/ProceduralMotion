package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BounceAnimatorTest {

	@Test
	void walkingAndSprintingFootStrikesProduceSpringBounceOscillation() {
		LocomotionAnimator walkLoco = new LocomotionAnimator();
		BounceAnimator walkBounce = new BounceAnimator();
		LocomotionAnimator sprintLoco = new LocomotionAnimator();
		BounceAnimator sprintBounce = new BounceAnimator();
		ActivityMask walkMask = new ActivityMask();
		ActivityMask sprintMask = new ActivityMask();

		PlayerMotionInput walkIn = new PlayerMotionInput();
		walkIn.onGround = true;
		walkMask.reset(walkIn);

		PlayerMotionInput sprintIn = new PlayerMotionInput();
		sprintIn.onGround = true;
		sprintIn.sprinting = true;
		sprintMask.reset(sprintIn);

		ProceduralPose walkPose = new ProceduralPose();
		ProceduralPose sprintPose = new ProceduralPose();

		float maxWalkDown = 0.0f;
		float maxWalkUp = 0.0f;
		float maxSprintDown = 0.0f;
		float maxSprintUp = 0.0f;

		for (int i = 0; i < 40; i++) {
			walkPose.zero();
			sprintPose.zero();

			walkLoco.tickAndApply(walkIn, walkMask, 0.0f, 0.21f, 0.05f, true, false, true, walkPose);
			walkBounce.tickAndApply(walkIn, walkMask, walkLoco, null, 0.05f, true, walkPose);

			sprintLoco.tickAndApply(sprintIn, sprintMask, 0.0f, 0.29f, 0.05f, true, false, true, sprintPose);
			sprintBounce.tickAndApply(sprintIn, sprintMask, sprintLoco, null, 0.05f, true, sprintPose);

			maxWalkDown = Math.max(maxWalkDown, -walkPose.rootYOffset);
			maxWalkUp = Math.max(maxWalkUp, walkPose.rootYOffset);
			maxSprintDown = Math.max(maxSprintDown, -sprintPose.rootYOffset);
			maxSprintUp = Math.max(maxSprintUp, sprintPose.rootYOffset);
		}

		assertTrue(maxWalkDown > 0.01f, "Walking foot strikes should compress vertical bounce spring");
		assertTrue(maxWalkUp > 0.002f, "Under-damped bounce spring should produce buoyant upward rebound while walking");
		assertTrue(maxSprintDown > maxWalkDown, "Sprinting should produce stronger bounce compression than walking");
		assertTrue(maxSprintUp > maxWalkUp, "Sprinting should produce stronger upward rebound than walking");
	}

	@Test
	void landingTriggersCompressionThenBuoyantReboundAndSettles() {
		AirborneAnimator airborne = new AirborneAnimator();
		BounceAnimator bounce = new BounceAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 12; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			airborne.tickAndApply(input, mask, -0.55f, 0.0f, 0.05f, true, pose);
			bounce.tickAndApply(input, mask, null, airborne, 0.05f, true, pose);
		}

		// Touch down
		input.onGround = true;
		float maxCompress = 0.0f;
		float maxRebound = 0.0f;
		for (int i = 0; i < 45; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			airborne.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, pose);
			bounce.tickAndApply(input, mask, null, airborne, 0.05f, true, pose);
			maxCompress = Math.max(maxCompress, bounce.getBounceValue());
			maxRebound = Math.max(maxRebound, -bounce.getBounceValue());
		}

		assertTrue(maxCompress > 0.25f, "Landing should drive strong downward compression");
		assertTrue(maxRebound > 0.03f, "Under-damped landing bounce should rebound upward");
		assertEquals(0.0f, bounce.getBounceValue(), 0.02f, "Landing bounce should settle back to 0");
	}
}
