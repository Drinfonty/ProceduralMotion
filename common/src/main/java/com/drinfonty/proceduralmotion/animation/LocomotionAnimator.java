package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural directional locomotion animator:
 * <ul>
 *   <li>Decomposes horizontal velocity into body-local forward/strafe components.</li>
 *   <li>Advances gait phase proportionally to ground distance traveled.</li>
 *   <li>Aligns leg swing plane ({@code xRot}, {@code zRot}, {@code yRot}) to actual movement
 *       direction (forward, backward, pure strafe, diagonal) with swing-phase foot lift.</li>
 *   <li>Applies torso counter-twist (with head gaze counter-compensation), double-frequency step
 *       bob, momentum lean, strafe bank, arm counter-swing, and subtle idle breathing.</li>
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
		smoothedForward = AnimMath.expApproach(smoothedForward, rawForward, 16.0f, dt);
		smoothedStrafe = AnimMath.expApproach(smoothedStrafe, rawStrafe, 16.0f, dt);

		float horizSpeed = (float) Math.hypot(smoothedForward, smoothedStrafe);
		float groundWeight = mask.overallMask * mask.groundMask;
		float targetMoveWeight = AnimMath.smoothstep(0.012f, 0.09f, horizSpeed) * groundWeight;
		smoothedMoveWeight = AnimMath.expApproach(smoothedMoveWeight, targetMoveWeight, 14.0f, dt);

		if (horizSpeed > 0.012f) {
			float targetDirF = smoothedForward / horizSpeed;
			float targetDirS = smoothedStrafe / horizSpeed;
			smoothedDirF = AnimMath.expApproach(smoothedDirF, targetDirF, 15.0f, dt);
			smoothedDirS = AnimMath.expApproach(smoothedDirS, targetDirS, 15.0f, dt);
			float norm = (float) Math.hypot(smoothedDirF, smoothedDirS);
			if (norm > 1e-4f) {
				smoothedDirF /= norm;
				smoothedDirS /= norm;
			}
		}

		// Advance gait phase strictly proportional to distance traveled when on ground.
		if (horizSpeed > 0.008f && groundWeight > 0.05f) {
			float strideRate = input.crouching ? 4.35f : (input.sprinting ? 3.55f : 3.85f);
			gaitPhase = (gaitPhase + horizSpeed * strideRate) % AnimMath.TWO_PI;
		} else {
			// Smoothly settle phase toward neutral stance (0 or PI) when stopping.
			float nearestNeutral = (Math.abs(AnimMath.wrapRadians(gaitPhase)) < AnimMath.PI * 0.5f)
					? 0.0f
					: AnimMath.PI;
			float diff = AnimMath.wrapRadians(nearestNeutral - gaitPhase);
			gaitPhase = AnimMath.wrapRadians(gaitPhase + diff * Math.min(1.0f, 10.0f * dt));
		}

		if (!locomotionEnabled && !idleBreathingEnabled) {
			return;
		}

		// Subtle idle breathing when stationary and not in a special vanilla pose.
		if (idleBreathingEnabled && mask.overallMask > 0.01f) {
			float idleWeight = mask.overallMask * (1.0f - smoothedMoveWeight * 0.75f);
			float breath = AnimMath.sin(idleTime * 1.85f);
			float microSway = AnimMath.sin(idleTime * 0.92f);

			out.body.addPosition(0.0f, breath * 0.14f * idleWeight, 0.0f);
			out.head.addPosition(0.0f, breath * 0.14f * idleWeight, 0.0f);
			out.head.addRotation(breath * 0.014f * idleWeight, 0.0f, microSway * 0.012f * idleWeight);
			out.rightArmAdditive.addPosition(0.0f, breath * 0.12f * idleWeight, 0.0f);
			out.leftArmAdditive.addPosition(0.0f, breath * 0.12f * idleWeight, 0.0f);
			out.rightArmAdditive.addRotation(0.0f, 0.0f, (0.03f + breath * 0.018f) * idleWeight * mask.rightArmFreeMask);
			out.leftArmAdditive.addRotation(0.0f, 0.0f, -(0.03f + breath * 0.018f) * idleWeight * mask.leftArmFreeMask);
		}

		if (!locomotionEnabled || groundWeight <= 0.005f) {
			return;
		}

		float moveW = smoothedMoveWeight;
		if (moveW <= 0.005f) {
			return;
		}

		// Normalized speed factor for amplitude scaling (Vanilla+ grounded feel).
		float speedNorm = AnimMath.clamp(horizSpeed / SPRINT_SPEED_REF, 0.0f, 1.25f);
		float crouchScale = AnimMath.lerp(1.0f, 0.68f, mask.crouchMask);
		float strideAmp = (0.48f + 0.34f * speedNorm) * crouchScale * moveW;

		// Opposing leg phases: right = sin(phi), left = -sin(phi).
		float rightSin = AnimMath.sin(gaitPhase);
		float leftSin = -rightSin;
		// Swing-phase foot lift peaks when the leg passes through mid-swing (cos > 0 for forward swing).
		float rightCos = AnimMath.cos(gaitPhase);
		float leftCos = -rightCos;

		// Directional stride projection:
		// Forward (+dirF) -> negative xRot swings leg forward (-Z).
		// Strafe Right (+dirS) -> positive zRot swings leg toward -X (character's right).
		float rightXRot = -smoothedDirF * rightSin * strideAmp;
		float leftXRot = -smoothedDirF * leftSin * strideAmp;

		float strafeAmp = strideAmp * 0.72f;
		// Add a tiny outward clearance bias during pure sideways strafing so legs don't clip through each other.
		float lateralMagnitude = Math.abs(smoothedDirS);
		float clearance = lateralMagnitude * 0.07f * moveW;
		float rightZRot = smoothedDirS * rightSin * strafeAmp + clearance;
		float leftZRot = smoothedDirS * leftSin * strafeAmp - clearance;

		// Foot/leg turn-out in travel direction, clamped so backward walking doesn't twist hips 180 deg.
		float travelTurnAngle = (float) Math.atan2(smoothedDirS, Math.abs(smoothedDirF) + 0.35f);
		float footYaw = AnimMath.clamp(travelTurnAngle * 0.65f, -0.52f, 0.52f) * moveW;
		// Subtle outward toe splay for natural athletic stance.
		float rightYRot = footYaw + 0.04f * moveW;
		float leftYRot = footYaw - 0.04f * moveW;

		// Foot lift during swing phase (negative Y in ModelPart lifts leg upward).
		float liftAmp = (0.75f + 0.55f * speedNorm) * crouchScale * moveW;
		float rightLift = -Math.max(0.0f, rightCos) * liftAmp;
		float leftLift = -Math.max(0.0f, leftCos) * liftAmp;

		out.rightLeg.add(0.0f, rightLift, 0.0f, rightXRot, rightYRot, rightZRot);
		out.leftLeg.add(0.0f, leftLift, 0.0f, leftXRot, leftYRot, leftZRot);
		out.legOverrideWeight = Math.max(out.legOverrideWeight, moveW);

		// Double-frequency vertical step bob (body dips slightly at contact, rises at mid-stance).
		float bob = -(Math.abs(rightSin) - 0.5f) * (0.48f + 0.35f * speedNorm) * crouchScale * moveW;
		out.body.addPosition(0.0f, bob, 0.0f);
		out.head.addPosition(0.0f, bob * 0.9f, 0.0f);
		out.rightArmAdditive.addPosition(0.0f, bob * 0.85f, 0.0f);
		out.leftArmAdditive.addPosition(0.0f, bob * 0.85f, 0.0f);

		// Biomechanical torso counter-twist (shoulders twist opposite hips) + head gaze lock.
		float torsoTwist = -rightSin * (0.09f + 0.08f * speedNorm) * (0.55f + 0.45f * Math.abs(smoothedDirF)) * crouchScale * moveW;
		out.body.addRotation(0.0f, torsoTwist, 0.0f);
		out.head.addRotation(0.0f, -torsoTwist * 0.85f, 0.0f);

		// Forward momentum & acceleration lean + lateral strafe bank.
		float accelForward = (smoothedForward - prevSmoothedForward) / Math.max(dt, 0.02f);
		float forwardLean = (smoothedForward / WALK_SPEED_REF) * 0.07f
				+ mask.sprintMask * 0.075f * moveW
				+ AnimMath.clamp(accelForward * 0.015f, -0.06f, 0.08f);
		forwardLean *= (1.0f - mask.crouchMask * 0.7f) * moveW;
		float strafeBank = AnimMath.clamp(smoothedStrafe / WALK_SPEED_REF, -1.2f, 1.2f) * 0.065f * moveW;

		out.rootPitch += forwardLean;
		out.rootRoll += strafeBank;
		out.body.addRotation(forwardLean * 0.35f, 0.0f, 0.0f);
		out.head.addRotation(-forwardLean * 0.55f, 0.0f, -strafeBank * 0.65f);

		// Natural arm counter-swing (arms swing opposite legs, muted on occupied/blocking arms).
		float armSwingAmp = (0.42f + 0.36f * speedNorm) * crouchScale * moveW;
		float rightArmSwingX = smoothedDirF * rightSin * armSwingAmp;
		float leftArmSwingX = smoothedDirF * leftSin * armSwingAmp;
		float armOutFlare = (0.05f + 0.07f * speedNorm) * moveW;

		if (mask.rightArmFreeMask > 0.01f) {
			float w = moveW * mask.rightArmFreeMask;
			out.rightArm.addRotation(rightArmSwingX, -torsoTwist * 0.4f, armOutFlare + smoothedDirS * leftSin * 0.12f * moveW);
			out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, w);
		}
		if (mask.leftArmFreeMask > 0.01f) {
			float w = moveW * mask.leftArmFreeMask;
			out.leftArm.addRotation(leftArmSwingX, -torsoTwist * 0.4f, -armOutFlare + smoothedDirS * rightSin * 0.12f * moveW);
			out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, w);
		}
	}

	public float getSmoothedSpeed() {
		return (float) Math.hypot(smoothedForward, smoothedStrafe);
	}
}
