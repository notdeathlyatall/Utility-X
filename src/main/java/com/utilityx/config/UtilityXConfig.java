package com.utilityx.config;

/**
 * Persisted settings for both modules. Instances are serialised to
 * {@code config/utilityx.json} and sanitised on every load/save so an edited
 * file can never produce an invalid CPS range.
 */
public final class UtilityXConfig {
	public static final int MIN_CPS = 1;
	public static final int MAX_CPS = 20;
	public static final int MIN_NOTIFY_DURATION = 250;
	public static final int MAX_NOTIFY_DURATION = 10000;
	public static final int MIN_AIM_STRENGTH = 1;
	public static final int MAX_AIM_STRENGTH = 100;
	public static final int MIN_AIM_RANGE = 3;
	public static final int MAX_AIM_RANGE = 32;
	public static final int MIN_AIM_FOV = 10;
	public static final int MAX_AIM_FOV = 360;

	// Eagle
	public boolean eagleEnabled = false;
	public boolean notificationsEnabled = true;
	public int notificationDurationMs = 2000;
	public String eagleOnMessage = "Eagle enabled";
	public String eagleOffMessage = "Eagle disabled";

	// Auto clicker
	public boolean autoClickerEnabled = false;
	public boolean leftClickEnabled = true;
	public int leftMinCps = 5;
	public int leftMaxCps = 10;
	public boolean rightClickEnabled = true;
	public int rightMinCps = 5;
	public int rightMaxCps = 10;

	// Rapid tap
	public boolean rapidTapEnabled = false;

	// Aim assist
	public boolean aimAssistEnabled = false;
	public boolean aimbotMode = false;
	public int aimAssistStrength = 55;
	public int aimAssistRange = 8;
	public int aimAssistFov = 90;

	public void setEagleOnMessage(String message) {
		this.eagleOnMessage = sanitiseMessage(message, "Eagle enabled");
	}

	public void setEagleOffMessage(String message) {
		this.eagleOffMessage = sanitiseMessage(message, "Eagle disabled");
	}

	public void setNotificationDurationMs(int durationMs) {
		this.notificationDurationMs = clamp(durationMs, MIN_NOTIFY_DURATION, MAX_NOTIFY_DURATION);
	}

	public void setLeftMinCps(int cps) {
		this.leftMinCps = clamp(cps, MIN_CPS, MAX_CPS);
		if (this.leftMinCps > this.leftMaxCps) {
			this.leftMaxCps = this.leftMinCps;
		}
	}

	public void setLeftMaxCps(int cps) {
		this.leftMaxCps = clamp(cps, MIN_CPS, MAX_CPS);
		if (this.leftMaxCps < this.leftMinCps) {
			this.leftMinCps = this.leftMaxCps;
		}
	}

	public void setRightMinCps(int cps) {
		this.rightMinCps = clamp(cps, MIN_CPS, MAX_CPS);
		if (this.rightMinCps > this.rightMaxCps) {
			this.rightMaxCps = this.rightMinCps;
		}
	}

	public void setRightMaxCps(int cps) {
		this.rightMaxCps = clamp(cps, MIN_CPS, MAX_CPS);
		if (this.rightMaxCps < this.rightMinCps) {
			this.rightMinCps = this.rightMaxCps;
		}
	}

	public void setAimAssistStrength(int strength) {
		this.aimAssistStrength = clamp(strength, MIN_AIM_STRENGTH, MAX_AIM_STRENGTH);
	}

	public void setAimAssistRange(int range) {
		this.aimAssistRange = clamp(range, MIN_AIM_RANGE, MAX_AIM_RANGE);
	}

	public void setAimAssistFov(int fov) {
		this.aimAssistFov = clamp(fov, MIN_AIM_FOV, MAX_AIM_FOV);
	}

	/**
	 * Forces every field into a safe range. Also repairs partially written or
	 * hand-edited config files.
	 */
	public void sanitise() {
		this.notificationDurationMs = clamp(this.notificationDurationMs, MIN_NOTIFY_DURATION, MAX_NOTIFY_DURATION);
		this.eagleOnMessage = sanitiseMessage(this.eagleOnMessage, "Eagle enabled");
		this.eagleOffMessage = sanitiseMessage(this.eagleOffMessage, "Eagle disabled");

		this.leftMinCps = clamp(this.leftMinCps, MIN_CPS, MAX_CPS);
		this.leftMaxCps = clamp(this.leftMaxCps, MIN_CPS, MAX_CPS);
		if (this.leftMaxCps < this.leftMinCps) {
			this.leftMaxCps = this.leftMinCps;
		}

		this.rightMinCps = clamp(this.rightMinCps, MIN_CPS, MAX_CPS);
		this.rightMaxCps = clamp(this.rightMaxCps, MIN_CPS, MAX_CPS);
		if (this.rightMaxCps < this.rightMinCps) {
			this.rightMaxCps = this.rightMinCps;
		}

		this.aimAssistStrength = clamp(this.aimAssistStrength, MIN_AIM_STRENGTH, MAX_AIM_STRENGTH);
		this.aimAssistRange = clamp(this.aimAssistRange, MIN_AIM_RANGE, MAX_AIM_RANGE);
		this.aimAssistFov = clamp(this.aimAssistFov, MIN_AIM_FOV, MAX_AIM_FOV);
	}

	private static String sanitiseMessage(String message, String fallback) {
		if (message == null || message.isBlank()) {
			return fallback;
		}
		String trimmed = message.trim();
		return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
	}

	public static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
