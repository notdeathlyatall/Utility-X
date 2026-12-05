package com.utilityx.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/**
 * Small centred HUD toast used for module on/off messages. Only one toast is kept
 * at a time, and nothing is drawn while a screen is open.
 */
public final class NotificationManager {
	private static final long FADE_MILLIS = 250L;

	private String message;
	private long expiresAt;

	public void show(String text, int durationMs) {
		if (text == null || text.isBlank()) {
			return;
		}
		String trimmed = text.length() > 128 ? text.substring(0, 128) : text;
		this.message = trimmed;
		this.expiresAt = System.currentTimeMillis() + Math.max(250, durationMs);
	}

	public void clear() {
		this.message = null;
		this.expiresAt = 0L;
	}

	public void tick() {
		if (this.message != null && System.currentTimeMillis() >= this.expiresAt) {
			this.message = null;
		}
	}

	public void render(DrawContext context, RenderTickCounter tickCounter) {
		if (this.message == null) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.textRenderer == null || client.options.hudHidden || client.currentScreen != null) {
			return;
		}
		long remaining = this.expiresAt - System.currentTimeMillis();
		if (remaining <= 0L) {
			this.message = null;
			return;
		}

		TextRenderer textRenderer = client.textRenderer;
		int textWidth = textRenderer.getWidth(this.message);
		int boxWidth = textWidth + 16;
		int boxHeight = textRenderer.fontHeight + 10;
		int x = (context.getScaledWindowWidth() - boxWidth) / 2;
		int y = 10;

		float alpha = Math.min(1.0F, remaining / (float) FADE_MILLIS);
		int alphaBits = (int) (alpha * 255.0F) << 24;
		int background = alphaBits | 0x101010;
		int foreground = alphaBits | 0xFFFFFF;

		context.fill(x, y, x + boxWidth, y + boxHeight, background);
		context.drawText(textRenderer, this.message, x + 8, y + 5, foreground, true);
	}
}
