package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural airborne &amp; multi-mode landing animator:
 * <ul>
 *   <li><b>Moving jump lunge</b>: leans torso forward into the leap, drives lead leg high/forward,
 *       extends trailing leg behind, and punches the opposite arm forward.</li>
 *   <li><b>Freefall</b>: air-time and fall-speed gated so stairs/slabs never trigger flailing,
 *       escalating smoothly into wind-fluttered arms and scissoring legs during high drops.</li>
 *   <li><b>4 Distinct Landing Modes</b> (all scaling impact smoothly with damage taken):
 *     <ol>
 *       <li>{@link LandingType#WALK_SQUISH}: crisp, brief squish &amp; rebound when landing while walking.</li>
 *       <li>{@link LandingType#PARKOUR_ROLL}: full 360-degree forward tucked shoulder-roll when landing while running/sprinting.</li>
 *       <li>{@link LandingType#SHORT_KNEEL}: athletic one-knee crouch &amp; rise when landing stationary without heavy damage.</li>
 *       <li>{@link LandingType#HEAVY_KNEEL}: deeper, longer kneeling impact with hand bracing when taking &gt; 1 heart (&gt; 2.0 HP) of fall damage.</li>
 *     </ol>
 *   </li>
 * </ul>
 */
public final class AirborneAnimator {
	public enum LandingType {
		NONE,
		WALK_SQUISH,
		SHORT_KNEEL,
		HEAVY_KNEEL,
		PARKOUR_ROLL
	}

	/** 1 heart in Minecraft = 2.0 HP. */
	public static final float HEAVY_DAMAGE_THRESHOLD_HP = 2.0f;
	/** Minimum fall height (in blocks) required to trigger kneel/roll/squish landing animations. */
	public static final float MIN_LANDING_ANIM_FALL_BLOCKS = 4.0f;
	/** Maximum height above water (in blocks) at which the head-first water diving animation plays. */
	public static final float MAX_DIVE_WATER_DISTANCE = 20.0f;
	/** Minimum total drop height above water (in blocks) required to trigger the water diving animation. */
	public static final float MIN_DIVE_TOTAL_DROP_BLOCKS = 10.0f;

	private int airTicks;
	private float peakFallSpeed;
	private float fallDistance;
	private boolean wasAirborne;
	private boolean justLanded;
	private int ticksSinceLanding = 100;
	private float lastImpactStrength;
	private float airAnimTime;
	private float airBlend;
	private float diveBlend;
	private float lastWaterDist = MAX_DIVE_WATER_DISTANCE;
	private float jumpForwardMomentum;
	private float jumpHorizSpeed;
	private boolean wasSprintingInAir;
	private float jumpLeadRight = 1.0f;

	// Active landing animation state
	private LandingType activeLanding = LandingType.NONE;
	private float landingElapsed;
	private float landingDuration;
	private float landingImpactScale = 1.0f;
	private float landingDamageHp;

	private final SpringDamper landingSpring = SpringDamper.fromFrequency(3.2f, 0.74f);

	public void reset() {
		airTicks = 0;
		peakFallSpeed = 0.0f;
		fallDistance = 0.0f;
		wasAirborne = false;
		justLanded = false;
		ticksSinceLanding = 100;
		lastImpactStrength = 0.0f;
		airAnimTime = 0.0f;
		airBlend = 0.0f;
		diveBlend = 0.0f;
		lastWaterDist = MAX_DIVE_WATER_DISTANCE;
		jumpForwardMomentum = 0.0f;
		jumpHorizSpeed = 0.0f;
		wasSprintingInAir = false;
		activeLanding = LandingType.NONE;
		landingElapsed = 0.0f;
		landingDuration = 0.0f;
		landingImpactScale = 1.0f;
		landingDamageHp = 0.0f;
		landingSpring.reset(0.0f);
	}

	/**
	 * Injects extra landing compression (e.g., when fall damage arrives on or right after touchdown).
	 */
	public void amplifyLanding(float extraStrength) {
		landingSpring.impulseForPeak(AnimMath.clamp(extraStrength, 0.0f, 0.75f));
	}

	/**
	 * Called when fall damage arrives on the landing tick or within the 3-tick network grace window.
	 * Scales impact by {@code damageHp} and upgrades non-rolling landings to {@link LandingType#HEAVY_KNEEL}
	 * when {@code damageHp > 2.0f} (more than 1 heart).
	 */
	public void applyLandingDamage(float damageHp) {
		if (damageHp <= 0.0f || ticksSinceLanding > 3) {
			return;
		}
		landingDamageHp = Math.max(landingDamageHp, damageHp);
		float dmgScale = computeDamageImpactScale(landingDamageHp);
		landingImpactScale = Math.max(landingImpactScale, dmgScale);
		amplifyLanding(0.22f + AnimMath.clamp(landingDamageHp / 14.0f, 0.0f, 0.55f));

		if (landingDamageHp > HEAVY_DAMAGE_THRESHOLD_HP) {
			if (activeLanding != LandingType.PARKOUR_ROLL) {
				activeLanding = LandingType.HEAVY_KNEEL;
				landingElapsed = Math.min(landingElapsed, 0.08f);
				landingDuration = computeHeavyKneelDuration(landingDamageHp);
			} else {
				// Heavy damage during a sprint roll makes the roll slightly longer & deeper.
				landingDuration = Math.max(landingDuration, 0.54f);
			}
		} else if (activeLanding == LandingType.NONE) {
			activeLanding = LandingType.SHORT_KNEEL;
			landingElapsed = 0.0f;
			landingDuration = 0.44f;
		}
	}

	public boolean isWithinLandingDamageWindow() {
		return ticksSinceLanding <= 3;
	}

	public boolean wasJustLanded() {
		return justLanded;
	}

	public float getLastImpactStrength() {
		return lastImpactStrength;
	}

	public LandingType getActiveLanding() {
		return activeLanding;
	}

	public float getLandingImpactScale() {
		return landingImpactScale;
	}

	public float getDiveBlend() {
		return diveBlend;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dy,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		tickAndApply(input, mask, dy, 0.0f, 0.0f, 0.0f, dt, enabled, out);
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
		tickAndApply(input, mask, dy, forwardSpeed, Math.abs(forwardSpeed), 0.0f, dt, enabled, out);
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dy,
			float forwardSpeed,
			float horizSpeed,
			float damageTakenHp,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		justLanded = false;
		lastImpactStrength = 0.0f;
		if (ticksSinceLanding < 100) {
			ticksSinceLanding++;
		}

		boolean airborne = !input.onGround && !input.inWater && !input.isSpecialVanillaPose();

		if (airborne) {
			if (!wasAirborne) {
				// Alternate lead leg on consecutive jumps for organic parkour feel.
				jumpLeadRight = -jumpLeadRight;
				peakFallSpeed = 0.0f;
				fallDistance = 0.0f;
				airTicks = 0;
				jumpForwardMomentum = Math.max(0.0f, forwardSpeed);
				jumpHorizSpeed = horizSpeed;
				wasSprintingInAir = input.sprinting;
				// Cancel any leftover landing animation when jumping back into the air.
				activeLanding = LandingType.NONE;
				landingElapsed = 0.0f;
			} else {
				jumpForwardMomentum = AnimMath.expApproach(jumpForwardMomentum, Math.max(0.0f, forwardSpeed), 6.0f, dt);
				jumpHorizSpeed = AnimMath.expApproach(jumpHorizSpeed, horizSpeed, 6.0f, dt);
				if (input.sprinting) {
					wasSprintingInAir = true;
				}
			}
			airTicks++;
			airAnimTime += dt;
			if (dy < 0.0f) {
				peakFallSpeed = Math.max(peakFallSpeed, -dy);
				fallDistance += -dy;
			} else if (dy > 0.01f) {
				// Reset fall distance on upward velocity (matches vanilla fall distance tracking).
				fallDistance = 0.0f;
			}
		} else {
			if (wasAirborne && input.onGround && !input.inWater && !input.isSpecialVanillaPose()) {
				boolean qualifiedFall = fallDistance >= MIN_LANDING_ANIM_FALL_BLOCKS || damageTakenHp > 0.0f;
				if (peakFallSpeed > 0.18f || airTicks >= 5 || damageTakenHp > 0.0f) {
					float impact = AnimMath.clamp((peakFallSpeed - 0.14f) / 0.62f, 0.16f, 1.30f);
					float dmgScale = computeDamageImpactScale(damageTakenHp);
					landingImpactScale = dmgScale * AnimMath.clamp(0.85f + impact * 0.35f, 0.85f, 1.45f);
					landingDamageHp = Math.max(0.0f, damageTakenHp);
					landingSpring.impulseForPeak(AnimMath.clamp(impact * (qualifiedFall ? 0.85f : 0.45f) * dmgScale, 0.12f, 1.35f));
					justLanded = true;
					ticksSinceLanding = 0;
					lastImpactStrength = impact * (qualifiedFall ? dmgScale : 0.55f);

					if (qualifiedFall) {
						selectLandingMode(input, horizSpeed, damageTakenHp, impact);
					}
				}
			}
			airTicks = 0;
			peakFallSpeed = 0.0f;
			fallDistance = 0.0f;
			wasSprintingInAir = false;
			jumpForwardMomentum = AnimMath.expApproach(jumpForwardMomentum, 0.0f, 12.0f, dt);
			jumpHorizSpeed = AnimMath.expApproach(jumpHorizSpeed, 0.0f, 12.0f, dt);
		}
		wasAirborne = airborne;

		// Handle delayed fall damage arriving 1-3 ticks after touchdown.
		if (!justLanded && damageTakenHp > 0.0f && ticksSinceLanding <= 3) {
			applyLandingDamage(damageTakenHp);
		}

		float targetAirBlend = airborne ? mask.overallMask : 0.0f;
		airBlend = AnimMath.expApproach(airBlend, targetAirBlend, airborne ? 11.0f : 15.0f, dt);

		float totalDropToWater = fallDistance + input.waterDistanceBelow;
		boolean divingIntoWater = airborne
				&& input.waterDistanceBelow <= MAX_DIVE_WATER_DISTANCE
				&& totalDropToWater >= MIN_DIVE_TOTAL_DROP_BLOCKS
				&& dy < -0.15f
				&& (airTicks >= 3 || peakFallSpeed > 0.25f);
		if (divingIntoWater) {
			lastWaterDist = input.waterDistanceBelow;
		}
		float targetDiveBlend = divingIntoWater ? mask.overallMask : 0.0f;
		float diveRate = targetDiveBlend > diveBlend ? 10.5f : (input.inWater ? 11.0f : 16.0f);
		diveBlend = AnimMath.expApproach(diveBlend, targetDiveBlend, diveRate, dt);

		float squash = landingSpring.step(0.0f, dt);

		if (activeLanding != LandingType.NONE) {
			landingElapsed += dt;
			if (landingElapsed >= landingDuration) {
				activeLanding = LandingType.NONE;
				landingElapsed = 0.0f;
				landingDuration = 0.0f;
			}
		}

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		// 1. Airborne pose (forward jump lunge / ascent vs progressive freefall, yielding cleanly to water dive).
		float nonDiveAir = airBlend * (1.0f - diveBlend);
		if (nonDiveAir > 0.01f) {
			float ascentWeight = AnimMath.smoothstep(-0.08f, 0.24f, dy) * nonDiveAir;
			float fallSpeedFactor = AnimMath.smoothstep(0.18f, 0.65f, -dy);
			float airTimeFactor = AnimMath.smoothstep(4.0f, 11.0f, airTicks);
			float freefallWeight = Math.max(fallSpeedFactor * airTimeFactor, AnimMath.smoothstep(0.36f, 0.74f, -dy)) * nonDiveAir;
			float jumpPhaseWeight = nonDiveAir * (1.0f - freefallWeight);

			float lungeFactor = AnimMath.smoothstep(0.03f, 0.23f, jumpForwardMomentum);

			if (jumpPhaseWeight > 0.01f) {
				float lead = jumpLeadRight;
				float lungeW = jumpPhaseWeight * lungeFactor;
				float stationaryW = jumpPhaseWeight * (1.0f - lungeFactor);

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

				float forwardLungePitch = (0.05f * stationaryW + (0.20f + 0.08f * ascentWeight) * lungeW);
				out.rootPitch += forwardLungePitch;
				out.body.addRotation(forwardLungePitch * 0.72f, -lead * 0.14f * lungeW, 0.0f);
				out.head.addRotation(-forwardLungePitch * 0.85f, 0.0f, 0.0f);
			}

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

		// 1b. Streamlined head-first water diving pose when falling within 20 blocks of open water.
		if (diveBlend > 0.01f) {
			applyWaterDive(input, diveBlend, lastWaterDist, mask, out);
		}

		// 2. Specialized Landing Mode Pose (Walk Squish, Parkour Roll, Short Kneel, Heavy Kneel).
		if (activeLanding != LandingType.NONE && landingDuration > 0.0f) {
			float p = AnimMath.clamp(landingElapsed / landingDuration, 0.0f, 1.0f);
			float w = mask.overallMask;
			switch (activeLanding) {
				case WALK_SQUISH -> applyWalkSquish(p, w, landingImpactScale, mask, out);
				case PARKOUR_ROLL -> applyParkourRoll(p, w, landingImpactScale, mask, out);
				case SHORT_KNEEL -> applyKneel(p, w, landingImpactScale, false, mask, out);
				case HEAVY_KNEEL -> applyKneel(p, w, landingImpactScale, true, mask, out);
				case NONE -> {
				}
			}
		}

		// 3. Spring-damper landing compression baseline (adds tactile rebound on top of landing pose).
		float clampedSquash = AnimMath.clamp(squash, -0.25f, 1.25f) * mask.overallMask;
		if (Math.abs(clampedSquash) > 0.008f && activeLanding != LandingType.PARKOUR_ROLL) {
			float downSquash = Math.max(0.0f, clampedSquash);
			float springWeight = (activeLanding == LandingType.HEAVY_KNEEL || activeLanding == LandingType.SHORT_KNEEL) ? 0.35f : 0.70f;
			out.rootYOffset -= downSquash * 0.14f * springWeight;
			out.rootPitch += downSquash * 0.08f * springWeight;
			out.body.addRotation(downSquash * 0.20f * springWeight, 0.0f, 0.0f);
			out.head.addRotation(-downSquash * 0.14f * springWeight, 0.0f, 0.0f);
		}
	}

	private void selectLandingMode(PlayerMotionInput input, float horizSpeed, float damageTakenHp, float impact) {
		float effectiveSpeed = Math.max(horizSpeed, jumpHorizSpeed);
		boolean running = input.sprinting || wasSprintingInAir || effectiveSpeed >= 0.235f;
		boolean walking = !running && effectiveSpeed >= 0.055f;

		if (running && (peakFallSpeed > 0.28f || airTicks >= 7 || damageTakenHp > 0.0f)) {
			// Running/sprinting landing -> dynamic forward parkour roll!
			activeLanding = LandingType.PARKOUR_ROLL;
			landingElapsed = 0.0f;
			landingDuration = damageTakenHp > HEAVY_DAMAGE_THRESHOLD_HP ? 0.54f : 0.46f;
		} else if (damageTakenHp > HEAVY_DAMAGE_THRESHOLD_HP) {
			// > 1 heart of fall damage -> longer, heavier kneeling impact scaled by damage!
			activeLanding = LandingType.HEAVY_KNEEL;
			landingElapsed = 0.0f;
			landingDuration = computeHeavyKneelDuration(damageTakenHp);
		} else if (walking) {
			// Walking landing -> brief, slight squish that preserves forward flow.
			activeLanding = LandingType.WALK_SQUISH;
			landingElapsed = 0.0f;
			landingDuration = 0.24f + AnimMath.clamp(damageTakenHp * 0.04f, 0.0f, 0.08f);
		} else {
			// Stationary / low-speed landing without heavy damage -> crisp short kneeling animation.
			activeLanding = LandingType.SHORT_KNEEL;
			landingElapsed = 0.0f;
			landingDuration = 0.40f + AnimMath.clamp(impact * 0.08f, 0.0f, 0.10f);
		}
	}

	private static float computeDamageImpactScale(float damageHp) {
		if (damageHp <= 0.0f) {
			return 1.0f;
		}
		// Smoothly ramps from 1.0x (no damage) up to 1.85x for heavy multi-heart falls.
		return 1.0f + AnimMath.clamp(damageHp / 12.0f, 0.0f, 0.85f);
	}

	private static float computeHeavyKneelDuration(float damageHp) {
		// Longer recovery for heavier fall damage (~0.78s at 1.5 hearts up to ~1.20s at 6+ hearts).
		return AnimMath.clamp(0.72f + (damageHp - HEAVY_DAMAGE_THRESHOLD_HP) * 0.055f, 0.75f, 1.22f);
	}

	private static void applyWaterDive(PlayerMotionInput input, float w, float waterDist, ActivityMask mask, ProceduralPose out) {
		// As the player nears the water surface (20 -> 2 blocks), tuck from a graceful swan arc (~135 deg)
		// into a steep streamlined arrow dive (~160 deg) for a crisp hands-first water entry.
		float closeness = 1.0f - AnimMath.smoothstep(2.0f, MAX_DIVE_WATER_DISTANCE, waterDist);
		float divePitch = AnimMath.lerp(2.35f, 2.78f, closeness);
		out.divePitch = divePitch * w;

		// Slight athletic arch early in the dive, straightening to arrow-straight near entry.
		float arch = 1.0f - closeness * 0.75f;
		out.body.addRotation(-0.12f * arch * w, 0.0f, 0.0f);

		// Aim the face straight down at the water surface (world pitch = +PI/2) right between the hands.
		float vanillaHeadPitchRad = input.headPitch * AnimMath.DEG_TO_RAD;
		float lookDownX = AnimMath.clamp((AnimMath.PI * 0.5f) - divePitch - vanillaHeadPitchRad, -1.40f, 0.40f);
		out.head.addRotation(lookDownX * w, 0.0f, 0.0f);

		// Legs held straight, extended, and close together (toes pointed).
		out.rightLeg.add(0.0f, 0.0f, 0.25f * w, (0.10f + 0.08f * arch) * w, 0.0f, -0.04f * w);
		out.leftLeg.add(0.0f, 0.0f, 0.25f * w, (0.10f + 0.08f * arch) * w, 0.0f, 0.04f * w);
		out.legOverrideWeight = Math.max(out.legOverrideWeight, w);

		// Arms extended straight overhead, converging slightly inward into a streamlined diver's point.
		if (mask.rightArmFreeMask > 0.01f) {
			float aw = w * mask.rightArmFreeMask;
			out.rightArm.add(0.0f, -0.4f * aw, -0.4f * aw, -3.02f * aw, 0.12f * aw, 0.14f * aw);
			out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, aw);
		}
		if (mask.leftArmFreeMask > 0.01f) {
			float aw = w * mask.leftArmFreeMask;
			out.leftArm.add(0.0f, -0.4f * aw, -0.4f * aw, -3.02f * aw, -0.12f * aw, -0.14f * aw);
			out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, aw);
		}
	}

	private static void applyWalkSquish(float p, float w, float impactScale, ActivityMask mask, ProceduralPose out) {
		// Quick dip peaking around p = 0.30, smooth rise back to walking stride.
		float env = (p < 0.30f) ? AnimMath.smoothstep(0.0f, 0.30f, p) : (1.0f - AnimMath.smoothstep(0.30f, 1.0f, p));
		float s = env * w * AnimMath.clamp(impactScale, 0.85f, 1.55f);

		out.rootYOffset -= 0.10f * s;
		out.rootPitch += 0.08f * s;
		out.body.addPosition(0.0f, 0.85f * s, 0.0f);
		out.head.addPosition(0.0f, 0.90f * s, 0.0f);
		out.body.addRotation(0.16f * s, 0.0f, 0.0f);
		out.head.addRotation(-0.12f * s, 0.0f, 0.0f);
		out.rightLeg.add(0.0f, -0.7f * s, 0.0f, -0.18f * s, 0.0f, 0.12f * s);
		out.leftLeg.add(0.0f, -0.7f * s, 0.0f, 0.14f * s, 0.0f, -0.12f * s);
		out.rightArmAdditive.addRotation(0.18f * s * mask.rightArmFreeMask, 0.0f, 0.18f * s * mask.rightArmFreeMask);
		out.leftArmAdditive.addRotation(0.18f * s * mask.leftArmFreeMask, 0.0f, -0.18f * s * mask.leftArmFreeMask);
	}

	private static void applyParkourRoll(float p, float w, float impactScale, ActivityMask mask, ProceduralPose out) {
		// Smooth ease-in-out 360-degree forward somersault.
		float rollProgress = p * p * (3.0f - 2.0f * p);
		// Broad tuck envelope so the player curls up quickly on entry and stays compact through the inverted apex.
		float tuck = (float) Math.pow(Math.max(0.0f, AnimMath.sin(p * AnimMath.PI)), 0.65);
		float s = tuck * w;
		float scale = AnimMath.clamp(impactScale, 0.9f, 1.45f);

		out.somersaultAngle = rollProgress * AnimMath.TWO_PI * w;
		// Keep curled ball center (~0.92 - 0.24 = 0.68 blocks) cleanly above the floor while kissing the ground.
		out.rootYOffset -= (0.20f + 0.04f * (scale - 1.0f)) * s;
		out.rootRoll += 0.18f * s;

		// Tightly curl torso & bury chin into chest/knees (pulling head & shoulders down toward waist center).
		out.body.add(0.0f, 3.2f * s, 0.8f * s, 0.85f * s, 0.20f * s, 0.0f);
		out.head.add(0.0f, 4.2f * s, -2.2f * s, 0.95f * s, 0.0f, 0.0f);

		// Tuck legs tightly up into the chest to form a compact ball.
		out.rightLeg.add(0.0f, -4.2f * s, -2.4f * s, -1.55f * s, 0.0f, 0.12f * s);
		out.leftLeg.add(0.0f, -3.9f * s, -2.1f * s, -1.40f * s, 0.0f, -0.12f * s);
		out.legOverrideWeight = Math.max(out.legOverrideWeight, s);

		// Pull arms down & wrap tightly around shins/knees so they stay inside the ball radius.
		if (mask.rightArmFreeMask > 0.05f) {
			float aw = s * mask.rightArmFreeMask;
			out.rightArm.add(0.0f, 3.2f * aw, -2.0f * aw, -1.65f * aw, -0.55f * aw, -0.28f * aw);
			out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, aw);
		}
		if (mask.leftArmFreeMask > 0.05f) {
			float aw = s * mask.leftArmFreeMask;
			out.leftArm.add(0.0f, 3.2f * aw, -2.0f * aw, -1.55f * aw, 0.55f * aw, 0.28f * aw);
			out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, aw);
		}
	}

	private void applyKneel(float p, float w, float impactScale, boolean heavy, ActivityMask mask, ProceduralPose out) {
		// Fast slam down (0..0.18), brief hold (heavy holds longer: 0.18..0.46 vs short 0.18..0.30), smooth rise to 1.0.
		float holdEnd = heavy ? 0.46f : 0.30f;
		float env;
		if (p < 0.18f) {
			env = AnimMath.smoothstep(0.0f, 0.18f, p);
		} else if (p < holdEnd) {
			env = 1.0f;
		} else {
			env = 1.0f - AnimMath.smoothstep(holdEnd, 1.0f, p);
		}

		float scale = AnimMath.clamp(impactScale, 0.9f, 1.75f);
		float s = env * w;
		float depth = (heavy ? 0.32f : 0.22f) * Math.min(1.38f, scale);
		float lead = jumpLeadRight;

		// Deep kneeling drop.
		out.rootYOffset -= depth * s;
		out.rootPitch += (heavy ? 0.16f : 0.09f) * Math.min(1.35f, scale) * s;

		// Torso & head impact crunch (heavy kneel drops head on impact before lifting as player rises).
		float bodyPitch = (heavy ? 0.56f : 0.36f) * Math.min(1.35f, scale);
		out.body.addPosition(0.0f, (heavy ? 1.8f : 1.1f) * s, (heavy ? 0.6f : 0.3f) * s);
		out.head.addPosition(0.0f, (heavy ? 2.1f : 1.2f) * s, (heavy ? -0.5f : -0.2f) * s);
		out.body.addRotation(bodyPitch * s, -lead * (heavy ? 0.22f : 0.14f) * s, 0.0f);
		float headImpactNod = heavy ? (0.28f * (1.0f - AnimMath.smoothstep(0.25f, 0.85f, p)) - 0.10f) : -0.14f;
		out.head.addRotation(headImpactNod * s, 0.0f, 0.0f);

		// One-knee athletic kneel: front leg planted forward/bent, back leg folded behind.
		float frontLegX = -(heavy ? 0.82f : 0.58f) * s;
		float backLegX = (heavy ? 1.08f : 0.82f) * s;
		float frontLegY = -(heavy ? 2.4f : 1.6f) * s;
		float backLegZ = (heavy ? 2.8f : 1.9f) * s;

		if (lead > 0.0f) {
			out.rightLeg.add(0.0f, frontLegY, -1.2f * s, frontLegX, 0.10f * s, 0.14f * s);
			out.leftLeg.add(0.0f, -0.4f * s, backLegZ, backLegX, -0.08f * s, -0.10f * s);
		} else {
			out.leftLeg.add(0.0f, frontLegY, -1.2f * s, frontLegX, -0.10f * s, -0.14f * s);
			out.rightLeg.add(0.0f, -0.4f * s, backLegZ, backLegX, 0.08f * s, 0.10f * s);
		}
		out.legOverrideWeight = Math.max(out.legOverrideWeight, s);

		// Hand bracing: short kneel steadies one hand near knee; heavy kneel plants main hand down + braces off-hand.
		if (mask.rightArmFreeMask > 0.05f) {
			float aw = s * mask.rightArmFreeMask;
			float rX = (lead < 0.0f || heavy) ? -(heavy ? 0.95f : 0.65f) : 0.30f;
			float rZ = heavy ? 0.26f : 0.22f;
			out.rightArm.add(0.0f, (heavy ? 1.6f : 0.9f) * aw, -0.8f * aw, rX * aw, -0.12f * aw, rZ * aw);
			out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, aw * (heavy ? 0.95f : 0.75f));
		}
		if (mask.leftArmFreeMask > 0.05f) {
			float aw = s * mask.leftArmFreeMask;
			float lX = (lead > 0.0f || heavy) ? -(heavy ? 0.85f : 0.65f) : 0.30f;
			float lZ = heavy ? -0.32f : -0.22f;
			out.leftArm.add(0.0f, (heavy ? 1.6f : 0.9f) * aw, -0.8f * aw, lX * aw, 0.12f * aw, lZ * aw);
			out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, aw * (heavy ? 0.95f : 0.75f));
		}
	}

	public float getLandingSquash() {
		return landingSpring.getValue();
	}
}
