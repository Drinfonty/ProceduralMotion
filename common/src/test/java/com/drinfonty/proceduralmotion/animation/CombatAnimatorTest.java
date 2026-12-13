package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CombatAnimatorTest {

	@Test
	void rapidSwingsCycleThreeHitComboAndTimeoutResets() {
		CombatAnimator anim = new CombatAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.weaponCategory = PlayerMotionInput.WeaponCategory.BLADE;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();

		// Swing 1
		input.attackAnim = 0.25f;
		anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		assertEquals(0, anim.getComboIndex());

		// End swing 1, start swing 2 quickly
		input.attackAnim = 0.0f;
		anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		input.attackAnim = 0.25f;
		anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		assertEquals(1, anim.getComboIndex());

		// End swing 2, start swing 3 quickly
		input.attackAnim = 0.0f;
		anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		input.attackAnim = 0.25f;
		anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		assertEquals(2, anim.getComboIndex());

		// Wait past combo window -> resets to 0
		input.attackAnim = 0.0f;
		for (int i = 0; i < 30; i++) {
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}
		assertEquals(0, anim.getComboIndex());
	}

	@Test
	void leftAndRightHandSwingsMirrorTorsoYaw() {
		CombatAnimator rightAnim = new CombatAnimator();
		CombatAnimator leftAnim = new CombatAnimator();
		ActivityMask mask = new ActivityMask();

		PlayerMotionInput rightIn = new PlayerMotionInput();
		rightIn.onGround = true;
		rightIn.weaponCategory = PlayerMotionInput.WeaponCategory.BLADE;
		rightIn.swingHandRight = true;
		rightIn.attackAnim = 0.55f;

		PlayerMotionInput leftIn = new PlayerMotionInput();
		leftIn.onGround = true;
		leftIn.weaponCategory = PlayerMotionInput.WeaponCategory.BLADE;
		leftIn.swingHandRight = false;
		leftIn.attackAnim = 0.55f;

		mask.reset(rightIn);

		ProceduralPose rightPose = new ProceduralPose();
		ProceduralPose leftPose = new ProceduralPose();
		rightAnim.tickAndApply(rightIn, mask, 0.0f, 0.05f, true, rightPose);
		leftAnim.tickAndApply(leftIn, mask, 0.0f, 0.05f, true, leftPose);

		assertEquals(-rightPose.body.yRot, leftPose.body.yRot, 1e-4f,
				"Left-hand and right-hand melee swings should mirror torso yaw exactly");
		assertTrue(rightPose.rightArmOverrideWeight > 0.5f);
		assertTrue(leftPose.leftArmOverrideWeight > 0.5f);
	}

	@Test
	void occupiedArmSuppressesCombatOverride() {
		CombatAnimator anim = new CombatAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.weaponCategory = PlayerMotionInput.WeaponCategory.BLADE;
		input.rightArmFreedom = PlayerMotionInput.ArmFreedom.OCCUPIED;
		input.attackAnim = 0.5f;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		assertEquals(0.0f, pose.rightArmOverrideWeight, 1e-5f);
	}
}
