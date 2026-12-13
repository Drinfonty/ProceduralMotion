package com.drinfonty.proceduralmotion.client.test;

import com.drinfonty.proceduralmotion.ProceduralMotionMod;
import com.drinfonty.proceduralmotion.animation.PlayerAnimationController;
import com.drinfonty.proceduralmotion.animation.ProceduralPose;
import com.drinfonty.proceduralmotion.client.PlayerAnimationStore;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Headless in-game smoke test active only when {@code -Dproceduralmotion.smokeTest=true}
 * or {@code PROCEDURALMOTION_SMOKE_TEST=true}.
 * Verifies live client-side procedural pose generation across locomotion, turning, swinging,
 * and third-person rendering, captures a screenshot, and exits cleanly.
 */
public final class InGameSmokeTest {
	public static final boolean ENABLED = Boolean.getBoolean("proceduralmotion.smokeTest")
			|| "true".equalsIgnoreCase(System.getenv("PROCEDURALMOTION_SMOKE_TEST"));

	private static volatile boolean playerSpawned = false;
	private static int state = 0;
	private static int tickCounter = 0;
	private static boolean sawLocomotionPose = false;
	private static boolean sawCombatPose = false;

	private InGameSmokeTest() {
	}

	public static void onPlayerSpawned() {
		if (!playerSpawned) {
			playerSpawned = true;
			ProceduralMotionMod.LOGGER.info("[SmokeTest] Intercepted LocalPlayer spawn in ClientLevel.");
		}
	}

	public static void tick(Minecraft client) {
		if (!ENABLED || state == 99) {
			return;
		}

		if (state == 0) {
			tickCounter++;
			Object activeScreen = getActiveScreen(client);
			if (activeScreen != null && tickCounter % 20 == 0) {
				ProceduralMotionMod.LOGGER.info("[SmokeTest] Waiting for player spawn... Active screen: {}", activeScreen.getClass().getName());
				tryAutoConfirmScreen(activeScreen);
			}
			if (!playerSpawned || activeScreen != null || client.player == null || client.level == null) {
				return;
			}

			state = 1;
			tickCounter = 0;
			ProceduralMotionMod.LOGGER.info("==========================================================");
			ProceduralMotionMod.LOGGER.info("Starting ProceduralMotion In-Game Smoke Test");
			ProceduralMotionMod.LOGGER.info("==========================================================");

			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			hideGui(client);
			return;
		}

		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			return;
		}

		if (state == 1) {
			tickCounter++;
			player.setDeltaMovement(0.22, player.getDeltaMovement().y, 0.14);
			player.setYRot(player.getYRot() + 6.0f);

			PlayerAnimationController controller = PlayerAnimationStore.get().getController(player.getId());
			if (controller != null) {
				ProceduralPose pose = controller.getCurrentPose();
				if (pose.legOverrideWeight > 0.1f && (Math.abs(pose.rightLeg.xRot) > 0.05f || Math.abs(pose.rightLeg.zRot) > 0.05f)) {
					sawLocomotionPose = true;
				}
			}

			if (tickCounter >= 25) {
				state = 2;
				tickCounter = 0;
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
				player.swing(InteractionHand.MAIN_HAND);
			}
			return;
		}

		if (state == 2) {
			tickCounter++;
			PlayerAnimationController controller = PlayerAnimationStore.get().getController(player.getId());
			if (controller != null) {
				ProceduralPose pose = controller.getCurrentPose();
				if (pose.rightArmOverrideWeight > 0.1f || Math.abs(pose.body.yRot) > 0.05f) {
					sawCombatPose = true;
				}
			}

			if (tickCounter == 4) {
				captureScreenshot(client);
			}

			if (tickCounter >= 12) {
				if (!sawLocomotionPose) {
					fail("ProceduralMotion never produced a non-zero locomotion pose during live movement!");
					return;
				}
				if (!sawCombatPose) {
					fail("ProceduralMotion never produced a non-zero combat pose during sword swing!");
					return;
				}
				ProceduralMotionMod.LOGGER.info("==========================================================");
				ProceduralMotionMod.LOGGER.info("ALL PROCEDURALMOTION IN-GAME SMOKE TESTS PASSED!");
				ProceduralMotionMod.LOGGER.info("==========================================================");
				state = 99;
				new Thread(() -> {
					try {
						Thread.sleep(1000);
						client.execute(client::stop);
					} catch (Exception ignored) {
					}
				}, "ProceduralMotion-SmokeTest-Shutdown").start();
			}
		}
	}

	private static void tryAutoConfirmScreen(Object screen) {
		try {
			for (java.lang.reflect.Field f : screen.getClass().getDeclaredFields()) {
				f.setAccessible(true);
				Object val = f.get(screen);
				if (val != null) {
					for (java.lang.reflect.Method cbMethod : val.getClass().getMethods()) {
						if (cbMethod.getName().equals("proceed") && cbMethod.getParameterCount() == 2) {
							cbMethod.setAccessible(true);
							cbMethod.invoke(val, false, false);
							return;
						}
						if (cbMethod.getName().equals("accept") && cbMethod.getParameterCount() == 1
								&& cbMethod.getParameterTypes()[0] == boolean.class) {
							cbMethod.setAccessible(true);
							cbMethod.invoke(val, true);
							return;
						}
					}
				}
			}
		} catch (Throwable ignored) {
		}
	}

	private static Object getActiveScreen(Minecraft client) {
		try {
			if (client.gui != null) {
				try {
					return client.gui.getClass().getMethod("screen").invoke(client.gui);
				} catch (NoSuchMethodException ignored) {
				}
			}
			return Minecraft.class.getField("screen").get(client);
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static void hideGui(Minecraft client) {
		try {
			Object hud = client.gui.getClass().getField("hud").get(client.gui);
			if (hud != null) {
				boolean hidden = (boolean) hud.getClass().getMethod("isHidden").invoke(hud);
				if (!hidden) {
					hud.getClass().getMethod("toggle").invoke(hud);
				}
				return;
			}
		} catch (Throwable ignored) {
		}
		try {
			client.options.getClass().getField("hideGui").setBoolean(client.options, true);
		} catch (Throwable ignored) {
		}
	}

	private static void captureScreenshot(Minecraft client) {
		hideGui(client);
		try {
			Screenshot.grab(client, false);
			ProceduralMotionMod.LOGGER.info("[SmokeTest] Screenshot captured via Screenshot.grab(Minecraft, boolean).");
		} catch (Throwable t) {
			ProceduralMotionMod.LOGGER.warn("[SmokeTest] Screenshot capture failed: {}", t.getMessage());
		}
	}

	private static void fail(String message) {
		ProceduralMotionMod.LOGGER.error("[SmokeTest] FAILED: {}", message);
		state = 99;
		Runtime.getRuntime().halt(1);
	}
}
