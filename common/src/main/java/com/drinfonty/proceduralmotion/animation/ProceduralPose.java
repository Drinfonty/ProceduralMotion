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
	/** Whole-body vertical offset in blocks (negative = squat/kneel down). */
	public float rootYOffset;
	/** Forward somersault angle in radians [0, 2*PI] for parkour landing rolls. */
	public float somersaultAngle;
	/** Forward head-first dive pitch in radians [0, 3.0] pivoted around body center when diving into water. */
	public float divePitch;

	/** Held-item local pitch/roll overrides in radians (aligns blade flat along slashes or along arm in combat mode). */
	public float rightItemPitch;
	public float rightItemRoll;
	public float leftItemPitch;
	public float leftItemRoll;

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
		somersaultAngle = 0.0f;
		divePitch = 0.0f;
		rightItemPitch = 0.0f;
		rightItemRoll = 0.0f;
		leftItemPitch = 0.0f;
		leftItemRoll = 0.0f;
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
		somersaultAngle = other.somersaultAngle;
		divePitch = other.divePitch;
		rightItemPitch = other.rightItemPitch;
		rightItemRoll = other.rightItemRoll;
		leftItemPitch = other.leftItemPitch;
		leftItemRoll = other.leftItemRoll;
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
		// Do not scale somersaultAngle or blade alignment angles so geometry stays accurate.
	}

	public void clampSafe() {
		head.clamp(4.5f, 1.45f);
		body.clamp(4.5f, 1.35f);
		rightArm.clamp(5.5f, 3.25f);
		leftArm.clamp(5.5f, 3.25f);
		rightArmAdditive.clamp(4.5f, 1.85f);
		leftArmAdditive.clamp(4.5f, 1.85f);
		rightLeg.clamp(7.5f, 2.20f);
		leftLeg.clamp(7.5f, 2.20f);
		legOverrideWeight = AnimMath.clamp(legOverrideWeight, 0.0f, 1.0f);
		rightArmOverrideWeight = AnimMath.clamp(rightArmOverrideWeight, 0.0f, 1.0f);
		leftArmOverrideWeight = AnimMath.clamp(leftArmOverrideWeight, 0.0f, 1.0f);
		rootPitch = AnimMath.clamp(rootPitch, -0.35f, 0.45f);
		rootRoll = AnimMath.clamp(rootRoll, -0.38f, 0.38f);
		rootYOffset = AnimMath.clamp(rootYOffset, -0.48f, 0.16f);
		somersaultAngle = AnimMath.clamp(somersaultAngle, 0.0f, AnimMath.TWO_PI);
		divePitch = AnimMath.clamp(divePitch, 0.0f, 3.0f);
		rightItemPitch = AnimMath.clamp(rightItemPitch, -1.8f, 1.8f);
		rightItemRoll = AnimMath.clamp(rightItemRoll, -1.8f, 1.8f);
		leftItemPitch = AnimMath.clamp(leftItemPitch, -1.8f, 1.8f);
		leftItemRoll = AnimMath.clamp(leftItemRoll, -1.8f, 1.8f);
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
		out.divePitch = AnimMath.lerp(a.divePitch, b.divePitch, k);
		out.rightItemPitch = AnimMath.lerp(a.rightItemPitch, b.rightItemPitch, k);
		out.rightItemRoll = AnimMath.lerp(a.rightItemRoll, b.rightItemRoll, k);
		out.leftItemPitch = AnimMath.lerp(a.leftItemPitch, b.leftItemPitch, k);
		out.leftItemRoll = AnimMath.lerp(a.leftItemRoll, b.leftItemRoll, k);
		// Avoid backward snap when somersault resets from ~2*PI back to 0.
		if (a.somersaultAngle > AnimMath.PI && b.somersaultAngle < 0.5f) {
			out.somersaultAngle = AnimMath.lerp(a.somersaultAngle, AnimMath.TWO_PI, k) % AnimMath.TWO_PI;
		} else {
			out.somersaultAngle = AnimMath.lerp(a.somersaultAngle, b.somersaultAngle, k);
		}
	}
}
