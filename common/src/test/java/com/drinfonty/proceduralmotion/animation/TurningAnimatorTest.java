package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TurningAnimatorTest {

	@Test
	void stationaryTurningTriggersPivotStepsAndSettlesWhenStopped() {
		TurningAnimator anim = new TurningAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.bodyYaw = 0.0f;
		input.headYaw = 0.0f;
		mask.reset(input);
		anim.reset(0.0f);

		ProceduralPose pose = new ProceduralPose();
		float maxLift = 0.0f;
		float maxPivotWeight = 0.0f;

		// Turn right continuously in place at 12 deg/tick
		for (int i = 0; i < 15; i++) {
			input.bodyYaw += 12.0f;
			input.headYaw = input.bodyYaw + 15.0f;
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
			maxLift = Math.max(maxLift, Math.max(-pose.rightLeg.y, -pose.leftLeg.y));
			maxPivotWeight = Math.max(maxPivotWeight, anim.getPivotWeight());
		}

		assertTrue(maxPivotWeight > 0.6f, "In-place turning should engage pivot step weight");
		assertTrue(maxLift > 0.3f, "In-place turning should lift stepping feet");

		// Stop turning and let settle
		input.headYaw = input.bodyYaw;
		for (int i = 0; i < 30; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}
		assertTrue(anim.getPivotWeight() < 0.05f, "Pivot weight should decay back to 0 after stopping");
	}

	@Test
	void turningWhileRunningBanksIntoTheCurve() {
		TurningAnimator anim = new TurningAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.bodyYaw = 0.0f;
		mask.reset(input);
		anim.reset(0.0f);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 8; i++) {
			input.bodyYaw += 10.0f; // Turning right
			input.headYaw = input.bodyYaw;
			pose.zero();
			anim.tickAndApply(input, mask, 0.28f, 0.05f, true, pose);
		}

		assertTrue(pose.rootRoll > 0.02f, "Turning right while running should bank right (+rootRoll)");
	}
}
