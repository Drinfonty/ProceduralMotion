package com.drinfonty.proceduralmotion.animation;

import com.drinfonty.proceduralmotion.config.AnimationPreset;

/**
 * Procedural turning animator with world-locked feet:
 * <ul>
 *   <li>When stationary: both feet stay planted at their locked world orientation and XZ ground
 *       positions (preventing foot sliding) while the head and upper torso lead into the turn.</li>
 *   <li>Once body yaw twists past a biomechanical limit ({@value #TURN_STEP_LIMIT_DEG} deg) from
 *       a planted foot, that foot lifts and takes a crisp reposition step to align with the body,
 *       while the other foot remains locked as the pivot; the trailing foot then squares up so
 *       only one foot is off the ground at a time.</li>
 *   <li>When moving: computes centripetal turn rate to bank the body naturally into curves.</li>
 * </ul>
 */
public final class TurningAnimator {
	private static final float LEG_LENGTH_PX = 12.0f;
	private static final float HIP_HALF_WIDTH_PX = 1.9f;
	/** Maximum yaw twist (degrees) a planted foot absorbs before lifting to reposition. */
	public static final float TURN_STEP_LIMIT_DEG = 42.0f;
	/** Maximum yaw spread (degrees) between the two feet before the trailing foot squares up. */
	private static final float FOOT_SPREAD_LIMIT_DEG = 26.0f;
	/** Hard biomechanical clamp (degrees) on rendered planted-foot twist during ultra-fast snaps. */
	private static final float MAX_RENDER_TWIST_DEG = 60.0f;

	private float prevBodyYaw;
	private boolean initialized;
	private float smoothedAngularVel; // deg/tick
	private float smoothedTorsoLead;
	private float pivotWeight;

	// World-locked foot orientations (degrees, same convention as input.bodyYaw).
	private float rightFootYaw;
	private float leftFootYaw;

	// Active reposition step state (at most one foot steps at a time).
	private int steppingFoot; // 0 = none, 1 = right, -1 = left
	private float stepProgress; // [0, 1]
	private float stepDuration = 0.22f;
	private float stepStartYaw;
	private float stepTargetYaw;
	private AnimationPreset preset = AnimationPreset.DEFAULT;

	public void setPreset(AnimationPreset preset) {
		this.preset = (preset != null) ? preset : AnimationPreset.DEFAULT;
	}

	public void reset(float bodyYaw) {
		prevBodyYaw = bodyYaw;
		initialized = true;
		smoothedAngularVel = 0.0f;
		smoothedTorsoLead = 0.0f;
		pivotWeight = 0.0f;
		rightFootYaw = bodyYaw;
		leftFootYaw = bodyYaw;
		steppingFoot = 0;
		stepProgress = 0.0f;
		stepDuration = 0.22f;
		stepStartYaw = bodyYaw;
		stepTargetYaw = bodyYaw;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float horizSpeed,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		if (!initialized) {
			reset(input.bodyYaw);
		}

		float rawDelta = AnimMath.wrapDegrees(input.bodyYaw - prevBodyYaw);
		prevBodyYaw = input.bodyYaw;
		if (Math.abs(rawDelta) > 120.0f) {
			// Teleport/respawn yaw snap: resync feet cleanly.
			rightFootYaw = input.bodyYaw;
			leftFootYaw = input.bodyYaw;
			steppingFoot = 0;
			stepProgress = 0.0f;
			rawDelta = 0.0f;
		}
		float bodyYawDelta = AnimMath.clamp(rawDelta, -45.0f, 45.0f);
		smoothedAngularVel = AnimMath.expApproach(smoothedAngularVel, bodyYawDelta, 14.0f, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			syncFeetToBody(input.bodyYaw, dt, 18.0f);
			pivotWeight = AnimMath.expApproach(pivotWeight, 0.0f, 16.0f, dt);
			return;
		}

		float groundWeight = mask.overallMask * mask.groundMask;
		float headBodyDiff = AnimMath.wrapDegrees(input.headYaw - input.bodyYaw);
		float stationaryWeight = (1.0f - AnimMath.smoothstep(0.025f, 0.09f, horizSpeed)) * groundWeight;

		// 1. Stationary foot-locked turning & threshold-triggered reposition steps.
		if (stationaryWeight > 0.02f) {
			updateStationaryFootLock(input, mask, stationaryWeight, headBodyDiff, dt, out);
		} else {
			syncFeetToBody(input.bodyYaw, dt, 18.0f);
			smoothedTorsoLead = AnimMath.expApproach(smoothedTorsoLead, 0.0f, 12.0f, dt);
			pivotWeight = AnimMath.expApproach(pivotWeight, 0.0f, 14.0f, dt);
		}

		// 2. Moving curve bank (runner/motorcycle lean into turns).
		float absAngular = Math.abs(smoothedAngularVel);
		float movingWeight = AnimMath.smoothstep(0.06f, 0.18f, horizSpeed) * groundWeight;
		if (movingWeight > 0.01f && absAngular > 0.4f) {
			// Turning right (+angularVel) banks right (+rootRoll).
			float bank = AnimMath.clamp(smoothedAngularVel * horizSpeed * 0.065f * preset.leanScale, -0.26f, 0.26f) * movingWeight;
			out.rootRoll += bank;
			out.head.addRotation(0.0f, 0.0f, -bank * 0.7f);
		}
	}

	private void updateStationaryFootLock(
			PlayerMotionInput input,
			ActivityMask mask,
			float stationaryWeight,
			float headBodyDiff,
			float dt,
			ProceduralPose out
	) {
		float absAngular = Math.abs(smoothedAngularVel);

		// Advance active reposition step if one foot is currently in the air.
		float rightLift = 0.0f;
		float leftLift = 0.0f;
		if (steppingFoot != 0) {
			// Track ongoing turn smoothly so fast spins stay responsive without lagging behind.
			float leadOffset = AnimMath.clamp(smoothedAngularVel * 1.15f, -14.0f, 14.0f);
			stepTargetYaw = input.bodyYaw + leadOffset;
			stepProgress += dt / Math.max(stepDuration, 0.10f);

			float t = AnimMath.clamp(stepProgress, 0.0f, 1.0f);
			float eased = t * t * (3.0f - 2.0f * t);
			float interpYaw = stepStartYaw + AnimMath.wrapDegrees(stepTargetYaw - stepStartYaw) * eased;
			float liftArc = AnimMath.sin(t * AnimMath.PI);

			if (steppingFoot > 0) {
				rightFootYaw = interpYaw;
				rightLift = liftArc;
			} else {
				leftFootYaw = interpYaw;
				leftLift = liftArc;
			}

			if (stepProgress >= 1.0f) {
				if (steppingFoot > 0) {
					rightFootYaw = stepTargetYaw;
				} else {
					leftFootYaw = stepTargetYaw;
				}
				steppingFoot = 0;
				stepProgress = 0.0f;
			}
		}

		// Check if a planted foot has exceeded the yaw twist limit (or trails too far behind the other foot).
		if (steppingFoot == 0) {
			float rightErr = AnimMath.wrapDegrees(rightFootYaw - input.bodyYaw);
			float leftErr = AnimMath.wrapDegrees(leftFootYaw - input.bodyYaw);
			float absRight = Math.abs(rightErr);
			float absLeft = Math.abs(leftErr);
			float footSpread = Math.abs(AnimMath.wrapDegrees(rightFootYaw - leftFootYaw));

			boolean rightOver = absRight > TURN_STEP_LIMIT_DEG;
			boolean leftOver = absLeft > TURN_STEP_LIMIT_DEG;
			boolean needSquareUp = footSpread > FOOT_SPREAD_LIMIT_DEG
					&& (absRight > 12.0f || absLeft > 12.0f);

			if (rightOver || leftOver || needSquareUp) {
				int chosen;
				if (Math.abs(absRight - absLeft) > 3.0f) {
					// Reposition whichever foot is twisted further out of alignment.
					chosen = (absRight > absLeft) ? 1 : -1;
				} else {
					// Tie-break: step with the turning-side foot first (right foot for right turn).
					float avgErr = 0.5f * (rightErr + leftErr);
					chosen = (avgErr <= 0.0f) ? 1 : -1;
				}

				steppingFoot = chosen;
				stepProgress = 0.0f;
				// Brisker step cadence during rapid turns, relaxed natural step during slow turns.
				stepDuration = AnimMath.lerp(0.22f, 0.135f, AnimMath.clamp(absAngular / 14.0f, 0.0f, 1.0f));
				stepStartYaw = (chosen > 0) ? rightFootYaw : leftFootYaw;
				float leadOffset = AnimMath.clamp(smoothedAngularVel * 1.15f, -14.0f, 14.0f);
				stepTargetYaw = input.bodyYaw + leadOffset;
			}
		}

		// Update smoothed stepping weight (1 while stepping, decays cleanly when planted/settled).
		float targetPivot = (steppingFoot != 0 ? 1.0f : 0.0f) * stationaryWeight;
		pivotWeight = AnimMath.expApproach(pivotWeight, targetPivot, targetPivot > pivotWeight ? 22.0f : 9.0f, dt);

		// Compute each foot's yaw offset relative to current bodyYaw, clamped to safe biomechanical limits.
		float rightErrDeg = AnimMath.clamp(
				AnimMath.wrapDegrees(rightFootYaw - input.bodyYaw),
				-MAX_RENDER_TWIST_DEG,
				MAX_RENDER_TWIST_DEG
		);
		float leftErrDeg = AnimMath.clamp(
				AnimMath.wrapDegrees(leftFootYaw - input.bodyYaw),
				-MAX_RENDER_TWIST_DEG,
				MAX_RENDER_TWIST_DEG
		);
		float rightAlpha = rightErrDeg * AnimMath.DEG_TO_RAD * stationaryWeight;
		float leftAlpha = leftErrDeg * AnimMath.DEG_TO_RAD * stationaryWeight;

		float maxTwistAbs = Math.max(Math.abs(rightAlpha), Math.abs(leftAlpha));
		float lockActive = (steppingFoot != 0 || maxTwistAbs > 0.005f || pivotWeight > 0.01f) ? stationaryWeight : 0.0f;

		if (lockActive > 0.01f) {
			float liftPixels = 2.15f * stationaryWeight * preset.legLiftScale;
			applyWorldLockedLeg(-HIP_HALF_WIDTH_PX, rightAlpha, rightLift * liftPixels, out.rightLeg);
			applyWorldLockedLeg(+HIP_HALF_WIDTH_PX, leftAlpha, leftLift * liftPixels, out.leftLeg);
			out.legOverrideWeight = Math.max(out.legOverrideWeight, lockActive);

			// Subtle weight shift onto the planted pivot foot while the other foot is lifted.
			float weightShift = (leftLift - rightLift) * 0.055f * stationaryWeight * preset.poseExaggerationScale;
			out.body.addRotation(0.0f, 0.0f, weightShift);
			out.rootRoll += weightShift * 0.45f;

			// Centrifugal arm counterbalance during brisk turns.
			if (pivotWeight > 0.01f) {
				float armFlare = AnimMath.clamp(absAngular / 18.0f, 0.0f, 1.0f) * 0.14f * pivotWeight * preset.poseExaggerationScale;
				out.rightArmAdditive.addRotation(0.0f, 0.0f, armFlare * mask.rightArmFreeMask);
				out.leftArmAdditive.addRotation(0.0f, 0.0f, -armFlare * mask.leftArmFreeMask);
			}
		}

		// Head-led upper torso anticipation + subtle waist twist connecting torso to planted feet.
		float avgFootAlpha = 0.5f * (rightAlpha + leftAlpha);
		float targetTorsoLead = (AnimMath.clamp(headBodyDiff * AnimMath.DEG_TO_RAD, -0.55f, 0.55f) * 0.28f
				+ avgFootAlpha * 0.22f) * stationaryWeight;
		smoothedTorsoLead = AnimMath.expApproach(smoothedTorsoLead, targetTorsoLead, 12.0f, dt);
		if (Math.abs(smoothedTorsoLead) > 0.002f) {
			out.body.addRotation(0.0f, smoothedTorsoLead, 0.0f);
		}
	}

	/**
	 * Keeps the hip anchored to the pelvis while solving exact {@code (xRot, yRot, zRot)} so the
	 * bottom of the 12 px leg stays locked at the foot's world XZ coordinate and orientation
	 * ({@code alpha = footYaw - bodyYaw}), preventing any foot sliding while turning.
	 */
	private static void applyWorldLockedLeg(float hipX, float alpha, float liftPx, PartTransform legOut) {
		float cosA = AnimMath.cos(alpha);
		float sinA = AnimMath.sin(alpha);
		float safeCos = Math.max(0.45f, cosA);

		// Target foot displacement in body-local space to keep world XZ fixed at (hipX, 0) in foot frame:
		// dx = hipX * (cosA - 1), dz = -hipX * sinA.
		// In ModelPart rotation order (ZP * YP * XP), the bottom of the leg (0, L, 0) lands at:
		//   z_foot = L * sin(xRot) * cosA        => sin(xRot) = -hipX * sinA / (L * cosA)
		//   x_foot = L * sin(xRot) * sinA - L * sin(zRot) => sin(zRot) = -hipX * (1 - cosA) / (L * cosA)
		float sinX = AnimMath.clamp((-hipX * sinA) / (LEG_LENGTH_PX * safeCos), -0.45f, 0.45f);
		float sinZ = AnimMath.clamp((-hipX * (1.0f - cosA)) / (LEG_LENGTH_PX * safeCos), -0.35f, 0.35f);
		float xRot = (float) Math.asin(sinX);
		float zRot = (float) Math.asin(sinZ);

		// Small vertical compensation when tilted so the boot stays flush with the ground, plus step lift.
		float tiltDropComp = LEG_LENGTH_PX * (1.0f - (float) Math.sqrt(Math.max(0.5f, 1.0f - sinX * sinX - sinZ * sinZ)));
		float yOffset = -liftPx + tiltDropComp;

		legOut.add(0.0f, yOffset, 0.0f, xRot, alpha, zRot);
	}

	private void syncFeetToBody(float bodyYaw, float dt, float rate) {
		steppingFoot = 0;
		stepProgress = 0.0f;
		float rightDiff = AnimMath.wrapDegrees(bodyYaw - rightFootYaw);
		float leftDiff = AnimMath.wrapDegrees(bodyYaw - leftFootYaw);
		float alpha = 1.0f - (float) Math.exp(-rate * dt);
		rightFootYaw += rightDiff * alpha;
		leftFootYaw += leftDiff * alpha;
	}

	public float getPivotWeight() {
		return pivotWeight;
	}

	public float getRightFootYaw() {
		return rightFootYaw;
	}

	public float getLeftFootYaw() {
		return leftFootYaw;
	}

	public int getSteppingFoot() {
		return steppingFoot;
	}
}
