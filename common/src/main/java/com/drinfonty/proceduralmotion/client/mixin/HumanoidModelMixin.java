package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.render.ProceduralPoseApplier;
import com.drinfonty.proceduralmotion.client.render.ProceduralRenderStateAccess;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks {@link HumanoidModel#setupAnim} for {@link AvatarRenderState} so both the player's
 * {@code PlayerModel} (including outer layers) and worn {@code HumanoidArmorLayer} models receive
 * the exact same procedural animation pose.
 */
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin<T extends HumanoidRenderState> {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void proceduralmotion$applyProceduralPose(T state, CallbackInfo ci) {
		if (state instanceof AvatarRenderState) {
			ProceduralRenderStateAccess access = (ProceduralRenderStateAccess) state;
			if (access.proceduralmotion$isActive()) {
				ProceduralPoseApplier.applyToHumanoidModel(
						(HumanoidModel<?>) (Object) this,
						state,
						access.proceduralmotion$getPlayerUuid(),
						access.proceduralmotion$getPose()
				);
			}
		}
	}
}
