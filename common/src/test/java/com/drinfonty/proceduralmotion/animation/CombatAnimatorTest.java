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

	@Test
	void weaponAttackEntersTenSecondCombatModeWithSideHeldSwordAndExpires() {
		CombatAnimator anim = new CombatAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.mainArmRight = true;
		input.weaponCategory = PlayerMotionInput.WeaponCategory.BLADE;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		// Trigger a sword swing -> enters 10-second combat mode and angles blade flat along the horizontal slash
		input.attackAnim = 0.50f;
		anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, pose);
		assertTrue(anim.isInCombatMode(), "Weapon swing should activate combat mode");
		assertEquals(10.0f, anim.getCombatModeRemainingSeconds(), 0.01f);
		assertTrue(Math.abs(pose.rightItemRoll) > 1.0f, "Sword blade should angle flat along the horizontal slash");

		// Finish swing and stand still for 1 second -> alert standing stance (natural sword grip, staggered legs)
		input.attackAnim = 0.0f;
		for (int i = 0; i < 20; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, pose);
		}
		assertTrue(anim.isInCombatMode(), "Combat mode should still be active after 1 second");
		assertEquals(0.0f, pose.rightItemPitch, 1e-4f, "Standing combat stance should keep natural sword grip");
		assertTrue(pose.body.yRot > 0.2f, "Torso should turn into a guarded combat profile");
		assertTrue(pose.legOverrideWeight > 0.6f, "Standing still in combat mode should plant into staggered combat leg stance");

		// Now sprint while in combat mode -> arm extends diagonally down, sword points along arm, extra forward lean!
		input.sprinting = true;
		for (int i = 0; i < 15; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, 0.0f, 0.28f, 0.05f, true, pose);
		}
		assertTrue(pose.rightArm.zRot > 0.40f, "Sprinting in combat mode should extend weapon arm diagonally down");
		assertTrue(pose.rightItemPitch < -0.95f, "Sprinting in combat mode should align sword along the extended arm");
		assertTrue(pose.rootPitch > 0.10f, "Sprinting in combat mode should tilt player further forward");

		// Stop sprinting and advance past 10s total with no attacks -> combat mode expires cleanly
		input.sprinting = false;
		for (int i = 0; i < 180; i++) {
			pose.zero();
			mask.update(input, 0.05f);
			anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, pose);
		}
		assertEquals(0.0f, anim.getCombatModeRemainingSeconds(), 1e-5f);
		assertTrue(!anim.isInCombatMode(), "Combat mode should end after 10 seconds with no attacks");
	}

	@Test
	void unarmedPunchThrustsStraightForwardAndAlternatesHands() {
		CombatAnimator anim = new CombatAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.swingHandRight = true;
		input.weaponCategory = PlayerMotionInput.WeaponCategory.UNARMED;
		mask.reset(input);

		// Punch 1 at peak extension (p = 0.40): right arm shoots straight forward (-Z) at shoulder height (-PI/2)
		ProceduralPose punch1 = new ProceduralPose();
		input.attackAnim = 0.40f;
		anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, punch1);
		assertTrue(punch1.rightArm.z < -2.8f, "First punch should thrust right fist straight forward (-Z)");
		assertTrue(punch1.rightArm.xRot < -1.35f, "Punching arm should extend horizontally at shoulder height");
		assertTrue(punch1.leftArm.xRot < -0.7f, "Guard arm should stay raised defensively");

		// Reset swing and throw punch 2 quickly -> alternates to left hand!
		input.attackAnim = 0.0f;
		anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, new ProceduralPose());
		ProceduralPose punch2 = new ProceduralPose();
		input.attackAnim = 0.40f;
		anim.tickAndApply(input, mask, 0.0f, 0.0f, 0.05f, true, punch2);
		assertTrue(punch2.leftArm.z < -2.8f, "Second punch in combo should alternate to left hand");
	}
}
