package com.utilityx.mixin;

import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Access to {@code Mouse#onMouseButton}, the private method the GLFW mouse
 * callback routes every real button press/release through.
 */
@Mixin(Mouse.class)
public interface MouseAccessor {
	@Invoker("onMouseButton")
	void utilityx$onMouseButton(long window, MouseInput input, int action);
}
