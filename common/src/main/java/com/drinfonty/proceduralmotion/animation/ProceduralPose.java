package com.drinfonty.proceduralmotion.animation;

/**
 * Complete procedural animation output for a player:
 * <ul>
 *   <li>{@code head}, {@code body}: additive offsets on top of vanilla look/crouch baseline.</li>
 *   <li>{@code rightLeg}, {@code leftLeg}: full procedural leg target blended against vanilla via {@code legOverrideWeight}.</li>
 *   <li>{@code rightArm}, {@code leftArm}: procedural arm target blended against vanilla via {@code rightArmOverrideWeight} / {@code leftArmOverrideWeight},
 *       plus additive offsets ({@code rightArmAdditive}, {@code leftArmAdditive}) that can layer safely on top of neutral/combat poses.</li>
 *   <li>{@code rootPitch}, {@code rootRoll}, {@code rootYOffset}: subtle whole-body grounded lean/bank/squash applied in {@code AvatarRenderer.setupRotations}.</li>
 * </ul>
 */
public final class ProceduralPose {
	public final PartTransform head = new PartTransform();
	public final PartTransform body = new PartTransform();
	public final PartTransform rightArm = new PartTransform();
	public final PartTransform leftArm = new PartTransform();
	public final PartTransform rightArmAdditive = new PartTransform();
	public final PartTransform leftArmAdditive = new PartTransform();
	public final PartTransform rightLeg = new PartTransform();
	public final PartTransform leftLeg = new PartTransform();

	/** 0 = pure vanilla legs, 1 = full procedural directional legs. */
	public float legOverrideWeight;
	/** 0 = pure vanilla right arm, 1 = full procedural right arm (used for locomotion & combat swings). */
	public float rightArmOverrideWeight;
	/** 0 = pure vanilla left arm, 1 = full procedural left arm. */
	public float leftArmOverrideWeight;

	/** Whole-body root pitch in radians (positive = lean forward). */
	public float rootPitch;
	/** Whole-body root roll in radians (positive = bank right). */
	public float rootRoll;
	/** Whole-body vertical offset in blocks (negative = squat/compress down). */
	public float rootYOffset;

	public void zero() {
		head.zero();
		body.zero();
		rightArm.zero();
		leftArm.zero();
		rightArmAdditive.zero();
		leftArmAdditive.zero();
		rightLeg.zero();
		leftLeg.zero();
		legOverrideWeight = 0.0f;
		rightArmOverrideWeight = 0.0f;
		leftArmOverrideWeight = 0.0f;
		rootPitch = 0.0f;
		rootRoll = 0.0f;
		rootYOffset = 0.0f;
	}

	public void copyFrom(ProceduralPose other) {
		head.copyFrom(other.head);
		body.copyFrom(other.body);
		rightArm.copyFrom(other.rightArm);
		leftArm.copyFrom(other.leftArm);
		rightArmAdditive.copyFrom(other.rightArmAdditive);
		leftArmAdditive.copyFrom(other.leftArmAdditive);
		rightLeg.copyFrom(other.rightLeg);
		leftLeg.copyFrom(other.leftLeg);
		legOverrideWeight = other.legOverrideWeight;
		rightArmOverrideWeight = other.rightArmOverrideWeight;
		leftArmOverrideWeight = other.leftArmOverrideWeight;
		rootPitch = other.rootPitch;
		rootRoll = other.rootRoll;
		rootYOffset = other.rootYOffset;
	}

	public void scaleIntensity(float intensity) {
		head.scale(intensity);
		body.scale(intensity);
		rightArm.scale(intensity);
		leftArm.scale(intensity);
		rightArmAdditive.scale(intensity);
		leftArmAdditive.scale(intensity);
		rightLeg.scale(intensity);
		leftLeg.scale(intensity);
		rootPitch *= intensity;
		rootRoll *= intensity;
		rootYOffset *= intensity;
	}

	public void clampSafe() {
		head.clamp(4.0f, 1.35f);
		body.clamp(4.0f, 1.2f);
		rightArm.clamp(5.0f, 2.75f);
		leftArm.clamp(5.0f, 2.75f);
		rightArmAdditive.clamp(4.0f, 1.8f);
		leftArmAdditive.clamp(4.0f, 1.8f);
		rightLeg.clamp(5.0f, 1.85f);
		leftLeg.clamp(5.0f, 1.85f);
		legOverrideWeight = AnimMath.clamp(legOverrideWeight, 0.0f, 1.0f);
		rightArmOverrideWeight = AnimMath.clamp(rightArmOverrideWeight, 0.0f, 1.0f);
		leftArmOverrideWeight = AnimMath.clamp(leftArmOverrideWeight, 0.0f, 1.0f);
		rootPitch = AnimMath.clamp(rootPitch, -0.35f, 0.40f);
		rootRoll = AnimMath.clamp(rootRoll, -0.35f, 0.35f);
		rootYOffset = AnimMath.clamp(rootYOffset, -0.28f, 0.12f);
	}

	public static void lerp(ProceduralPose a, ProceduralPose b, float t, ProceduralPose out) {
		float k = AnimMath.clamp(t, 0.0f, 1.0f);
		PartTransform.lerp(a.head, b.head, k, out.head);
		PartTransform.lerp(a.body, b.body, k, out.body);
		PartTransform.lerp(a.rightArm, b.rightArm, k, out.rightArm);
		PartTransform.lerp(a.leftArm, b.leftArm, k, out.leftArm);
		PartTransform.lerp(a.rightArmAdditive, b.rightArmAdditive, k, out.rightArmAdditive);
		PartTransform.lerp(a.leftArmAdditive, b.leftArmAdditive, k, out.leftArmAdditive);
		PartTransform.lerp(a.rightLeg, b.rightLeg, k, out.rightLeg);
		PartTransform.lerp(a.leftLeg, b.leftLeg, k, out.leftLeg);
		out.legOverrideWeight = AnimMath.lerp(a.legOverrideWeight, b.legOverrideWeight, k);
		out.rightArmOverrideWeight = AnimMath.lerp(a.rightArmOverrideWeight, b.rightArmOverrideWeight, k);
		out.leftArmOverrideWeight = AnimMath.lerp(a.leftArmOverrideWeight, b.leftArmOverrideWeight, k);
		out.rootPitch = AnimMath.lerp(a.rootPitch, b.rootPitch, k);
		out.rootRoll = AnimMath.lerp(a.rootRoll, b.rootRoll, k);
		out.rootYOffset = AnimMath.lerp(a.rootYOffset, b.rootYOffset, k);
	}
}
