package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural airborne &amp; landing animator:
 * <ul>
 *   <li>Jump launch: athletic split-leg tuck and balanced arm sweep while ascending.</li>
 *   <li>Freefall: air-time and fall-speed gated so stairs/slabs never trigger flailing, escalating
 *       smoothly into wind-fluttered arms and scissoring legs during high drops.</li>
 *   <li>Landing compression: 2nd-order spring-damper squash and rebound scaled by peak fall speed.</li>
 * </ul>
 */
public final class AirborneAnimator {
	private int airTicks;
	private float peakFallSpeed;
	private boolean wasAirborne;
	private boolean justLanded;
	private float lastImpactStrength;
	private float airAnimTime;
	private float airBlend;
	private float jumpLeadRight = 1.0f;
	private final SpringDamper landingSpring = SpringDamper.fromFrequency(3.4f, 0.72f);

	public void reset() {
		airTicks = 0;
		peakFallSpeed = 0.0f;
		wasAirborne = false;
		justLanded = false;
		lastImpactStrength = 0.0f;
		airAnimTime = 0.0f;
		airBlend = 0.0f;
		landingSpring.reset(0.0f);
	}

	/**
	 * Injects extra landing compression (e.g., when fall damage coincides with touchdown).
	 */
	public void amplifyLanding(float extraStrength) {
		landingSpring.impulseForPeak(AnimMath.clamp(extraStrength, 0.0f, 0.65f));
	}

	public boolean wasJustLanded() {
		return justLanded;
	}

	public float getLastImpactStrength() {
		return lastImpactStrength;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dy,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		justLanded = false;
		lastImpactStrength = 0.0f;

		boolean airborne = !input.onGround && !input.inWater && !input.isSpecialVanillaPose();

		if (airborne) {
			if (!wasAirborne) {
				// Alternate lead leg on consecutive jumps for organic parkour feel.
				jumpLeadRight = -jumpLeadRight;
				peakFallSpeed = 0.0f;
				airTicks = 0;
			}
			airTicks++;
			airAnimTime += dt;
			if (dy < 0.0f) {
				peakFallSpeed = Math.max(peakFallSpeed, -dy);
			}
		} else {
			if (wasAirborne && input.onGround && !input.inWater && !input.isSpecialVanillaPose()) {
				// Ignore tiny stair/slab step-downs (< 0.18 blocks/tick) to keep normal walking crisp.
				if (peakFallSpeed > 0.18f || airTicks >= 5) {
					float impact = AnimMath.clamp((peakFallSpeed - 0.14f) / 0.62f, 0.14f, 1.25f);
					landingSpring.impulseForPeak(impact * 0.85f);
					justLanded = true;
					lastImpactStrength = impact;
				}
			}
			airTicks = 0;
			peakFallSpeed = 0.0f;
		}
		wasAirborne = airborne;

		float targetAirBlend = airborne ? mask.overallMask : 0.0f;
		airBlend = AnimMath.expApproach(airBlend, targetAirBlend, airborne ? 12.0f : 18.0f, dt);

		float squash = landingSpring.step(0.0f, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		// 1. Airborne pose (jump ascent vs progressive freefall).
		if (airBlend > 0.01f) {
			float ascentWeight = AnimMath.smoothstep(0.03f, 0.24f, dy) * airBlend;
			// Gate freefall by both air time (>= 4 ticks) and downward speed so stairs don't flail.
			float fallSpeedFactor = AnimMath.smoothstep(0.16f, 0.65f, -dy);
			float airTimeFactor = AnimMath.smoothstep(3.0f, 10.0f, airTicks);
			float freefallWeight = Math.max(fallSpeedFactor * airTimeFactor, AnimMath.smoothstep(0.32f, 0.72f, -dy)) * airBlend;
			float mildAirWeight = airBlend * (1.0f - freefallWeight);

			// Jump launch / mild airborne silhouette (split-leg athletic tuck).
			if (mildAirWeight > 0.01f) {
				float lead = jumpLeadRight;
				float split = (0.34f + 0.18f * ascentWeight) * mildAirWeight;
				out.rightLeg.add(0.0f, (lead > 0 ? -0.9f : 0.1f) * mildAirWeight, 0.0f, -lead * split, 0.0f, 0.08f * mildAirWeight);
				out.leftLeg.add(0.0f, (lead < 0 ? -0.9f : 0.1f) * mildAirWeight, 0.0f, lead * split, 0.0f, -0.08f * mildAirWeight);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, mildAirWeight * 0.9f);

				// Balanced arm sweep during jump.
				if (mask.rightArmFreeMask > 0.01f) {
					float w = mildAirWeight * mask.rightArmFreeMask;
					out.rightArm.addRotation((0.28f * lead - 0.18f * ascentWeight) * w, 0.0f, (0.24f + 0.12f * ascentWeight) * w);
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, w * 0.85f);
				}
				if (mask.leftArmFreeMask > 0.01f) {
					float w = mildAirWeight * mask.leftArmFreeMask;
					out.leftArm.addRotation((-0.28f * lead - 0.18f * ascentWeight) * w, 0.0f, -(0.24f + 0.12f * ascentWeight) * w);
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, w * 0.85f);
				}
				out.body.addRotation(0.08f * ascentWeight, 0.0f, 0.0f);
			}

			// High-speed freefall: arms rise with wind flutter, legs scissor gently, torso arches slightly.
			if (freefallWeight > 0.01f) {
				float flutter = AnimMath.sin(airAnimTime * 15.0f);
				float scissor = AnimMath.sin(airAnimTime * 7.5f);

				out.rightLeg.add(0.0f, -0.55f * freefallWeight, 0.0f, (0.18f + scissor * 0.34f) * freefallWeight, 0.0f, 0.16f * freefallWeight);
				out.leftLeg.add(0.0f, -0.55f * freefallWeight, 0.0f, (0.18f - scissor * 0.34f) * freefallWeight, 0.0f, -0.16f * freefallWeight);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, freefallWeight);

				if (mask.rightArmFreeMask > 0.01f) {
					float w = freefallWeight * mask.rightArmFreeMask;
					out.rightArm.addRotation((-2.15f + flutter * 0.22f) * w, 0.0f, (0.58f + flutter * 0.16f) * w);
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, w);
				}
				if (mask.leftArmFreeMask > 0.01f) {
					float w = freefallWeight * mask.leftArmFreeMask;
					out.leftArm.addRotation((-2.15f - flutter * 0.22f) * w, 0.0f, -(0.58f - flutter * 0.16f) * w);
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, w);
				}

				out.body.addRotation(-0.14f * freefallWeight, 0.0f, 0.0f);
				out.rootPitch -= 0.09f * freefallWeight;
				out.head.addRotation(0.16f * freefallWeight, 0.0f, 0.0f);
			}
		}

		// 2. Landing compression spring (active on touchdown and brief rebound).
		float clampedSquash = AnimMath.clamp(squash, -0.25f, 1.25f) * mask.overallMask;
		if (Math.abs(clampedSquash) > 0.008f) {
			float downSquash = Math.max(0.0f, clampedSquash);
			out.rootYOffset -= downSquash * 0.16f;
			out.body.addRotation(downSquash * 0.28f, 0.0f, 0.0f);
			out.head.addRotation(-downSquash * 0.16f, 0.0f, 0.0f);
			out.rightLeg.addRotation(-downSquash * 0.24f, 0.0f, downSquash * 0.12f);
			out.leftLeg.addRotation(downSquash * 0.20f, 0.0f, -downSquash * 0.12f);
			out.rightArmAdditive.addRotation(downSquash * 0.22f * mask.rightArmFreeMask, 0.0f, downSquash * 0.26f * mask.rightArmFreeMask);
			out.leftArmAdditive.addRotation(downSquash * 0.22f * mask.leftArmFreeMask, 0.0f, -downSquash * 0.26f * mask.leftArmFreeMask);
		}
	}

	public float getLandingSquash() {
		return landingSpring.getValue();
	}
}
