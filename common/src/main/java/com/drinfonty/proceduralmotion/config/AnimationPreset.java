package com.drinfonty.proceduralmotion.config;

/**
 * Style presets that reshape procedural movement kinematics and spring physics:
 * <ul>
 *   <li>{@link #DEFAULT}: Balanced, athletic ProceduralMotion feel.</li>
 *   <li>{@link #REALISTIC}: Grounded, weighted human biomechanics with restrained swings and damped suspension.</li>
 *   <li>{@link #CARTOONY}: Snappy, bouncy, exaggerated character motion with lively squash-and-rebound springs.</li>
 * </ul>
 */
public enum AnimationPreset {
	DEFAULT(
			"Default",
			1.00f, // strideRateScale
			1.00f, // strideAmpScale
			1.00f, // legLiftScale
			1.00f, // armSwingScale
			1.00f, // leanScale
			1.00f, // bounceStrengthScale
			3.05f, // bounceFreqHz
			0.56f, // bounceDampingRatio
			1.00f, // stepVariationScale
			1.00f  // poseExaggerationScale
	),
	REALISTIC(
			"Realistic",
			0.92f, // measured, grounded cadence
			0.86f, // controlled natural stride angle
			0.82f, // realistic foot clearance without high-stepping
			0.80f, // understated, relaxed arm swing
			0.82f, // subtle forward lean & curve bank
			0.62f, // heavier, grounded suspension
			2.75f, // slightly lower spring frequency
			0.78f, // higher damping = minimal rebound
			1.15f, // natural human micro-variation
			0.86f  // restrained torso twist & counterbalance
	),
	CARTOONY(
			"Cartoony",
			1.22f, // peppy, brisk cartoon cadence
			1.18f, // big, jaunty strides
			1.34f, // high, energetic step lift
			1.36f, // expressive wide arm swings
			1.40f, // exaggerated sprint lean & curve banking
			1.55f, // extra squash-and-stretch vertical bounce
			3.55f, // snappier elastic spring frequency
			0.38f, // low damping = lively cartoon boing
			0.70f, // punchier rhythmic cadence
			1.24f  // expressive torso twist & counterbalance
	);

	public final String displayName;
	public final float strideRateScale;
	public final float strideAmpScale;
	public final float legLiftScale;
	public final float armSwingScale;
	public final float leanScale;
	public final float bounceStrengthScale;
	public final float bounceFreqHz;
	public final float bounceDampingRatio;
	public final float stepVariationScale;
	public final float poseExaggerationScale;

	AnimationPreset(
			String displayName,
			float strideRateScale,
			float strideAmpScale,
			float legLiftScale,
			float armSwingScale,
			float leanScale,
			float bounceStrengthScale,
			float bounceFreqHz,
			float bounceDampingRatio,
			float stepVariationScale,
			float poseExaggerationScale
	) {
		this.displayName = displayName;
		this.strideRateScale = strideRateScale;
		this.strideAmpScale = strideAmpScale;
		this.legLiftScale = legLiftScale;
		this.armSwingScale = armSwingScale;
		this.leanScale = leanScale;
		this.bounceStrengthScale = bounceStrengthScale;
		this.bounceFreqHz = bounceFreqHz;
		this.bounceDampingRatio = bounceDampingRatio;
		this.stepVariationScale = stepVariationScale;
		this.poseExaggerationScale = poseExaggerationScale;
	}

	public AnimationPreset next() {
		AnimationPreset[] all = values();
		return all[(this.ordinal() + 1) % all.length];
	}

	public static AnimationPreset fromName(String name) {
		if (name == null || name.isBlank()) {
			return DEFAULT;
		}
		for (AnimationPreset preset : values()) {
			if (preset.name().equalsIgnoreCase(name.trim())
					|| preset.displayName.equalsIgnoreCase(name.trim())) {
				return preset;
			}
		}
		return DEFAULT;
	}
}
