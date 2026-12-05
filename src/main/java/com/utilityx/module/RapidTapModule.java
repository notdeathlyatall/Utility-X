package com.utilityx.module;

import com.utilityx.UtilityXClient;
import com.utilityx.config.UtilityXConfig;
import net.minecraft.client.MinecraftClient;

/**
 * Rapid tap (snap tap) for the two opposing movement pairs: A/D and W/S.
 *
 * <p>Normally, holding A and then pressing D keeps both keys active, and the game
 * simply cancels the two directions out, so swapping directions always has the
 * key you still hold "fighting" the new one. With rapid tap the key that was
 * pressed last wins immediately: pressing D while A is held stops the left
 * movement in the same tick, and releasing D makes the still-held A take over
 * again at once, with no dead moment in between.</p>
 *
 * <p>The module only tracks which of a pair is the newest key. The input itself
 * is rewritten by {@code KeyboardInputMixin} when the tick's movement input is
 * built, so no key binding is ever touched and disabling the module restores
 * normal movement on the next tick.</p>
 */
public final class RapidTapModule {
	/** Whether each key of a pair was held on the previous frame. */
	private boolean leftHeld;
	private boolean rightHeld;
	private boolean forwardHeld;
	private boolean backwardHeld;

	/** Which key of each pair was pressed last. */
	private boolean leftNewest;
	private boolean rightNewest;
	private boolean forwardNewest;
	private boolean backwardNewest;

	/** Keys to drop from the movement input of the current tick. */
	private boolean suppressLeft;
	private boolean suppressRight;
	private boolean suppressForward;
	private boolean suppressBackward;

	public boolean suppressLeft() {
		return this.suppressLeft;
	}

	public boolean suppressRight() {
		return this.suppressRight;
	}

	public boolean suppressForward() {
		return this.suppressForward;
	}

	public boolean suppressBackward() {
		return this.suppressBackward;
	}

	/** Drops every held state; the next tick uses the plain key bindings. */
	public void reset() {
		this.leftHeld = false;
		this.rightHeld = false;
		this.forwardHeld = false;
		this.backwardHeld = false;
		this.leftNewest = false;
		this.rightNewest = false;
		this.forwardNewest = false;
		this.backwardNewest = false;
		this.suppressLeft = false;
		this.suppressRight = false;
		this.suppressForward = false;
		this.suppressBackward = false;
	}

	/**
	 * Called once per rendered frame, before the game tick. Reading the key
	 * bindings here keeps the press order at frame rate, which is far finer than
	 * the tick the movement input is built in.
	 */
	public void frame(MinecraftClient client) {
		UtilityXConfig config = UtilityXClient.config();
		if (!config.rapidTapEnabled
				|| client.options == null
				|| client.currentScreen != null
				|| client.getOverlay() != null
				|| !client.isWindowFocused()) {
			reset();
			return;
		}

		boolean left = client.options.leftKey.isPressed();
		boolean right = client.options.rightKey.isPressed();
		boolean forward = client.options.forwardKey.isPressed();
		boolean backward = client.options.backKey.isPressed();

		// Only a key that goes down on its own takes priority; when both of a pair
		// arrive in the same frame the previous order is kept, so the result never
		// flips back and forth between frames.
		boolean leftDown = left && !this.leftHeld;
		boolean rightDown = right && !this.rightHeld;
		if (leftDown != rightDown) {
			this.leftNewest = leftDown;
			this.rightNewest = rightDown;
		}

		boolean forwardDown = forward && !this.forwardHeld;
		boolean backwardDown = backward && !this.backwardHeld;
		if (forwardDown != backwardDown) {
			this.forwardNewest = forwardDown;
			this.backwardNewest = backwardDown;
		}

		this.leftHeld = left;
		this.rightHeld = right;
		this.forwardHeld = forward;
		this.backwardHeld = backward;

		// Holding both keys only ever applies the newest one; a single key is never
		// touched, so normal walking is unaffected.
		this.suppressLeft = left && right && !this.leftNewest;
		this.suppressRight = left && right && !this.rightNewest;
		this.suppressForward = forward && backward && !this.forwardNewest;
		this.suppressBackward = forward && backward && !this.backwardNewest;
	}
}
