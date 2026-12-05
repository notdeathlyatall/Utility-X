package com.utilityx.mixin;

import com.utilityx.UtilityXClient;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes a key binding that lost snap tap priority read as released.
 *
 * <p>{@code KeyboardInput#tick} builds the movement input from
 * {@code KeyBinding#isPressed}, and every other action in the game reads the same
 * method, so hiding the older key here is enough to make the newest key win for
 * walking, jumping, sneaking, sprinting, hotbar keys and any other control bound
 * to those keys - without touching a single binding.</p>
 *
 * <p>Suppressed keys also stop reporting presses through {@code wasPressed}; the
 * press is dropped instead of queued, so releasing the newest key can never fire
 * a stale press of the key that was held underneath it.</p>
 */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
	@Shadow
	private int timesPressed;

	@Inject(method = "isPressed", at = @At("HEAD"), cancellable = true)
	private void utilityx$snapTapIsPressed(CallbackInfoReturnable<Boolean> info) {
		if (UtilityXClient.SNAP_TAP.isBindingSuppressed((KeyBinding) (Object) this)) {
			info.setReturnValue(false);
		}
	}

	@Inject(method = "wasPressed", at = @At("HEAD"), cancellable = true)
	private void utilityx$snapTapWasPressed(CallbackInfoReturnable<Boolean> info) {
		if (UtilityXClient.SNAP_TAP.isBindingSuppressed((KeyBinding) (Object) this)) {
			this.timesPressed = 0;
			info.setReturnValue(false);
		}
	}
}
