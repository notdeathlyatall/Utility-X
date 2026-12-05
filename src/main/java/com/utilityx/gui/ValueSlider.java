package com.utilityx.gui;

import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Vanilla slider bound to an integer range with step snapping. */
public class ValueSlider extends SliderWidget {
	private final int min;
	private final int max;
	private final int step;
	private final IntFunction<String> formatter;
	private final IntConsumer onChange;

	public ValueSlider(int x, int y, int width, int height, String label, int min, int max, int step,
			int initialValue, IntFunction<String> formatter, IntConsumer onChange) {
		super(x, y, width, height, Text.literal(label), toProgress(min, max, initialValue));
		this.min = min;
		this.max = max;
		this.step = step;
		this.formatter = formatter;
		this.onChange = onChange;
		this.updateMessage();
	}

	private static double toProgress(int min, int max, int value) {
		if (max <= min) {
			return 0.0D;
		}
		double clamped = Math.max(min, Math.min(max, value));
		return (clamped - min) / (double) (max - min);
	}

	private int currentValue() {
		int raw = (int) Math.round(this.min + this.value * (this.max - this.min));
		int snapped = this.min + Math.round((raw - this.min) / (float) this.step) * this.step;
		return Math.max(this.min, Math.min(this.max, snapped));
	}

	/** Re-reads the value from the config (e.g. after a related field was clamped). */
	public void syncFrom(int value) {
		double progress = toProgress(this.min, this.max, value);
		if (Math.abs(progress - this.value) > 0.0001D) {
			this.value = progress;
		}
		this.updateMessage();
	}

	@Override
	protected void updateMessage() {
		this.setMessage(Text.literal(this.formatter.apply(this.currentValue())));
	}

	@Override
	protected void applyValue() {
		this.onChange.accept(this.currentValue());
	}
}
