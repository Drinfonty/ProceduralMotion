package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural combat &amp; melee combo animator:
 * <ul>
 *   <li>3-hit melee combo for blades/heavy weapons (Forehand Diagonal Cleave -&gt; Backhand Return
 *       Slash -&gt; Overhead / Falling Critical Smash) with full torso drive and off-hand counterbalance.</li>
 *   <li>Distinct profiles for {@code THRUST} (spears/stabs), {@code UNARMED} (alternating jab/cross),
 *       and {@code TOOL} (crisp compact swing for mining).</li>
 *   <li>Decaying post-swing combat-ready stance and shield-block bracing.</li>
 *   <li>Mirrored cleanly across {@code swingHandRight} / {@code mainArmRight}.</li>
 * </ul>
 */
public final class CombatAnimator {
	private static final float COMBO_WINDOW_SECONDS = 1.15f;
	private static final float STANCE_DURATION_SECONDS = 1.6f;

	private float prevAttackAnim;
	private int comboIndex;
	private float timeSinceLastSwing = 10.0f;
	private float combatStanceWeight;
	private boolean activeFallingCrit;

	public void reset() {
		prevAttackAnim = 0.0f;
		comboIndex = 0;
		timeSinceLastSwing = 10.0f;
		combatStanceWeight = 0.0f;
		activeFallingCrit = false;
	}

	public int getComboIndex() {
		return comboIndex;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dy,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		timeSinceLastSwing += dt;

		boolean swingStarted = input.attackAnim > 0.0f
				&& (prevAttackAnim <= 0.001f || input.attackAnim < prevAttackAnim - 0.15f);
		prevAttackAnim = input.attackAnim;

		if (swingStarted) {
			if (timeSinceLastSwing <= COMBO_WINDOW_SECONDS) {
				comboIndex = (comboIndex + 1) % 3;
			} else {
				comboIndex = 0;
			}
			timeSinceLastSwing = 0.0f;
			activeFallingCrit = !input.onGround && dy < -0.06f && !input.inWater;
		} else if (timeSinceLastSwing > COMBO_WINDOW_SECONDS && input.attackAnim <= 0.001f) {
			comboIndex = 0;
		}

		float targetStance = (timeSinceLastSwing < STANCE_DURATION_SECONDS && input.weaponCategory != PlayerMotionInput.WeaponCategory.TOOL)
				? 1.0f - AnimMath.smoothstep(0.6f, STANCE_DURATION_SECONDS, timeSinceLastSwing)
				: 0.0f;
		combatStanceWeight = AnimMath.expApproach(combatStanceWeight, targetStance, 10.0f, dt);

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		float w = mask.overallMask;

		// 1. Shield-block bracing (subtle torso angle & forward lean without overriding arm pose).
		boolean rightBlocking = input.rightArmFreedom == PlayerMotionInput.ArmFreedom.BLOCKING;
		boolean leftBlocking = input.leftArmFreedom == PlayerMotionInput.ArmFreedom.BLOCKING;
		if (rightBlocking || leftBlocking) {
			float shieldSide = rightBlocking ? 1.0f : -1.0f; // +1 right arm blocking -> angle right shoulder forward (-yRot)
			out.body.addRotation(0.10f * w, -shieldSide * 0.24f * w, 0.0f);
			out.head.addRotation(-0.04f * w, shieldSide * 0.20f * w, 0.0f);
			out.rootPitch += 0.04f * w;
		}

		// 2. Active swing animation.
		if (input.attackAnim > 0.001f) {
			float p = AnimMath.clamp(input.attackAnim, 0.0f, 1.0f);
			// Envelope smoothly blends in/out at swing boundaries so transitions never pop.
			float env = AnimMath.sin(p * AnimMath.PI);
			// Snappy swing curve: quick wind-up (0..0.22), explosive strike (0.22..0.55), smooth follow-through (0.55..1.0).
			float strike = swingCurve(p);

			boolean useRight = input.swingHandRight;
			float side = useRight ? 1.0f : -1.0f; // +1 for right arm, -1 for left arm
			float attackArmMask = useRight ? mask.rightArmFreeMask : mask.leftArmFreeMask;
			float offArmMask = useRight ? mask.leftArmFreeMask : mask.rightArmFreeMask;

			PartTransform attackArm = useRight ? out.rightArm : out.leftArm;
			PartTransform offArmAdd = useRight ? out.leftArmAdditive : out.rightArmAdditive;

			if (attackArmMask > 0.05f) {
				float aw = w * attackArmMask;
				switch (input.weaponCategory) {
					case THRUST -> applyThrustSwing(strike, env, side, aw, offArmMask, attackArm, offArmAdd, out);
					case UNARMED -> applyUnarmedPunch(strike, env, side, aw, offArmMask, comboIndex, attackArm, offArmAdd, out);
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
		} else if (combatStanceWeight > 0.02f && !rightBlocking && !leftBlocking) {
			// 3. Decaying athletic combat-ready stance after melee strikes.
			float sw = combatStanceWeight * w;
			float mainSide = input.mainArmRight ? 1.0f : -1.0f;
			out.body.addRotation(0.05f * sw, mainSide * 0.14f * sw, 0.0f);
			out.head.addRotation(0.0f, -mainSide * 0.12f * sw, 0.0f);
			if (input.mainArmRight) {
				out.rightArmAdditive.addRotation(-0.24f * sw * mask.rightArmFreeMask, -0.08f * sw * mask.rightArmFreeMask, 0.10f * sw * mask.rightArmFreeMask);
				out.leftArmAdditive.addRotation(-0.14f * sw * mask.leftArmFreeMask, 0.12f * sw * mask.leftArmFreeMask, -0.10f * sw * mask.leftArmFreeMask);
			} else {
				out.leftArmAdditive.addRotation(-0.24f * sw * mask.leftArmFreeMask, 0.08f * sw * mask.leftArmFreeMask, -0.10f * sw * mask.leftArmFreeMask);
				out.rightArmAdditive.addRotation(-0.14f * sw * mask.rightArmFreeMask, -0.12f * sw * mask.rightArmFreeMask, 0.10f * sw * mask.rightArmFreeMask);
			}
		}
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
		float heavyScale = heavy ? 1.15f : 1.0f;
		if (move == 0) {
			// Combo 1: Forehand diagonal cleave (wind-up right/high -> slash across left/down).
			float armX = AnimMath.lerp(-1.55f, -0.35f, strike) * env * heavyScale;
			float armY = AnimMath.lerp(-0.55f, 0.85f, strike) * side * env;
			float armZ = AnimMath.lerp(0.42f, -0.25f, strike) * side * env;
			float torsoYaw = AnimMath.lerp(0.28f, -0.44f, strike) * side * env * heavyScale;

			attackArm.add(0.0f, 0.0f, -1.2f * env, armX * w, armY * w, armZ * w);
			out.body.addRotation(0.14f * env * w, torsoYaw * w, 0.0f);
			out.head.addRotation(-0.05f * env * w, -torsoYaw * 0.78f * w, 0.0f);
			out.rootPitch += 0.05f * env * w;
			offArmAdd.addRotation(0.25f * strike * env * w * offArmMask, 0.0f, -side * 0.22f * env * w * offArmMask);
		} else if (move == 1) {
			// Combo 2: Backhand return slash (flows naturally from Hit 1 follow-through back across).
			float armX = AnimMath.lerp(-0.50f, -1.45f, strike) * env * heavyScale;
			float armY = AnimMath.lerp(0.85f, -0.65f, strike) * side * env;
			float armZ = AnimMath.lerp(-0.30f, 0.55f, strike) * side * env;
			float torsoYaw = AnimMath.lerp(-0.38f, 0.36f, strike) * side * env * heavyScale;

			attackArm.add(0.0f, 0.0f, -1.0f * env, armX * w, armY * w, armZ * w);
			out.body.addRotation(0.12f * env * w, torsoYaw * w, 0.0f);
			out.head.addRotation(-0.04f * env * w, -torsoYaw * 0.78f * w, 0.0f);
			out.rootPitch += 0.04f * env * w;
			offArmAdd.addRotation(-0.20f * strike * env * w * offArmMask, 0.0f, -side * 0.26f * env * w * offArmMask);
		} else {
			// Combo 3 / Falling Crit: High overhead wind-up -> heavy downward smash.
			float armX = AnimMath.lerp(-2.45f, -0.15f, strike) * env * heavyScale;
			float armY = AnimMath.lerp(-0.12f, 0.22f, strike) * side * env;
			float armZ = AnimMath.lerp(0.22f, -0.08f, strike) * side * env;
			float torsoPitch = AnimMath.lerp(-0.18f, 0.34f, strike) * env * heavyScale;
			float torsoYaw = AnimMath.lerp(0.18f, -0.22f, strike) * side * env;

			attackArm.add(0.0f, 0.0f, -1.35f * env, armX * w, armY * w, armZ * w);
			out.body.addRotation(torsoPitch * w, torsoYaw * w, 0.0f);
			out.head.addRotation(-torsoPitch * 0.55f * w, -torsoYaw * 0.80f * w, 0.0f);
			out.rootPitch += torsoPitch * 0.25f * w;
			offArmAdd.addRotation(0.32f * strike * env * w * offArmMask, 0.0f, -side * 0.28f * env * w * offArmMask);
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
		float lunge = AnimMath.lerp(-1.2f, -3.2f, strike) * env;
		float armX = AnimMath.lerp(-0.85f, -1.55f, strike) * env;
		float torsoYaw = AnimMath.lerp(0.32f, -0.34f, strike) * side * env;

		attackArm.add(0.0f, 0.0f, lunge * w, armX * w, 0.08f * side * env * w, 0.05f * side * env * w);
		out.body.addRotation(0.12f * env * w, torsoYaw * w, 0.0f);
		out.head.addRotation(-0.05f * env * w, -torsoYaw * 0.85f * w, 0.0f);
		offArmAdd.addRotation(0.35f * strike * env * w * offArmMask, 0.0f, -side * 0.20f * env * w * offArmMask);
	}

	private static void applyUnarmedPunch(
			float strike,
			float env,
			float side,
			float w,
			float offArmMask,
			int combo,
			PartTransform attackArm,
			PartTransform offArmAdd,
			ProceduralPose out
	) {
		// Alternate jab/hook feel based on combo parity.
		float hookBias = (combo % 2 == 1) ? 0.42f : 0.14f;
		float armX = AnimMath.lerp(-0.55f, -1.58f, strike) * env;
		float armY = AnimMath.lerp(-0.15f, hookBias, strike) * side * env;
		float lunge = AnimMath.lerp(-0.4f, -2.5f, strike) * env;
		float torsoYaw = AnimMath.lerp(0.20f, -0.32f, strike) * side * env;

		attackArm.add(0.0f, 0.0f, lunge * w, armX * w, armY * w, 0.06f * side * env * w);
		out.body.addRotation(0.08f * env * w, torsoYaw * w, 0.0f);
		out.head.addRotation(0.0f, -torsoYaw * 0.85f * w, 0.0f);
		offArmAdd.addRotation(-0.32f * env * w * offArmMask, side * 0.25f * env * w * offArmMask, 0.0f);
	}

	private static void applyToolSwing(
			float strike,
			float env,
			float side,
			float w,
			PartTransform attackArm,
			ProceduralPose out
	) {
		// Crisp compact downward arc suitable for rapid mining without excessive torso flailing.
		float armX = AnimMath.lerp(-1.65f, -0.40f, strike) * env;
		float armY = AnimMath.lerp(-0.15f, 0.22f, strike) * side * env;
		float torsoYaw = AnimMath.lerp(0.10f, -0.14f, strike) * side * env;

		attackArm.add(0.0f, 0.0f, -0.7f * env * w, armX * w, armY * w, 0.08f * side * env * w);
		out.body.addRotation(0.07f * env * w, torsoYaw * w, 0.0f);
		out.head.addRotation(0.0f, -torsoYaw * 0.8f * w, 0.0f);
	}

	/**
	 * Maps linear attack progress p in [0, 1] to a snappy combat swing curve in [0, 1]:
	 * brief wind-up, explosive strike acceleration, and smooth damped follow-through.
	 */
	public static float swingCurve(float p) {
		float t = AnimMath.clamp(p, 0.0f, 1.0f);
		if (t < 0.20f) {
			// Slight anticipation pullback before snapping forward.
			float u = t / 0.20f;
			return -0.10f * AnimMath.sin(u * AnimMath.PI);
		}
		float u = (t - 0.20f) / 0.80f;
		// Fast ease-out cubic so strike lands crisply near p = 0.45..0.55.
		float inv = 1.0f - u;
		return 1.0f - inv * inv * inv;
	}
}
