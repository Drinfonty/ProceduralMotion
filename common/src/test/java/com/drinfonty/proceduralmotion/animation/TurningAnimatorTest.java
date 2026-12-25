package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TurningAnimatorTest {

	@Test
	void smallTurnWithinLimitKeepsFeetPlantedWithoutSliding() {
		TurningAnimator anim = new TurningAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.bodyYaw = 0.0f;
		input.headYaw = 0.0f;
		mask.reset(input);
		anim.reset(0.0f);

		ProceduralPose pose = new ProceduralPose();
		// Turn right by 28 degrees (within the 42-degree step limit)
		for (int i = 0; i < 7; i++) {
			input.bodyYaw += 4.0f;
			input.headYaw = input.bodyYaw;
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}

		// Neither foot should have lifted or moved from 0 degrees world yaw
		assertEquals(0, anim.getSteppingFoot(), "Small turn within limit should not trigger a step");
		assertEquals(0.0f, anim.getRightFootYaw(), 1e-4f, "Right foot should stay locked at 0 deg");
		assertEquals(0.0f, anim.getLeftFootYaw(), 1e-4f, "Left foot should stay locked at 0 deg");

		float expectedAlpha = -28.0f * AnimMath.DEG_TO_RAD;
		assertEquals(expectedAlpha, pose.rightLeg.yRot, 1e-3f, "Right leg should counter-rotate to stay world-locked");
		assertEquals(expectedAlpha, pose.leftLeg.yRot, 1e-3f, "Left leg should counter-rotate to stay world-locked");

		// Anti-slide tilt: turning right puts the planted right foot slightly in front (-xRot)
		// and the planted left foot slightly behind (+xRot) relative to the rotated hips.
		assertTrue(pose.rightLeg.xRot < -0.05f, "Planted right foot should tilt forward to stay on its ground spot");
		assertTrue(pose.leftLeg.xRot > 0.05f, "Planted left foot should tilt back to stay on its ground spot");
		assertTrue(pose.rightLeg.y >= -0.05f && pose.leftLeg.y >= -0.05f, "Planted feet should not lift off ground");
	}

	@Test
	void turningPastLimitStepsOneFootAtATimeAndSquaresUp() {
		TurningAnimator anim = new TurningAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.bodyYaw = 0.0f;
		input.headYaw = 0.0f;
		mask.reset(input);
		anim.reset(0.0f);

		ProceduralPose pose = new ProceduralPose();
		boolean sawRightLiftOnly = false;
		boolean sawLeftLiftOnly = false;

		// Turn right to 55 degrees (past the 42-degree limit), then hold steady
		for (int i = 0; i < 30; i++) {
			if (i < 11) {
				input.bodyYaw += 5.0f;
			}
			input.headYaw = input.bodyYaw;
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);

			boolean rightLifted = pose.rightLeg.y < -0.35f;
			boolean leftLifted = pose.leftLeg.y < -0.35f;
			assertTrue(!(rightLifted && leftLifted), "Never lift both feet off the ground simultaneously");
			if (rightLifted) {
				sawRightLiftOnly = true;
			}
			if (leftLifted) {
				sawLeftLiftOnly = true;
			}
		}

		assertTrue(sawRightLiftOnly, "Leading foot should lift to reposition once past the yaw limit");
		assertTrue(sawLeftLiftOnly, "Trailing foot should follow with a square-up step");
		assertEquals(0, anim.getSteppingFoot(), "Both feet should finish stepping after holding steady");
		assertTrue(Math.abs(AnimMath.wrapDegrees(anim.getRightFootYaw() - 55.0f)) < 2.0f,
				"Right foot should end aligned with body yaw");
		assertTrue(Math.abs(AnimMath.wrapDegrees(anim.getLeftFootYaw() - 55.0f)) < 2.0f,
				"Left foot should end aligned with body yaw");
	}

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
