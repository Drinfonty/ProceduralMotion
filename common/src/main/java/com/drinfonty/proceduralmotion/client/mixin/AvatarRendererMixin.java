package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.PlayerAnimationStore;
import com.drinfonty.proceduralmotion.client.render.ProceduralPoseApplier;
import com.drinfonty.proceduralmotion.client.render.ProceduralRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin<AvatarlikeEntity extends Avatar & ClientAvatarEntity> {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void proceduralmotion$extractProceduralPose(AvatarlikeEntity avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		ProceduralRenderStateAccess access = (ProceduralRenderStateAccess) state;
		boolean active = PlayerAnimationStore.get().samplePose(avatar.getId(), partialTick, access.proceduralmotion$getPose());
		access.proceduralmotion$setActive(active);
		access.proceduralmotion$setPlayerUuid(avatar.getUUID());
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
	private void proceduralmotion$applyRootRotations(AvatarRenderState state, PoseStack poseStack, float bodyRot, float scale, CallbackInfo ci) {
		ProceduralRenderStateAccess access = (ProceduralRenderStateAccess) state;
		if (access.proceduralmotion$isActive()) {
			ProceduralPoseApplier.applyRootTransform(access.proceduralmotion$getPose(), poseStack);
		}
	}
}
