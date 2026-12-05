package com.utilityx.mixin;

import com.utilityx.UtilityXClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eagle sneaking is applied to the built {@link PlayerInput} for the tick instead
 * of touching the sneak key binding. That keeps manual sneak intact (the flag is
 * only ever added, never removed) and clears automatically on the next tick.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void utilityx$applyEagleSneak(CallbackInfo info) {
		if (!UtilityXClient.shouldForceSneak()) {
			return;
		}
		Input input = (Input) (Object) this;
		PlayerInput current = input.playerInput;
		if (current == null || current.sneak()) {
			return;
		}
		input.playerInput = new PlayerInput(
				current.forward(),
				current.backward(),
				current.left(),
				current.right(),
				current.jump(),
				true,
				current.sprint());
	}
}
