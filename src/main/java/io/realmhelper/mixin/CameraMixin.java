package io.realmhelper.mixin;

import io.realmhelper.RealmHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Camera;

/** Narrows the view while the zoom key is held. */
@Mixin(Camera.class)
public class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void realmhelper$zoom(float partialTicks, CallbackInfoReturnable<Float> info) {
		if (RealmHelper.isZooming()) {
			info.setReturnValue(info.getReturnValueF() / 4);
		}
	}
}
