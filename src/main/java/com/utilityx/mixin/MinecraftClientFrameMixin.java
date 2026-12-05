package com.utilityx.mixin;

import com.utilityx.UtilityXClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs the auto clicker once per rendered frame. The game tick only happens 20
 * times a second, which is too coarse to place clicks at a chosen CPS rate (and
 * makes the real rate drift away from the configured one); a frame runs at the
 * player's refresh/frame rate, which is where real mouse events also arrive.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientFrameMixin {
	@Inject(method = "render(Z)V", at = @At("HEAD"))
	private void utilityx$frameStart(boolean tick, CallbackInfo info) {
		UtilityXClient.AUTO_CLICKER.frame((MinecraftClient) (Object) this);
	}
}
