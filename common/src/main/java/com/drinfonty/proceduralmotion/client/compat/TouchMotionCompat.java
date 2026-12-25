package com.drinfonty.proceduralmotion.client.compat;

import com.drinfonty.proceduralmotion.animation.ExternalPoseBlender;
import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/**
 * Optional zero-dependency runtime compatibility bridge for <b>Touch'n Motion</b> and
 * <b>EMF (Entity Model Features)</b>.
 * <p>
 * Provides two layers of seamless interoperability:
 * <ol>
 *   <li><b>External pose yielding</b>: when EMF / external model animators have posed a limb before
 *       ProceduralMotion runs, smoothly yields conflicting ProceduralMotion overrides on that limb.</li>
 *   <li><b>Direct Touch'n Motion stage bridge (no EMF resource pack required)</b>: when Touch'n Motion
 *       is installed, invokes Touch'n Motion's own {@code SUPPORT}, {@code TorsoLean}, {@code REACH},
 *       and {@code HANDS} stages directly on the vanilla {@link HumanoidModel} right after
 *       ProceduralMotion applies — skipping Touch'n Motion's {@code LEGS} (Foot IK) stage so
 *       ProceduralMotion's legs remain clean and crisp while Touch'n Motion's wall-hands, block reach,
 *       fence/table lean, and interaction gestures play natively alongside ProceduralMotion.</li>
 * </ol>
 */
public final class TouchMotionCompat {
	private static final String[] TOUCH_MOTION_MOD_IDS = {
			"touch_n_motion",
			"touch_and_motion",
			"touchnmotion",
			"touchandmotion"
	};
	private static final String[] EMF_MOD_IDS = {
			"entity_model_features",
			"emf",
			"emf_compat",
			"emfcompat"
	};
	private static final String[] TOUCH_MOTION_PROBE_CLASSES = {
			"strm.touchnmotion.TouchNMotionMod",
			"strm.touchnmotion.TouchNMotionHook"
	};
	private static final String[] EMF_PROBE_CLASSES = {
			"traben.entity_model_features.EMF",
			"traben.entity_model_features.EMFAnimationApi"
	};

	private static volatile boolean initialized;
	private static boolean touchMotionLoaded;
	private static boolean emfLoaded;

	// Reflective handles into Touch'n Motion's public stage pipeline (resolved once when present).
	private static boolean directBridgeReady;
	private static boolean directBridgeErrorLogged;
	private static List<?> stageLegs;
	private static List<?> stageSupport;
	private static List<?> stageReach;
	private static List<?> stageHands;
	private static Method bodyStagesRun;
	private static Constructor<?> passCtor;
	private static Method beginSupport;
	private static Method finishSupport;
	private static Method beginHands;
	private static Method finishHands;
	private static Method torsoLeanApply;
	private static Method footGroundingRecordAnimated;
	private static Method footGroundingFeatureEnabled;
	private static Method emfFrameCounter;

	private TouchMotionCompat() {
	}

	public static boolean isTouchMotionLoaded() {
		ensureInitialized();
		return touchMotionLoaded;
	}

	public static boolean isEmfLoaded() {
		ensureInitialized();
		return emfLoaded;
	}

	public static boolean isBridgeActive() {
		ensureInitialized();
		return (touchMotionLoaded || emfLoaded) && ProceduralMotionConfig.get().touchMotionCompatEnabled;
	}

	public static boolean isDirectStageBridgeActive() {
		ensureInitialized();
		return directBridgeReady && ProceduralMotionConfig.get().touchMotionCompatEnabled;
	}

	public static boolean isTouchMotionFootIkActive() {
		if (!isDirectStageBridgeActive() || footGroundingFeatureEnabled == null) {
			return false;
		}
		try {
			return Boolean.TRUE.equals(footGroundingFeatureEnabled.invoke(null));
		} catch (Throwable ignored) {
			return false;
		}
	}

	/**
	 * Applies Touch'n Motion's full stage pipeline ({@code LEGS} / Foot IK, {@code SUPPORT},
	 * {@code TorsoLean}, {@code REACH}, and {@code HANDS}) directly onto the vanilla
	 * {@link HumanoidModel} on top of ProceduralMotion's pose. Works without any EMF resource pack.
	 */
	public static void applyTouchMotionUpperBody(UUID playerUuid, HumanoidModel<?> model, float fallbackAgeInTicks) {
		if (!isDirectStageBridgeActive() || playerUuid == null || model == null) {
			return;
		}
		try {
			Function<String, ModelPart> parts = name -> switch (name) {
				case "head" -> model.head;
				case "body" -> model.body;
				case "right_arm" -> model.rightArm;
				case "left_arm" -> model.leftArm;
				case "right_leg" -> model.rightLeg;
				case "left_leg" -> model.leftLeg;
				default -> null;
			};

			boolean mainModel = model instanceof PlayerModel;
			float frameCounter = resolveFrameCounter(fallbackAgeInTicks);

			Object pass = passCtor.newInstance(null, mainModel);

			// Record ProceduralMotion's animated leg pose so Touch'n Motion's Foot IK solves cleanly relative to it.
			if (footGroundingRecordAnimated != null && mainModel) {
				footGroundingRecordAnimated.invoke(null, playerUuid, parts);
			}
			if (stageLegs != null) {
				bodyStagesRun.invoke(null, stageLegs, playerUuid, parts, pass);
			}

			Object supportBase = beginSupport.invoke(null, playerUuid, parts);
			bodyStagesRun.invoke(null, stageSupport, playerUuid, parts, pass);
			torsoLeanApply.invoke(null, playerUuid, parts);
			bodyStagesRun.invoke(null, stageReach, playerUuid, parts, pass);
			finishSupport.invoke(null, playerUuid, parts, supportBase, frameCounter, mainModel);

			Object handsBase = beginHands.invoke(null, playerUuid, parts);
			Object handsPass = passCtor.newInstance(handsBase, mainModel);
			bodyStagesRun.invoke(null, stageHands, playerUuid, parts, handsPass);
			finishHands.invoke(null, playerUuid, parts, handsBase, frameCounter, mainModel);
		} catch (Throwable t) {
			if (!directBridgeErrorLogged) {
				directBridgeErrorLogged = true;
				System.err.println("[ProceduralMotion] Touch'n Motion direct stage bridge error: " + t);
			}
		}
	}

	private static float resolveFrameCounter(float fallbackAgeInTicks) {
		if (emfFrameCounter != null) {
			try {
				Object v = emfFrameCounter.invoke(null);
				if (v instanceof Float f && Float.isFinite(f) && f > 0.0f) {
					return f;
				}
			} catch (Throwable ignored) {
				// Fall back to render state's ageInTicks.
			}
		}
		return fallbackAgeInTicks;
	}

	/**
	 * Inspects the current {@link HumanoidModel} part transforms (after vanilla {@code setupAnim}
	 * and any earlier external animation mixins) to determine which limbs are currently driven by
	 * Touch'n Motion / EMF.
	 */
	public static void sampleExternalWeights(
			HumanoidModel<?> model,
			HumanoidRenderState state,
			ExternalPoseBlender.Weights out
	) {
		out.zero();
		if (model == null) {
			return;
		}
		boolean swinging = state != null && state.attackTime > 0.0f;
		boolean crouching = state != null && state.isCrouching;

		out.rightArm = ExternalPoseBlender.detectExternalArmWeight(
				model.rightArm.xRot,
				model.rightArm.yRot,
				model.rightArm.zRot,
				model.rightArm.x - (-5.0f),
				model.rightArm.y - 2.0f,
				model.rightArm.z,
				swinging
		);
		out.leftArm = ExternalPoseBlender.detectExternalArmWeight(
				model.leftArm.xRot,
				model.leftArm.yRot,
				model.leftArm.zRot,
				model.leftArm.x - 5.0f,
				model.leftArm.y - 2.0f,
				model.leftArm.z,
				swinging
		);
		out.body = ExternalPoseBlender.detectExternalBodyWeight(
				model.body.xRot,
				model.body.yRot,
				model.body.zRot,
				model.body.x,
				model.body.y,
				model.body.z,
				crouching
		);
		float rLeg = ExternalPoseBlender.detectExternalLegWeight(
				model.rightLeg.yRot,
				model.rightLeg.zRot,
				model.rightLeg.x - (-1.9f),
				model.rightLeg.y - 12.0f,
				model.rightLeg.z
		);
		float lLeg = ExternalPoseBlender.detectExternalLegWeight(
				model.leftLeg.yRot,
				model.leftLeg.zRot,
				model.leftLeg.x - 1.9f,
				model.leftLeg.y - 12.0f,
				model.leftLeg.z
		);
		out.legs = Math.max(rLeg, lLeg);
	}

	private static void ensureInitialized() {
		if (initialized) {
			return;
		}
		synchronized (TouchMotionCompat.class) {
			if (initialized) {
				return;
			}
			touchMotionLoaded = anyModLoaded(TOUCH_MOTION_MOD_IDS) || anyClassPresent(TOUCH_MOTION_PROBE_CLASSES);
			emfLoaded = anyModLoaded(EMF_MOD_IDS) || anyClassPresent(EMF_PROBE_CLASSES);
			if (touchMotionLoaded) {
				initDirectTouchMotionBridge();
			}
			if (touchMotionLoaded || emfLoaded) {
				System.out.println("[ProceduralMotion] Detected external animation runtime (Touch'n Motion="
						+ touchMotionLoaded + ", directStageBridge=" + directBridgeReady
						+ ", EMF=" + emfLoaded + "); compatibility bridge enabled.");
			}
			initialized = true;
		}
	}

	private static void initDirectTouchMotionBridge() {
		try {
			ClassLoader loader = TouchMotionCompat.class.getClassLoader();
			Class<?> bodyStagesClass = Class.forName("strm.touchnmotion.stages.BodyStages", false, loader);
			Class<?> passClass = Class.forName("strm.touchnmotion.stages.BodyStages$Pass", false, loader);
			Class<?> runtimeClass = Class.forName("strm.touchnmotion.interaction.InteractionRuntime", false, loader);
			Class<?> torsoLeanClass = Class.forName("strm.touchnmotion.torso.TorsoLean", false, loader);

			stageLegs = (List<?>) bodyStagesClass.getField("LEGS").get(null);
			stageSupport = (List<?>) bodyStagesClass.getField("SUPPORT").get(null);
			stageReach = (List<?>) bodyStagesClass.getField("REACH").get(null);
			stageHands = (List<?>) bodyStagesClass.getField("HANDS").get(null);
			bodyStagesRun = bodyStagesClass.getMethod("run", List.class, UUID.class, Function.class, passClass);
			passCtor = passClass.getConstructor(Map.class, boolean.class);

			beginSupport = runtimeClass.getMethod("beginSupport", UUID.class, Function.class);
			finishSupport = runtimeClass.getMethod("finishSupport", UUID.class, Function.class, Map.class, float.class, boolean.class);
			beginHands = runtimeClass.getMethod("beginHands", UUID.class, Function.class);
			finishHands = runtimeClass.getMethod("finishHands", UUID.class, Function.class, Map.class, float.class, boolean.class);
			torsoLeanApply = torsoLeanClass.getMethod("apply", UUID.class, Function.class);

			try {
				Class<?> footGroundingClass = Class.forName("strm.touchnmotion.footgrounding.compat.FootGrounding", false, loader);
				footGroundingRecordAnimated = footGroundingClass.getMethod("recordAnimated", UUID.class, Function.class);
				Class<?> footFeatureClass = Class.forName("strm.touchnmotion.footgrounding.FootGroundingFeature", false, loader);
				footGroundingFeatureEnabled = footFeatureClass.getMethod("isEnabled");
			} catch (Throwable ignored) {
				footGroundingRecordAnimated = null;
				footGroundingFeatureEnabled = null;
			}

			try {
				Class<?> emfStateClass = Class.forName("traben.entity_model_features.models.animation.state.EMFState", false, loader);
				emfFrameCounter = emfStateClass.getMethod("getFrameCounter");
			} catch (Throwable ignored) {
				emfFrameCounter = null;
			}

			directBridgeReady = (stageSupport != null && stageReach != null && stageHands != null);
		} catch (Throwable t) {
			directBridgeReady = false;
			System.err.println("[ProceduralMotion] Could not bind Touch'n Motion direct stage bridge: " + t);
		}
	}

	private static boolean anyClassPresent(String[] classNames) {
		ClassLoader loader = TouchMotionCompat.class.getClassLoader();
		for (String name : classNames) {
			try {
				Class.forName(name, false, loader);
				return true;
			} catch (Throwable ignored) {
				// Optional runtime dependency not present.
			}
		}
		return false;
	}

	private static boolean anyModLoaded(String[] modIds) {
		try {
			Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
			Object instance = fabricLoader.getMethod("getInstance").invoke(null);
			Method isModLoaded = fabricLoader.getMethod("isModLoaded", String.class);
			for (String id : modIds) {
				if (Boolean.TRUE.equals(isModLoaded.invoke(instance, id))) {
					return true;
				}
			}
			return false;
		} catch (Throwable ignored) {
			// Not running on Fabric.
		}

		try {
			Class<?> modListClass = Class.forName("net.neoforged.fml.ModList");
			Object modList = modListClass.getMethod("get").invoke(null);
			if (modList != null) {
				Method isLoaded = modListClass.getMethod("isLoaded", String.class);
				for (String id : modIds) {
					if (Boolean.TRUE.equals(isLoaded.invoke(modList, id))) {
						return true;
					}
				}
			}
		} catch (Throwable ignored) {
			// Not running on NeoForge or ModList not yet initialized.
		}
		return false;
	}
}
