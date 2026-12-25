package com.drinfonty.proceduralmotion.animation;

import com.drinfonty.proceduralmotion.config.AnimationPreset;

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
	private float prevGaitSin;
	private boolean footStrikeThisTick;
	private int stepIndex;
	private float idleTime;
	private float smoothedForward;
	private float smoothedStrafe;
	private float prevSmoothedForward;
	private float smoothedMoveWeight;
	private float smoothedDirF = 1.0f;
	private float smoothedDirS = 0.0f;

	// Per-step organic micro-variation (smoothly blended so consecutive steps feel unique without popping).
	private float strideVar = 1.0f;
	private float targetStrideVar = 1.0f;
	private float liftVar = 1.0f;
	private float targetLiftVar = 1.0f;
	private float footYawVar = 0.0f;
	private float targetFootYawVar = 0.0f;
	private float twistVar = 1.0f;
	private float targetTwistVar = 1.0f;
	private float armVar = 1.0f;
	private float targetArmVar = 1.0f;
	private float bounceVar = 1.0f;
	private float targetBounceVar = 1.0f;
	private AnimationPreset preset = AnimationPreset.DEFAULT;

	public void setPreset(AnimationPreset preset) {
		this.preset = (preset != null) ? preset : AnimationPreset.DEFAULT;
	}

	public void reset() {
		gaitPhase = 0.0f;
		prevGaitSin = 0.0f;
		footStrikeThisTick = false;
		stepIndex = 0;
		idleTime = 0.0f;
		smoothedForward = 0.0f;
		smoothedStrafe = 0.0f;
		prevSmoothedForward = 0.0f;
		smoothedMoveWeight = 0.0f;
		smoothedDirF = 1.0f;
		smoothedDirS = 0.0f;
		strideVar = 1.0f;
		targetStrideVar = 1.0f;
		liftVar = 1.0f;
		targetLiftVar = 1.0f;
		footYawVar = 0.0f;
		targetFootYawVar = 0.0f;
		twistVar = 1.0f;
		targetTwistVar = 1.0f;
		armVar = 1.0f;
		targetArmVar = 1.0f;
		bounceVar = 1.0f;
		targetBounceVar = 1.0f;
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
		tickAndApply(input, mask, dx, dz, dt, locomotionEnabled, idleBreathingEnabled, false, out);
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dx,
			float dz,
			float dt,
			boolean locomotionEnabled,
			boolean idleBreathingEnabled,
			boolean physicsBounceActive,
			ProceduralPose out
	) {
		idleTime += dt;
		footStrikeThisTick = false;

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

		// Natural stride cadence: relaxed long steps when walking, brisk athletic cadence when running.
		if (horizSpeed > 0.008f && groundWeight > 0.05f) {
			float strideRate = (input.crouching ? 2.55f : (input.sprinting ? 2.28f : 2.05f)) * preset.strideRateScale;
			gaitPhase = (gaitPhase + horizSpeed * strideRate) % AnimMath.TWO_PI;
			float currSin = AnimMath.sin(gaitPhase);
			// Detect heel-strike each time gait phase crosses 0 or PI (twice per full stride cycle).
			if (horizSpeed > 0.035f && ((prevGaitSin <= 0.0f && currSin > 0.0f) || (prevGaitSin >= 0.0f && currSin < 0.0f))) {
				footStrikeThisTick = true;
				stepIndex++;
				refreshStepVariation(stepIndex);
			}
			prevGaitSin = currSin;
		} else {
			// Gently settle phase toward neutral stance (0 or PI) when stopping.
			float nearestNeutral = (Math.abs(AnimMath.wrapRadians(gaitPhase)) < AnimMath.PI * 0.5f)
					? 0.0f
					: AnimMath.PI;
			float diff = AnimMath.wrapRadians(nearestNeutral - gaitPhase);
			gaitPhase = AnimMath.wrapRadians(gaitPhase + diff * Math.min(1.0f, 7.5f * dt));
			prevGaitSin = AnimMath.sin(gaitPhase);
		}

		// Smoothly interpolate step-to-step micro-variations so transitions never pop.
		strideVar = AnimMath.expApproach(strideVar, targetStrideVar, 7.5f, dt);
		liftVar = AnimMath.expApproach(liftVar, targetLiftVar, 7.5f, dt);
		footYawVar = AnimMath.expApproach(footYawVar, targetFootYawVar, 7.5f, dt);
		twistVar = AnimMath.expApproach(twistVar, targetTwistVar, 7.5f, dt);
		armVar = AnimMath.expApproach(armVar, targetArmVar, 7.5f, dt);
		bounceVar = AnimMath.expApproach(bounceVar, targetBounceVar, 8.5f, dt);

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

		// Normalized speed factor for longer, athletic stride amplitudes + per-step micro-variation.
		float speedNorm = AnimMath.clamp(horizSpeed / SPRINT_SPEED_REF, 0.0f, 1.25f);
		float crouchScale = AnimMath.lerp(1.0f, 0.66f, mask.crouchMask);
		float organicDrift = AnimMath.sin(idleTime * 1.13f) * 0.045f + AnimMath.sin(idleTime * 0.67f) * 0.03f;
		float strideAmp = (0.58f + 0.42f * speedNorm - 0.08f * mask.sprintMask) * crouchScale * moveW * strideVar * preset.strideAmpScale;

		// Opposing leg phases for fluid stride reach & push-off.
		float rightSin = AnimMath.sin(gaitPhase);
		float leftSin = -rightSin;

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
		float rightYRot = footYaw + (0.045f + footYawVar) * moveW;
		float leftYRot = footYaw - (0.045f - footYawVar * 0.7f) * moveW;

		// Pronounced swing-phase leg lift shifted slightly into the forward knee-drive so walking
		// and running clearly pick each foot up off the ground instead of skimming it.
		float swingCos = AnimMath.cos(gaitPhase - 0.22f);
		float rightSwingPhase = Math.max(0.0f, swingCos);
		float leftSwingPhase = Math.max(0.0f, -swingCos);
		float liftAmp = (2.95f + 1.95f * speedNorm + 0.85f * mask.sprintMask) * crouchScale * moveW * liftVar * preset.legLiftScale;
		float rightLift = -(float) Math.pow(rightSwingPhase, 0.65) * liftAmp;
		float leftLift = -(float) Math.pow(leftSwingPhase, 0.65) * liftAmp;
		float reachZScale = (0.55f + 0.45f * speedNorm - 0.12f * mask.sprintMask) * crouchScale * moveW * strideVar;
		float rightReachZ = -smoothedDirF * rightSin * reachZScale;
		float leftReachZ = -smoothedDirF * leftSin * reachZScale;

		out.rightLeg.add(0.0f, rightLift, rightReachZ, rightXRot, rightYRot, rightZRot);
		out.leftLeg.add(0.0f, leftLift, leftReachZ, leftXRot, leftYRot, leftZRot);
		out.legOverrideWeight = Math.max(out.legOverrideWeight, moveW);

		// Kinematic step bob only when physics-based bounce is disabled (avoids double-bobbing).
		if (!physicsBounceActive) {
			float bob = -(Math.abs(rightSin) - 0.5f) * (0.55f + 0.45f * speedNorm) * crouchScale * moveW * bounceVar;
			out.body.addPosition(0.0f, bob, 0.0f);
			out.head.addPosition(0.0f, bob * 0.88f, 0.0f);
			out.rightArmAdditive.addPosition(0.0f, bob * 0.85f, 0.0f);
			out.leftArmAdditive.addPosition(0.0f, bob * 0.85f, 0.0f);
		}

		// Biomechanical torso counter-twist + subtle hip weight-shift roll.
		// Note: head is a sibling of body in HumanoidModel, so head stays naturally gaze-locked without counter-yaw.
		float torsoTwist = -rightSin * (0.11f + 0.10f * speedNorm) * (0.55f + 0.45f * Math.abs(smoothedDirF)) * crouchScale * moveW * twistVar * preset.poseExaggerationScale;
		float hipSwayRoll = (rightSin * (0.025f + 0.02f * speedNorm) + organicDrift * 0.25f) * crouchScale * moveW * preset.poseExaggerationScale;
		out.body.addRotation(0.0f, torsoTwist, hipSwayRoll);

		// Natural forward lean (gentle while walking, athletic while sprinting) + lateral strafe bank.
		float accelForward = (smoothedForward - prevSmoothedForward) / Math.max(dt, 0.02f);
		float forwardLean = (smoothedForward / WALK_SPEED_REF) * 0.065f
				+ mask.sprintMask * 0.115f * moveW
				+ AnimMath.clamp(accelForward * 0.012f, -0.04f, 0.06f)
				+ organicDrift * 0.18f * moveW;
		forwardLean *= (1.0f - mask.crouchMask * 0.75f) * moveW * preset.leanScale;
		float strafeBank = AnimMath.clamp(smoothedStrafe / WALK_SPEED_REF, -1.2f, 1.2f) * 0.065f * moveW * preset.leanScale;

		out.rootPitch += forwardLean;
		out.rootRoll += strafeBank;
		out.body.addRotation(forwardLean * 0.30f, 0.0f, 0.0f);
		// Counter-stabilize head only for PoseStack rootPitch/rootRoll (which DO affect head).
		out.head.addRotation(-forwardLean * 0.75f, 0.0f, -strafeBank * 0.75f);

		// Athletic arm counter-swing (arms swing opposite legs, with natural inward drive when sprinting).
		float armSwingAmp = (0.50f + 0.45f * speedNorm + 0.10f * mask.sprintMask) * crouchScale * moveW * armVar * preset.armSwingScale;
		float rightArmSwingX = smoothedDirF * rightSin * armSwingAmp - mask.sprintMask * 0.14f * moveW;
		float leftArmSwingX = smoothedDirF * leftSin * armSwingAmp - mask.sprintMask * 0.14f * moveW;
		float armOutFlare = (0.055f + 0.075f * speedNorm + organicDrift * 0.16f) * moveW;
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

	private void refreshStepVariation(int step) {
		float v = preset.stepVariationScale;
		targetStrideVar = 1.0f + signedHash(step, 1) * 0.10f * v;
		targetLiftVar = 1.0f + signedHash(step, 2) * 0.17f * v;
		targetFootYawVar = signedHash(step, 3) * 0.075f * v;
		targetTwistVar = 1.0f + signedHash(step, 4) * 0.14f * v;
		targetArmVar = 1.0f + signedHash(step, 5) * 0.14f * v;
		targetBounceVar = 1.0f + signedHash(step, 6) * 0.16f * v;
	}

	/**
	 * Deterministic hash returning a well-distributed value in [-1, +1] for (step, channel)
	 * so consecutive steps always feel organically distinct without random flicker.
	 */
	private static float signedHash(int step, int channel) {
		int h = step * 0x9E3779B9 ^ (channel * 0x85EBCA6B);
		h = (h ^ (h >>> 16)) * 0x7FEB352D;
		h = (h ^ (h >>> 15)) * 0x846CA68B;
		h = h ^ (h >>> 16);
		return ((h & 0xFFFF) / 32767.5f) - 1.0f;
	}

	public boolean didFootStrike() {
		return footStrikeThisTick;
	}

	public float getStepBounceScale() {
		return bounceVar;
	}

	public float getStrideVariation() {
		return strideVar;
	}

	public float getLiftVariation() {
		return liftVar;
	}

	public float getSmoothedSpeed() {
		return (float) Math.hypot(smoothedForward, smoothedStrafe);
	}

	public float getSmoothedForward() {
		return smoothedForward;
	}
}
