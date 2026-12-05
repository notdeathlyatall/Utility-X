package com.utilityx.mixin;

import com.utilityx.UtilityXClient;
import com.utilityx.module.RapidTapModule;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rewrites the movement input the tick was just built with.
 *
 * <p>Eagle sneaking adds the sneak flag instead of touching the sneak key
 * binding, which keeps manual sneak intact (the flag is only ever added, never
 * removed) and clears itself on the next tick.</p>
 *
 * <p>Rapid tap removes the older key of a held A/D or W/S pair, so the key
 * pressed last wins; the key bindings themselves stay untouched.</p>
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void utilityx$applyInput(CallbackInfo info) {
		Input input = (Input) (Object) this;
		PlayerInput current = input.playerInput;
		if (current == null) {
			return;
		}
		RapidTapModule rapidTap = UtilityXClient.RAPID_TAP;
		boolean sneak = current.sneak() || UtilityXClient.shouldForceSneak();
		input.playerInput = new PlayerInput(
				current.forward() && !rapidTap.suppressForward(),
				current.backward() && !rapidTap.suppressBackward(),
				current.left() && !rapidTap.suppressLeft(),
				current.right() && !rapidTap.suppressRight(),
				current.jump(),
				sneak,
				current.sprint());
	}
}
