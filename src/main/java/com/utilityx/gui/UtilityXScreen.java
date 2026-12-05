package com.utilityx.gui;

import com.utilityx.UtilityXClient;
import com.utilityx.config.ConfigManager;
import com.utilityx.config.SnapTapGroup;
import com.utilityx.config.SnapTapKey;
import com.utilityx.config.UtilityXConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Configuration screen for both modules. Every change is written back to the
 * config immediately (coalesced on disk by {@link ConfigManager}).
 */
public class UtilityXScreen extends Screen {
	private static final int COLUMN_WIDTH = 200;
	private static final int ROW_STEP = 22;
	private static final int ROW_TOP = 50;
	private static final int LABEL_WIDTH = 84;
	private static final int TEXT_COLOR = 0xFFFFFFFF;
	private static final int MUTED_COLOR = 0xFFA0A0A0;
	private static final int ACCENT_COLOR = 0xFFFFD37F;
	private static final String[] AIM_HINTS = {
			"N toggles aim assist.",
			"Any living entity you can see",
			"can be targeted: players, mobs.",
			"Strength: higher = faster aim.",
			"In aimbot mode the view locks",
			"instantly, ignoring strength.",
			"Range and FOV still apply.",
	};
	private static final String[] RAPID_TAP_HINTS = {
			"V toggles rapid tap.",
			"A/D and W/S behave like snap tap:",
			"the key you press last wins at once.",
			"Let go of it while the other key is",
			"still held and that key takes over",
			"again with no release delay.",
			"Binding keys are never changed.",
	};

	private final List<Runnable> refreshers = new ArrayList<>();
	private final List<SliderBinding> sliderBindings = new ArrayList<>();
	private final List<CpsField> cpsFields = new ArrayList<>();

	private KeyBinding listeningBinding;
	private boolean updatingFields;
	/** 0 = Eagle and Auto Clicker, 1 = Aim Assist, 2 = Rapid Tap, 3 = Snap Tap. */
	private int page;
	/** Snap tap key capture: 0 = none, 1 = add a key, 2 = remove a key. */
	private int captureMode;
	private int snapTapGroupIndex;

	private int leftX;
	private int rightX;
	private int footerY;
	private int onMessageLabelY;
	private int offMessageLabelY;

	public UtilityXScreen() {
		super(Text.literal("UtilityX"));
	}

	@Override
	protected void init() {
		this.refreshers.clear();
		this.sliderBindings.clear();
		this.cpsFields.clear();
		this.listeningBinding = null;
		this.captureMode = 0;

		UtilityXConfig config = UtilityXClient.config();

		this.leftX = this.width / 2 - COLUMN_WIDTH - 6;
		this.rightX = this.width / 2 + 6;
		this.footerY = Math.min(this.height - 26, ROW_TOP + 7 * ROW_STEP + 8);
		this.onMessageLabelY = 0;
		this.offMessageLabelY = 0;

		switch (this.page) {
			case 0 -> buildMainPage(config);
			case 1 -> buildAimPage(config);
			case 2 -> buildRapidTapPage(config);
			default -> buildSnapTapPage(config);
		}

		this.addDrawableChild(ButtonWidget.builder(
				Text.literal(navLabel()),
				button -> {
					this.page = (this.page + 1) % 4;
					this.clearAndInit();
				}).position(6, 8).width(92).build());

		this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> this.close())
				.position(this.rightX, this.footerY)
				.width(COLUMN_WIDTH)
				.build());

		refreshAll();
	}

	private void buildMainPage(UtilityXConfig config) {
		int y = ROW_TOP;
		addToggle(this.leftX, y, "Eagle",
				() -> config.eagleEnabled,
				UtilityXClient::setEagleEnabled,
				"Automatically crouch near block edges to avoid walking off.");
		y += ROW_STEP;
		addToggle(this.leftX, y, "Notifications",
				() -> config.notificationsEnabled,
				enabled -> {
					config.notificationsEnabled = enabled;
					ConfigManager.requestSave();
				},
				"Show a short on-screen message when a module is enabled or disabled.");
		y += ROW_STEP;
		addSlider(this.leftX, y, UtilityXConfig.MIN_NOTIFY_DURATION, UtilityXConfig.MAX_NOTIFY_DURATION, 250,
				() -> config.notificationDurationMs,
				value -> {
					config.setNotificationDurationMs(value);
					ConfigManager.requestSave();
				},
				value -> "Duration: " + value + " ms",
				"How long notifications stay on screen, in milliseconds.");
		y += ROW_STEP;
		this.onMessageLabelY = y;
		addMessageField(this.leftX, y, () -> config.eagleOnMessage, config::setEagleOnMessage,
				"Message shown when Eagle is enabled.");
		y += ROW_STEP;
		this.offMessageLabelY = y;
		addMessageField(this.leftX, y, () -> config.eagleOffMessage, config::setEagleOffMessage,
				"Message shown when Eagle is disabled.");
		y += ROW_STEP;
		addKeybindButton(this.leftX, y, "Eagle key", UtilityXClient.eagleKey());

		int ry = ROW_TOP;
		addToggle(this.rightX, ry, "Auto Clicker",
				() -> config.autoClickerEnabled,
				UtilityXClient::setAutoClickerEnabled,
				"Hold the left or right mouse button to generate clicks automatically.");
		ry += ROW_STEP;
		addToggle(this.rightX, ry, "Left click",
				() -> config.leftClickEnabled,
				enabled -> {
					config.leftClickEnabled = enabled;
					ConfigManager.requestSave();
				},
				"Generate left clicks while the left mouse button is held.");
		ry += ROW_STEP;
		addCpsRow(this.rightX, ry, "Left min",
				() -> config.leftMinCps,
				value -> {
					config.setLeftMinCps(value);
					ConfigManager.requestSave();
				},
				"Left-click rate the ladder starts at and eases back to. Drag the slider or type a number and press Enter. Cannot be higher than the left maximum. Left clicks are queued into the tick's attack loop and the vanilla miss timer is cleared for each generated click, so rates above 20 CPS still reach the server.");
		ry += ROW_STEP;
		addCpsRow(this.rightX, ry, "Left max",
				() -> config.leftMaxCps,
				value -> {
					config.setLeftMaxCps(value);
					ConfigManager.requestSave();
				},
				"Peak left-click rate, up to 200 CPS: the ladder climbs here one CPS at a time, then drops by 1-2 CPS. Drag the slider or type a number and press Enter. Cannot be lower than the left minimum. Each left click is delivered as one attack or swing, several per tick when needed, so this is the rate the server receives.");
		ry += ROW_STEP;
		addToggle(this.rightX, ry, "Right click",
				() -> config.rightClickEnabled,
				enabled -> {
					config.rightClickEnabled = enabled;
					ConfigManager.requestSave();
				},
				"Generate right clicks while the right mouse button is held.");
		ry += ROW_STEP;
		addCpsRow(this.rightX, ry, "Right min",
				() -> config.rightMinCps,
				value -> {
					config.setRightMinCps(value);
					ConfigManager.requestSave();
				},
				"Right-click rate the ladder starts at and eases back to. Drag the slider or type a number and press Enter. Cannot be higher than the right maximum. The game processes item use once per tick, so the right button caps at 20 actions per second.");
		ry += ROW_STEP;
		addCpsRow(this.rightX, ry, "Right max",
				() -> config.rightMaxCps,
				value -> {
					config.setRightMaxCps(value);
					ConfigManager.requestSave();
				},
				"Peak right-click rate: the ladder climbs here one CPS at a time, then drops by 1-2 CPS. Drag the slider or type a number and press Enter. Cannot be lower than the right minimum. Vanilla processes one use per tick and items have their own delay, so the right button tops out at 20 per second.");

		addKeybindButton(this.leftX, this.footerY, "Menu key", UtilityXClient.menuKey());
	}

	private void buildAimPage(UtilityXConfig config) {
		int y = ROW_TOP;
		addToggle(this.leftX, y, "Aim Assist",
				() -> config.aimAssistEnabled,
				UtilityXClient::setAimAssistEnabled,
				"Smoothly turn the view towards the closest player or mob in range and inside the field of view. Default key N.");
		y += ROW_STEP;
		addToggle(this.leftX, y, "Aimbot mode",
				() -> config.aimbotMode,
				enabled -> {
					config.aimbotMode = enabled;
					ConfigManager.requestSave();
				},
				"ON: the view locks onto the target instantly and ignores the strength. OFF: the view eases towards the target at the chosen strength.");
		y += ROW_STEP;
		addSlider(this.leftX, y, UtilityXConfig.MIN_AIM_STRENGTH, UtilityXConfig.MAX_AIM_STRENGTH, 1,
				() -> config.aimAssistStrength,
				value -> {
					config.setAimAssistStrength(value);
					ConfigManager.requestSave();
				},
				value -> "Strength: " + value,
				"How fast the view eases towards a target: low is very gentle, high closes the angle quickly. Aimbot mode ignores this.");
		y += ROW_STEP;
		addSlider(this.leftX, y, UtilityXConfig.MIN_AIM_RANGE, UtilityXConfig.MAX_AIM_RANGE, 1,
				() -> config.aimAssistRange,
				value -> {
					config.setAimAssistRange(value);
					ConfigManager.requestSave();
				},
				value -> "Range: " + value + " blocks",
				"Targets further away than this are ignored, in both aim assist and aimbot mode.");
		y += ROW_STEP;
		addSlider(this.leftX, y, UtilityXConfig.MIN_AIM_FOV, UtilityXConfig.MAX_AIM_FOV, 5,
				() -> config.aimAssistFov,
				value -> {
					config.setAimAssistFov(value);
					ConfigManager.requestSave();
				},
				value -> "FOV: " + value + " deg",
				"Only targets inside this cone in front of the crosshair are picked. 360 covers every direction.");
		y += ROW_STEP;
		addKeybindButton(this.leftX, y, "Aim key", UtilityXClient.aimKey());
		addKeybindButton(this.leftX, this.footerY, "Menu key", UtilityXClient.menuKey());
	}

	private void buildRapidTapPage(UtilityXConfig config) {
		int y = ROW_TOP;
		addToggle(this.leftX, y, "Rapid Tap",
				() -> config.rapidTapEnabled,
				UtilityXClient::setRapidTapEnabled,
				"Snap tap for the movement keys: when A and D, or W and S, are held together, only the key pressed last moves you. Default key V.");
		y += ROW_STEP;
		addKeybindButton(this.leftX, y, "Rapid Tap key", UtilityXClient.rapidTapKey());
		addKeybindButton(this.leftX, this.footerY, "Menu key", UtilityXClient.menuKey());
	}

	/**
	 * Snap tap page: the module switches, the selected group with its per-key
	 * switches, and buttons to add, remove and regroup keys.
	 */
	private void buildSnapTapPage(UtilityXConfig config) {
		clampSnapTapSelection(config);
		int groupCount = config.snapTapGroups == null ? 0 : config.snapTapGroups.size();
		SnapTapGroup selected = selectedSnapTapGroup(config);

		int y = ROW_TOP;
		addToggle(this.leftX, y, "Snap Tap",
				() -> config.snapTapEnabled,
				UtilityXClient::setSnapTapEnabled,
				"Last input priority for ordinary keyboards: while two keys of a group are held, only the key pressed last is active, and releasing it hands control back to the key still held. No driver, firmware or special hardware needed.");
		y += ROW_STEP;
		addToggle(this.leftX, y, "Global (all keys)",
				() -> config.snapTapGlobal,
				enabled -> {
					config.snapTapGlobal = enabled;
					ConfigManager.requestSave();
				},
				"ON: every key of every group competes, ignoring the per-key switches. OFF: only keys that are switched on inside an enabled group take part.");
		y += ROW_STEP;
		String groupLabel = selected == null
				? "No groups - press New group"
				: "Group: " + selected.name + " (" + (this.snapTapGroupIndex + 1) + "/" + groupCount + ")";
		addButton(this.leftX, y, groupLabel, COLUMN_WIDTH, () -> {
			if (groupCount > 0) {
				this.snapTapGroupIndex = (this.snapTapGroupIndex + 1) % groupCount;
			}
			this.clearAndInit();
		}, "Click to switch to the next group. The keys of the selected group are shown on the right.");
		y += ROW_STEP;
		addToggle(this.leftX, y, "Group enabled",
				() -> {
					SnapTapGroup group = selectedSnapTapGroup(config);
					return group != null && group.enabled;
				},
				enabled -> {
					SnapTapGroup group = selectedSnapTapGroup(config);
					if (group != null) {
						group.enabled = enabled;
						ConfigManager.requestSave();
					}
				},
				"Turn the selected group on or off. Only enabled groups apply priority, so a group can be kept configured while it is out of the way.");
		y += ROW_STEP;
		addButton(this.leftX, y,
				this.captureMode == 1 ? "Add key: press a key (Esc)" : "Add key to group",
				COLUMN_WIDTH, () -> {
					this.captureMode = 1;
					refreshAll();
				},
				"Click, then press the keyboard key to add it to the selected group. Every normal keyboard key works: letters, digits, arrows, space, shift, ctrl, alt, F-keys, keypad. Escape cancels.");
		y += ROW_STEP;
		addButton(this.leftX, y,
				this.captureMode == 2 ? "Remove key: press a key (Esc)" : "Remove key from group",
				COLUMN_WIDTH, () -> {
					this.captureMode = 2;
					refreshAll();
				},
				"Click, then press the keyboard key to remove it from the selected group. Escape cancels.");
		y += ROW_STEP;
		addButton(this.leftX, y, "Reset to defaults", COLUMN_WIDTH, () -> {
			config.snapTapEnabled = false;
			config.snapTapGlobal = false;
			config.snapTapGroups = UtilityXConfig.defaultSnapTapGroups();
			this.snapTapGroupIndex = 0;
			ConfigManager.requestSave();
			this.clearAndInit();
		}, "Restore the default groups (A/D, W/S and both arrow pairs), switch every key back on and turn Snap Tap off.");

		// Right column: the keys of the selected group, two columns of five.
		if (selected != null) {
			for (int index = 0; index < selected.keys.size(); index++) {
				SnapTapKey key = selected.keys.get(index);
				int x = this.rightX + (index / 5) * 102;
				int keyY = ROW_TOP + (index % 5) * ROW_STEP;
				addButton(x, keyY, keyLabel(key), 98, () -> {
					SnapTapGroup group = selectedSnapTapGroup(UtilityXClient.config());
					SnapTapKey entry = group == null ? null : group.find(key.code);
					if (entry != null) {
						entry.enabled = !entry.enabled;
						ConfigManager.requestSave();
						this.clearAndInit();
					}
				}, "Click to switch this key on or off for snap tap. A key that is off keeps its normal behavior.");
			}
		}

		int bottom = ROW_TOP + 5 * ROW_STEP;
		addButton(this.rightX, bottom, "New group", COLUMN_WIDTH, () -> {
			if (config.snapTapGroups != null && config.snapTapGroups.size() < UtilityXConfig.MAX_SNAP_TAP_GROUPS) {
				config.snapTapGroups.add(SnapTapGroup.empty("Group " + (config.snapTapGroups.size() + 1)));
				this.snapTapGroupIndex = config.snapTapGroups.size() - 1;
				ConfigManager.requestSave();
				this.clearAndInit();
			}
		}, "Create an empty group and select it, then add keys with Add key. Up to " + UtilityXConfig.MAX_SNAP_TAP_GROUPS + " groups of " + UtilityXConfig.MAX_SNAP_TAP_KEYS + " keys.");
		addButton(this.rightX, bottom + ROW_STEP, "Delete group", COLUMN_WIDTH, () -> {
			if (config.snapTapGroups != null && !config.snapTapGroups.isEmpty()
					&& this.snapTapGroupIndex < config.snapTapGroups.size()) {
				config.snapTapGroups.remove(this.snapTapGroupIndex);
				if (this.snapTapGroupIndex >= config.snapTapGroups.size()) {
					this.snapTapGroupIndex = Math.max(0, config.snapTapGroups.size() - 1);
				}
				ConfigManager.requestSave();
				this.clearAndInit();
			}
		}, "Delete the selected group. Its keys go back to normal behavior.");

		addKeybindButton(this.leftX, this.footerY, "Menu key", UtilityXClient.menuKey());
	}

	private void clampSnapTapSelection(UtilityXConfig config) {
		int size = config.snapTapGroups == null ? 0 : config.snapTapGroups.size();
		if (size == 0) {
			this.snapTapGroupIndex = 0;
		} else {
			this.snapTapGroupIndex = Math.floorMod(this.snapTapGroupIndex, size);
		}
	}

	private SnapTapGroup selectedSnapTapGroup(UtilityXConfig config) {
		if (config.snapTapGroups == null || config.snapTapGroups.isEmpty()) {
			return null;
		}
		clampSnapTapSelection(config);
		return config.snapTapGroups.get(this.snapTapGroupIndex);
	}

	private static String keyLabel(SnapTapKey key) {
		String name = InputUtil.Type.KEYSYM.createFromCode(key.code).getLocalizedText().getString();
		return name + ": " + (key.enabled ? "ON" : "OFF");
	}

	private void addButton(int x, int y, String label, int width, Runnable action, String description) {
		ButtonWidget button = ButtonWidget.builder(Text.literal(label), pressed -> action.run())
				.position(x, y)
				.width(width)
				.build();
		button.setTooltip(Tooltip.of(Text.literal(description)));
		this.addDrawableChild(button);
	}

	private String navLabel() {
		return switch (this.page) {
			case 0 -> "Aim Assist >";
			case 1 -> "Rapid Tap >";
			case 2 -> "Snap Tap >";
			default -> "< Main";
		};
	}

	private void addToggle(int x, int y, String label, Supplier<Boolean> getter, Consumer<Boolean> setter, String description) {
		ButtonWidget button = ButtonWidget.builder(toggleText(label, getter.get()), pressed -> {
			setter.accept(!getter.get());
			refreshAll();
		}).position(x, y).width(COLUMN_WIDTH).build();
		button.setTooltip(Tooltip.of(Text.literal(description)));
		this.addDrawableChild(button);
		this.refreshers.add(() -> button.setMessage(toggleText(label, getter.get())));
	}

	private void addSlider(int x, int y, int min, int max, int step, IntSupplier getter, IntConsumer setter,
			IntFunction<String> formatter, String description) {
		int initial = getter.getAsInt();
		ValueSlider slider = new ValueSlider(x, y, COLUMN_WIDTH, 20, formatter.apply(initial), min, max, step,
				initial, formatter, value -> {
					setter.accept(value);
					refreshValues();
				});
		slider.setTooltip(Tooltip.of(Text.literal(description)));
		this.addDrawableChild(slider);
		this.sliderBindings.add(new SliderBinding(slider, getter));
	}

	/**
	 * A CPS row: a slider for quick changes plus a text box to type an exact
	 * value. Typed values are committed on Enter, when the box loses focus or
	 * when the screen closes, so a half-typed number never clamps its pair.
	 */
	private void addCpsRow(int x, int y, String label, IntSupplier getter, IntConsumer setter, String description) {
		int sliderWidth = COLUMN_WIDTH - 62;
		int initial = getter.getAsInt();
		ValueSlider slider = new ValueSlider(x, y, sliderWidth, 20,
				label + " CPS: " + initial, UtilityXConfig.MIN_CPS, UtilityXConfig.MAX_CPS, 1, initial,
				value -> label + " CPS: " + value, value -> {
					setter.accept(value);
					refreshValues();
				});
		slider.setTooltip(Tooltip.of(Text.literal(description)));
		this.addDrawableChild(slider);
		this.sliderBindings.add(new SliderBinding(slider, getter));

		TextFieldWidget field = new TextFieldWidget(this.textRenderer, x + sliderWidth + 4, y, 58, 20,
				Text.literal(label + " CPS"));
		field.setMaxLength(3);
		field.setTextPredicate(text -> text.isEmpty() || text.chars().allMatch(Character::isDigit));
		field.setText(Integer.toString(initial));
		field.setTooltip(Tooltip.of(Text.literal("Type a " + label.toLowerCase() + " CPS value ("
				+ UtilityXConfig.MIN_CPS + "-" + UtilityXConfig.MAX_CPS + ") and press Enter.")));
		this.addDrawableChild(field);
		this.cpsFields.add(new CpsField(field, getter, setter));
	}

	private void commitCpsField(CpsField binding) {
		String text = binding.field().getText().trim();
		int value = binding.getter().getAsInt();
		if (!text.isEmpty()) {
			try {
				value = Integer.parseInt(text);
			} catch (NumberFormatException ignored) {
				value = binding.getter().getAsInt();
			}
		}
		binding.setter().accept(UtilityXConfig.clamp(value, UtilityXConfig.MIN_CPS, UtilityXConfig.MAX_CPS));
		binding.field().setText(Integer.toString(binding.getter().getAsInt()));
		refreshValues();
	}

	/** Commits typed CPS values from boxes the player has clicked away from. */
	private void commitUnfocusedCpsFields() {
		for (CpsField binding : this.cpsFields) {
			if (binding.field().isFocused()) {
				continue;
			}
			if (!binding.field().getText().equals(Integer.toString(binding.getter().getAsInt()))) {
				commitCpsField(binding);
			}
		}
	}

	private void addMessageField(int x, int y, Supplier<String> getter, Consumer<String> setter, String description) {
		TextFieldWidget field = new TextFieldWidget(this.textRenderer, x + LABEL_WIDTH + 2, y,
				COLUMN_WIDTH - LABEL_WIDTH - 2, 20, Text.literal(description));
		field.setMaxLength(64);
		field.setText(getter.get());
		field.setChangedListener(value -> {
			if (this.updatingFields) {
				return;
			}
			setter.accept(value);
			ConfigManager.requestSave();
		});
		field.setTooltip(Tooltip.of(Text.literal(description)));
		this.addDrawableChild(field);
		this.refreshers.add(() -> {
			String current = getter.get();
			if (!field.getText().equals(current)) {
				this.updatingFields = true;
				field.setText(current);
				this.updatingFields = false;
			}
		});
	}

	private void addKeybindButton(int x, int y, String label, KeyBinding binding) {
		ButtonWidget button = ButtonWidget.builder(Text.empty(), pressed -> {
			this.listeningBinding = binding;
			refreshAll();
		}).position(x, y).width(COLUMN_WIDTH).build();
		button.setTooltip(Tooltip.of(Text.literal(
				"Click, then press a key to rebind. Delete or Backspace unbinds, Escape cancels.")));
		this.addDrawableChild(button);
		this.refreshers.add(() -> button.setMessage(Text.literal(keybindLabel(label, binding))));
	}

	private String keybindLabel(String label, KeyBinding binding) {
		if (this.listeningBinding == binding) {
			return label + ": press a key (Esc cancels)";
		}
		String key = binding.isUnbound() ? "Unbound" : binding.getBoundKeyLocalizedText().getString();
		return label + ": " + key;
	}

	private static Text toggleText(String label, boolean enabled) {
		return Text.literal(label + ": " + (enabled ? "ON" : "OFF"));
	}

	private void refreshAll() {
		for (Runnable refresher : this.refreshers) {
			refresher.run();
		}
		refreshValues();
	}

	private void refreshValues() {
		for (SliderBinding binding : this.sliderBindings) {
			binding.slider().syncFrom(binding.getter().getAsInt());
		}
		for (CpsField binding : this.cpsFields) {
			if (binding.field().isFocused()) {
				continue;
			}
			String current = Integer.toString(binding.getter().getAsInt());
			if (!binding.field().getText().equals(current)) {
				binding.field().setText(current);
			}
		}
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (this.captureMode != 0) {
			int keyCode = input.key();
			if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
				this.captureMode = 0;
				refreshAll();
				return true;
			}
			SnapTapGroup group = selectedSnapTapGroup(UtilityXClient.config());
			if (group != null && UtilityXConfig.isKeyboardKey(keyCode)) {
				if (this.captureMode == 1) {
					group.addKey(keyCode);
				} else {
					group.removeKey(keyCode);
				}
				ConfigManager.requestSave();
			}
			this.captureMode = 0;
			this.clearAndInit();
			return true;
		}
		KeyBinding binding = this.listeningBinding;
		if (binding != null) {
			int keyCode = input.key();
			if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
				this.listeningBinding = null;
				refreshAll();
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
				binding.setBoundKey(InputUtil.UNKNOWN_KEY);
			} else {
				binding.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(keyCode));
			}
			if (this.client != null) {
				this.client.options.write();
			}
			ConfigManager.save(UtilityXClient.config());
			this.listeningBinding = null;
			refreshAll();
			return true;
		}
		if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
			for (CpsField field : this.cpsFields) {
				if (field.field().isFocused()) {
					commitCpsField(field);
					return true;
				}
			}
		}
		return super.keyPressed(input);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		commitUnfocusedCpsFields();
		this.renderBackground(context, mouseX, mouseY, deltaTicks);
		super.render(context, mouseX, mouseY, deltaTicks);

		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 14, TEXT_COLOR);
		if (this.page == 0) {
			context.drawCenteredTextWithShadow(this.textRenderer, "Eagle edge protection & humanized auto clicker",
					this.width / 2, 26, MUTED_COLOR);
			context.drawText(this.textRenderer, "Eagle", this.leftX, 38, ACCENT_COLOR, false);
			context.drawText(this.textRenderer, "Auto Clicker", this.rightX, 38, ACCENT_COLOR, false);
			context.drawText(this.textRenderer, "ON message", this.leftX + 2, this.onMessageLabelY + 6, MUTED_COLOR, false);
			context.drawText(this.textRenderer, "OFF message", this.leftX + 2, this.offMessageLabelY + 6, MUTED_COLOR, false);
		} else if (this.page == 1) {
			context.drawCenteredTextWithShadow(this.textRenderer, "Smooth aim assist and aimbot",
					this.width / 2, 26, MUTED_COLOR);
			context.drawText(this.textRenderer, "Aim Assist", this.leftX, 38, ACCENT_COLOR, false);
			context.drawText(this.textRenderer, "How it behaves", this.rightX, 38, ACCENT_COLOR, false);
			int line = 52;
			for (String hint : AIM_HINTS) {
				context.drawText(this.textRenderer, hint, this.rightX, line, MUTED_COLOR, false);
				line += 12;
			}
		} else if (this.page == 2) {
			context.drawCenteredTextWithShadow(this.textRenderer, "Rapid tap - snap tap for movement keys",
					this.width / 2, 26, MUTED_COLOR);
			context.drawText(this.textRenderer, "Rapid Tap", this.leftX, 38, ACCENT_COLOR, false);
			context.drawText(this.textRenderer, "How it behaves", this.rightX, 38, ACCENT_COLOR, false);
			int line = 52;
			for (String hint : RAPID_TAP_HINTS) {
				context.drawText(this.textRenderer, hint, this.rightX, line, MUTED_COLOR, false);
				line += 12;
			}
		} else {
			SnapTapGroup group = selectedSnapTapGroup(UtilityXClient.config());
			context.drawCenteredTextWithShadow(this.textRenderer, "Snap Tap - priority: Last Input Priority",
					this.width / 2, 26, MUTED_COLOR);
			context.drawText(this.textRenderer, "Snap Tap", this.leftX, 38, ACCENT_COLOR, false);
			context.drawText(this.textRenderer, group == null ? "Keys" : "Keys in " + group.name,
					this.rightX, 38, ACCENT_COLOR, false);
		}
	}

	@Override
	public void removed() {
		for (CpsField binding : this.cpsFields) {
			if (!binding.field().getText().equals(Integer.toString(binding.getter().getAsInt()))) {
				commitCpsField(binding);
			}
		}
		ConfigManager.save(UtilityXClient.config());
		super.removed();
	}

	private record SliderBinding(ValueSlider slider, IntSupplier getter) {
	}

	private record CpsField(TextFieldWidget field, IntSupplier getter, IntConsumer setter) {
	}
}
