package com.drinfonty.proceduralmotion.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProceduralMotionConfigTest {

	@Test
	void roundTripsJsonAndClampsIntensity(@TempDir Path tempDir) {
		File configFile = tempDir.resolve("proceduralmotion.json").toFile();
		ProceduralMotionConfig cfg = new ProceduralMotionConfig();
		cfg.enabled = false;
		cfg.animationIntensity = 9.0f; // above max -> should clamp to 1.5
		cfg.turningEnabled = false;
		cfg.animateOtherPlayers = false;
		cfg.save(configFile);

		ProceduralMotionConfig loaded = ProceduralMotionConfig.load(configFile);
		assertFalse(loaded.enabled);
		assertEquals(ProceduralMotionConfig.MAX_INTENSITY, loaded.animationIntensity, 1e-5f);
		assertFalse(loaded.turningEnabled);
		assertFalse(loaded.animateOtherPlayers);
		assertTrue(loaded.locomotionEnabled);

		loaded.resetToDefaults();
		assertTrue(loaded.enabled);
		assertEquals(1.0f, loaded.animationIntensity, 1e-5f);
		assertTrue(loaded.turningEnabled);
		assertTrue(loaded.animateOtherPlayers);
	}
}
