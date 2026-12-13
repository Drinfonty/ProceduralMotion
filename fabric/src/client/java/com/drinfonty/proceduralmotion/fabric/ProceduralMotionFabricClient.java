package com.drinfonty.proceduralmotion.fabric;

import com.drinfonty.proceduralmotion.ProceduralMotionMod;
import com.drinfonty.proceduralmotion.client.PlayerAnimationStore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class ProceduralMotionFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ProceduralMotionMod.LOGGER.info("Initializing ProceduralMotion Fabric client entry point!");

		ClientTickEvents.END_CLIENT_TICK.register(client ->
				PlayerAnimationStore.get().tickClientLevel(client));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
				PlayerAnimationStore.get().clearAll());
	}
}
