package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.compat.RealCameraCompat;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional compatibility mixin for Real Camera ({@code com.xtracr.realcamera.RealCameraCore}).
 * <p>
 * Real Camera's default head targets set {@code bindRotation = false}, which keeps the camera
 * upright instead of rotating with the player's face during animations like water diving and
 * 360-degree parkour rolls. When ProceduralMotion's Real Camera compatibility is enabled, this
 * mixin returns Real Camera's own face-bound Euler rotation so the first-person camera always
 * follows the face.
 */
@Pseudo
@Mixin(targets = "com.xtracr.realcamera.RealCameraCore", remap = false)
public class RealCameraRotationMixin {
	@Inject(method = "getEulerAngle(FFF)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true, require = 0)
	private static void proceduralmotion$alwaysFollowFaceRotation(
			float pitch,
			float yaw,
			float roll,
			CallbackInfoReturnable<Vec3> cir
	) {
		Vec3 faceEuler = RealCameraCompat.computeFaceEulerAngle();
		if (faceEuler != null) {
			cir.setReturnValue(faceEuler);
		}
	}
}
