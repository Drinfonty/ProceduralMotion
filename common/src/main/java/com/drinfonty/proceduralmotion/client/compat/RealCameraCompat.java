package com.drinfonty.proceduralmotion.client.compat;

import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Optional zero-dependency runtime compatibility bridge for the <b>Real Camera</b> mod
 * ({@code com.xtracr.realcamera}).
 * <p>
 * Detects whether Real Camera is installed and currently active in first-person for the local
 * player, exposes Real Camera's face-bound rotation so the first-person camera always follows the
 * player's face (including during water dives and 360-degree parkour rolls), and lets Touch'n Motion
 * animate the local player's visible first-person body.
 */
public final class RealCameraCompat {
	private static final double RAD_TO_DEG = Math.toDegrees(1.0);

	private static volatile boolean initialized;
	private static boolean realCameraLoaded;
	private static Method realCameraIsActive;
	private static Field smoothedCameraField;
	private static Method getRotationMethod;
	private static Method getEulerAngleYxzMethod;
	private static Method ikFrameCaptureMethod;
	private static Method drawnRootMethod;

	private RealCameraCompat() {
	}

	public static boolean isRealCameraLoaded() {
		ensureInitialized();
		return realCameraLoaded;
	}

	public static boolean isActiveForLocalPlayer(UUID playerUuid) {
		if (playerUuid == null || !isEnabled()) {
			return false;
		}
		ensureInitialized();
		if (!realCameraLoaded || realCameraIsActive == null) {
			return false;
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null || !playerUuid.equals(client.player.getUUID())) {
			return false;
		}
		try {
			return Boolean.TRUE.equals(realCameraIsActive.invoke(null));
		} catch (Throwable ignored) {
			return false;
		}
	}

	/**
	 * Reads Real Camera's own {@code smoothedCamera.getRotation()} and converts it into Euler angles
	 * using Real Camera's {@code MathUtil.getEulerAngleYXZ}, so the first-person camera always
	 * follows the player's face orientation (even when Real Camera's default target has
	 * {@code bindRotation = false}).
	 */
	public static Vec3 computeFaceEulerAngle() {
		if (!isEnabled() || !ProceduralMotionConfig.get().realCameraFollowFace) {
			return null;
		}
		ensureInitialized();
		if (!realCameraLoaded || smoothedCameraField == null || getRotationMethod == null || getEulerAngleYxzMethod == null) {
			return null;
		}
		try {
			if (!Boolean.TRUE.equals(realCameraIsActive.invoke(null))) {
				return null;
			}
			Object smoothed = smoothedCameraField.get(null);
			if (smoothed == null) {
				return null;
			}
			Object rotObj = getRotationMethod.invoke(smoothed);
			if (!(rotObj instanceof Matrix3f rot)) {
				return null;
			}
			Object eulerObj = getEulerAngleYxzMethod.invoke(null, rot);
			if (!(eulerObj instanceof Vec3 euler)) {
				return null;
			}
			if (!Double.isFinite(euler.x) || !Double.isFinite(euler.y) || !Double.isFinite(euler.z)) {
				return null;
			}
			return euler.multiply(RAD_TO_DEG, -RAD_TO_DEG, RAD_TO_DEG);
		} catch (Throwable ignored) {
			return null;
		}
	}

	/**
	 * Fixes Touch'n Motion's {@code ModelSpace.frame(Entity, PoseStack)} during Real Camera's
	 * {@code computeCamera} vertex-capture pass. Real Camera submits the local player at
	 * {@code (0, 0, 0)} instead of {@code entityPos - camPos}, which otherwise causes Touch'n Motion's
	 * {@code IKFrame.capture(pose, camPos)} to think the player's feet are floating at eye height.
	 * Substituting {@code entity.getPosition(partialTick)} restores exact world coordinates for
	 * Foot IK, wall hands, and block-reach interactions.
	 */
	public static Object captureRealCameraIKFrame(Entity entity, PoseStack poseStack) {
		if (entity == null || poseStack == null || !isActiveForLocalPlayer(entity.getUUID())) {
			return null;
		}
		if (ikFrameCaptureMethod == null) {
			return null;
		}
		try {
			Matrix4f pose = poseStack.last().pose();
			float tx = pose.m30();
			float ty = pose.m31();
			float tz = pose.m32();
			// Only override when poseStack is at local origin (Real Camera's computeCamera pass).
			if (tx * tx + ty * ty + tz * tz > 0.04f) {
				return null;
			}
			Matrix4f matrix = pose;
			if (drawnRootMethod != null) {
				Object rootObj = drawnRootMethod.invoke(null, entity.getUUID());
				if (rootObj instanceof Matrix4f root) {
					matrix = new Matrix4f(pose).mul(root);
				}
			}
			Minecraft client = Minecraft.getInstance();
			float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			Vec3 entityPos = entity.getPosition(partialTick);
			return ikFrameCaptureMethod.invoke(null, matrix, entityPos);
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static boolean isEnabled() {
		ProceduralMotionConfig cfg = ProceduralMotionConfig.get();
		return cfg.enabled && cfg.realCameraCompatEnabled;
	}

	private static void ensureInitialized() {
		if (initialized) {
			return;
		}
		synchronized (RealCameraCompat.class) {
			if (initialized) {
				return;
			}
			try {
				ClassLoader loader = RealCameraCompat.class.getClassLoader();
				Class<?> coreClass = Class.forName("com.xtracr.realcamera.RealCameraCore", false, loader);
				realCameraIsActive = coreClass.getMethod("isActive");
				smoothedCameraField = coreClass.getDeclaredField("smoothedCamera");
				smoothedCameraField.setAccessible(true);

				Class<?> camTransformClass = Class.forName("com.xtracr.realcamera.util.CameraTransform", false, loader);
				getRotationMethod = camTransformClass.getMethod("getRotation");

				Class<?> mathUtilClass = Class.forName("com.xtracr.realcamera.util.MathUtil", false, loader);
				getEulerAngleYxzMethod = mathUtilClass.getMethod("getEulerAngleYXZ", Matrix3f.class);

				try {
					Class<?> ikFrameClass = Class.forName("strm.emfcompat.core.ik.IKFrame", false, loader);
					ikFrameCaptureMethod = ikFrameClass.getMethod("capture", Matrix4f.class, Vec3.class);
					Class<?> drawnClass = Class.forName("strm.touchnmotion.TouchNMotionHook$Drawn", false, loader);
					drawnRootMethod = drawnClass.getDeclaredMethod("root", UUID.class);
					drawnRootMethod.setAccessible(true);
				} catch (Throwable ignored) {
					ikFrameCaptureMethod = null;
					drawnRootMethod = null;
				}

				realCameraLoaded = true;
				System.out.println("[ProceduralMotion] Detected Real Camera; first-person face-following alignment enabled.");
			} catch (Throwable ignored) {
				realCameraLoaded = false;
				realCameraIsActive = null;
				smoothedCameraField = null;
				getRotationMethod = null;
				getEulerAngleYxzMethod = null;
			}
			initialized = true;
		}
	}
}
