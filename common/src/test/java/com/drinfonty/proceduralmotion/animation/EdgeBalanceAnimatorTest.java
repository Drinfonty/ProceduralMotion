package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EdgeBalanceAnimatorTest {

	@Test
	void rightFootOverLedgeAnglesLegInwardWithMinimalHipShift() {
		EdgeBalanceAnimator anim = new EdgeBalanceAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.rightFootDrop = 1.5f; // Right foot over open air
		input.leftFootDrop = 0.0f;  // Left foot on solid block
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 12; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}

		assertTrue(pose.rightLeg.x > 0.1f && pose.rightLeg.x < 0.6f, "Hip position should shift only a very small amount");
		assertTrue(pose.rightLeg.zRot < -0.15f, "Hanging right leg should rotate inward (-zRot) so the foot stays on the block");
		assertTrue(pose.rootRoll < -0.04f, "Torso weight should lean away from the right drop (-rootRoll)");
		assertTrue(pose.rightArmAdditive.zRot > 0.15f, "Arms should flare out for edge balance");
	}

	@Test
	void frontEdgeOverhangAnglesFeetBackwardOntoBlock() {
		EdgeBalanceAnimator anim = new EdgeBalanceAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.frontEdgeDrop = 1.5f;
		input.backEdgeDrop = 0.0f;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 12; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}

		assertTrue(pose.rightLeg.xRot > 0.10f && pose.leftLeg.xRot > 0.05f,
				"Legs should angle backward (+xRot) so feet stay on the solid block when toes hang over an edge");
		assertTrue(pose.rightLeg.z < 0.6f, "Hip Z shift should remain subtle");
		assertTrue(pose.rootPitch < -0.03f, "Torso should counter-lean slightly backward away from front cliff");
	}

	@Test
	void unevenSlabStepLowersSteppingFootToMatchGround() {
		EdgeBalanceAnimator anim = new EdgeBalanceAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.rightFootDrop = 0.5f; // Half-slab below right foot
		input.leftFootDrop = 0.0f;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 12; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.0f, 0.05f, true, pose);
		}

		assertTrue(pose.rightLeg.y > 1.0f, "Foot over a lower half-slab should extend downward (+Y) to touch it");
	}

	@Test
	void walkingAlongEdgeKeepsLegsAngledOntoBlock() {
		EdgeBalanceAnimator anim = new EdgeBalanceAnimator();
		ActivityMask mask = new ActivityMask();
		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.rightFootDrop = 1.5f;
		input.leftFootDrop = 0.0f;
		mask.reset(input);

		ProceduralPose pose = new ProceduralPose();
		for (int i = 0; i < 15; i++) {
			pose.zero();
			anim.tickAndApply(input, mask, 0.21f, 0.05f, true, pose);
		}

		assertTrue(anim.getEdgeBalanceWeight() > 0.85f, "Edge leg placement should stay active while walking");
		assertTrue(pose.rightLeg.zRot < -0.15f, "Walking along a ledge should keep the overhanging leg angled onto the block");
		assertTrue(pose.rightLeg.x < 0.6f, "Hip translation should remain minimal while walking along an edge");
	}
}
