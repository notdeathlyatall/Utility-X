package com.utilityx.module;

import com.utilityx.UtilityXClient;
import com.utilityx.config.UtilityXConfig;
import com.utilityx.mixin.MinecraftClientAccessor;
import com.utilityx.mixin.MouseAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/**
 * Generates left/right clicks while the matching physical mouse button is held.
 *
 * <p>Clicks are delivered through {@code Mouse#onMouseButton} - the private method
 * the GLFW mouse callback routes every real button press and release through - so
 * the client sees an ordinary press/release pair. Vanilla then handles that press
 * itself ({@code doAttack} / {@code doItemUse}), which means reach, attack charge,
 * item cooldowns and server validation behave exactly as they do for a physical
 * mouse. Nothing is sent to the server that a real click would not send.</p>
 *
 * <p>Clicks are handed over at most once per client tick, because that is where the
 * game drains queued clicks ({@code handleInputEvents}) and every press past the
 * first one in a tick would be thrown away. Right before the tick the vanilla
 * miss-swing timer ({@code attackCooldown}, 10 ticks after a swing that hit nothing)
 * is cleared for the left button, so each generated click becomes one attack or
 * swing for the server instead of the two per second the timer would allow.
 *
 * <p>The rate follows an ordered ladder instead of jumping around at random: while
 * a button is held it climbs from the configured minimum to the maximum one CPS per
 * step (10, 11, 12 ... 16), then eases back down in steps of only one or two CPS and
 * climbs again. Each click gets a small amount of timing noise, so the measured CPS
 * stays inside [min, max] and the rhythm reads like a hand speeding up and slowing
 * down rather than a metronome.</p>
 */
public final class AutoClickerModule {
	private static final long NANOS_PER_SECOND = 1_000_000_000L;
	/** Time between two steps of the CPS ladder. */
	private static final long RAMP_STEP_NANOS = 300_000_000L;
	private static final long RAMP_STEP_JITTER_NANOS = 150_000_000L;
	/** Per-click timing noise, as a fraction of the current interval (human variance). */
	private static final double INTERVAL_JITTER = 0.04D;
	/** Upper bound on ladder steps per frame so a long stall cannot skip the ramp. */
	private static final int MAX_RAMP_STEPS_PER_FRAME = 8;

	private final Random random = new Random();
	/** Increments once per client tick; used to allow one click per tick. */
	private long tickSerial;
	private final Clicker left = new Clicker(GLFW.GLFW_MOUSE_BUTTON_LEFT);
	private final Clicker right = new Clicker(GLFW.GLFW_MOUSE_BUTTON_RIGHT);

	/** Called once per client tick, after the tick has processed its input. */
	public void tick() {
		this.tickSerial++;
	}

	/** Clears timers and ladder state; the next hold starts again at the minimum CPS. */
	public void reset() {
		this.left.reset();
		this.right.reset();
	}

	/**
	 * Called once per rendered frame by {@code MinecraftClientFrameMixin}. A frame is
	 * where real mouse events arrive, so this is also where generated clicks get a
	 * sub-tick, evenly spaced timing.
	 */
	public void frame(MinecraftClient client) {
		UtilityXConfig config = UtilityXClient.config();
		if (!config.autoClickerEnabled
				|| client.player == null
				|| client.world == null
				|| client.interactionManager == null
				|| client.currentScreen != null
				|| client.getOverlay() != null
				|| !client.isWindowFocused()) {
			reset();
			return;
		}

		long now = System.nanoTime();
		// Holding the use button (blocking with a shield, eating, a 1.21.11 spear
		// charge, right-clicking an item) only pauses the use button itself. The
		// attack button keeps its own ladder and its own timer, exactly like a real
		// mouse where holding right click never stops left clicks from arriving.
		boolean usingItem = client.player.isUsingItem();
		handleButton(client, this.left, config.leftClickEnabled,
				config.leftMinCps, config.leftMaxCps, now, false);
		handleButton(client, this.right, config.rightClickEnabled,
				config.rightMinCps, config.rightMaxCps, now, usingItem);
	}

	private void handleButton(MinecraftClient client, Clicker clicker, boolean enabled,
			int minCps, int maxCps, long now, boolean blocked) {
		if (!isButtonDown(client, clicker.button)) {
			// Released: stop immediately and drop the state so the next hold starts
			// again from the minimum CPS.
			clicker.reset();
			return;
		}
		if (!enabled || blocked) {
			// Paused, not released: keep the ladder and timers so the rate carries on
			// where it left off instead of restarting at the minimum.
			return;
		}

		int low = UtilityXConfig.clamp(minCps, UtilityXConfig.MIN_CPS, UtilityXConfig.MAX_CPS);
		int high = UtilityXConfig.clamp(maxCps, low, UtilityXConfig.MAX_CPS);

		if (!clicker.started) {
			clicker.start(low, now);
		}
		clicker.ramp(now, low, high, this.random);

		// One click per tick: the game drains the queued presses only once per tick and
		// drops the rest, so a second click in the same tick would never be registered.
		if (now >= clicker.nextClick && clicker.lastClickSerial != this.tickSerial) {
			click(client, clicker.button);
			clicker.lastClickSerial = this.tickSerial;
			clicker.nextClick = now + nextInterval(clicker.cps, low, high);
		}
	}

	/**
	 * Delivers one click the same way the OS would: a press immediately followed by a
	 * release, both handed to the client's mouse handler.
	 */
	private void click(MinecraftClient client, int button) {
		Mouse mouse = client.mouse;
		Window window = client.getWindow();
		if (mouse == null || window == null) {
			return;
		}

		long handle = window.getHandle();
		MouseInput input = new MouseInput(button, 0);
		MouseAccessor accessor = (MouseAccessor) mouse;
		accessor.utilityx$onMouseButton(handle, input, GLFW.GLFW_PRESS);
		accessor.utilityx$onMouseButton(handle, input, GLFW.GLFW_RELEASE);

		// A physically held button stays down between clicks. Restoring that state makes
		// block breaking and held item use continue exactly as they do for a real mouse;
		// it does not queue another click.
		if (isButtonDown(client, button)) {
			KeyBinding.setKeyPressed(InputUtil.Type.MOUSE.createFromCode(button), true);
		}

		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			// Vanilla stops attacking for 10 ticks after a swing that hit nothing, which
			// would cut a 20 CPS setting down to 2 swings per second for the server.
			// Clearing the timer now lets the click just queued be processed by the tick.
			((MinecraftClientAccessor) client).utilityx$setAttackCooldown(0);
		}
	}

	/**
	 * Interval to the next click for the current rung of the ladder, with a little
	 * timing noise. The result is clamped so the effective rate can never leave
	 * [minCps, maxCps].
	 */
	private long nextInterval(double cps, int minCps, int maxCps) {
		long fastest = NANOS_PER_SECOND / maxCps;
		long slowest = NANOS_PER_SECOND / minCps;
		double base = NANOS_PER_SECOND / Math.max(0.5D, cps);
		double jitter = 1.0D + (this.random.nextDouble() * 2.0D - 1.0D) * INTERVAL_JITTER;
		long nanos = (long) (base * jitter);
		return Math.max(fastest, Math.min(slowest, nanos));
	}

	private static boolean isButtonDown(MinecraftClient client, int button) {
		Window window = client.getWindow();
		return window != null && GLFW.glfwGetMouseButton(window.getHandle(), button) == GLFW.GLFW_PRESS;
	}

	/** Per-button timing and CPS-ladder state. */
	private static final class Clicker {
		private final int button;
		private boolean started;
		private boolean climbing = true;
		private double cps;
		private long nextRamp;
		private long nextClick;
		private long lastClickSerial = -1L;

		private Clicker(int button) {
			this.button = button;
		}

		private void start(int minCps, long now) {
			this.started = true;
			this.cps = minCps;
			this.climbing = true;
			this.nextRamp = now + RAMP_STEP_NANOS;
			this.nextClick = now;
		}

		/**
		 * Moves the target CPS along the ladder: one CPS up per step until the maximum is
		 * reached, then one to two CPS down per step until the minimum is reached again.
		 */
		private void ramp(long now, int minCps, int maxCps, Random random) {
			int steps = 0;
			while (now >= this.nextRamp && steps++ < MAX_RAMP_STEPS_PER_FRAME) {
				if (maxCps <= minCps) {
					this.cps = minCps;
				} else if (this.climbing) {
					this.cps = Math.min(maxCps, this.cps + 1.0D);
					if (this.cps >= maxCps) {
						this.climbing = false;
					}
				} else {
					this.cps = Math.max(minCps, this.cps - (1.0D + random.nextDouble()));
					if (this.cps <= minCps) {
						this.cps = minCps;
						this.climbing = true;
					}
				}
				this.nextRamp += RAMP_STEP_NANOS + (long) (random.nextDouble() * RAMP_STEP_JITTER_NANOS);
			}
			this.cps = Math.max(minCps, Math.min(maxCps, this.cps));
		}

		private void reset() {
			this.started = false;
			this.lastClickSerial = -1L;
			this.climbing = true;
			this.cps = 0.0D;
			this.nextRamp = 0L;
			this.nextClick = 0L;
		}
	}
}
