package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural combat &amp; melee combo animator:
 * <ul>
 *   <li><b>Wide Sweeping 3-Hit Melee Combo</b> for blades/heavy weapons (Wide Forehand Sweep -&gt;
 *       Wide Backhand Return Sweep -&gt; High Diagonal Cleave / Falling Critical Smash) with full
 *       torso whip and off-hand counterbalance.</li>
 *   <li><b>10-Second Weapon Combat Mode</b>: attacking with a weapon (sword, axe, mace, trident,
 *       spear) places the player in an alert combat stance for 10 seconds—holding the weapon
 *       pointing out to the side, turning into a guarded torso profile, and planting into a wide
 *       staggered leg stance when standing still. Ends smoothly after 10 seconds with no attacks.</li>
 *   <li>Distinct profiles for {@code THRUST}, {@code UNARMED}, and {@code TOOL}, plus shield-block
 *       bracing and full left/right {@code mainArm} mirroring.</li>
 * </ul>
 */
public final class CombatAnimator {
	private static final float COMBO_WINDOW_SECONDS = 1.25f;
	public static final float COMBAT_MODE_DURATION_SECONDS = 10.0f;

	private float prevAttackAnim;
	private int comboIndex;
	private float timeSinceLastSwing = 20.0f;
	private float combatModeRemaining;
	private float combatStanceBlend;
	private float stanceTime;
	private boolean activeFallingCrit;

	public void reset() {
		prevAttackAnim = 0.0f;
		comboIndex = 0;
		timeSinceLastSwing = 20.0f;
		combatModeRemaining = 0.0f;
		combatStanceBlend = 0.0f;
		stanceTime = 0.0f;
		activeFallingCrit = false;
	}

	public int getComboIndex() {
		return comboIndex;
	}

	public boolean isInCombatMode() {
		return combatModeRemaining > 0.0f;
	}

	public float getCombatModeRemainingSeconds() {
		return combatModeRemaining;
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
			float horizSpeed,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		timeSinceLastSwing += dt;
		stanceTime += dt;

		boolean swingStarted = input.attackAnim > 0.0f
				&& (prevAttackAnim <= 0.001f || input.attackAnim < prevAttackAnim - 0.15f);
		prevAttackAnim = input.attackAnim;

		boolean isWeapon = isCombatWeapon(input.weaponCategory);

		if (swingStarted) {
			if (timeSinceLastSwing <= COMBO_WINDOW_SECONDS) {
				comboIndex = (comboIndex + 1) % 3;
			} else {
				comboIndex = 0;
			}
			timeSinceLastSwing = 0.0f;
			activeFallingCrit = !input.onGround && dy < -0.06f && !input.inWater;
			if (isWeapon) {
				combatModeRemaining = COMBAT_MODE_DURATION_SECONDS;
			}
		} else {
			if (timeSinceLastSwing > COMBO_WINDOW_SECONDS && input.attackAnim <= 0.001f) {
				comboIndex = 0;
			}
			if (combatModeRemaining > 0.0f) {
				combatModeRemaining = Math.max(0.0f, combatModeRemaining - dt);
			}
		}

		// Combat mode stays active for 10s after a weapon attack, fading smoothly in/out.
		float targetStance = (combatModeRemaining > 0.0f && enabled && !input.isSpecialVanillaPose()) ? 1.0f : 0.0f;
		combatStanceBlend = AnimMath.expApproach(combatStanceBlend, targetStance, targetStance > combatStanceBlend ? 10.0f : 6.0f, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		float w = mask.overallMask;

		// 1. Shield-block bracing (subtle torso angle & forward lean without overriding arm pose).
		boolean rightBlocking = input.rightArmFreedom == PlayerMotionInput.ArmFreedom.BLOCKING;
		boolean leftBlocking = input.leftArmFreedom == PlayerMotionInput.ArmFreedom.BLOCKING;
		if (rightBlocking || leftBlocking) {
			float shieldSide = rightBlocking ? 1.0f : -1.0f;
			out.body.addRotation(0.10f * w, -shieldSide * 0.24f * w, 0.0f);
			out.head.addRotation(-0.04f * w, 0.0f, 0.0f);
			out.rootPitch += 0.04f * w;
		}

		// 2. Active swing animation (wide, sweeping arcs).
		if (input.attackAnim > 0.001f) {
			float p = AnimMath.clamp(input.attackAnim, 0.0f, 1.0f);
			float env = AnimMath.sin(p * AnimMath.PI);
			float strike = swingCurve(p);

			boolean useRight = input.swingHandRight;
			// For unarmed 1-2 boxing combos, alternate hands when the off-hand is free.
			if (input.weaponCategory == PlayerMotionInput.WeaponCategory.UNARMED && (comboIndex % 2 == 1)) {
				float otherFree = useRight ? mask.leftArmFreeMask : mask.rightArmFreeMask;
				if (otherFree > 0.5f) {
					useRight = !useRight;
				}
			}
			float side = useRight ? 1.0f : -1.0f; // +1 for right arm, -1 for left arm
			float attackArmMask = useRight ? mask.rightArmFreeMask : mask.leftArmFreeMask;
			float offArmMask = useRight ? mask.leftArmFreeMask : mask.rightArmFreeMask;

			PartTransform attackArm = useRight ? out.rightArm : out.leftArm;
			PartTransform offArm = useRight ? out.leftArm : out.rightArm;
			PartTransform offArmAdd = useRight ? out.leftArmAdditive : out.rightArmAdditive;

			if (attackArmMask > 0.05f) {
				float aw = w * attackArmMask;
				switch (input.weaponCategory) {
					case THRUST -> applyThrustSwing(strike, env, side, aw, offArmMask, attackArm, offArmAdd, out);
					case UNARMED -> applyUnarmedPunch(p, env, side, aw, offArmMask, useRight, attackArm, offArm, out);
					case TOOL -> applyToolSwing(strike, env, side, aw, attackArm, out);
					case BLADE, HEAVY -> applyMeleeCombo(strike, env, side, aw, offArmMask,
							activeFallingCrit ? 2 : comboIndex,
							input.weaponCategory == PlayerMotionInput.WeaponCategory.HEAVY,
							attackArm, offArmAdd, out);
				}

				if (useRight) {
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, env * aw);
				} else {
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, env * aw);
				}
			}
		} else if (combatStanceBlend > 0.01f && !rightBlocking && !leftBlocking) {
			// 3. 10-second Alert Combat Mode stance (when not actively swinging or shield-blocking).
			applyCombatModeStance(input, mask, horizSpeed, combatStanceBlend * w, isWeapon, out);
		}
	}

	private void applyCombatModeStance(
			PlayerMotionInput input,
			ActivityMask mask,
			float horizSpeed,
			float sw,
			boolean holdingWeapon,
			ProceduralPose out
	) {
		float mainSide = input.mainArmRight ? 1.0f : -1.0f;
		// Tighter, alert combat breathing pulse.
		float alertBreath = AnimMath.sin(stanceTime * 2.8f);
		float stationaryWeight = (1.0f - AnimMath.smoothstep(0.02f, 0.095f, horizSpeed)) * mask.groundMask;

		// Guarded, alert upper body: slight sideways combat profile when standing, extra forward tilt when running!
		float sprintW = sw * mask.sprintMask;
		float torsoWeight = sw * (0.40f + 0.60f * stationaryWeight);
		out.body.addRotation(0.11f * torsoWeight + 0.14f * sprintW, mainSide * (0.34f * torsoWeight + 0.18f * sprintW), 0.0f);
		out.body.addPosition(0.0f, (0.35f + alertBreath * 0.14f) * torsoWeight, 0.0f);
		out.head.addPosition(0.0f, (0.35f + alertBreath * 0.14f) * torsoWeight, 0.0f);
		out.head.addRotation(-0.06f * torsoWeight - 0.14f * sprintW, 0.0f, 0.0f);
		out.rootPitch += 0.055f * torsoWeight + 0.13f * sprintW;

		// Wide, athletic staggered leg combat stance when standing still.
		float legW = sw * stationaryWeight;
		if (legW > 0.01f) {
			out.rootYOffset -= 0.045f * legW;
			// Lead foot (opposite main weapon hand) steps forward; weapon-side foot braces back & angled out.
			if (input.mainArmRight) {
				out.leftLeg.add(0.45f * legW, -0.25f * legW, -1.05f * legW, -0.20f * legW, -0.14f * legW, -0.12f * legW);
				out.rightLeg.add(-0.55f * legW, 0.0f, 1.15f * legW, 0.24f * legW, 0.34f * legW, 0.14f * legW);
			} else {
				out.rightLeg.add(-0.45f * legW, -0.25f * legW, -1.05f * legW, -0.20f * legW, 0.14f * legW, 0.12f * legW);
				out.leftLeg.add(0.55f * legW, 0.0f, 1.15f * legW, 0.24f * legW, -0.34f * legW, -0.14f * legW);
			}
			out.legOverrideWeight = Math.max(out.legOverrideWeight, legW * 0.90f);
		}

		// Weapon hand:
		// - While RUNNING in combat mode: arm extended diagonally down WITHOUT swinging, sword pointing straight along arm.
		// - While STANDING STILL in combat mode: alert ready guard with natural sword grip.
		float mainArmFree = input.mainArmRight ? mask.rightArmFreeMask : mask.leftArmFreeMask;
		float offArmFree = input.mainArmRight ? mask.leftArmFreeMask : mask.rightArmFreeMask;
		PartTransform mainArm = input.mainArmRight ? out.rightArm : out.leftArm;
		PartTransform mainArmAdd = input.mainArmRight ? out.rightArmAdditive : out.leftArmAdditive;
		PartTransform offArm = input.mainArmRight ? out.leftArm : out.rightArm;

		if (holdingWeapon && mainArmFree > 0.05f) {
			float runHoldW = sprintW * mainArmFree;
			float standGuardW = sw * stationaryWeight * mainArmFree;

			if (runHoldW > 0.05f) {
				// Replace locomotion swing on the weapon arm while running in combat mode.
				mainArm.scale(1.0f - runHoldW);
				mainArmAdd.scale(1.0f - runHoldW);
				float armX = -0.16f * runHoldW;
				float armY = -0.18f * mainSide * runHoldW;
				float armZ = 0.58f * mainSide * runHoldW;
				mainArm.add(0.0f, 0.20f * runHoldW, -0.20f * runHoldW, armX, armY, armZ);
				if (input.mainArmRight) {
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, runHoldW);
					out.rightItemPitch = -1.42f * runHoldW;
					out.rightItemRoll = 0.0f;
				} else {
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, runHoldW);
					out.leftItemPitch = -1.42f * runHoldW;
					out.leftItemRoll = 0.0f;
				}
			} else if (standGuardW > 0.05f) {
				// Alert ready combat guard when standing still (blade held naturally out to the side).
				float armX = (-0.52f + alertBreath * 0.03f) * standGuardW;
				float armY = (-0.42f * mainSide) * standGuardW;
				float armZ = (0.48f + alertBreath * 0.025f) * mainSide * standGuardW;
				mainArm.add(0.0f, 0.20f * standGuardW, -0.40f * standGuardW, armX, armY, armZ);
				if (input.mainArmRight) {
					out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, standGuardW * 0.90f);
				} else {
					out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, standGuardW * 0.90f);
				}
			}
		}

		if (offArmFree > 0.05f && stationaryWeight > 0.05f) {
			float ow = sw * offArmFree * stationaryWeight;
			float offX = (-0.68f - alertBreath * 0.03f) * ow;
			float offY = (0.38f * mainSide) * ow;
			float offZ = (-0.22f * mainSide) * ow;
			offArm.add(0.0f, 0.25f * ow, -0.55f * ow, offX, offY, offZ);
			if (input.mainArmRight) {
				out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, ow * 0.85f);
			} else {
				out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, ow * 0.85f);
			}
		}
	}

	private static boolean isCombatWeapon(PlayerMotionInput.WeaponCategory category) {
		return category == PlayerMotionInput.WeaponCategory.BLADE
				|| category == PlayerMotionInput.WeaponCategory.HEAVY
				|| category == PlayerMotionInput.WeaponCategory.THRUST;
	}

	private static void applyMeleeCombo(
			float strike,
			float env,
			float side,
			float w,
			float offArmMask,
			int move,
			boolean heavy,
			PartTransform attackArm,
			PartTransform offArmAdd,
			ProceduralPose out
	) {
		boolean isRight = side > 0.0f;
		float heavyScale = heavy ? 1.10f : 1.0f;
		// Broad envelope so the blade stays visibly flat throughout almost the entire horizontal sweep.
		float bladeFlatEnv = (float) Math.pow(Math.max(0.0f, env), 0.45);
		if (move == 0) {
			// Combo 1: Wide Horizontal Forehand Sweep (stays level near chest height, sweeps wide across, blade flat).
			float armX = AnimMath.lerp(-1.32f, -1.16f, strike) * env * heavyScale;
			float armY = AnimMath.lerp(-1.38f, 1.48f, strike) * side * env;
			float armZ = AnimMath.lerp(0.68f, -0.35f, strike) * side * env;
			float torsoYaw = AnimMath.lerp(0.52f, -0.72f, strike) * side * env * heavyScale;

			attackArm.add(0.0f, 0.0f, -1.6f * env, armX * w, armY * w, armZ * w);
			out.body.addRotation(0.14f * env * w, torsoYaw * w, -0.06f * side * env * w);
			out.head.addRotation(-0.04f * env * w, 0.0f, 0.0f);
			out.rootPitch += 0.05f * env * w;
			offArmAdd.addRotation(0.32f * strike * env * w * offArmMask, 0.0f, -side * 0.34f * env * w * offArmMask);
			// Angle sword/axe blade ~87 degrees sideways (flat along the horizontal forehand slash).
			setHeldItemOrientation(isRight, -0.35f * bladeFlatEnv * w, 1.52f * side * bladeFlatEnv * w, out);
		} else if (move == 1) {
			// Combo 2: Wide Horizontal Backhand Return Sweep (level sweep all the way back across, blade flat).
			float armX = AnimMath.lerp(-1.16f, -1.34f, strike) * env * heavyScale;
			float armY = AnimMath.lerp(1.48f, -1.38f, strike) * side * env;
			float armZ = AnimMath.lerp(-0.35f, 0.72f, strike) * side * env;
			float torsoYaw = AnimMath.lerp(-0.62f, 0.58f, strike) * side * env * heavyScale;

			attackArm.add(0.0f, 0.0f, -1.4f * env, armX * w, armY * w, armZ * w);
			out.body.addRotation(0.12f * env * w, torsoYaw * w, 0.06f * side * env * w);
			out.head.addRotation(-0.04f * env * w, 0.0f, 0.0f);
			out.rootPitch += 0.05f * env * w;
			offArmAdd.addRotation(-0.26f * strike * env * w * offArmMask, 0.0f, -side * 0.36f * env * w * offArmMask);
			// Angle sword/axe blade ~87 degrees sideways (flat along the horizontal backhand slash).
			setHeldItemOrientation(isRight, -0.35f * bladeFlatEnv * w, -1.52f * side * bladeFlatEnv * w, out);
		} else {
			// Combo 3 / Falling Crit: Wide Power Horizontal-Diagonal Cleave (strong horizontal sweep with slight downward angle).
			float armX = AnimMath.lerp(-1.72f, -0.82f, strike) * env * heavyScale;
			float armY = AnimMath.lerp(-1.25f, 1.52f, strike) * side * env;
			float armZ = AnimMath.lerp(0.82f, -0.48f, strike) * side * env;
			float torsoPitch = AnimMath.lerp(-0.10f, 0.26f, strike) * env * heavyScale;
			float torsoYaw = AnimMath.lerp(0.56f, -0.68f, strike) * side * env;

			attackArm.add(0.0f, 0.0f, -1.75f * env, armX * w, armY * w, armZ * w);
			out.body.addRotation(torsoPitch * w, torsoYaw * w, 0.0f);
			out.head.addRotation(-torsoPitch * 0.25f * w, 0.0f, 0.0f);
			out.rootPitch += torsoPitch * 0.22f * w;
			offArmAdd.addRotation(0.38f * strike * env * w * offArmMask, 0.0f, -side * 0.34f * env * w * offArmMask);
			// Angle blade flat along the wide power cleave.
			setHeldItemOrientation(isRight, -0.40f * bladeFlatEnv * w, 1.32f * side * bladeFlatEnv * w, out);
		}
	}

	private static void setHeldItemOrientation(boolean isRight, float pitch, float roll, ProceduralPose out) {
		if (isRight) {
			out.rightItemPitch = pitch;
			out.rightItemRoll = roll;
		} else {
			out.leftItemPitch = pitch;
			out.leftItemRoll = roll;
		}
	}

	private static void applyThrustSwing(
			float strike,
			float env,
			float side,
			float w,
			float offArmMask,
			PartTransform attackArm,
			PartTransform offArmAdd,
			ProceduralPose out
	) {
		float lunge = AnimMath.lerp(-1.2f, -3.6f, strike) * env;
		float armX = AnimMath.lerp(-0.80f, -1.60f, strike) * env;
		float torsoYaw = AnimMath.lerp(0.45f, -0.46f, strike) * side * env;

		attackArm.add(0.0f, 0.0f, lunge * w, armX * w, 0.12f * side * env * w, 0.08f * side * env * w);
		out.body.addRotation(0.14f * env * w, torsoYaw * w, 0.0f);
		out.head.addRotation(-0.05f * env * w, 0.0f, 0.0f);
		offArmAdd.addRotation(0.40f * strike * env * w * offArmMask, 0.0f, -side * 0.24f * env * w * offArmMask);
	}

	private static void applyUnarmedPunch(
			float p,
			float env,
			float side,
			float w,
			float offArmMask,
			boolean useRight,
			PartTransform attackArm,
			PartTransform guardArm,
			ProceduralPose out
	) {
		// Boxing punch curve: quick chamber back (-0.35), explosive straight thrust (+1.0 at p=0.40), crisp snap-back.
		float ext = punchExtensionCurve(p);
		float extNorm = AnimMath.clamp((ext + 0.35f) / 1.35f, 0.0f, 1.0f);
		float punchEnv = (float) Math.pow(Math.max(0.0f, env), 0.48);

		// Keep punching arm raised horizontally at shoulder height (-1.55 rad) and drive it straight forward (-Z).
		float armX = AnimMath.lerp(-1.22f, -1.58f, extNorm) * punchEnv;
		float armY = AnimMath.lerp(-0.10f, 0.18f, extNorm) * side * punchEnv;
		float armZ = AnimMath.lerp(0.14f, -0.10f, extNorm) * side * punchEnv;
		float punchZ = AnimMath.lerp(1.6f, -4.2f, extNorm) * punchEnv;
		float punchX = -0.55f * side * Math.max(0.0f, ext) * punchEnv;

		attackArm.add(punchX * w, 0.0f, punchZ * w, armX * w, armY * w, armZ * w);

		// Shoulder & torso twist drives the straight punch forward.
		float torsoYaw = AnimMath.lerp(0.32f, -0.52f, extNorm) * side * punchEnv;
		float forwardDrive = Math.max(0.0f, ext);
		out.body.addRotation((0.08f + 0.08f * forwardDrive) * punchEnv * w, torsoYaw * w, -0.05f * side * forwardDrive * w);
		out.rootPitch += 0.07f * forwardDrive * punchEnv * w;
		out.head.addRotation(-0.05f * forwardDrive * punchEnv * w, 0.0f, 0.0f);

		// Non-punching hand stays tucked up in a compact guard near the chest/chin.
		if (offArmMask > 0.05f) {
			float gw = punchEnv * w * offArmMask;
			guardArm.add(0.45f * side * gw, 0.25f * gw, -1.1f * gw, -0.92f * gw, 0.36f * side * gw, -0.14f * side * gw);
			if (useRight) {
				out.leftArmOverrideWeight = Math.max(out.leftArmOverrideWeight, gw * 0.85f);
			} else {
				out.rightArmOverrideWeight = Math.max(out.rightArmOverrideWeight, gw * 0.85f);
			}
		}
	}

	/**
	 * Straight-punch extension curve in [-0.35, +1.0]:
	 * brief chamber back (0..0.16), explosive thrust to full extension (0.16..0.40), snappy retraction (0.40..1.0).
	 */
	private static float punchExtensionCurve(float p) {
		float t = AnimMath.clamp(p, 0.0f, 1.0f);
		if (t < 0.16f) {
			float u = t / 0.16f;
			return -0.35f * AnimMath.sin(u * AnimMath.PI * 0.5f);
		}
		if (t < 0.40f) {
			float u = (t - 0.16f) / 0.24f;
			float inv = 1.0f - u;
			float snap = 1.0f - inv * inv * inv;
			return AnimMath.lerp(-0.35f, 1.0f, snap);
		}
		float u = (t - 0.40f) / 0.60f;
		float retract = u * u * (3.0f - 2.0f * u);
		return 1.0f - retract;
	}

	private static void applyToolSwing(
			float strike,
			float env,
			float side,
			float w,
			PartTransform attackArm,
			ProceduralPose out
	) {
		float armX = AnimMath.lerp(-1.65f, -0.40f, strike) * env;
		float armY = AnimMath.lerp(-0.15f, 0.22f, strike) * side * env;
		float torsoYaw = AnimMath.lerp(0.10f, -0.14f, strike) * side * env;

		attackArm.add(0.0f, 0.0f, -0.7f * env * w, armX * w, armY * w, 0.08f * side * env * w);
		out.body.addRotation(0.07f * env * w, torsoYaw * w, 0.0f);
	}

	/**
	 * Maps linear attack progress p in [0, 1] to a snappy combat swing curve in [0, 1]:
	 * brief wind-up, explosive strike acceleration, and smooth damped follow-through.
	 */
	public static float swingCurve(float p) {
		float t = AnimMath.clamp(p, 0.0f, 1.0f);
		if (t < 0.20f) {
			float u = t / 0.20f;
			return -0.10f * AnimMath.sin(u * AnimMath.PI);
		}
		float u = (t - 0.20f) / 0.80f;
		float inv = 1.0f - u;
		return 1.0f - inv * inv * inv;
	}
}
