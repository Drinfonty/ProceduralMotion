package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.compat.RealCameraCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional compatibility mixin for Touch'n Motion ({@code strm.touchnmotion.ModelSpace}).
 * <p>
 * Real Camera's {@code computeCamera} pass submits the local player at {@code (0, 0, 0)} instead
 * of {@code entityPos - cameraPos}, which shifts Touch'n Motion's captured {@code IKFrame} up to
 * eye height and breaks Foot IK and block/wall reach in Real Camera. This mixin supplies the
 * entity's true world position so Touch'n Motion's Foot IK, wall hands, and block reach work
 * accurately in Real Camera.
 */
@Pseudo
@Mixin(targets = "strm.touchnmotion.ModelSpace", remap = false)
public class RealCameraModelSpaceMixin {
	@Inject(
			method = "frame(Lnet/minecraft/world/entity/Entity;Lcom/mojang/blaze3d/vertex/PoseStack;)Lstrm/emfcompat/core/ik/IKFrame;",
			at = @At("HEAD"),
			cancellable = true,
			require = 0
	)
	private static void proceduralmotion$fixRealCameraIKFrame(
			Entity entity,
			PoseStack poseStack,
			CallbackInfoReturnable<Object> cir
	) {
		Object fixedFrame = RealCameraCompat.captureRealCameraIKFrame(entity, poseStack);
		if (fixedFrame != null) {
			cir.setReturnValue(fixedFrame);
		}
	}
}
