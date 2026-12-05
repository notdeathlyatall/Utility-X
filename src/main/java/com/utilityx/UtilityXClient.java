package com.utilityx;

import com.utilityx.config.ConfigManager;
import com.utilityx.config.UtilityXConfig;
import com.utilityx.gui.UtilityXScreen;
import com.utilityx.hud.NotificationManager;
import com.utilityx.module.AimAssistModule;
import com.utilityx.module.AutoClickerModule;
import com.utilityx.module.EagleModule;
import com.utilityx.module.RapidTapModule;
import com.utilityx.module.SnapTapModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class UtilityXClient implements ClientModInitializer {
	public static final String MOD_ID = "utilityx";
	public static final Logger LOGGER = LoggerFactory.getLogger("UtilityX");

	private static final int DEFAULT_EAGLE_KEY = GLFW.GLFW_KEY_B;
	private static final int DEFAULT_MENU_KEY = GLFW.GLFW_KEY_RIGHT_SHIFT;
	private static final int DEFAULT_AIM_KEY = GLFW.GLFW_KEY_N;
	private static final int DEFAULT_RAPID_TAP_KEY = GLFW.GLFW_KEY_V;

	public static final EagleModule EAGLE = new EagleModule();
	public static final AutoClickerModule AUTO_CLICKER = new AutoClickerModule();
	public static final AimAssistModule AIM_ASSIST = new AimAssistModule();
	public static final RapidTapModule RAPID_TAP = new RapidTapModule();
	public static final SnapTapModule SNAP_TAP = new SnapTapModule();
	public static final NotificationManager NOTIFICATIONS = new NotificationManager();

	private static UtilityXConfig config = new UtilityXConfig();
	private static KeyBinding eagleKey;
	private static KeyBinding menuKey;
	private static KeyBinding aimKey;
	private static KeyBinding rapidTapKey;

	public static UtilityXConfig config() {
		return config;
	}

	public static KeyBinding eagleKey() {
		return eagleKey;
	}

	public static KeyBinding menuKey() {
		return menuKey;
	}

	public static KeyBinding aimKey() {
		return aimKey;
	}

	public static KeyBinding rapidTapKey() {
		return rapidTapKey;
	}

	@Override
	public void onInitializeClient() {
		config = ConfigManager.load();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
		eagleKey = KeyBindingHelper.registerKeyBinding(
				new KeyBinding("key.utilityx.eagle", InputUtil.Type.KEYSYM, DEFAULT_EAGLE_KEY, category));
		menuKey = KeyBindingHelper.registerKeyBinding(
				new KeyBinding("key.utilityx.menu", InputUtil.Type.KEYSYM, DEFAULT_MENU_KEY, category));
		aimKey = KeyBindingHelper.registerKeyBinding(
				new KeyBinding("key.utilityx.aim", InputUtil.Type.KEYSYM, DEFAULT_AIM_KEY, category));
		rapidTapKey = KeyBindingHelper.registerKeyBinding(
				new KeyBinding("key.utilityx.rapidtap", InputUtil.Type.KEYSYM, DEFAULT_RAPID_TAP_KEY, category));

		ClientTickEvents.START_CLIENT_TICK.register(EAGLE::tick);
		ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> resetInputState());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			resetInputState();
			ConfigManager.save(config);
		});
		HudElementRegistry.addLast(Identifier.of(MOD_ID, "notifications"), NOTIFICATIONS::render);
	}

	private void onEndTick(MinecraftClient client) {
		while (eagleKey.wasPressed()) {
			setEagleEnabled(!config.eagleEnabled);
		}
		while (menuKey.wasPressed()) {
			openConfigScreen(client);
		}
		while (aimKey.wasPressed()) {
			setAimAssistEnabled(!config.aimAssistEnabled);
		}
		while (rapidTapKey.wasPressed()) {
			setRapidTapEnabled(!config.rapidTapEnabled);
		}

		AUTO_CLICKER.tick();
		NOTIFICATIONS.tick();
		ConfigManager.flush(config);

		if (client.player == null || client.world == null) {
			resetInputState();
		}
	}

	private static void openConfigScreen(MinecraftClient client) {
		if (client.currentScreen == null) {
			client.setScreen(new UtilityXScreen());
		}
	}

	/** Used by the mixin while the player's input is being built. */
	public static boolean shouldForceSneak() {
		if (!EAGLE.isActive()) {
			return false;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player != null
				&& client.world != null
				&& client.currentScreen == null
				&& client.isWindowFocused();
	}

	public static void setEagleEnabled(boolean enabled) {
		if (config.eagleEnabled == enabled) {
			return;
		}
		config.eagleEnabled = enabled;
		EAGLE.reset();
		ConfigManager.save(config);
		if (config.notificationsEnabled) {
			NOTIFICATIONS.show(enabled ? config.eagleOnMessage : config.eagleOffMessage, config.notificationDurationMs);
		}
	}

	public static void setAutoClickerEnabled(boolean enabled) {
		if (config.autoClickerEnabled == enabled) {
			return;
		}
		config.autoClickerEnabled = enabled;
		AUTO_CLICKER.reset();
		ConfigManager.save(config);
		if (config.notificationsEnabled) {
			NOTIFICATIONS.show(enabled ? "Auto Clicker enabled" : "Auto Clicker disabled", config.notificationDurationMs);
		}
	}

	public static void setAimAssistEnabled(boolean enabled) {
		if (config.aimAssistEnabled == enabled) {
			return;
		}
		config.aimAssistEnabled = enabled;
		AIM_ASSIST.reset();
		ConfigManager.save(config);
		if (config.notificationsEnabled) {
			String mode = config.aimbotMode ? "Aimbot" : "Aim Assist";
			NOTIFICATIONS.show(enabled ? mode + " enabled" : mode + " disabled", config.notificationDurationMs);
		}
	}

	public static void setSnapTapEnabled(boolean enabled) {
		if (config.snapTapEnabled == enabled) {
			return;
		}
		config.snapTapEnabled = enabled;
		SNAP_TAP.reset();
		ConfigManager.save(config);
		if (config.notificationsEnabled) {
			NOTIFICATIONS.show(enabled ? "Snap Tap enabled" : "Snap Tap disabled", config.notificationDurationMs);
		}
	}

	public static void setRapidTapEnabled(boolean enabled) {
		if (config.rapidTapEnabled == enabled) {
			return;
		}
		config.rapidTapEnabled = enabled;
		RAPID_TAP.reset();
		ConfigManager.save(config);
		if (config.notificationsEnabled) {
			NOTIFICATIONS.show(enabled ? "Rapid Tap enabled" : "Rapid Tap disabled", config.notificationDurationMs);
		}
	}

	/** Drops every temporary input state the mod may be holding. */
	public static void resetInputState() {
		EAGLE.reset();
		AUTO_CLICKER.reset();
		AIM_ASSIST.reset();
		RAPID_TAP.reset();
		SNAP_TAP.reset();
	}
}
