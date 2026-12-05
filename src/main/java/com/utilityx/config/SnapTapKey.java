package com.utilityx.config;

/**
 * One keyboard key inside a snap tap group.
 *
 * <p>{@code code} is the GLFW key code, so any ordinary keyboard key (letters,
 * digits, arrows, space, shift, ctrl, alt, F-keys, keypad) can take part. A key
 * that is switched off is ignored by the priority system but stays configured,
 * so it can be switched back on without pressing it again.</p>
 */
public final class SnapTapKey {
	public int code;
	public boolean enabled = true;

	public SnapTapKey() {
	}

	public SnapTapKey(int code) {
		this.code = code;
	}
}
