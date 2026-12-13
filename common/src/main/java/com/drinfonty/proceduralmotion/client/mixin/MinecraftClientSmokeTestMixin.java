package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.test.InGameSmokeTest;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftClientSmokeTestMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void proceduralmotion$onClientTick(CallbackInfo ci) {
		InGameSmokeTest.tick((Minecraft) (Object) this);
	}
}
