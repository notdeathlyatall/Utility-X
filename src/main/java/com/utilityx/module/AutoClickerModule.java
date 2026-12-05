package com.utilityx.module;

import com.utilityx.UtilityXClient;
import com.utilityx.config.UtilityXConfig;
import com.utilityx.mixin.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import java.util.Random;

/**
 * Generates left/right clicks while the matching physical mouse button is held.
 *
 * <p>Clicks are produced through {@code MinecraftClient#doAttack()} /
 * {@code MinecraftClient#doItemUse()} - the same client-side entry points vanilla
 * calls for a real mouse press - so normal cooldowns, reach checks and server
 * validation all still apply.</p>
 */
public final class AutoClickerModule {
	private static final long NANOS_PER_SECOND = 1_000_000_000L;

	private final Random random = new Random();

	private long nextLeftClick;
	private long nextRightClick;

	/** Clears pending timers; the next click always starts from a fresh interval. */
	public void reset() {
		this.nextLeftClick = 0L;
		this.nextRightClick = 0L;
	}

	public void tick(MinecraftClient client) {
		UtilityXConfig config = UtilityXClient.config();
		ClientPlayerEntity player = client.player;
		if (!config.autoClickerEnabled
				|| player == null
				|| client.world == null
				|| client.interactionManager == null
				|| client.currentScreen != null
				|| !client.isWindowFocused()) {
			reset();
			return;
		}

		long now = System.nanoTime();
		handleButton(client, player, config.leftClickEnabled && client.options.attackKey.isPressed(),
				config.leftMinCps, config.leftMaxCps, now, true);
		handleButton(client, player, config.rightClickEnabled && client.options.useKey.isPressed(),
				config.rightMinCps, config.rightMaxCps, now, false);
	}

	private void handleButton(MinecraftClient client, ClientPlayerEntity player, boolean held,
			int minCps, int maxCps, long now, boolean left) {
		if (!held) {
			// Physical button released: stop immediately and drop the timer.
			if (left) {
				this.nextLeftClick = 0L;
			} else {
				this.nextRightClick = 0L;
			}
			return;
		}
		// Vanilla ignores attack/use while an item is in use; mirror that so eating,
		// drinking or blocking is never interrupted by generated clicks.
		if (player.isUsingItem()) {
			if (left) {
				this.nextLeftClick = 0L;
			} else {
				this.nextRightClick = 0L;
			}
			return;
		}

		long next = left ? this.nextLeftClick : this.nextRightClick;
		if (next == 0L) {
			next = now + nextInterval(minCps, maxCps);
		} else if (now >= next) {
			if (left) {
				((MinecraftClientAccessor) client).utilityx$doAttack();
			} else {
				((MinecraftClientAccessor) client).utilityx$doItemUse();
			}
			next = now + nextInterval(minCps, maxCps);
		}

		if (left) {
			this.nextLeftClick = next;
		} else {
			this.nextRightClick = next;
		}
	}

	/**
	 * Random interval between clicks. The configured CPS range sets hard bounds, the
	 * randomised base plus jitter keeps the rhythm from becoming mechanical, and the
	 * final clamp guarantees the effective rate always stays inside [minCps, maxCps].
	 */
	private long nextInterval(int minCps, int maxCps) {
		int low = UtilityXConfig.clamp(minCps, UtilityXConfig.MIN_CPS, UtilityXConfig.MAX_CPS);
		int high = UtilityXConfig.clamp(maxCps, low, UtilityXConfig.MAX_CPS);
		long fastest = NANOS_PER_SECOND / high;
		long slowest = NANOS_PER_SECOND / low;
		double base = fastest + this.random.nextDouble() * (slowest - fastest);
		double jitter = 0.9D + this.random.nextDouble() * 0.2D;
		long nanos = (long) (base * jitter);
		return Math.max(fastest, Math.min(slowest, nanos));
	}
}
