package com.utilityx.mixin;

import com.utilityx.UtilityXClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs the auto clicker, the aim assist and the rapid tap tracker once per
 * rendered frame. The game tick only happens 20 times a second, which is too
 * coarse to place clicks at a chosen CPS rate (and makes the real rate drift away
 * from the configured one), too coarse for smooth aiming, and too coarse to keep
 * the order in which two movement keys were pressed. A frame runs at the player's
 * refresh/frame rate, which is also where real mouse events arrive.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientFrameMixin {
	@Inject(method = "render(Z)V", at = @At("HEAD"))
	private void utilityx$frameStart(boolean tick, CallbackInfo info) {
		MinecraftClient client = (MinecraftClient) (Object) this;
		UtilityXClient.SNAP_TAP.frame(client);
		UtilityXClient.AUTO_CLICKER.frame(client);
		UtilityXClient.AIM_ASSIST.frame(client);
		UtilityXClient.RAPID_TAP.frame(client);
	}
}
