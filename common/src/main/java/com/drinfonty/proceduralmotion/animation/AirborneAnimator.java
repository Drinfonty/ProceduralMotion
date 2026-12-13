package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural airborne &amp; landing animator:
 * <ul>
 *   <li>Moving jump lunge: when jumping while walking or running forward, leans the torso forward
 *       into the leap, drives the lead leg high/forward, extends the trailing leg behind, and
 *       punches the opposite arm forward like an athletic long-jump.</li>
 *   <li>Stationary jump: balanced split-leg tuck and arm sweep while ascending.</li>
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
	private float jumpForwardMomentum;
	private float jumpLeadRight = 1.0f;
	private final SpringDamper landingSpring = SpringDamper.fromFrequency(3.2f, 0.74f);

	public void reset() {
		airTicks = 0;
		peakFallSpeed = 0.0f;
		wasAirborne = false;
		justLanded = false;
		lastImpactStrength = 0.0f;
		airAnimTime = 0.0f;
		airBlend = 0.0f;
		jumpForwardMomentum = 0.0f;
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
		tickAndApply(input, mask, dy, 0.0f, dt, enabled, out);
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dy,
			float forwardSpeed,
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
				jumpForwardMomentum = Math.max(0.0f, forwardSpeed);
			} else {
				jumpForwardMomentum = AnimMath.expApproach(jumpForwardMomentum, Math.max(0.0f, forwardSpeed), 6.0f, dt);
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
			jumpForwardMomentum = AnimMath.expApproach(jumpForwardMomentum, 0.0f, 12.0f, dt);
		}
		wasAirborne = airborne;

		float targetAirBlend = airborne ? mask.overallMask : 0.0f;
		airBlend = AnimMath.expApproach(airBlend, targetAirBlend, airborne ? 11.0f : 15.0f, dt);

		float squash = landingSpring.step(0.0f, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		// 1. Airborne pose (forward jump lunge / ascent vs progressive freefall).
		if (airBlend > 0.01f) {
			float ascentWeight = AnimMath.smoothstep(-0.08f, 0.24f, dy) * airBlend;
			// Gate freefall by both air time (>= 4 ticks) and downward speed so stairs don't flail.
			float fallSpeedFactor = AnimMath.smoothstep(0.18f, 0.65f, -dy);
			float airTimeFactor = AnimMath.smoothstep(4.0f, 11.0f, airTicks);
			float freefallWeight = Math.max(fallSpeedFactor * airTimeFactor, AnimMath.smoothstep(0.36f, 0.74f, -dy)) * airBlend;
			float jumpPhaseWeight = airBlend * (1.0f - freefallWeight);

			// Forward lunge intensity scales smoothly from walk-jump (0.4-0.7) to sprint-jump (1.0).
			float lungeFactor = AnimMath.smoothstep(0.03f, 0.23f, jumpForwardMomentum);

			if (jumpPhaseWeight > 0.01f) {
				float lead = jumpLeadRight; // +1 = right leg leads, -1 = left leg leads
				float lungeW = jumpPhaseWeight * lungeFactor;
				float stationaryW = jumpPhaseWeight * (1.0f - lungeFactor);

				// Forward-lunge athletic leap: high front knee drive + extended trailing push-off leg.
				float leadLegX = -(0.42f * stationaryW + (0.78f + 0.26f * ascentWeight) * lungeW);
				float trailLegX = (0.34f * stationaryW + (0.66f + 0.22f * ascentWeight) * lungeW);
				float leadLegLift = -(0.85f * stationaryW + (1.45f + 0.45f * ascentWeight) * lungeW);
				float leadLegZ = -(0.35f * stationaryW + 1.15f * lungeW);
				float trailLegZ = (0.20f * stationaryW + 0.85f * lungeW);

				if (lead > 0.0f) {
					out.rightLeg.add(0.0f, leadLegLift, leadLegZ, leadLegX, 0.0f, 0.07f * jumpPhaseWeight);
					out.leftLeg.add(0.0f, 0.15f * jumpPhaseWeight, trailLegZ, trailLegX, 0.0f, -0.07f * jumpPhaseWeight);
				} else {
					out.leftLeg.add(0.0f, leadLegLift, leadLegZ, leadLegX, 0.0f, -0.07f * jumpPhaseWeight);
					out.rightLeg.add(0.0f, 0.15f * jumpPhaseWeight, trailLegZ, trailLegX, 0.0f, 0.07f * jumpPhaseWeight);
				}
				out.legOverrideWeight = Math.max(out.legOverrideWeight, jumpPhaseWeight * 0.95f);

				// Sprinter opposite-arm lunge drive: arm opposite lead leg drives forward/up, other sweeps back.
				float driveArmX = -(0.28f * stationaryW + (1.02f + 0.24f * ascentWeight) * lungeW);
				float backArmX = (0.26f * stationaryW + (0.64f + 0.16f * ascentWeight) * lungeW);
				float armFlare = (0.20f + 0.10f * ascentWeight) * jumpPhaseWeight;

				if (mask.rightArmFreeMask > 0.01f) {
					float w = jumpPhaseWeight * mask.rightArmFreeMask;
					float rArmX = (lead < 0.0f ? driveArmX : backArmX);
					float rArmZ = (lead < 0.0f ? -0.9f * lungeW : 0.6f * lungeW);
					out.rightArm.add(0.0f, 0.0f, rArmZ * mask.rightArmFreeMask, rArmX * mask.rightArmFreeMask, 0.0f, armFlare * mask.rightArmFreeMask);
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, w * 0.90f);
				}
				if (mask.leftArmFreeMask > 0.01f) {
					float w = jumpPhaseWeight * mask.leftArmFreeMask;
					float lArmX = (lead > 0.0f ? driveArmX : backArmX);
					float lArmZ = (lead > 0.0f ? -0.9f * lungeW : 0.6f * lungeW);
					out.leftArm.add(0.0f, 0.0f, lArmZ * mask.leftArmFreeMask, lArmX * mask.leftArmFreeMask, 0.0f, -armFlare * mask.leftArmFreeMask);
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, w * 0.90f);
				}

				// Forward torso & root lunge lean (looks ahead toward landing point).
				float forwardLungePitch = (0.05f * stationaryW + (0.20f + 0.08f * ascentWeight) * lungeW);
				out.rootPitch += forwardLungePitch;
				out.body.addRotation(forwardLungePitch * 0.72f, -lead * 0.14f * lungeW, 0.0f);
				out.head.addRotation(-forwardLungePitch * 0.85f, lead * 0.12f * lungeW, 0.0f);
			}

			// High-speed freefall: arms rise with wind flutter, legs scissor gently, torso arches slightly.
			if (freefallWeight > 0.01f) {
				float flutter = AnimMath.sin(airAnimTime * 13.5f);
				float scissor = AnimMath.sin(airAnimTime * 6.5f);

				out.rightLeg.add(0.0f, -0.55f * freefallWeight, 0.0f, (0.18f + scissor * 0.34f) * freefallWeight, 0.0f, 0.16f * freefallWeight);
				out.leftLeg.add(0.0f, -0.55f * freefallWeight, 0.0f, (0.18f - scissor * 0.34f) * freefallWeight, 0.0f, -0.16f * freefallWeight);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, freefallWeight);

				if (mask.rightArmFreeMask > 0.01f) {
					float w = freefallWeight * mask.rightArmFreeMask;
					out.rightArm.addRotation((-2.10f + flutter * 0.20f) * w, 0.0f, (0.56f + flutter * 0.14f) * w);
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, w);
				}
				if (mask.leftArmFreeMask > 0.01f) {
					float w = freefallWeight * mask.leftArmFreeMask;
					out.leftArm.addRotation((-2.10f - flutter * 0.20f) * w, 0.0f, -(0.56f - flutter * 0.14f) * w);
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, w);
				}

				out.body.addRotation(-0.12f * freefallWeight, 0.0f, 0.0f);
				out.rootPitch -= 0.08f * freefallWeight;
				out.head.addRotation(0.14f * freefallWeight, 0.0f, 0.0f);
			}
		}

		// 2. Landing compression spring (active on touchdown and brief rebound).
		float clampedSquash = AnimMath.clamp(squash, -0.25f, 1.25f) * mask.overallMask;
		if (Math.abs(clampedSquash) > 0.008f) {
			float downSquash = Math.max(0.0f, clampedSquash);
			out.rootYOffset -= downSquash * 0.16f;
			out.rootPitch += downSquash * 0.10f;
			out.body.addRotation(downSquash * 0.26f, 0.0f, 0.0f);
			out.head.addRotation(-downSquash * 0.20f, 0.0f, 0.0f);
			out.rightLeg.addRotation(-downSquash * 0.24f, 0.0f, downSquash * 0.12f);
			out.leftLeg.addRotation(downSquash * 0.20f, 0.0f, -downSquash * 0.12f);
			out.rightArmAdditive.addRotation(downSquash * 0.22f * mask.rightArmFreeMask, 0.0f, downSquash * 0.24f * mask.rightArmFreeMask);
			out.leftArmAdditive.addRotation(downSquash * 0.22f * mask.leftArmFreeMask, 0.0f, -downSquash * 0.24f * mask.leftArmFreeMask);
		}
	}

	public float getLandingSquash() {
		return landingSpring.getValue();
	}
}
