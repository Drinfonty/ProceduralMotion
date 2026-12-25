package com.drinfonty.proceduralmotion.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExternalPoseBlenderTest {

	@Test
	void vanillaNeutralPoseProducesZeroExternalWeightsAndExactPassthrough() {
		float armWeight = ExternalPoseBlender.detectExternalArmWeight(0.35f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0f, false);
		float bodyWeight = ExternalPoseBlender.detectExternalBodyWeight(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, false);
		float legWeight = ExternalPoseBlender.detectExternalLegWeight(0.0f, 0.0f, 0.0f, 0.0f, 0.0f);

		assertEquals(0.0f, armWeight, 1e-5f);
		assertEquals(0.0f, bodyWeight, 1e-5f);
		assertEquals(0.0f, legWeight, 1e-5f);

		ProceduralPose src = new ProceduralPose();
		src.rightArmOverrideWeight = 0.9f;
		src.legOverrideWeight = 1.0f;
		src.body.yRot = 0.25f;

		ExternalPoseBlender.Weights weights = new ExternalPoseBlender.Weights();
		ProceduralPose out = new ProceduralPose();
		ExternalPoseBlender.blendPose(src, weights, out);

		assertEquals(0.9f, out.rightArmOverrideWeight, 1e-5f);
		assertEquals(1.0f, out.legOverrideWeight, 1e-5f);
		assertEquals(0.25f, out.body.yRot, 1e-5f);
	}

	@Test
	void externalRightArmReachYieldsRightArmWhilePreservingLegsAndLeftArm() {
		// External animator (e.g., Touch'n Motion) reaches right hand toward a button/lever (yaw + reach + offset).
		float rightExt = ExternalPoseBlender.detectExternalArmWeight(-1.45f, -0.45f, 0.20f, 0.5f, 0.0f, -1.2f, false);
		assertTrue(rightExt > 0.85f, "External arm reach should be strongly detected");

		ProceduralPose src = new ProceduralPose();
		src.rightArmOverrideWeight = 1.0f;
		src.leftArmOverrideWeight = 0.9f;
		src.legOverrideWeight = 1.0f;
		src.rightArmAdditive.zRot = 0.20f;

		ExternalPoseBlender.Weights weights = new ExternalPoseBlender.Weights();
		weights.rightArm = rightExt;
		ProceduralPose out = new ProceduralPose();
		ExternalPoseBlender.blendPose(src, weights, out);

		assertTrue(out.rightArmOverrideWeight < 0.15f, "Procedural right arm override should yield to external reach");
		assertEquals(0.9f, out.leftArmOverrideWeight, 1e-5f, "Left arm should remain fully procedurally animated");
		assertEquals(1.0f, out.legOverrideWeight, 1e-5f, "Legs should remain fully procedurally animated");
		assertTrue(out.rightArmAdditive.zRot < 0.10f, "Right arm additive should soften while externally animated");
	}

	@Test
	void externalBodyLeanAttenuatesConflictingTorsoRotation() {
		float bodyExt = ExternalPoseBlender.detectExternalBodyWeight(0.05f, 0.40f, 0.25f, 0.8f, 0.0f, 0.0f, false);
		assertTrue(bodyExt > 0.8f, "External wall-lean torso pose should be detected");

		ProceduralPose src = new ProceduralPose();
		src.body.yRot = 0.30f;
		src.rootRoll = 0.20f;

		ExternalPoseBlender.Weights weights = new ExternalPoseBlender.Weights();
		weights.body = bodyExt;
		ProceduralPose out = new ProceduralPose();
		ExternalPoseBlender.blendPose(src, weights, out);

		assertTrue(out.body.yRot < 0.20f, "Body yaw should soften when external body pose is active");
		assertTrue(out.rootRoll < 0.15f, "Root roll should soften when external body pose is active");
	}
}
