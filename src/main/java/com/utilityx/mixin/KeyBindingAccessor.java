package com.utilityx.mixin;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the key a binding is currently bound to (it is a protected field). */
@Mixin(KeyBinding.class)
public interface KeyBindingAccessor {
	@Accessor("boundKey")
	InputUtil.Key utilityx$getBoundKey();
}
