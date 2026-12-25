package com.drinfonty.proceduralmotion.animation;

/**
 * Second-order damped harmonic spring for organic landing squash, hurt recoil, and inertia.
 * Uses sub-stepped semi-implicit Euler integration for guaranteed numerical stability even under
 * large dt values.
 */
public final class SpringDamper {
	private float stiffness;
	private float damping;
	private float omega;
	private float dampingRatio;
	private float value;
	private float velocity;

	public SpringDamper(float stiffness, float damping) {
		this.stiffness = Math.max(1.0f, stiffness);
		this.damping = Math.max(0.1f, damping);
		this.omega = (float) Math.sqrt(this.stiffness);
		this.dampingRatio = this.damping / (2.0f * this.omega);
	}

	/**
	 * Creates a spring parameterized by natural frequency (Hz) and damping ratio
	 * (1.0 = critically damped, &lt; 1.0 = lively bounce, &gt; 1.0 = overdamped).
	 */
	public static SpringDamper fromFrequency(float frequencyHz, float dampingRatio) {
		float omega = AnimMath.TWO_PI * Math.max(0.1f, frequencyHz);
		float stiffness = omega * omega;
		float damping = 2.0f * Math.max(0.05f, dampingRatio) * omega;
		return new SpringDamper(stiffness, damping);
	}

	/**
	 * Updates spring frequency and damping ratio in place without resetting current displacement or velocity.
	 */
	public void reconfigure(float frequencyHz, float dampingRatio) {
		this.omega = AnimMath.TWO_PI * Math.max(0.1f, frequencyHz);
		this.stiffness = Math.max(1.0f, this.omega * this.omega);
		this.dampingRatio = Math.max(0.05f, dampingRatio);
		this.damping = Math.max(0.1f, 2.0f * this.dampingRatio * this.omega);
	}

	public void impulse(float deltaVelocity) {
		if (Float.isFinite(deltaVelocity)) {
			this.velocity += deltaVelocity;
		}
	}

	/**
	 * Injects a velocity impulse analytically calibrated so a spring at rest reaches approximately
	 * {@code desiredPeak} displacement before rebounding.
	 */
	public void impulseForPeak(float desiredPeak) {
		if (!Float.isFinite(desiredPeak)) {
			return;
		}
		float peakFactor;
		if (dampingRatio < 0.999f) {
			float zeta = Math.max(0.05f, dampingRatio);
			double decay = Math.exp(-(zeta / Math.sqrt(1.0 - zeta * zeta)) * Math.acos(zeta));
			peakFactor = (float) Math.max(0.15, decay);
		} else {
			peakFactor = 0.36787944f; // 1/e for critically damped
		}
		this.velocity += (desiredPeak * omega) / peakFactor;
	}

	public void reset(float initialValue) {
		this.value = Float.isFinite(initialValue) ? initialValue : 0.0f;
		this.velocity = 0.0f;
	}

	public float step(float target, float dt) {
		float clampedDt = AnimMath.clamp(dt, 0.0f, 0.1f);
		if (clampedDt <= 0.0f) {
			return value;
		}
		int substeps = 4;
		float h = clampedDt / substeps;
		for (int i = 0; i < substeps; i++) {
			float force = (target - value) * stiffness - velocity * damping;
			velocity += force * h;
			value += velocity * h;
		}
		if (!Float.isFinite(value) || !Float.isFinite(velocity)) {
			value = target;
			velocity = 0.0f;
		}
		return value;
	}

	public float getValue() {
		return value;
	}

	public float getVelocity() {
		return velocity;
	}
}
