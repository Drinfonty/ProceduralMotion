package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpringDamperTest {

	@Test
	void convergesToTargetAfterImpulse() {
		SpringDamper spring = SpringDamper.fromFrequency(4.0f, 0.7f);
		spring.impulseForPeak(0.5f);

		float peak = 0.0f;
		for (int i = 0; i < 150; i++) {
			float v = spring.step(0.0f, 0.01f);
			peak = Math.max(peak, v);
			assertTrue(Float.isFinite(v), "Spring value must remain finite");
		}

		assertTrue(peak > 0.40f && peak < 0.65f, "Calibrated impulse should deflect spring near target peak, got " + peak);
		assertEquals(0.0f, spring.getValue(), 0.01f, "Spring should settle back to target");
	}

	@Test
	void remainsStableUnderLargeDeltaTime() {
		SpringDamper spring = SpringDamper.fromFrequency(6.0f, 0.6f);
		spring.impulse(10.0f);

		for (int i = 0; i < 30; i++) {
			float v = spring.step(0.0f, 5.0f);
			assertTrue(Float.isFinite(v));
			assertTrue(Math.abs(v) < 50.0f);
		}
	}

	@Test
	void resetClearsPositionAndVelocity() {
		SpringDamper spring = SpringDamper.fromFrequency(3.0f, 0.8f);
		spring.impulse(5.0f);
		spring.step(0.0f, 0.05f);

		spring.reset(0.0f);
		assertEquals(0.0f, spring.getValue(), 1e-6f);
		assertEquals(0.0f, spring.getVelocity(), 1e-6f);
	}
}
