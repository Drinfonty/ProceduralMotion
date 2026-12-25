package com.drinfonty.proceduralmotion.animation;

import com.drinfonty.proceduralmotion.config.AnimationPreset;

/**
 * Physics-based vertical bounce animator using coupled 2nd-order spring-dampers:
 * <ul>
 *   <li><b>Primary suspension spring</b>: receives downward impulses on every walking/running
 *       foot-strike and on jump/fall landings, producing organic compression followed by a
 *       buoyant upward rebound.</li>
 *   <li><b>Secondary inertial spring</b>: tracks primary bounce velocity with slight lag so the
 *       head and arms exhibit subtle secondary follow-through.</li>
 *   <li>Compensates leg vertical offset during downward compression so boots stay grounded rather
 *       than clipping into the floor.</li>
 * </ul>
 */
public final class BounceAnimator {
	// Lively under-damped vertical body suspension (zeta ~ 0.56 gives natural squash + buoyant rebound).
	private final SpringDamper bodySpring = SpringDamper.fromFrequency(3.05f, 0.56f);
	// Secondary follow-through spring for head & shoulders.
	private final SpringDamper secondarySpring = SpringDamper.fromFrequency(4.2f, 0.64f);
	private AnimationPreset preset = AnimationPreset.DEFAULT;

	public void setPreset(AnimationPreset newPreset) {
		AnimationPreset resolved = (newPreset != null) ? newPreset : AnimationPreset.DEFAULT;
		if (resolved != this.preset) {
			this.preset = resolved;
			bodySpring.reconfigure(resolved.bounceFreqHz, resolved.bounceDampingRatio);
			secondarySpring.reconfigure(resolved.bounceFreqHz * 1.38f, Math.min(0.95f, resolved.bounceDampingRatio * 1.14f));
		}
	}

	public void reset() {
		bodySpring.reset(0.0f);
		secondarySpring.reset(0.0f);
	}

	/**
	 * Injects an external downward bounce impulse (e.g., fall damage coinciding with landing).
	 * Positive {@code strength} compresses downward first, then rebounds upward.
	 */
	public void injectImpact(float strength) {
		bodySpring.impulseForPeak(AnimMath.clamp(strength, 0.0f, 1.35f));
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			LocomotionAnimator locomotion,
			AirborneAnimator airborne,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		float groundWeight = mask.overallMask * mask.groundMask;

		if (enabled && mask.overallMask > 0.01f) {
			// 1. Foot-strike bounce impulse during walking & running.
			if (locomotion != null && locomotion.didFootStrike() && groundWeight > 0.25f) {
				float speedNorm = AnimMath.clamp(locomotion.getSmoothedSpeed() / 0.285f, 0.0f, 1.3f);
				float crouchScale = AnimMath.lerp(1.0f, 0.45f, mask.crouchMask);
				// Walking gives a gentle buoyant bounce; sprinting gives a punchier athletic spring.
				float stepImpulse = (0.14f + 0.22f * speedNorm + 0.14f * mask.sprintMask)
						* crouchScale * groundWeight * locomotion.getStepBounceScale() * preset.bounceStrengthScale;
				bodySpring.impulseForPeak(stepImpulse);
			}

			// 2. Landing impact impulse from jump or fall touchdown.
			if (airborne != null && airborne.wasJustLanded()) {
				float impact = airborne.getLastImpactStrength();
				float landingImpulse = AnimMath.clamp(impact * 0.92f * preset.bounceStrengthScale, 0.14f, 1.40f);
				bodySpring.impulseForPeak(landingImpulse);
			}
		}

		// Positive spring value = downward compression; negative value = upward buoyant rebound.
		float bounce = bodySpring.step(0.0f, dt);
		float secondary = secondarySpring.step(bounce, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		float w = mask.overallMask;
		float clampedBounce = AnimMath.clamp(bounce, -0.75f, 1.25f) * w;
		float clampedSecondary = AnimMath.clamp(secondary, -0.75f, 1.25f) * w;

		if (Math.abs(clampedBounce) <= 0.004f && Math.abs(clampedSecondary) <= 0.004f) {
			return;
		}

		// Downward compression (clampedBounce > 0) dips body & compresses stance;
		// upward rebound (clampedBounce < 0) lifts the whole player cleanly into buoyant flight.
		float downCompress = Math.max(0.0f, clampedBounce);
		float upRebound = Math.max(0.0f, -clampedBounce);

		// Whole-body vertical offset in blocks:
		// Upward rebound lifts smoothly; downward compression dips subtly while upper body absorbs the rest.
		out.rootYOffset += upRebound * 0.11f - downCompress * 0.13f;

		// Upper-body squash & secondary inertial follow-through (in model pixels, +Y = down).
		float torsoBounceY = downCompress * 1.15f - upRebound * 0.35f;
		float headLagY = (clampedSecondary - clampedBounce) * 0.85f;
		out.body.addPosition(0.0f, torsoBounceY, 0.0f);
		out.head.addPosition(0.0f, torsoBounceY + headLagY, 0.0f);

		// Subtle forward torso absorption on compression, chest lift on upward rebound.
		out.body.addRotation(downCompress * 0.16f - upRebound * 0.04f, 0.0f, 0.0f);
		out.head.addRotation(-downCompress * 0.10f + (clampedSecondary - clampedBounce) * 0.12f, 0.0f, 0.0f);

		// Compensate legs upward slightly during heavy downward compression so boots don't sink into the floor.
		if (downCompress > 0.01f) {
			float legCompY = -downCompress * 0.95f;
			out.rightLeg.addPosition(0.0f, legCompY, 0.0f);
			out.leftLeg.addPosition(0.0f, legCompY, 0.0f);
		}

		// Secondary inertial lag on free arms (slight drop & outward flare on compression, lift on rebound).
		float armBounceY = torsoBounceY + headLagY * 0.9f;
		float armFlare = downCompress * 0.14f - upRebound * 0.05f;
		out.rightArmAdditive.addPosition(0.0f, armBounceY * mask.rightArmFreeMask, 0.0f);
		out.leftArmAdditive.addPosition(0.0f, armBounceY * mask.leftArmFreeMask, 0.0f);
		out.rightArmAdditive.addRotation(downCompress * 0.10f * mask.rightArmFreeMask, 0.0f, armFlare * mask.rightArmFreeMask);
		out.leftArmAdditive.addRotation(downCompress * 0.10f * mask.leftArmFreeMask, 0.0f, -armFlare * mask.leftArmFreeMask);
	}

	public float getBounceValue() {
		return bodySpring.getValue();
	}

	public float getSecondaryValue() {
		return secondarySpring.getValue();
	}
}
