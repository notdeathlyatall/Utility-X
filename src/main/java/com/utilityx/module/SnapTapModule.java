package com.utilityx.module;

import com.utilityx.UtilityXClient;
import com.utilityx.config.SnapTapGroup;
import com.utilityx.config.SnapTapKey;
import com.utilityx.config.UtilityXConfig;
import com.utilityx.mixin.KeyBindingAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Universal snap tap (last input priority) for ordinary keyboards.
 *
 * <p>Every configured group is an ordered list of keyboard keys. Once per
 * rendered frame the physical state of those keys is polled, and each group keeps
 * a stack of the keys that are currently held, oldest first. While more than one
 * key of a group is held, every key except the newest one is suppressed: the
 * {@code KeyBinding} mixin reports those bindings as not pressed, so the game
 * only sees the key pressed last.</p>
 *
 * <p>Because the stack keeps the older keys, releasing the newest key promotes
 * the previous one in the same frame - the direction never dead-ends, and both
 * directions behave the same. Repeated key events are irrelevant: only a change
 * from "not held" to "held" adds a key to the stack, so keyboard auto-repeat
 * cannot reorder anything. Keys outside a group keep their normal behavior.</p>
 *
 * <p>Nothing here touches the key bindings themselves and no synthetic keyboard
 * event is produced: the game's own bindings are read, the suppressed ones are
 * simply excluded from the input for as long as another key of their group is
 * held. When the module is disabled, a screen or the chat is open, the window
 * loses focus or the world unloads, every suppression is dropped immediately so
 * the original input behavior is restored.</p>
 */
public final class SnapTapModule {
	/**
	 * Keys of every group that are currently held, oldest first. One list per
	 * configured group, so the group order in the config is never relied on for
	 * press order - only real presses are.
	 */
	private final List<List<Integer>> stacks = new ArrayList<>();
	private final Set<Integer> suppressed = new HashSet<>();
	private boolean active;

	public boolean isActive() {
		return this.active;
	}

	/** True while this binding's key must be ignored because a newer key is held. */
	public boolean isBindingSuppressed(KeyBinding binding) {
		if (!this.active || binding == null || this.suppressed.isEmpty()) {
			return false;
		}
		InputUtil.Key key = ((KeyBindingAccessor) binding).utilityx$getBoundKey();
		return key != null
				&& key.getCategory() == InputUtil.Type.KEYSYM
				&& this.suppressed.contains(key.getCode());
	}

	/** Drops every held stack and suppression; the next frame starts clean. */
	public void reset() {
		this.active = false;
		this.suppressed.clear();
		for (List<Integer> stack : this.stacks) {
			stack.clear();
		}
	}

	/**
	 * Called once per rendered frame, before the game tick builds its movement
	 * input. Polling the keys at frame rate keeps the press order finer than the
	 * tick, which is also where real keyboard events arrive.
	 */
	public void frame(MinecraftClient client) {
		UtilityXConfig config = UtilityXClient.config();
		Window window = client.getWindow();
		if (!config.snapTapEnabled
				|| client.options == null
				|| window == null
				|| client.player == null
				|| client.world == null
				|| client.currentScreen != null
				|| client.getOverlay() != null
				|| !client.isWindowFocused()) {
			reset();
			return;
		}

		this.active = true;
		List<SnapTapGroup> groups = config.snapTapGroups;
		int groupCount = groups == null ? 0 : groups.size();
		while (this.stacks.size() < groupCount) {
			this.stacks.add(new ArrayList<>());
		}
		while (this.stacks.size() > groupCount) {
			this.stacks.remove(this.stacks.size() - 1);
		}
		this.suppressed.clear();

		for (int index = 0; index < groupCount; index++) {
			SnapTapGroup group = groups.get(index);
			List<Integer> stack = this.stacks.get(index);
			if (group == null || !effective(config, group, null)) {
				stack.clear();
				continue;
			}

			// Keys that were released, removed, switched off or unbound only stop
			// taking part; the older keys that are still held keep their order.
			for (Iterator<Integer> iterator = stack.iterator(); iterator.hasNext();) {
				int code = iterator.next();
				SnapTapKey entry = group.find(code);
				if (entry == null
						|| !effective(config, group, entry)
						|| !InputUtil.isKeyPressed(window, code)) {
					iterator.remove();
				}
			}

			// A key only counts as a new press when it was not held on the previous
			// frame, so auto-repeat and held keys cannot reorder the stack.
			for (SnapTapKey entry : group.keys) {
				if (entry == null || !effective(config, group, entry)) {
					continue;
				}
				if (!InputUtil.isKeyPressed(window, entry.code) || stack.contains(entry.code)) {
					continue;
				}
				stack.add(entry.code);
			}

			// Every held key except the newest one is suppressed, so a single held
			// key of a group is never touched and normal input stays intact.
			for (int held = 0; held < stack.size() - 1; held++) {
				this.suppressed.add(stack.get(held));
			}
		}
	}

	/**
	 * Whether a key takes part. With the global switch on, every key of every
	 * enabled group competes; otherwise the per-key switch is respected as well.
	 */
	private static boolean effective(UtilityXConfig config, SnapTapGroup group, SnapTapKey key) {
		if (config.snapTapGlobal) {
			return true;
		}
		return group.enabled && (key == null || key.enabled);
	}

	/** True for the GLFW key codes an ordinary keyboard can send. */
	public static boolean isKeyboardKey(int code) {
		return code >= GLFW.GLFW_KEY_SPACE && code <= GLFW.GLFW_KEY_LAST;
	}
}
