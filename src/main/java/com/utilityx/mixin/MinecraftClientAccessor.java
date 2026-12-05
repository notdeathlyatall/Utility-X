package com.utilityx.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invokers for the private methods vanilla calls on a real mouse press. */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
	@Invoker("doAttack")
	boolean utilityx$doAttack();

	@Invoker("doItemUse")
	void utilityx$doItemUse();
}
