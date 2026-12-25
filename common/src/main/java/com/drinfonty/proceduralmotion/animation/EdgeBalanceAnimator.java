package com.drinfonty.proceduralmotion.animation;

/**
 * Procedural edge-balancing &amp; foot-to-ground alignment animator:
 * <ul>
 *   <li>When one foot hangs over an open ledge while the other is on solid ground, pulls the
 *       overhanging foot inward onto the block, shifts torso weight away from the drop, and
 *       flares the arms with a gentle tightrope balance wobble.</li>
 *   <li>When standing across an uneven step/slab/stair edge, adjusts each leg's vertical offset
 *       so both feet visually touch their respective surfaces.</li>
 *   <li>When toes or heels hang over a front/back cliff edge, shifts feet back onto the solid
 *       ledge with a natural counter-lean and arm balance.</li>
 *   <li>When perched on a narrow beam/fence (both sides drop), pulls both feet inward into a
 *       staggered tightrope stance.</li>
 * </ul>
 */
public final class EdgeBalanceAnimator {
	private static final float EDGE_DROP_THRESHOLD = 0.65f;
	private static final float STEP_MIN_DROP = 0.12f;

	private float balanceTime;
	private float rightOverhangWeight;
	private float leftOverhangWeight;
	private float frontOverhangWeight;
	private float backOverhangWeight;
	private float rightStepWeight;
	private float leftStepWeight;
	private float smoothedRightStepDrop;
	private float smoothedLeftStepDrop;

	public void reset() {
		balanceTime = 0.0f;
		rightOverhangWeight = 0.0f;
		leftOverhangWeight = 0.0f;
		frontOverhangWeight = 0.0f;
		backOverhangWeight = 0.0f;
		rightStepWeight = 0.0f;
		leftStepWeight = 0.0f;
		smoothedRightStepDrop = 0.0f;
		smoothedLeftStepDrop = 0.0f;
	}

	public void tickAndApply(
			PlayerMotionInput input,
			ActivityMask mask,
			float horizSpeed,
			float dt,
			boolean enabled,
			ProceduralPose out
	) {
		balanceTime += dt;

		float groundWeight = mask.overallMask * mask.groundMask;
		// Keep leg-to-ground edge placement active while standing, sneaking, and walking
		// (only gently tapering at full sprint so feet stay on ledges while walking along them).
		float legSpeedScale = 1.0f - AnimMath.smoothstep(0.24f, 0.34f, horizSpeed) * 0.45f;
		float activeMask = enabled ? (groundWeight * legSpeedScale) : 0.0f;
		// Tightrope arm/torso wobble is strongest when stationary/creeping and softens while walking.
		float swayScale = 1.0f - AnimMath.smoothstep(0.06f, 0.24f, horizSpeed) * 0.60f;

		boolean rightOverEdge = input.rightFootDrop >= EDGE_DROP_THRESHOLD;
		boolean leftOverEdge = input.leftFootDrop >= EDGE_DROP_THRESHOLD;
		boolean frontOverEdge = input.frontEdgeDrop >= EDGE_DROP_THRESHOLD;
		boolean backOverEdge = input.backEdgeDrop >= EDGE_DROP_THRESHOLD;

		boolean rightOnStep = !rightOverEdge && input.rightFootDrop >= STEP_MIN_DROP;
		boolean leftOnStep = !leftOverEdge && input.leftFootDrop >= STEP_MIN_DROP;

		rightOverhangWeight = AnimMath.expApproach(rightOverhangWeight, rightOverEdge ? activeMask : 0.0f, 10.0f, dt);
		leftOverhangWeight = AnimMath.expApproach(leftOverhangWeight, leftOverEdge ? activeMask : 0.0f, 10.0f, dt);
		frontOverhangWeight = AnimMath.expApproach(frontOverhangWeight, frontOverEdge ? activeMask : 0.0f, 10.0f, dt);
		backOverhangWeight = AnimMath.expApproach(backOverhangWeight, backOverEdge ? activeMask : 0.0f, 10.0f, dt);

		rightStepWeight = AnimMath.expApproach(rightStepWeight, rightOnStep ? activeMask : 0.0f, 10.0f, dt);
		leftStepWeight = AnimMath.expApproach(leftStepWeight, leftOnStep ? activeMask : 0.0f, 10.0f, dt);
		smoothedRightStepDrop = AnimMath.expApproach(smoothedRightStepDrop, rightOnStep ? input.rightFootDrop : 0.0f, 10.0f, dt);
		smoothedLeftStepDrop = AnimMath.expApproach(smoothedLeftStepDrop, leftOnStep ? input.leftFootDrop : 0.0f, 10.0f, dt);

		float totalBalance = Math.max(
				Math.max(rightOverhangWeight, leftOverhangWeight),
				Math.max(frontOverhangWeight, backOverhangWeight)
		);
		if (totalBalance <= 0.005f && rightStepWeight <= 0.005f && leftStepWeight <= 0.005f) {
			return;
		}

		// Gentle organic tightrope balancing sway while perched on an edge.
		float wobble = (AnimMath.sin(balanceTime * 3.4f) * 0.65f + AnimMath.sin(balanceTime * 5.7f) * 0.35f) * swayScale;

		// 1. Side overhang: keep hips in their normal position (tiny shift) and angle legs from the hip
		//    (zRot) so the feet stay on the solid block without detaching the hips.
		if (rightOverhangWeight > 0.005f || leftOverhangWeight > 0.005f) {
			float bothSides = Math.min(rightOverhangWeight, leftOverhangWeight);
			float onlyRight = Math.max(0.0f, rightOverhangWeight - bothSides);
			float onlyLeft = Math.max(0.0f, leftOverhangWeight - bothSides);

			// Right foot over ledge (-X side): angle right leg inward (-zRot moves foot toward +X onto block).
			if (onlyRight > 0.005f) {
				out.rightLeg.add(0.35f * onlyRight, -0.15f * onlyRight * swayScale, 0.20f * onlyRight * swayScale,
						0.08f * onlyRight * swayScale, -0.14f * onlyRight, -0.22f * onlyRight);
				out.leftLeg.add(0.10f * onlyRight, 0.0f, -0.15f * onlyRight * swayScale,
						-0.05f * onlyRight * swayScale, 0.06f * onlyRight, 0.04f * onlyRight);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, onlyRight * 0.90f);

				// Shift torso weight away from the right drop (toward left = -rootRoll).
				out.rootRoll -= (0.09f * swayScale + wobble * 0.03f) * onlyRight;
				out.body.addRotation(0.04f * onlyRight * swayScale, 0.08f * onlyRight * swayScale, -0.06f * onlyRight * swayScale);
				out.head.addRotation(0.0f, 0.0f, (0.07f * swayScale + wobble * 0.02f) * onlyRight);
			}

			// Left foot over ledge (+X side): angle left leg inward (+zRot moves foot toward -X onto block).
			if (onlyLeft > 0.005f) {
				out.leftLeg.add(-0.35f * onlyLeft, -0.15f * onlyLeft * swayScale, 0.20f * onlyLeft * swayScale,
						0.08f * onlyLeft * swayScale, 0.14f * onlyLeft, 0.22f * onlyLeft);
				out.rightLeg.add(-0.10f * onlyLeft, 0.0f, -0.15f * onlyLeft * swayScale,
						-0.05f * onlyLeft * swayScale, -0.06f * onlyLeft, -0.04f * onlyLeft);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, onlyLeft * 0.90f);

				// Shift torso weight away from the left drop (toward right = +rootRoll).
				out.rootRoll += (0.09f * swayScale + wobble * 0.03f) * onlyLeft;
				out.body.addRotation(0.04f * onlyLeft * swayScale, -0.08f * onlyLeft * swayScale, 0.06f * onlyLeft * swayScale);
				out.head.addRotation(0.0f, 0.0f, -(0.07f * swayScale + wobble * 0.02f) * onlyLeft);
			}

			// Narrow beam / fence (both left & right sides drop): angle both feet slightly inward from normal hips.
			if (bothSides > 0.005f) {
				out.rightLeg.add(0.30f * bothSides, 0.0f, -0.25f * bothSides * swayScale,
						-0.08f * bothSides * swayScale, -0.06f * bothSides, -0.12f * bothSides);
				out.leftLeg.add(-0.30f * bothSides, 0.0f, 0.25f * bothSides * swayScale,
						0.08f * bothSides * swayScale, 0.06f * bothSides, 0.12f * bothSides);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, bothSides * 0.90f);

				out.rootRoll += wobble * 0.055f * bothSides;
				out.head.addRotation(0.0f, 0.0f, -wobble * 0.045f * bothSides);
			}
		}

		// 2. Front / Back cliff edge overhang: angle feet gently backward/forward from the hip onto the solid block.
		if (frontOverhangWeight > 0.005f || backOverhangWeight > 0.005f) {
			float onlyFront = Math.max(0.0f, frontOverhangWeight - backOverhangWeight);
			float onlyBack = Math.max(0.0f, backOverhangWeight - frontOverhangWeight);

			if (onlyFront > 0.005f) {
				// Front toes over drop -> angle legs slightly backward (+xRot moves feet toward +Z onto block).
				out.rightLeg.add(0.0f, 0.0f, 0.40f * onlyFront, 0.16f * onlyFront, 0.08f * onlyFront, 0.04f * onlyFront);
				out.leftLeg.add(0.0f, 0.0f, 0.25f * onlyFront, 0.11f * onlyFront, -0.08f * onlyFront, -0.04f * onlyFront);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, onlyFront * 0.85f);

				out.rootPitch -= 0.07f * onlyFront * swayScale;
				out.body.addRotation(-0.06f * onlyFront * swayScale, 0.0f, wobble * 0.025f * onlyFront);
				out.head.addRotation(0.10f * onlyFront * swayScale, 0.0f, 0.0f);
			}

			if (onlyBack > 0.005f) {
				// Heels over drop -> angle legs slightly forward (-xRot moves feet toward -Z onto block).
				out.rightLeg.add(0.0f, 0.0f, -0.40f * onlyBack, -0.16f * onlyBack, 0.06f * onlyBack, 0.04f * onlyBack);
				out.leftLeg.add(0.0f, 0.0f, -0.25f * onlyBack, -0.11f * onlyBack, -0.06f * onlyBack, -0.04f * onlyBack);
				out.legOverrideWeight = Math.max(out.legOverrideWeight, onlyBack * 0.85f);

				out.rootPitch += 0.08f * onlyBack * swayScale;
				out.body.addRotation(0.08f * onlyBack * swayScale, 0.0f, wobble * 0.025f * onlyBack);
				out.head.addRotation(-0.08f * onlyBack * swayScale, 0.0f, 0.0f);
			}
		}

		// 3. Uneven step/slab/stair height: gently extend lower foot while keeping hips naturally placed.
		if (rightStepWeight > 0.005f) {
			float dropPx = AnimMath.clamp(smoothedRightStepDrop, 0.0f, 0.60f) * 4.0f * rightStepWeight;
			out.rightLeg.add(0.0f, dropPx, -0.20f * rightStepWeight * swayScale, -0.08f * rightStepWeight * swayScale, 0.0f, 0.04f * rightStepWeight);
			out.leftLeg.add(0.0f, -dropPx * 0.30f, 0.15f * rightStepWeight * swayScale, 0.06f * rightStepWeight * swayScale, 0.0f, 0.0f);
			out.legOverrideWeight = Math.max(out.legOverrideWeight, rightStepWeight * 0.75f);
		}
		if (leftStepWeight > 0.005f) {
			float dropPx = AnimMath.clamp(smoothedLeftStepDrop, 0.0f, 0.60f) * 4.0f * leftStepWeight;
			out.leftLeg.add(0.0f, dropPx, -0.20f * leftStepWeight * swayScale, -0.08f * leftStepWeight * swayScale, 0.0f, -0.04f * leftStepWeight);
			out.rightLeg.add(0.0f, -dropPx * 0.30f, 0.15f * leftStepWeight * swayScale, 0.06f * leftStepWeight * swayScale, 0.0f, 0.0f);
			out.legOverrideWeight = Math.max(out.legOverrideWeight, leftStepWeight * 0.75f);
		}

		// 4. Balancing arm flare & gentle tightrope wobble when perched on an open edge.
		if (totalBalance > 0.005f) {
			float armFlare = (0.36f * swayScale + wobble * 0.14f) * totalBalance;
			float armPitch = (-0.18f * swayScale + wobble * 0.08f) * totalBalance;
			out.rightArmAdditive.addRotation(
					armPitch * mask.rightArmFreeMask,
					0.0f,
					armFlare * mask.rightArmFreeMask
			);
			out.leftArmAdditive.addRotation(
					(-0.18f * swayScale - wobble * 0.08f) * totalBalance * mask.leftArmFreeMask,
					0.0f,
					-(0.36f * swayScale - wobble * 0.14f) * totalBalance * mask.leftArmFreeMask
			);
		}
	}

	public float getEdgeBalanceWeight() {
		return Math.max(
				Math.max(rightOverhangWeight, leftOverhangWeight),
				Math.max(frontOverhangWeight, backOverhangWeight)
		);
	}
}
