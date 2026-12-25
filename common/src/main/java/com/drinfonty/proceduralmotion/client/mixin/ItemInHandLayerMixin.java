package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.render.ProceduralPoseApplier;
import com.drinfonty.proceduralmotion.client.render.ProceduralRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies procedural held-item pitch/roll overrides (e.g., angling a sword flat along a horizontal
 * slash or aligning the blade straight along the diagonally extended arm in combat mode).
 */
@Mixin(ItemInHandLayer.class)
public class ItemInHandLayerMixin<S extends ArmedEntityRenderState> {
	@Inject(
			method = "submitArmWithItem",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
			)
	)
	private void proceduralmotion$orientHeldWeapon(
			S state,
			ItemStackRenderState itemRenderState,
			ItemStack itemStack,
			HumanoidArm arm,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int packedLight,
			CallbackInfo ci
	) {
		if (state instanceof AvatarRenderState) {
			ProceduralRenderStateAccess access = (ProceduralRenderStateAccess) state;
			if (access.proceduralmotion$isActive()) {
				ProceduralPoseApplier.applyHeldItemTransform(access.proceduralmotion$getPose(), arm, poseStack);
			}
		}
	}
}
