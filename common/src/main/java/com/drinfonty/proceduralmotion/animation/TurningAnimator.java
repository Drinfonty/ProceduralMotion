package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural turning animator:
 * <ul>
 *   <li>When stationary: head turns lead the upper torso (anticipation), and body yaw rotation
 *       triggers alternating pivot/shuffle steps with foot lift, turn-out, weight shift, and
 *       centrifugal arm counterbalance.</li>
 *   <li>When moving: computes centripetal turn rate to bank the body naturally into curves.</li>
 * </ul>
 */
public final class TurningAnimator {
	private float prevBodyYaw;
	private boolean initialized;
	private float smoothedAngularVel; // deg/tick
	private float pivotPhase;
	private float pivotWeight;
	private float smoothedTorsoLead;

	public void reset(float bodyYaw) {
		prevBodyYaw = bodyYaw;
		initialized = true;
		smoothedAngularVel = 0.0f;
		pivotPhase = 0.0f;
		pivotWeight = 0.0f;
		smoothedTorsoLead = 0.0f;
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

		float bodyYawDelta = AnimMath.wrapDegrees(input.bodyYaw - prevBodyYaw);
		prevBodyYaw = input.bodyYaw;
		// Clamp huge single-tick yaw snaps (e.g., teleport/respawn) so legs don't spin wildly.
		bodyYawDelta = AnimMath.clamp(bodyYawDelta, -45.0f, 45.0f);

		smoothedAngularVel = AnimMath.expApproach(smoothedAngularVel, bodyYawDelta, 14.0f, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			pivotWeight = AnimMath.expApproach(pivotWeight, 0.0f, 16.0f, dt);
			return;
		}

		float groundWeight = mask.overallMask * mask.groundMask;
		float headBodyDiff = AnimMath.wrapDegrees(input.headYaw - input.bodyYaw);

		// 1. Stationary turning: head-led torso anticipation + alternating pivot steps.
		float stationaryWeight = (1.0f - AnimMath.smoothstep(0.025f, 0.09f, horizSpeed)) * groundWeight;
		float targetTorsoLead = AnimMath.clamp(headBodyDiff * AnimMath.DEG_TO_RAD, -0.55f, 0.55f) * 0.28f * stationaryWeight;
		smoothedTorsoLead = AnimMath.expApproach(smoothedTorsoLead, targetTorsoLead, 12.0f, dt);

		if (Math.abs(smoothedTorsoLead) > 0.002f) {
			out.body.addRotation(0.0f, smoothedTorsoLead, 0.0f);
			out.head.addRotation(0.0f, -smoothedTorsoLead * 0.85f, 0.0f);
		}

		float absAngular = Math.abs(smoothedAngularVel);
		float targetPivotWeight = AnimMath.smoothstep(1.2f, 6.5f, absAngular) * stationaryWeight;
		pivotWeight = AnimMath.expApproach(pivotWeight, targetPivotWeight, targetPivotWeight > pivotWeight ? 18.0f : 10.0f, dt);

		if (absAngular > 0.6f && stationaryWeight > 0.05f) {
			// Advance pivot step phase proportional to angular rotation turned.
			pivotPhase = (pivotPhase + Math.abs(bodyYawDelta) * 0.085f) % AnimMath.TWO_PI;
		} else {
			float diff = AnimMath.wrapRadians(-pivotPhase);
			pivotPhase = AnimMath.wrapRadians(pivotPhase + diff * Math.min(1.0f, 10.0f * dt));
		}

		if (pivotWeight > 0.01f) {
			float turnSign = smoothedAngularVel >= 0.0f ? 1.0f : -1.0f; // +1 = turning right, -1 = turning left
			float rightStep = Math.max(0.0f, AnimMath.sin(pivotPhase));
			float leftStep = Math.max(0.0f, -AnimMath.sin(pivotPhase));

			float stepAmp = 0.34f * pivotWeight;
			float liftAmp = 1.15f * pivotWeight;
			float yawTurnAmp = 0.28f * turnSign * pivotWeight;

			// Stepping foot lifts, shifts slightly, and turns in the rotation direction.
			out.rightLeg.add(
					0.0f,
					-rightStep * liftAmp,
					0.0f,
					-rightStep * stepAmp * 0.55f * turnSign,
					rightStep * yawTurnAmp,
					rightStep * 0.14f * pivotWeight
			);
			out.leftLeg.add(
					0.0f,
					-leftStep * liftAmp,
					0.0f,
					leftStep * stepAmp * 0.55f * turnSign,
					leftStep * yawTurnAmp,
					-leftStep * 0.14f * pivotWeight
			);
			out.legOverrideWeight = Math.max(out.legOverrideWeight, pivotWeight);

			// Subtle weight shift onto the planted pivot foot + torso turn inertia.
			float weightShift = (leftStep - rightStep) * 0.055f * pivotWeight;
			out.body.addRotation(0.0f, -turnSign * 0.09f * pivotWeight, weightShift);
			out.rootRoll += weightShift * 0.5f;

			// Centrifugal arm counterbalance during rapid turns.
			float armFlare = AnimMath.clamp(absAngular / 18.0f, 0.0f, 1.0f) * 0.16f * pivotWeight;
			out.rightArmAdditive.addRotation(0.0f, 0.0f, armFlare * mask.rightArmFreeMask);
			out.leftArmAdditive.addRotation(0.0f, 0.0f, -armFlare * mask.leftArmFreeMask);
		}

		// 2. Moving curve bank (runner/motorcycle lean into turns).
		float movingWeight = AnimMath.smoothstep(0.06f, 0.18f, horizSpeed) * groundWeight;
		if (movingWeight > 0.01f && absAngular > 0.4f) {
			// Turning right (+angularVel) banks right (+rootRoll).
			float bank = AnimMath.clamp(smoothedAngularVel * horizSpeed * 0.065f, -0.22f, 0.22f) * movingWeight;
			out.rootRoll += bank;
			out.head.addRotation(0.0f, 0.0f, -bank * 0.7f);
		}
	}

	public float getPivotWeight() {
		return pivotWeight;
	}
}
