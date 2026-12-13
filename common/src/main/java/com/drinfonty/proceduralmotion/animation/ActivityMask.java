package com.drinfonty.proceduralmotion.animation;

/**
 * Smoothly filtered activity masks in [0, 1] so transitions between walking, airborne, crouching,
 * swimming, riding, and item-use poses never snap or fight vanilla animations.
 */
public final class ActivityMask {
	public float overallMask = 1.0f;
	public float groundMask = 1.0f;
	public float crouchMask = 0.0f;
	public float sprintMask = 0.0f;
	public float rightArmFreeMask = 1.0f;
	public float leftArmFreeMask = 1.0f;

	public void reset(PlayerMotionInput input) {
		overallMask = input.isSpecialVanillaPose() ? 0.0f : 1.0f;
		groundMask = (input.onGround && !input.inWater) ? 1.0f : 0.0f;
		crouchMask = input.crouching ? 1.0f : 0.0f;
		sprintMask = input.sprinting ? 1.0f : 0.0f;
		rightArmFreeMask = freedomTarget(input.rightArmFreedom);
		leftArmFreeMask = freedomTarget(input.leftArmFreedom);
	}

	public void update(PlayerMotionInput input, float dt) {
		float targetOverall = input.isSpecialVanillaPose() ? 0.0f : 1.0f;
		float targetGround = (input.onGround && !input.inWater) ? 1.0f : 0.0f;
		float targetCrouch = input.crouching ? 1.0f : 0.0f;
		float targetSprint = input.sprinting ? 1.0f : 0.0f;

		// Blend out quickly on special poses (elytra/swim/ride/sleep) so vanilla takes over immediately.
		float overallSpeed = targetOverall < overallMask ? 22.0f : 10.0f;
		overallMask = AnimMath.expApproach(overallMask, targetOverall, overallSpeed, dt);
		groundMask = AnimMath.expApproach(groundMask, targetGround, 14.0f, dt);
		crouchMask = AnimMath.expApproach(crouchMask, targetCrouch, 14.0f, dt);
		sprintMask = AnimMath.expApproach(sprintMask, targetSprint, 10.0f, dt);

		float rTarget = freedomTarget(input.rightArmFreedom);
		float lTarget = freedomTarget(input.leftArmFreedom);
		rightArmFreeMask = AnimMath.expApproach(rightArmFreeMask, rTarget, rTarget < rightArmFreeMask ? 26.0f : 12.0f, dt);
		leftArmFreeMask = AnimMath.expApproach(leftArmFreeMask, lTarget, lTarget < leftArmFreeMask ? 26.0f : 12.0f, dt);
	}

	private static float freedomTarget(PlayerMotionInput.ArmFreedom freedom) {
		if (freedom == null) {
			return 1.0f;
		}
		return switch (freedom) {
			case FREE -> 1.0f;
			case BLOCKING -> 0.0f;
			case OCCUPIED -> 0.0f;
		};
	}
}
