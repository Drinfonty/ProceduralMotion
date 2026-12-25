package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural limb-to-block collision solver:
 * <ul>
 *   <li>Prevents arms and legs from swinging forward or backward into adjacent walls.</li>
 *   <li>Tucks arms and legs cleanly inward when brushing against a left or right wall, and
 *       suppresses root lean/bank into blocking surfaces.</li>
 *   <li>Clamps upward bounce and overhead arm raises under low ceilings.</li>
 * </ul>
 */
public final class LimbCollisionAnimator {
	private static final float LIMB_LENGTH_BLOCKS = 0.75f; // 12 model pixels
	private static final float LIMB_HALF_THICKNESS = 0.22f;

	private float smoothedFront = 1.0f;
	private float smoothedBack = 1.0f;
	private float smoothedRight = 1.0f;
	private float smoothedLeft = 1.0f;
	private float smoothedCeiling = 1.0f;

	public void reset() {
		smoothedFront = 1.0f;
		smoothedBack = 1.0f;
		smoothedRight = 1.0f;
		smoothedLeft = 1.0f;
		smoothedCeiling = 1.0f;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		if (!enabled || mask.overallMask <= 0.01f) {
			reset();
			return;
		}

		// React quickly when approaching a wall (rate 24) and release smoothly when moving away (rate 12).
		smoothedFront = smoothClearance(smoothedFront, input.frontWallClearance, dt);
		smoothedBack = smoothClearance(smoothedBack, input.backWallClearance, dt);
		smoothedRight = smoothClearance(smoothedRight, input.rightWallClearance, dt);
		smoothedLeft = smoothClearance(smoothedLeft, input.leftWallClearance, dt);
		smoothedCeiling = smoothClearance(smoothedCeiling, input.ceilingClearance, dt);

		float w = mask.overallMask;

		// 1. Front & back wall limits: restrict forward (-xRot, -z) and backward (+xRot, +z) limb reach.
		float maxForwardRot = maxPitchForClearance(smoothedFront);
		float maxBackRot = maxPitchForClearance(smoothedBack);
		float frontPress = (1.0f - AnimMath.smoothstep(0.35f, 0.58f, smoothedFront)) * w;
		float backPress = (1.0f - AnimMath.smoothstep(0.35f, 0.58f, smoothedBack)) * w;

		clampLegFrontBack(out.rightLeg, maxForwardRot, maxBackRot, frontPress, backPress);
		clampLegFrontBack(out.leftLeg, maxForwardRot, maxBackRot, frontPress, backPress);

		if (mask.rightArmFreeMask > 0.05f) {
			clampArmFrontBack(out.rightArm, out.rightArmAdditive, maxForwardRot, maxBackRot, frontPress, backPress);
			if (frontPress > 0.01f) {
				out.rightArmAdditive.addPosition(0.0f, 0.0f, 1.1f * frontPress * mask.rightArmFreeMask);
			}
		}
		if (mask.leftArmFreeMask > 0.05f) {
			clampArmFrontBack(out.leftArm, out.leftArmAdditive, maxForwardRot, maxBackRot, frontPress, backPress);
			if (frontPress > 0.01f) {
				out.leftArmAdditive.addPosition(0.0f, 0.0f, 1.1f * frontPress * mask.leftArmFreeMask);
			}
		}

		// Prevent leaning face-first into a wall directly in front (or leaning back into a wall behind).
		if (frontPress > 0.01f && out.rootPitch > 0.0f) {
			out.rootPitch *= (1.0f - frontPress * 0.90f);
		}
		if (backPress > 0.01f && out.rootPitch < 0.0f) {
			out.rootPitch *= (1.0f - backPress * 0.90f);
		}

		// 2. Side wall collision: tuck arm/leg cleanly out of the wall when brushing against a right or left block.
		float rightPress = (1.0f - AnimMath.smoothstep(0.35f, 0.62f, smoothedRight)) * w;
		float leftPress = (1.0f - AnimMath.smoothstep(0.35f, 0.62f, smoothedLeft)) * w;

		if (rightPress > 0.01f) {
			// Right arm sits at x = -5 px (outer sleeve at -7 px = 0.4375 blocks, outside the 0.30-block hitbox).
			// Pull it completely inside the hitbox (+2.35 px) and fold it slightly forward/inward out of the wall.
			if (mask.rightArmFreeMask > 0.05f) {
				float aw = rightPress * mask.rightArmFreeMask;
				if (out.rightArm.zRot > 0.0f) {
					out.rightArm.zRot *= (1.0f - aw);
				}
				if (out.rightArmAdditive.zRot > 0.0f) {
					out.rightArmAdditive.zRot *= (1.0f - aw);
				}
				out.rightArmAdditive.addPosition(2.35f * aw, -0.35f * aw, -1.15f * aw * (1.0f - frontPress));
				out.rightArmAdditive.addRotation(-0.42f * aw * (1.0f - frontPress), 0.14f * aw, -0.18f * aw);
			}
			// Prevent right leg from swinging outward (+zRot) into right wall and nudge slightly inward.
			if (out.rightLeg.zRot > 0.0f) {
				out.rightLeg.zRot *= (1.0f - rightPress);
			}
			out.rightLeg.x += 0.80f * rightPress;
			if (out.rootRoll > 0.0f) {
				out.rootRoll *= (1.0f - rightPress * 0.95f);
			}
		}

		if (leftPress > 0.01f) {
			// Left arm sits at x = +5 px (outer sleeve at +7 px). Pull completely inside the hitbox (-2.35 px).
			if (mask.leftArmFreeMask > 0.05f) {
				float aw = leftPress * mask.leftArmFreeMask;
				if (out.leftArm.zRot < 0.0f) {
					out.leftArm.zRot *= (1.0f - aw);
				}
				if (out.leftArmAdditive.zRot < 0.0f) {
					out.leftArmAdditive.zRot *= (1.0f - aw);
				}
				out.leftArmAdditive.addPosition(-2.35f * aw, -0.35f * aw, -1.15f * aw * (1.0f - frontPress));
				out.leftArmAdditive.addRotation(-0.42f * aw * (1.0f - frontPress), -0.14f * aw, 0.18f * aw);
			}
			// Prevent left leg from swinging outward (-zRot) into left wall and nudge slightly inward.
			if (out.leftLeg.zRot < 0.0f) {
				out.leftLeg.zRot *= (1.0f - leftPress);
			}
			out.leftLeg.x -= 0.80f * leftPress;
			if (out.rootRoll < 0.0f) {
				out.rootRoll *= (1.0f - leftPress * 0.95f);
			}
		}

		// 3. Low ceiling collision: clamp upward bounce & prevent arms from raising into blocks overhead.
		float ceilPress = (1.0f - AnimMath.smoothstep(0.06f, 0.55f, smoothedCeiling)) * w;
		if (ceilPress > 0.01f) {
			float maxUpOffset = Math.max(0.0f, smoothedCeiling - 0.05f);
			if (out.rootYOffset > maxUpOffset) {
				out.rootYOffset = maxUpOffset;
			}
			// Prevent overhead arm raises (< -1.55 rad) from poking through a low ceiling.
			float minOverheadX = AnimMath.lerp(-3.15f, -1.45f, ceilPress);
			if (mask.rightArmFreeMask > 0.05f && out.rightArm.xRot < minOverheadX) {
				out.rightArm.xRot = minOverheadX;
			}
			if (mask.leftArmFreeMask > 0.05f && out.leftArm.xRot < minOverheadX) {
				out.leftArm.xRot = minOverheadX;
			}
		}
	}

	private static float smoothClearance(float current, float target, float dt) {
		float clampedTarget = AnimMath.clamp(target, 0.0f, 1.0f);
		float rate = clampedTarget < current ? 24.0f : 12.0f;
		return AnimMath.expApproach(current, clampedTarget, rate, dt);
	}

	private static float maxPitchForClearance(float clearance) {
		float available = Math.max(0.0f, clearance - LIMB_HALF_THICKNESS);
		float ratio = AnimMath.clamp(available / LIMB_LENGTH_BLOCKS, 0.0f, 1.0f);
		return (float) Math.asin(ratio);
	}

	private static void clampLegFrontBack(
			PartTransform leg,
			float maxForwardRot,
			float maxBackRot,
			float frontPress,
			float backPress
	) {
		if (leg.xRot < -maxForwardRot) {
			leg.xRot = -maxForwardRot;
		} else if (leg.xRot > maxBackRot) {
			leg.xRot = maxBackRot;
		}
		if (frontPress > 0.01f && leg.z < 0.0f) {
			leg.z *= (1.0f - frontPress);
		}
		if (backPress > 0.01f && leg.z > 0.0f) {
			leg.z *= (1.0f - backPress);
		}
	}

	private static void clampArmFrontBack(
			PartTransform arm,
			PartTransform armAdd,
			float maxForwardRot,
			float maxBackRot,
			float frontPress,
			float backPress
	) {
		// Only clamp forward-reaching arm pitches (-1.85..0); leave straight-overhead poses to ceiling check.
		if (arm.xRot > -1.85f && arm.xRot < -maxForwardRot) {
			arm.xRot = -maxForwardRot;
		} else if (arm.xRot > maxBackRot) {
			arm.xRot = maxBackRot;
		}
		if (frontPress > 0.01f && armAdd.xRot < 0.0f) {
			armAdd.xRot *= (1.0f - frontPress);
		}
		if (backPress > 0.01f && armAdd.xRot > 0.0f) {
			armAdd.xRot *= (1.0f - backPress);
		}
		if (frontPress > 0.01f && arm.z < 0.0f) {
			arm.z *= (1.0f - frontPress);
		}
		if (backPress > 0.01f && arm.z > 0.0f) {
			arm.z *= (1.0f - backPress);
		}
	}
}
