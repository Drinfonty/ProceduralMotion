package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural directional damage &amp; flinch animator.
 * Detects client-side {@code hurtTime} onset, resolves local hit direction from {@code hurtDirDegrees}
 * (falling back to knockback delta if environmental), and drives damped recoil springs on torso,
 * head, arms, and stance.
 */
public final class DamageAnimator {
	private int prevHurtTime;
	private final SpringDamper pitchRecoil = SpringDamper.fromFrequency(4.2f, 0.65f);
	private final SpringDamper rollRecoil = SpringDamper.fromFrequency(4.2f, 0.65f);
	private final SpringDamper flinchSpring = SpringDamper.fromFrequency(4.5f, 0.72f);

	public void reset() {
		prevHurtTime = 0;
		pitchRecoil.reset(0.0f);
		rollRecoil.reset(0.0f);
		flinchSpring.reset(0.0f);
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			AirborneAnimator airborneAnimator,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		tickAndApply(input, mask, airborneAnimator, null, 0.0f, dt, enabled, out);
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			AirborneAnimator airborneAnimator,
			BounceAnimator bounceAnimator,
			float damageTakenHp,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		boolean hitStarted = input.hurtTime > 0
				&& (input.hurtTime > prevHurtTime || (input.hurtDuration > 0 && input.hurtTime == input.hurtDuration && prevHurtTime == 0));
		prevHurtTime = input.hurtTime;

		if (hitStarted && enabled && !input.deadOrDying) {
			float dmgScale = 1.0f + AnimMath.clamp(damageTakenHp / 12.0f, 0.0f, 0.75f);
			// If damage coincides with a landing impact (including 1-3 tick server sync grace window),
			// route into landing kneel/squish/roll + bounce instead of unnatural backward knockback snap.
			if (airborneAnimator != null && airborneAnimator.isWithinLandingDamageWindow()) {
				float effectiveDmg = damageTakenHp > 0.0f ? damageTakenHp : 1.0f;
				airborneAnimator.applyLandingDamage(effectiveDmg);
				if (bounceAnimator != null) {
					bounceAnimator.injectImpact(0.28f + AnimMath.clamp(effectiveDmg / 12.0f, 0.0f, 0.65f));
				}
				flinchSpring.impulseForPeak(0.45f * dmgScale);
			} else {
				// Vanilla LivingEntity.getHurtDir() returns angle in degrees relative to entity yaw:
				// 0 = hit from front, 90 = hit from left, -90 = hit from right, 180 = hit from back.
				float dirRad = input.hurtDirDegrees * AnimMath.DEG_TO_RAD;
				float fromFront = AnimMath.cos(dirRad); // +1 = front hit -> recoil backward (-xRot)
				float fromLeft = AnimMath.sin(dirRad);  // +1 = left hit  -> recoil right (+zRot)

				pitchRecoil.impulseForPeak(-fromFront * 0.42f * dmgScale);
				rollRecoil.impulseForPeak(fromLeft * 0.38f * dmgScale);
				flinchSpring.impulseForPeak(0.65f * dmgScale);
			}
		}

		float pitch = pitchRecoil.step(0.0f, dt);
		float roll = rollRecoil.step(0.0f, dt);
		float flinch = Math.max(0.0f, flinchSpring.step(0.0f, dt));

		if (!enabled || mask.overallMask <= 0.01f) {
			return;
		}

		float w = mask.overallMask;
		if (Math.abs(pitch) > 0.005f || Math.abs(roll) > 0.005f || flinch > 0.005f) {
			float clampedPitch = AnimMath.clamp(pitch, -0.55f, 0.55f) * w;
			float clampedRoll = AnimMath.clamp(roll, -0.50f, 0.50f) * w;
			float clampedFlinch = AnimMath.clamp(flinch, 0.0f, 1.0f) * w;

			// Torso & head recoil away from the hit vector.
			out.body.addRotation(clampedPitch * 0.52f, clampedRoll * 0.35f, clampedRoll * 0.30f);
			out.rootPitch += clampedPitch * 0.25f;
			out.rootRoll += clampedRoll * 0.24f;
			out.head.addRotation(clampedPitch * 0.72f, -clampedRoll * 0.25f, clampedRoll * 0.45f);

			// Defensive arm flinch (respects arm freedom masks).
			out.rightArmAdditive.addRotation(
					(-0.28f * clampedFlinch + clampedPitch * 0.25f) * mask.rightArmFreeMask,
					0.0f,
					(0.24f * clampedFlinch + clampedRoll * 0.20f) * mask.rightArmFreeMask
			);
			out.leftArmAdditive.addRotation(
					(-0.28f * clampedFlinch + clampedPitch * 0.25f) * mask.leftArmFreeMask,
					0.0f,
					(-0.24f * clampedFlinch + clampedRoll * 0.20f) * mask.leftArmFreeMask
			);

			// Subtle micro-stagger brace on legs.
			out.rightLeg.addRotation(clampedPitch * 0.18f, 0.0f, clampedRoll * 0.12f);
			out.leftLeg.addRotation(-clampedPitch * 0.14f, 0.0f, clampedRoll * 0.12f);
		}
	}

	public float getPitchRecoil() {
		return pitchRecoil.getValue();
	}

	public float getRollRecoil() {
		return rollRecoil.getValue();
	}
}
