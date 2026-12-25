package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.drinfonty.proceduralmotion.config.AnimationPreset;
import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;
import java.io.File;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AnimationPresetTest {

	@Test
	void presetCyclingAndParsingRoundTrip() {
		assertEquals(AnimationPreset.REALISTIC, AnimationPreset.DEFAULT.next());
		assertEquals(AnimationPreset.CARTOONY, AnimationPreset.REALISTIC.next());
		assertEquals(AnimationPreset.DEFAULT, AnimationPreset.CARTOONY.next());

		assertEquals(AnimationPreset.REALISTIC, AnimationPreset.fromName("realistic"));
		assertEquals(AnimationPreset.CARTOONY, AnimationPreset.fromName("Cartoony"));
		assertEquals(AnimationPreset.DEFAULT, AnimationPreset.fromName("unknown"));
		assertEquals(AnimationPreset.DEFAULT, AnimationPreset.fromName(null));
	}

	@Test
	void configPersistsAnimationPresetToJson(@TempDir Path tempDir) {
		File configFile = tempDir.resolve("proceduralmotion.json").toFile();
		ProceduralMotionConfig saved = new ProceduralMotionConfig();
		saved.animationPreset = AnimationPreset.CARTOONY;
		saved.save(configFile);

		ProceduralMotionConfig loaded = ProceduralMotionConfig.load(configFile);
		assertEquals(AnimationPreset.CARTOONY, loaded.animationPreset);

		loaded.resetToDefaults();
		assertEquals(AnimationPreset.DEFAULT, loaded.animationPreset);
	}

	@Test
	void presetsProduceDistinctMovementStyles() {
		float realisticLift = measurePeakRunningLift(AnimationPreset.REALISTIC);
		float defaultLift = measurePeakRunningLift(AnimationPreset.DEFAULT);
		float cartoonyLift = measurePeakRunningLift(AnimationPreset.CARTOONY);

		assertTrue(realisticLift < defaultLift,
				"Realistic preset should have more restrained leg lift than Default");
		assertTrue(defaultLift < cartoonyLift,
				"Cartoony preset should have higher, more expressive leg lift than Default");
	}

	private static float measurePeakRunningLift(AnimationPreset preset) {
		PlayerAnimationController controller = new PlayerAnimationController();
		ProceduralMotionConfig config = new ProceduralMotionConfig();
		config.animationPreset = preset;

		PlayerMotionInput input = new PlayerMotionInput();
		input.onGround = true;
		input.sprinting = true;
		input.bodyYaw = 0.0f;
		input.headYaw = 0.0f;

		float maxLift = 0.0f;
		for (int tick = 0; tick < 30; tick++) {
			input.z = tick * 0.285;
			controller.tick(input, config, tick);
			ProceduralPose pose = controller.getCurrentPose();
			maxLift = Math.max(maxLift, Math.max(-pose.rightLeg.y, -pose.leftLeg.y));
		}
		return maxLift;
	}
}
