package com.drinfonty.proceduralmotion.animation;

/**
 * Pure-Java pose aligner for first-person body-camera mods (such as <b>Real Camera</b>).
 * <p>
 * Supports two modes controlled by {@code realCameraFollowFace}:
 * <ul>
 *   <li><b>Follow Face ({@code true})</b>: preserves full animated head orientation (leans, dives,
 *       and 360-degree parkour rolls) while keeping the camera clear of the chest and knees.</li>
 *   <li><b>Stable ({@code false})</b>: counter-stabilizes 100% of {@code rootPitch}/{@code rootRoll}
 *       on {@code head} and damps cosmetic yaw wobble for easier first-person aiming and gameplay.</li>
 * </ul>
 */
public final class FirstPersonCameraAligner {
	private FirstPersonCameraAligner() {
	}

	public static void alignForRealCamera(ProceduralPose source, ProceduralPose out) {
		alignForRealCamera(source, out, true);
	}

	public static void alignForRealCamera(ProceduralPose source, ProceduralPose out, boolean followFace) {
		out.copyFrom(source);

		// Keep head cleanly above/flush with the top of the torso so the camera never clips into the chest.
		if (out.head.y > out.body.y + 0.15f) {
			out.head.y = out.body.y + 0.15f;
		}

		// During 360-degree parkour rolls, soften extreme chin-into-knees pitch and keep the face
		// slightly forward of the curled knees so the rolling camera stays unobstructed.
		if (out.somersaultAngle > 0.05f) {
			out.head.xRot = AnimMath.clamp(out.head.xRot, -0.35f, 0.35f);
			out.head.z = Math.min(out.head.z, -1.2f);
		}

		if (followFace) {
			return;
		}

		// Stable mode: counter-stabilize root pitch/roll and damp head yaw wobble for steady aim.
		if (out.somersaultAngle > 0.05f || out.divePitch > 0.05f) {
			out.head.xRot = AnimMath.clamp(out.head.xRot * 0.20f, -0.25f, 0.25f);
			out.head.yRot *= 0.20f;
			out.head.zRot = -out.rootRoll;
			return;
		}

		float residualPitch = source.head.xRot + source.rootPitch;
		float residualRoll = source.head.zRot + source.rootRoll;
		out.head.xRot = -out.rootPitch + AnimMath.clamp(residualPitch * 0.15f, -0.08f, 0.08f);
		out.head.zRot = -out.rootRoll + AnimMath.clamp(residualRoll * 0.15f, -0.06f, 0.06f);
		out.head.yRot = AnimMath.clamp(source.head.yRot * 0.25f, -0.10f, 0.10f);
	}
}
