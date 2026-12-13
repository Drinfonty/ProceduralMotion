package com.drinfonty.proceduralmotion.neoforge.client;

import com.drinfonty.proceduralmotion.ProceduralMotionMod;
import com.drinfonty.proceduralmotion.client.PlayerAnimationStore;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ProceduralMotionNeoForgeClient {
	private ProceduralMotionNeoForgeClient() {
	}

	public static void init() {
		ProceduralMotionMod.LOGGER.info("Initializing ProceduralMotion NeoForge client entry point!");

		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event ->
				PlayerAnimationStore.get().tickClientLevel(Minecraft.getInstance()));

		NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event ->
				PlayerAnimationStore.get().clearAll());
	}
}
