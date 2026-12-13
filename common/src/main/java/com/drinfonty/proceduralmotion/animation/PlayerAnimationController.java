package com.drinfonty.proceduralmotion.animation;

import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;

/**
 * Per-player stateful procedural animation controller.
 * Ticked at fixed 20 Hz ({@code dt = 0.05s}), stores {@code prevPose} and {@code currPose},
 * and interpolates cleanly at render time via {@link #sample(float, ProceduralPose)}.
 */
public final class PlayerAnimationController {
	public static final float TICK_DT = 0.05f;
	private static final double TELEPORT_DIST_SQ = 9.0; // > 3 blocks in 1 tick => teleport reset

	private final ActivityMask activityMask = new ActivityMask();
	private final LocomotionAnimator locomotion = new LocomotionAnimator();
	private final TurningAnimator turning = new TurningAnimator();
	private final AirborneAnimator airborne = new AirborneAnimator();
	private final DamageAnimator damage = new DamageAnimator();
	private final CombatAnimator combat = new CombatAnimator();

	private final ProceduralPose prevPose = new ProceduralPose();
	private final ProceduralPose currPose = new ProceduralPose();

	private double prevX;
	private double prevY;
	private double prevZ;
	private boolean initialized;
	private long lastSeenTick;

	public void tick(PlayerMotionInput input, ProceduralMotionConfig config, long worldTick) {
		lastSeenTick = worldTick;

		float dx = 0.0f;
		float dy = 0.0f;
		float dz = 0.0f;

		if (!initialized) {
			resetPosition(input);
		} else {
			double ddx = input.x - prevX;
			double ddy = input.y - prevY;
			double ddz = input.z - prevZ;
			double distSq = ddx * ddx + ddy * ddy + ddz * ddz;
			if (distSq > TELEPORT_DIST_SQ || !Double.isFinite(distSq)) {
				resetPosition(input);
			} else {
				dx = (float) ddx;
				dy = (float) ddy;
				dz = (float) ddz;
				prevX = input.x;
				prevY = input.y;
				prevZ = input.z;
			}
		}

		prevPose.copyFrom(currPose);
		currPose.zero();

		activityMask.update(input, TICK_DT);

		if (!config.enabled) {
			return;
		}

		// Layer 1: Directional locomotion & idle breathing
		locomotion.tickAndApply(
				input,
				activityMask,
				dx,
				dz,
				TICK_DT,
				config.locomotionEnabled,
				config.idleBreathingEnabled,
				currPose
		);

		// Layer 2: In-place pivot turning & running curve bank
		turning.tickAndApply(
				input,
				activityMask,
				locomotion.getSmoothedSpeed(),
				TICK_DT,
				config.turningEnabled,
				currPose
		);

		// Layer 3: Jump launch/lunge, freefall & landing spring compression
		airborne.tickAndApply(
				input,
				activityMask,
				dy,
				locomotion.getSmoothedForward(),
				TICK_DT,
				config.fallingEnabled,
				currPose
		);

		// Layer 4: Directional hurt recoil & flinch
		damage.tickAndApply(
				input,
				activityMask,
				airborne,
				TICK_DT,
				config.damageEnabled,
				currPose
		);

		// Layer 5: Combat combos, thrust, punches, combat stance & shield bracing
		combat.tickAndApply(
				input,
				activityMask,
				dy,
				TICK_DT,
				config.combatEnabled,
				currPose
		);

		if (config.animationIntensity != 1.0f) {
			currPose.scaleIntensity(config.animationIntensity);
		}
		currPose.clampSafe();
	}

	public void sample(float partialTick, ProceduralPose out) {
		ProceduralPose.lerp(prevPose, currPose, partialTick, out);
	}

	public ProceduralPose getCurrentPose() {
		return currPose;
	}

	public long getLastSeenTick() {
		return lastSeenTick;
	}

	private void resetPosition(PlayerMotionInput input) {
		prevX = input.x;
		prevY = input.y;
		prevZ = input.z;
		initialized = true;
		activityMask.reset(input);
		locomotion.reset();
		turning.reset(input.bodyYaw);
		airborne.reset();
		damage.reset();
		combat.reset();
		prevPose.zero();
		currPose.zero();
	}
}
