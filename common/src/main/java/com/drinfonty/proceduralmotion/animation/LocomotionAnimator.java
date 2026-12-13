package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural directional locomotion animator:
 * <ul>
 *   <li>Decomposes horizontal velocity into body-local forward/strafe components.</li>
 *   <li>Advances gait phase proportionally to ground distance traveled with long, natural human
 *       stride lengths (no choppy cartoon dashing).</li>
 *   <li>Aligns leg swing plane ({@code xRot}, {@code zRot}, {@code yRot}) to actual movement
 *       direction (forward, backward, pure strafe, diagonal) with swing-phase foot lift.</li>
 *   <li>Applies fluid torso counter-twist (with head gaze counter-compensation), hip weight shift,
 *       double-frequency step bob, forward sprint lean, strafe bank, athletic arm counter-swing,
 *       and subtle idle breathing.</li>
 * </ul>
 */
public final class LocomotionAnimator {
	private static final float WALK_SPEED_REF = 0.215f; // blocks/tick normal walk
	private static final float SPRINT_SPEED_REF = 0.285f; // blocks/tick sprint

	private float gaitPhase;
	private float idleTime;
	private float smoothedForward;
	private float smoothedStrafe;
	private float prevSmoothedForward;
	private float smoothedMoveWeight;
	private float smoothedDirF = 1.0f;
	private float smoothedDirS = 0.0f;

	public void reset() {
		gaitPhase = 0.0f;
		idleTime = 0.0f;
		smoothedForward = 0.0f;
		smoothedStrafe = 0.0f;
		prevSmoothedForward = 0.0f;
		smoothedMoveWeight = 0.0f;
		smoothedDirF = 1.0f;
		smoothedDirS = 0.0f;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dx,
			float dz,
			float dt,
			boolean locomotionEnabled,
			boolean idleBreathingEnabled,
			ProceduralPose out
	) {
		idleTime += dt;

		// Decompose world horizontal delta into body-local forward (+front) and strafe (+right).
		float yawRad = input.bodyYaw * AnimMath.DEG_TO_RAD;
		float sinY = AnimMath.sin(yawRad);
		float cosY = AnimMath.cos(yawRad);
		float rawForward = dx * (-sinY) + dz * cosY;
		float rawStrafe = dx * (-cosY) + dz * (-sinY);

		prevSmoothedForward = smoothedForward;
		// Fluid velocity smoothing so starts, stops, and direction changes glide naturally.
		smoothedForward = AnimMath.expApproach(smoothedForward, rawForward, 10.5f, dt);
		smoothedStrafe = AnimMath.expApproach(smoothedStrafe, rawStrafe, 10.5f, dt);

		float horizSpeed = (float) Math.hypot(smoothedForward, smoothedStrafe);
		float groundWeight = mask.overallMask * mask.groundMask;
		float targetMoveWeight = AnimMath.smoothstep(0.012f, 0.095f, horizSpeed) * groundWeight;
		smoothedMoveWeight = AnimMath.expApproach(smoothedMoveWeight, targetMoveWeight, 9.5f, dt);

		if (horizSpeed > 0.012f) {
			smoothedDirF = smoothedForward / horizSpeed;
			smoothedDirS = smoothedStrafe / horizSpeed;
		}

		// Long, natural stride cadence calibrated to real human gait (~1.3-1.55 cycles/sec).
		if (horizSpeed > 0.008f && groundWeight > 0.05f) {
			float strideRate = input.crouching ? 2.55f : (input.sprinting ? 1.72f : 2.05f);
			gaitPhase = (gaitPhase + horizSpeed * strideRate) % AnimMath.TWO_PI;
		} else {
			// Gently settle phase toward neutral stance (0 or PI) when stopping.
			float nearestNeutral = (Math.abs(AnimMath.wrapRadians(gaitPhase)) < AnimMath.PI * 0.5f)
					? 0.0f
					: AnimMath.PI;
			float diff = AnimMath.wrapRadians(nearestNeutral - gaitPhase);
			gaitPhase = AnimMath.wrapRadians(gaitPhase + diff * Math.min(1.0f, 7.5f * dt));
		}

		if (!locomotionEnabled && !idleBreathingEnabled) {
			return;
		}

		// Organic idle breathing & subtle weight shift when standing still.
		if (idleBreathingEnabled && mask.overallMask > 0.01f) {
			float idleWeight = mask.overallMask * (1.0f - smoothedMoveWeight * 0.80f);
			float breath = AnimMath.sin(idleTime * 1.75f);
			float microSway = AnimMath.sin(idleTime * 0.85f);

			out.body.addPosition(0.0f, breath * 0.15f * idleWeight, 0.0f);
			out.head.addPosition(0.0f, breath * 0.15f * idleWeight, 0.0f);
			out.head.addRotation(breath * 0.016f * idleWeight, 0.0f, microSway * 0.014f * idleWeight);
			out.rightArmAdditive.addPosition(0.0f, breath * 0.13f * idleWeight, 0.0f);
			out.leftArmAdditive.addPosition(0.0f, breath * 0.13f * idleWeight, 0.0f);
			out.rightArmAdditive.addRotation(0.0f, 0.0f, (0.035f + breath * 0.020f) * idleWeight * mask.rightArmFreeMask);
			out.leftArmAdditive.addRotation(0.0f, 0.0f, -(0.035f + breath * 0.020f) * idleWeight * mask.leftArmFreeMask);
		}

		if (!locomotionEnabled || groundWeight <= 0.005f) {
			return;
		}

		float moveW = smoothedMoveWeight;
		if (moveW <= 0.005f) {
			return;
		}

		// Normalized speed factor for longer, athletic stride amplitudes.
		float speedNorm = AnimMath.clamp(horizSpeed / SPRINT_SPEED_REF, 0.0f, 1.25f);
		float crouchScale = AnimMath.lerp(1.0f, 0.66f, mask.crouchMask);
		float strideAmp = (0.58f + 0.42f * speedNorm + 0.08f * mask.sprintMask) * crouchScale * moveW;

		// Opposing leg phases with subtle 2nd-harmonic shaping so reach & push-off feel fluid.
		float rightSin = AnimMath.sin(gaitPhase);
		float leftSin = -rightSin;
		float rightCos = AnimMath.cos(gaitPhase);
		float leftCos = -rightCos;

		// Directional stride projection:
		// Forward (+dirF) -> negative xRot swings leg forward (-Z).
		// Strafe Right (+dirS) -> positive zRot swings leg toward -X (character's right).
		float rightXRot = -smoothedDirF * rightSin * strideAmp;
		float leftXRot = -smoothedDirF * leftSin * strideAmp;

		float strafeAmp = strideAmp * 0.68f;
		float lateralMagnitude = Math.abs(smoothedDirS);
		float clearance = lateralMagnitude * 0.075f * moveW;
		float rightZRot = smoothedDirS * rightSin * strafeAmp + clearance;
		float leftZRot = smoothedDirS * leftSin * strafeAmp - clearance;

		// Foot/leg turn-out in travel direction, clamped so backward walking doesn't twist hips 180 deg.
		float travelTurnAngle = (float) Math.atan2(smoothedDirS, Math.abs(smoothedDirF) + 0.35f);
		float footYaw = AnimMath.clamp(travelTurnAngle * 0.65f, -0.52f, 0.52f) * moveW;
		float rightYRot = footYaw + 0.045f * moveW;
		float leftYRot = footYaw - 0.045f * moveW;

		// Swing-phase foot lift + subtle forward reach offset for long grounded steps.
		float liftAmp = (0.95f + 0.65f * speedNorm) * crouchScale * moveW;
		float rightLift = -Math.max(0.0f, rightCos) * liftAmp;
		float leftLift = -Math.max(0.0f, leftCos) * liftAmp;
		float rightReachZ = -smoothedDirF * rightSin * (0.45f + 0.35f * speedNorm) * crouchScale * moveW;
		float leftReachZ = -smoothedDirF * leftSin * (0.45f + 0.35f * speedNorm) * crouchScale * moveW;

		out.rightLeg.add(0.0f, rightLift, rightReachZ, rightXRot, rightYRot, rightZRot);
		out.leftLeg.add(0.0f, leftLift, leftReachZ, leftXRot, leftYRot, leftZRot);
		out.legOverrideWeight = Math.max(out.legOverrideWeight, moveW);

		// Smooth double-frequency step bob (grounded vertical cadence).
		float bob = -(Math.abs(rightSin) - 0.5f) * (0.55f + 0.45f * speedNorm) * crouchScale * moveW;
		out.body.addPosition(0.0f, bob, 0.0f);
		out.head.addPosition(0.0f, bob * 0.88f, 0.0f);
		out.rightArmAdditive.addPosition(0.0f, bob * 0.85f, 0.0f);
		out.leftArmAdditive.addPosition(0.0f, bob * 0.85f, 0.0f);

		// Biomechanical torso counter-twist + subtle hip weight-shift roll + head gaze lock.
		float torsoTwist = -rightSin * (0.11f + 0.10f * speedNorm) * (0.55f + 0.45f * Math.abs(smoothedDirF)) * crouchScale * moveW;
		float hipSwayRoll = rightSin * (0.025f + 0.02f * speedNorm) * crouchScale * moveW;
		out.body.addRotation(0.0f, torsoTwist, hipSwayRoll);
		out.head.addRotation(0.0f, -torsoTwist * 0.88f, -hipSwayRoll * 0.75f);

		// Natural forward lean (gentle while walking, athletic while sprinting) + lateral strafe bank.
		float accelForward = (smoothedForward - prevSmoothedForward) / Math.max(dt, 0.02f);
		float forwardLean = (smoothedForward / WALK_SPEED_REF) * 0.065f
				+ mask.sprintMask * 0.115f * moveW
				+ AnimMath.clamp(accelForward * 0.012f, -0.04f, 0.06f);
		forwardLean *= (1.0f - mask.crouchMask * 0.75f) * moveW;
		float strafeBank = AnimMath.clamp(smoothedStrafe / WALK_SPEED_REF, -1.2f, 1.2f) * 0.065f * moveW;

		out.rootPitch += forwardLean;
		out.rootRoll += strafeBank;
		out.body.addRotation(forwardLean * 0.30f, 0.0f, 0.0f);
		out.head.addRotation(-forwardLean * 0.65f, 0.0f, -strafeBank * 0.65f);

		// Athletic arm counter-swing (arms swing opposite legs, with natural inward drive when sprinting).
		float armSwingAmp = (0.50f + 0.45f * speedNorm + 0.10f * mask.sprintMask) * crouchScale * moveW;
		float rightArmSwingX = smoothedDirF * rightSin * armSwingAmp - mask.sprintMask * 0.14f * moveW;
		float leftArmSwingX = smoothedDirF * leftSin * armSwingAmp - mask.sprintMask * 0.14f * moveW;
		float armOutFlare = (0.055f + 0.075f * speedNorm) * moveW;
		float rightSprintIn = -Math.max(0.0f, -rightArmSwingX) * 0.16f * mask.sprintMask;
		float leftSprintIn = Math.max(0.0f, -leftArmSwingX) * 0.16f * mask.sprintMask;

		if (mask.rightArmFreeMask > 0.01f) {
			float w = moveW * mask.rightArmFreeMask;
			out.rightArm.addRotation(rightArmSwingX, -torsoTwist * 0.45f + rightSprintIn, armOutFlare + smoothedDirS * leftSin * 0.12f * moveW);
			out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, w);
		}
		if (mask.leftArmFreeMask > 0.01f) {
			float w = moveW * mask.leftArmFreeMask;
			out.leftArm.addRotation(leftArmSwingX, -torsoTwist * 0.45f + leftSprintIn, -armOutFlare + smoothedDirS * rightSin * 0.12f * moveW);
			out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, w);
		}
	}

	public float getSmoothedSpeed() {
		return (float) Math.hypot(smoothedForward, smoothedStrafe);
	}

	public float getSmoothedForward() {
		return smoothedForward;
	}
}
