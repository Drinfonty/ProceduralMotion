package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DamageAnimatorTest {

	@Test
	void frontHitSnapsTorsoAndHeadBackwardAndRecovers() {
		DamageAnimator anim = new DamageAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		mask.reset(input);

		// Trigger hit from front (hurtDir = 0 deg)
		input.hurtTime = 10;
		input.hurtDuration = 10;
		input.hurtDirDegrees = 0.0f;

		ProceduralPose pose = new ProceduralPose();
		anim.tickAndApply(input, mask, null, 0.05f, true, pose);
		assertTrue(pose.body.xRot < -0.05f, "Front hit should snap torso backward (-xRot)");
		assertTrue(pose.head.xRot < -0.05f, "Front hit should snap head backward (-xRot)");

		// Let recover over 40 ticks
		input.hurtTime = 0;
		for (int i = 0; i < 40; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, null, 0.05f, true, pose);
		}
		assertEquals(0.0f, anim.getPitchRecoil(), 0.01f);
	}

	@Test
	void leftAndRightHitsProduceOppositeRollDirections() {
		DamageAnimator leftHit = new DamageAnimator();
		DamageAnimator rightHit = new DamageAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput inLeft = new PlayerMotionInput();
		PlayerMotionInput inRight = new PlayerMotionInput();
		inLeft.onGround = true;
		inRight.onGround = true;
		mask.reset(inLeft);

		inLeft.hurtTime = 10;
		inLeft.hurtDuration = 10;
		inLeft.hurtDirDegrees = 90.0f;

		inRight.hurtTime = 10;
		inRight.hurtDuration = 10;
		inRight.hurtDirDegrees = -90.0f;

		ProceduralPose poseL = new ProceduralPose();
		ProceduralPose poseR = new ProceduralPose();
		leftHit.tickAndApply(inLeft, mask, null, 0.05f, true, poseL);
		rightHit.tickAndApply(inRight, mask, null, 0.05f, true, poseR);

		assertTrue(poseL.rootRoll > 0.02f, "Hit from left should roll torso right (+rootRoll)");
		assertTrue(poseR.rootRoll < -0.02f, "Hit from right should roll torso left (-rootRoll)");
	}
}
