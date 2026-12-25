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

	@Test
	void movingJumpProducesStrongerForwardLungeThanStationaryJump() {
		AirborneAnimator stationaryAnim = new AirborneAnimator();
		AirborneAnimator runningAnim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		mask.reset(input);

		ProceduralPose stationaryPose = new ProceduralPose();
		ProceduralPose runningPose = new ProceduralPose();

		for (int i = 0; i < 4; i++) {
			stationaryPose.zero();
			runningPose.zero();
			stationaryAnim.tickAndApply(input, mask, 0.25f, 0.0f, 0.05f, true, stationaryPose);
			runningAnim.tickAndApply(input, mask, 0.25f, 0.26f, 0.05f, true, runningPose);
		}

		assertTrue(runningPose.rootPitch > stationaryPose.rootPitch + 0.08f,
				"Running jump should lean torso further forward than stationary jump");
		float runningLegSpread = Math.abs(runningPose.rightLeg.xRot - runningPose.leftLeg.xRot);
		float stationaryLegSpread = Math.abs(stationaryPose.rightLeg.xRot - stationaryPose.leftLeg.xRot);
		assertTrue(runningLegSpread > stationaryLegSpread + 0.35f,
				"Running jump should produce a wider athletic lunge stride");
	}

	@Test
	void shortFallBelowFourBlocksDoesNotTriggerLandingAnimation() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		input.sprinting = true;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Fall 2.4 blocks (8 ticks * 0.30 blocks/tick) -> below 4-block threshold
		for (int i = 0; i < 8; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.30f, 0.28f, 0.28f, 0.0f, 0.05f, true, pose);
		}

		input.onGround = true;
		pose.zero();
		mask.update(input, 0.05f);
		anim.tickAndApply(input, mask, 0.0f, 0.28f, 0.28f, 0.0f, 0.05f, true, pose);

		assertEquals(AirborneAnimator.LandingType.NONE, anim.getActiveLanding(),
				"Falls under 4 blocks should not trigger kneel/roll/squish landing animations");
	}

	@Test
	void stationaryLandingWithoutDamageTriggersShortKneel() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Fall 4.4 blocks (11 ticks * 0.40)
		for (int i = 0; i < 11; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.40f, 0.0f, 0.0f, 0.0f, 0.05f, true, pose);
		}

		input.onGround = true;
		pose.zero();
		mask.update(input, 0.05f);
		anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.0f, 0.0f, 0.05f, true, pose);

		assertEquals(AirborneAnimator.LandingType.SHORT_KNEEL, anim.getActiveLanding());
		assertTrue(pose.rootYOffset < -0.05f, "Short kneel should drop player downward");
	}

	@Test
	void heavyDamageLandingTriggersHeavyKneelAndScalesWithDamage() {
		AirborneAnimator moderate = new AirborneAnimator();
		AirborneAnimator severe = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		mask.reset(input);

		ProceduralPose modPose = new ProceduralPose();
		ProceduralPose sevPose = new ProceduralPose();
		for (int i = 0; i < 12; i++) {
			modPose.zero();
			sevPose.zero();
			mask.update(input, 0.05f);
			moderate.tickAndApply(input, mask, -0.55f, 0.0f, 0.0f, 0.0f, 0.05f, true, modPose);
			severe.tickAndApply(input, mask, -0.55f, 0.0f, 0.0f, 0.0f, 0.05f, true, sevPose);
		}

		// Touchdown: 3.0 HP (1.5 hearts) vs 10.0 HP (5 hearts)
		input.onGround = true;
		modPose.zero();
		sevPose.zero();
		mask.update(input, 0.05f);
		moderate.tickAndApply(input, mask, 0.0f, 0.0f, 0.0f, 3.0f, 0.05f, true, modPose);
		severe.tickAndApply(input, mask, 0.0f, 0.0f, 0.0f, 10.0f, 0.05f, true, sevPose);

		assertEquals(AirborneAnimator.LandingType.HEAVY_KNEEL, moderate.getActiveLanding());
		assertEquals(AirborneAnimator.LandingType.HEAVY_KNEEL, severe.getActiveLanding());
		assertTrue(severe.getLandingImpactScale() > moderate.getLandingImpactScale(),
				"Higher fall damage should scale up landing impact");

		// Heavy kneel should still be active past 0.55s (longer than short kneel)
		for (int i = 0; i < 11; i++) {
			sevPose.zero();
			severe.tickAndApply(input, mask, 0.0f, 0.0f, 0.0f, 0.0f, 0.05f, true, sevPose);
		}
		assertEquals(AirborneAnimator.LandingType.HEAVY_KNEEL, severe.getActiveLanding(),
				"Heavy kneel should persist longer than short kneel");
	}

	@Test
	void runningLandingTriggersParkourRollWithFullSomersault() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		input.sprinting = true;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Fall 4.4 blocks (11 ticks * 0.40) while sprinting
		for (int i = 0; i < 11; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.40f, 0.28f, 0.28f, 0.0f, 0.05f, true, pose);
		}

		input.onGround = true;
		float maxSomersault = 0.0f;
		float maxHeadTuckY = 0.0f;
		float maxLegTuckUp = 0.0f;
		boolean sawRoll = false;
		for (int i = 0; i < 12; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, 0.0f, 0.28f, 0.28f, 0.0f, 0.05f, true, pose);
			if (anim.getActiveLanding() == AirborneAnimator.LandingType.PARKOUR_ROLL) {
				sawRoll = true;
			}
			maxSomersault = Math.max(maxSomersault, pose.somersaultAngle);
			maxHeadTuckY = Math.max(maxHeadTuckY, pose.head.y);
			maxLegTuckUp = Math.max(maxLegTuckUp, -pose.rightLeg.y);
		}

		assertTrue(sawRoll, "Landing from >= 4 blocks while sprinting should trigger PARKOUR_ROLL");
		assertTrue(maxSomersault > AnimMath.PI * 1.5f, "Parkour roll should sweep through a full forward somersault");
		assertTrue(maxHeadTuckY > 3.0f, "Head should tuck tightly down toward waist during parkour roll");
		assertTrue(maxLegTuckUp > 3.0f, "Legs should tuck tightly up into chest during parkour roll");
	}

	@Test
	void walkingLandingWithoutHeavyDamageTriggersWalkSquish() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		input.sprinting = false;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Fall 4.4 blocks (11 ticks * 0.40) while walking
		for (int i = 0; i < 11; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.40f, 0.16f, 0.16f, 0.0f, 0.05f, true, pose);
		}

		input.onGround = true;
		pose.zero();
		mask.update(input, 0.05f);
		anim.tickAndApply(input, mask, 0.0f, 0.16f, 0.16f, 0.0f, 0.05f, true, pose);

		assertEquals(AirborneAnimator.LandingType.WALK_SQUISH, anim.getActiveLanding());
		assertEquals(0.0f, pose.somersaultAngle, 1e-5f);
	}

	@Test
	void fallingIntoWaterTriggersDiveWithinTwentyBlocksAndExitsInWater() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		input.waterDistanceBelow = 28.0f; // More than 20 blocks above water
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// High above water (> 20 blocks): should freefall, NOT dive
		for (int i = 0; i < 8; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.50f, 0.0f, 0.0f, 0.0f, 0.05f, true, pose);
		}
		assertEquals(0.0f, anim.getDiveBlend(), 1e-4f, "Should not dive when more than 20 blocks above water");
		assertEquals(0.0f, pose.divePitch, 1e-4f);

		// Cross within 20 blocks of water (18 -> 3 blocks): should smoothly enter head-first dive
		for (int i = 0; i < 15; i++) {
			input.waterDistanceBelow = Math.max(2.0f, 18.0f - i * 1.1f);
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.60f, 0.0f, 0.0f, 0.0f, 0.05f, true, pose);
		}
		assertTrue(anim.getDiveBlend() > 0.85f, "Should blend strongly into dive within 20 blocks of water");
		assertTrue(pose.divePitch > 2.2f, "Water dive should pitch body forward head-first");
		assertTrue(Math.abs((pose.divePitch + pose.head.xRot) - AnimMath.PI * 0.5f) < 0.25f,
				"Player face should look straight down at the water during the dive");
		assertTrue(pose.rightArm.xRot < -2.4f && pose.leftArm.xRot < -2.4f,
				"Water dive should extend both arms straight overhead");

		// Enter water: should smoothly exit dive and NOT trigger a ground landing animation
		input.inWater = true;
		input.waterDistanceBelow = 0.0f;
		for (int i = 0; i < 12; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.10f, 0.0f, 0.0f, 0.0f, 0.05f, true, pose);
		}
		assertEquals(AirborneAnimator.LandingType.NONE, anim.getActiveLanding(),
				"Splashing into water should never trigger ground landing kneel/roll");
		assertTrue(anim.getDiveBlend() < 0.05f, "Dive should blend cleanly back to 0 once inside water");
	}

	@Test
	void shortDropIntoWaterBelowTenBlocksDoesNotTriggerDive() {
		AirborneAnimator anim = new AirborneAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = false;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Drop from 6 blocks above water (total drop < 10 blocks)
		for (int i = 0; i < 8; i++) {
			input.waterDistanceBelow = Math.max(0.5f, 6.0f - i * 0.6f);
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, -0.60f, 0.0f, 0.0f, 0.0f, 0.05f, true, pose);
		}
		assertEquals(0.0f, anim.getDiveBlend(), 1e-4f,
				"Drops under 10 blocks into water should not trigger diving animation");
		assertEquals(0.0f, pose.divePitch, 1e-4f);
	}
}
