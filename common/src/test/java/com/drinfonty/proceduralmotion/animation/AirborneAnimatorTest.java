package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AirborneAnimatorTest {

	@Test
	void prolongedFreefallRaisesArmsAndLandingTriggersSpringSquash() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Fall for 15 ticks accelerating downward
		for (int i = 0; i < 15; i++) {
			float dy = -0.15f - i * 0.05f;
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, dy, 0.05f, true, pose);
		}

		assertTrue(pose.rightArm.xRot < -1.0f, "High-speed freefall should raise arms overhead (-xRot)");
		assertTrue(pose.leftArm.xRot < -1.0f, "High-speed freefall should raise both arms overhead");

		// Touch down on ground
		input.onGround = true;
		float maxDownOffset = 0.0f;
		for (int i = 0; i < 20; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
			maxDownOffset = Math.max(maxDownOffset, -pose.rootYOffset);
		}

		assertTrue(maxDownOffset > 0.04f, "Landing from a high drop should compress root Y downward");

		// Settle back to neutral
		for (int i = 0; i < 40; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}
		assertEquals(0.0f, anim.getLandingSquash(), 0.02f, "Landing spring should settle back to 0");
	}

	@Test
	void briefStepDownDoesNotTriggerHighSpeedFreefallArms() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		mask.reset(input);

		// 2-tick minor step down (like stairs)
		input.onGround = false;
		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 2; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.12f, 0.05f, true, pose);
		}

		assertTrue(pose.rightArm.xRot > -0.6f, "Tiny 2-tick step-down should not raise arms into freefall flailing");
	}
}
