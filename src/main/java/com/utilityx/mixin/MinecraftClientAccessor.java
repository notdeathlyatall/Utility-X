package com.utilityx.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Access to {@code MinecraftClient#attackCooldown}, the vanilla timer that blocks
 * attacks. In survival it is set to 10 ticks whenever a swing hits nothing
 * ({@code doAttack} case MISS), which is why clicking at nothing only ever produces
 * about two swings per second.
 */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
	@Accessor("attackCooldown")
	void utilityx$setAttackCooldown(int cooldown);
}
