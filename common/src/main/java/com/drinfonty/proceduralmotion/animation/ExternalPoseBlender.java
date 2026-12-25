package com.drinfonty.proceduralmotion.animation;

/**
 * Pure-Java pose blending utility for external animation bridges (such as Touch'n Motion / EMF).
 * <p>
 * When an external animator is actively posing one or more limbs (for example, reaching a hand
 * toward a button/lever/chest or leaning a shoulder against a wall), this blender smoothly yields
 * ProceduralMotion's conflicting overrides on those specific limbs while keeping ProceduralMotion's
 * locomotion, turning, bounce, and idle animations running on all remaining limbs.
 */
public final class ExternalPoseBlender {
	private ExternalPoseBlender() {
	}

	public static final class Weights {
		/** [0, 1] how strongly an external animator owns the right arm. */
		public float rightArm;
		/** [0, 1] how strongly an external animator owns the left arm. */
		public float leftArm;
		/** [0, 1] how strongly an external animator owns the torso/body. */
		public float body;
		/** [0, 1] how strongly an external animator owns the legs. */
		public float legs;

		public void zero() {
			rightArm = 0.0f;
			leftArm = 0.0f;
			body = 0.0f;
			legs = 0.0f;
		}

		public boolean isAnyActive() {
			return rightArm > 0.005f || leftArm > 0.005f || body > 0.005f || legs > 0.005f;
		}
	}

	/**
	 * Estimates whether an external animator (such as Touch'n Motion / EMF) has posed an arm away
	 * from vanilla's neutral/locomotion baseline (via non-vanilla yaw, large roll, or pivot shift).
	 */
	public static float detectExternalArmWeight(
			float rotX,
			float rotY,
			float rotZ,
			float offsetX,
			float offsetY,
			float offsetZ,
			boolean swinging
	) {
		if (swinging) {
			return 0.0f;
		}
		// Vanilla idle/walk arms keep yRot == 0, |zRot| <= ~0.12 (idle sway), and zero pivot offset.
		float yawSignal = AnimMath.smoothstep(0.08f, 0.35f, Math.abs(rotY));
		float rollSignal = AnimMath.smoothstep(0.18f, 0.55f, Math.abs(rotZ));
		float offsetMag = (float) Math.sqrt(offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ);
		float offsetSignal = AnimMath.smoothstep(0.35f, 1.40f, offsetMag);
		// Reaching straight out/up when not walking is also a strong signal (|rotX| > 0.95 rad).
		float reachSignal = AnimMath.smoothstep(0.95f, 1.55f, Math.abs(rotX));
		return AnimMath.clamp(Math.max(Math.max(yawSignal, rollSignal), Math.max(offsetSignal, reachSignal)), 0.0f, 1.0f);
	}

	/**
	 * Estimates whether an external animator has posed the torso/body away from vanilla's baseline.
	 */
	public static float detectExternalBodyWeight(
			float rotX,
			float rotY,
			float rotZ,
			float offsetX,
			float offsetY,
			float offsetZ,
			boolean crouching
	) {
		float expectedX = crouching ? 0.5f : 0.0f;
		float pitchSignal = AnimMath.smoothstep(0.15f, 0.45f, Math.abs(rotX - expectedX));
		float yawSignal = AnimMath.smoothstep(0.10f, 0.35f, Math.abs(rotY));
		float rollSignal = AnimMath.smoothstep(0.08f, 0.30f, Math.abs(rotZ));
		float offsetMag = (float) Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
		float offsetSignal = AnimMath.smoothstep(0.35f, 1.25f, offsetMag);
		return AnimMath.clamp(Math.max(Math.max(pitchSignal, yawSignal), Math.max(rollSignal, offsetSignal)), 0.0f, 1.0f);
	}

	/**
	 * Estimates whether an external animator has posed a leg away from vanilla's baseline
	 * (vanilla legs only animate xRot, never yRot, zRot, or pivot offsets).
	 */
	public static float detectExternalLegWeight(
			float rotY,
			float rotZ,
			float offsetX,
			float offsetY,
			float offsetZ
	) {
		float yawSignal = AnimMath.smoothstep(0.08f, 0.30f, Math.abs(rotY));
		float rollSignal = AnimMath.smoothstep(0.08f, 0.30f, Math.abs(rotZ));
		float offsetMag = (float) Math.sqrt(offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ);
		float offsetSignal = AnimMath.smoothstep(0.35f, 1.20f, offsetMag);
		return AnimMath.clamp(Math.max(Math.max(yawSignal, rollSignal), offsetSignal), 0.0f, 1.0f);
	}

	/**
	 * Produces a blended {@link ProceduralPose} that yields conflicting overrides on externally
	 * animated limbs while preserving ProceduralMotion on all remaining limbs.
	 */
	public static void blendPose(ProceduralPose source, Weights weights, ProceduralPose out) {
		out.copyFrom(source);
		if (weights == null || !weights.isAnyActive()) {
			return;
		}

		float rExt = AnimMath.clamp(weights.rightArm, 0.0f, 1.0f);
		if (rExt > 0.005f) {
			out.rightArmOverrideWeight *= (1.0f - rExt);
			out.rightArmAdditive.scale(1.0f - 0.65f * rExt);
		}

		float lExt = AnimMath.clamp(weights.leftArm, 0.0f, 1.0f);
		if (lExt > 0.005f) {
			out.leftArmOverrideWeight *= (1.0f - lExt);
			out.leftArmAdditive.scale(1.0f - 0.65f * lExt);
		}

		float bExt = AnimMath.clamp(weights.body, 0.0f, 1.0f);
		if (bExt > 0.005f) {
			out.body.scale(1.0f - 0.55f * bExt);
			out.rootPitch *= (1.0f - 0.50f * bExt);
			out.rootRoll *= (1.0f - 0.50f * bExt);
		}

		float legExt = AnimMath.clamp(weights.legs, 0.0f, 1.0f);
		if (legExt > 0.005f) {
			out.legOverrideWeight *= (1.0f - legExt);
			out.rightLeg.scale(1.0f - 0.50f * legExt);
			out.leftLeg.scale(1.0f - 0.50f * legExt);
		}
	}
}
