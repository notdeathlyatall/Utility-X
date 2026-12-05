package com.utilityx.config;

import java.util.ArrayList;
import java.util.List;

/**
 * A group of keyboard keys that snap tap treats as competing inputs: while two or
 * more enabled keys of the group are physically held, only the key that was
 * pressed last stays active in the game; releasing it hands control straight
 * back to the previous held key.
 *
 * <p>Groups are just key lists, so nothing is tied to WASD. A group can hold any
 * ordinary keyboard keys, and keys can be added, removed, switched on or off
 * from the Snap Tap page of the config screen.</p>
 */
public final class SnapTapGroup {
	public String name = "Group";
	public boolean enabled = true;
	public List<SnapTapKey> keys = new ArrayList<>();

	public SnapTapGroup() {
	}

	public static SnapTapGroup of(String name, int... codes) {
		SnapTapGroup group = new SnapTapGroup();
		group.name = name;
		for (int code : codes) {
			group.keys.add(new SnapTapKey(code));
		}
		return group;
	}

	public static SnapTapGroup empty(String name) {
		return of(name);
	}

	/** The entry for a key code, or {@code null} if the group does not hold it. */
	public SnapTapKey find(int code) {
		for (SnapTapKey key : this.keys) {
			if (key != null && key.code == code) {
				return key;
			}
		}
		return null;
	}

	public void addKey(int code) {
		if (this.keys == null) {
			this.keys = new ArrayList<>();
		}
		if (this.keys.size() >= UtilityXConfig.MAX_SNAP_TAP_KEYS || find(code) != null) {
			return;
		}
		this.keys.add(new SnapTapKey(code));
	}

	public void removeKey(int code) {
		if (this.keys != null) {
			this.keys.removeIf(key -> key.code == code);
		}
	}
}
