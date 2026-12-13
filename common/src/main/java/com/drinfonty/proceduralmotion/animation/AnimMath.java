package com.drinfonty.proceduralmotion.animation;

/**
 * Pure-Java math helpers for procedural animation (zero Minecraft dependencies).
 */
public final class AnimMath {
	public static final float PI = (float) Math.PI;
	public static final float TWO_PI = (float) (Math.PI * 2.0);
	public static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

	private AnimMath() {
	}

	public static float clamp(float value, float min, float max) {
		if (Float.isNaN(value)) {
			return min;
		}
		return Math.max(min, Math.min(max, value));
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/**
	 * Wraps an angle in degrees to (-180, 180].
	 */
	public static float wrapDegrees(float deg) {
		float v = deg % 360.0f;
		if (v > 180.0f) {
			v -= 360.0f;
		}
		if (v <= -180.0f) {
			v += 360.0f;
		}
		return v;
	}

	/**
	 * Wraps an angle in radians to (-PI, PI].
	 */
	public static float wrapRadians(float rad) {
		float v = rad % TWO_PI;
		if (v > PI) {
			v -= TWO_PI;
		}
		if (v <= -PI) {
			v += TWO_PI;
		}
		return v;
	}

	/**
	 * Frame-rate / tick-rate independent exponential smoothing toward {@code target}.
	 */
	public static float expApproach(float current, float target, float speed, float dt) {
		float alpha = 1.0f - (float) Math.exp(-speed * Math.max(0.0f, dt));
		return lerp(current, target, clamp(alpha, 0.0f, 1.0f));
	}

	public static float smoothstep(float edge0, float edge1, float x) {
		if (edge1 <= edge0) {
			return x >= edge1 ? 1.0f : 0.0f;
		}
		float t = clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	public static float sin(float rad) {
		return (float) Math.sin(rad);
	}

	public static float cos(float rad) {
		return (float) Math.cos(rad);
	}
}
