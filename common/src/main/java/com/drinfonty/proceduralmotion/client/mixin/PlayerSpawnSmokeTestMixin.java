package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.test.InGameSmokeTest;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class PlayerSpawnSmokeTestMixin {
	@Inject(method = "addEntity", at = @At("RETURN"))
	private void proceduralmotion$onPlayerSpawned(Entity entity, CallbackInfo ci) {
		if (InGameSmokeTest.ENABLED && entity instanceof LocalPlayer) {
			InGameSmokeTest.onPlayerSpawned();
		}
	}
}
