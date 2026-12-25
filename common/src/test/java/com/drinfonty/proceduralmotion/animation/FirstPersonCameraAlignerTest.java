package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FirstPersonCameraAlignerTest {

	@Test
	void preservesAnimatedHeadOrientationForFaceFollowingCamera() {
		ProceduralPose src = new ProceduralPose();
		src.rootPitch = 0.24f;
		src.rootRoll = 0.16f;
		src.head.xRot = -0.18f;
		src.head.zRot = -0.12f;
		src.divePitch = 2.60f;

		ProceduralPose aligned = new ProceduralPose();
		FirstPersonCameraAligner.alignForRealCamera(src, aligned);

		assertEquals(src.rootPitch, aligned.rootPitch, 1e-5f);
		assertEquals(src.rootRoll, aligned.rootRoll, 1e-5f);
		assertEquals(src.head.xRot, aligned.head.xRot, 1e-5f);
		assertEquals(src.head.zRot, aligned.head.zRot, 1e-5f);
		assertEquals(src.divePitch, aligned.divePitch, 1e-5f);
	}

	@Test
	void preventsHeadFromDippingBelowTorsoIntoChest() {
		ProceduralPose src = new ProceduralPose();
		src.body.y = 1.2f;
		src.head.y = 2.4f; // Inertial lag dipping head below torso

		ProceduralPose aligned = new ProceduralPose();
		FirstPersonCameraAligner.alignForRealCamera(src, aligned);

		assertTrue(aligned.head.y <= aligned.body.y + 0.15f + 1e-4f,
				"Head Y should stay above torso top so Real Camera never clips into chest");
	}

	@Test
	void parkourRollPreservesSomersaultWhileClearingKnees() {
		ProceduralPose src = new ProceduralPose();
		src.somersaultAngle = AnimMath.PI;
		src.body.y = 3.2f;
		src.head.y = 4.2f;
		src.head.xRot = 0.95f;

		ProceduralPose aligned = new ProceduralPose();
		FirstPersonCameraAligner.alignForRealCamera(src, aligned);

		assertEquals(AnimMath.PI, aligned.somersaultAngle, 1e-5f);
		assertTrue(aligned.head.xRot <= 0.35f, "Parkour roll chin-tuck should soften so camera stays clear of knees");
		assertTrue(aligned.head.y <= aligned.body.y + 0.15f + 1e-4f);
		assertTrue(aligned.head.z <= -1.2f);
	}

	@Test
	void stableModeCounterStabilizesRootPitchAndRollForEasierAiming() {
		ProceduralPose src = new ProceduralPose();
		src.rootPitch = 0.24f;
		src.rootRoll = 0.16f;
		src.head.xRot = -0.18f;
		src.head.zRot = -0.12f;
		src.head.yRot = 0.30f;

		ProceduralPose aligned = new ProceduralPose();
		FirstPersonCameraAligner.alignForRealCamera(src, aligned, false);

		assertTrue(Math.abs(aligned.rootPitch + aligned.head.xRot) < 0.02f);
		assertTrue(Math.abs(aligned.rootRoll + aligned.head.zRot) < 0.02f);
		assertTrue(Math.abs(aligned.head.yRot) <= 0.10f);
	}
}
