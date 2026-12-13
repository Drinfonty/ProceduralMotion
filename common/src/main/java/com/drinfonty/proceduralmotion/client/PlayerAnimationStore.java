package com.drinfonty.proceduralmotion.client;

import com.drinfonty.proceduralmotion.animation.PlayerAnimationController;
import com.drinfonty.proceduralmotion.animation.PlayerMotionInput;
import com.drinfonty.proceduralmotion.animation.ProceduralPose;
import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Client-side registry of per-player {@link PlayerAnimationController} instances, keyed by entity ID.
 * Updated once per client tick on the client thread and sampled during {@code AvatarRenderer.extractRenderState}.
 */
public final class PlayerAnimationStore {
	private static final PlayerAnimationStore INSTANCE = new PlayerAnimationStore();
	private static final long STALE_TICKS = 40L;

	private final Map<Integer, PlayerAnimationController> controllers = new ConcurrentHashMap<>();
	private final PlayerMotionInput scratchInput = new PlayerMotionInput();
	private long clientTickCounter;

	private PlayerAnimationStore() {
	}

	public static PlayerAnimationStore get() {
		return INSTANCE;
	}

	public void tickClientLevel(Minecraft client) {
		if (client == null || client.level == null) {
			if (!controllers.isEmpty()) {
				controllers.clear();
			}
			return;
		}
		if (client.isPaused()) {
			return;
		}

		ProceduralMotionConfig config = ProceduralMotionConfig.get();
		if (!config.enabled) {
			if (!controllers.isEmpty()) {
				controllers.clear();
			}
			return;
		}

		clientTickCounter++;
		int localPlayerId = client.player != null ? client.player.getId() : Integer.MIN_VALUE;

		for (AbstractClientPlayer player : client.level.players()) {
			boolean isLocal = (player.getId() == localPlayerId);
			if (isLocal && !config.animateSelf) {
				controllers.remove(player.getId());
				continue;
			}
			if (!isLocal && !config.animateOtherPlayers) {
				controllers.remove(player.getId());
				continue;
			}

			PlayerSnapshotExtractor.extract(player, scratchInput);
			PlayerAnimationController controller = controllers.computeIfAbsent(
					player.getId(),
					ignored -> new PlayerAnimationController()
			);
			controller.tick(scratchInput, config, clientTickCounter);
		}

		// Periodically prune controllers for despawned / out-of-range players.
		if ((clientTickCounter & 31L) == 0L) {
			Iterator<Map.Entry<Integer, PlayerAnimationController>> it = controllers.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<Integer, PlayerAnimationController> entry = it.next();
				if (clientTickCounter - entry.getValue().getLastSeenTick() > STALE_TICKS) {
					it.remove();
				}
			}
		}
	}

	public boolean samplePose(int entityId, float partialTick, ProceduralPose out) {
		if (!ProceduralMotionConfig.get().enabled) {
			return false;
		}
		PlayerAnimationController controller = controllers.get(entityId);
		if (controller == null) {
			return false;
		}
		controller.sample(partialTick, out);
		return true;
	}

	public PlayerAnimationController getController(int entityId) {
		return controllers.get(entityId);
	}

	public void clearAll() {
		controllers.clear();
		clientTickCounter = 0L;
	}
}
