package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.client.compat.RealCameraCompat;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional compatibility mixin for EMF Compat Core ({@code strm.emfcompat.core.EMFCompatCore}).
 * <p>
 * Touch'n Motion skips animating the local player whenever {@code isLocalPlayerInFirstPerson(UUID)}
 * returns {@code true}, because vanilla hides the player body in first person. When Real Camera is
 * active, the player's body IS rendered in first person — returning {@code false} lets all
 * Touch'n Motion animations (wall hands, block reach, leans, Foot IK, gestures) play live in
 * Real Camera's first-person view.
 */
@Pseudo
@Mixin(targets = "strm.emfcompat.core.EMFCompatCore", remap = false)
public class RealCameraEmfCompatMixin {
	@Inject(method = "isLocalPlayerInFirstPerson(Ljava/util/UUID;)Z", at = @At("HEAD"), cancellable = true, require = 0)
	private static void proceduralmotion$allowTouchMotionInRealCamera(UUID uuid, CallbackInfoReturnable<Boolean> cir) {
		if (RealCameraCompat.isActiveForLocalPlayer(uuid)) {
			cir.setReturnValue(false);
		}
	}
}
