package com.pearlfinder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.awt.Color;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** See-through menu with hue, saturation and brightness bars. */
public class ColorScreen extends Screen {
	private static final int W = 220, H = 232, INNER = 196;

	private static void play(String name) {
		SoundEvent sound = SoundEvent.createVariableRangeEvent(
				Identifier.fromNamespaceAndPath("pearlfinder", name));
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f));
	}

	private boolean editingAura = false;
	private final float[] hsb = new float[3];

	public ColorScreen() {
		super(Component.literal("Pearl Finder"));
	}

	private int left() { return (width - W) / 2; }
	private int top() { return (height - H) / 2; }
	private int color() { return editingAura ? Settings.auraColor : Settings.lineColor; }

	@Override
	protected void init() {
		int c = color();
		Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, hsb);
		int x = left() + 12, y = top();

		addRenderableWidget(new Flat(x, y + 22, 96, () -> "Trail color", () -> !editingAura,
				() -> { editingAura = false; rebuildWidgets(); }));
		addRenderableWidget(new Flat(x + 100, y + 22, 96, () -> "Aura color", () -> editingAura,
				() -> { editingAura = true; rebuildWidgets(); }));

		addRenderableWidget(new Bar(x, y + 54, 0));
		addRenderableWidget(new Bar(x, y + 80, 1));
		addRenderableWidget(new Bar(x, y + 106, 2));

		if (editingAura) {
			addRenderableWidget(new Flat(x, y + 146, INNER,
					() -> "Aura style: " + (Settings.nebula ? "Nebula" : "Single color"), () -> false,
					() -> Settings.nebula = !Settings.nebula));
		}
		addRenderableWidget(new Flat(x, y + 192, INNER,
				() -> "Pearl Finder: " + (Settings.enabled ? "ON" : "OFF"), () -> Settings.enabled,
				() -> Settings.enabled = !Settings.enabled));
		addRenderableWidget(new Flat(x, y + 170, INNER, () -> "Done", () -> false, this::onClose));
	}

	/** A color that cycles through the rainbow; offset shifts it along. */
	private static int rainbow(float offset) {
		float hue = (System.currentTimeMillis() % 4000) / 4000f + offset;
		return 0xFF000000 | Color.HSBtoRGB(hue, 0.8f, 1f);
	}

	/** No blur and no dimming, so the game stays visible. */
	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		int x = left(), y = top();
		g.fill(x, y, x + W, y + H, 0x80000000);
		for (int i = 0; i < W; i += 4) {
			g.fill(x + i, y - 2, x + i + 4, y, rainbow(i / (float) W));
			g.fill(x + i, y + H, x + i + 4, y + H + 2, rainbow(-i / (float) W));
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		int x = left() + 12, y = top();
		g.drawCenteredString(font, "* PEARL FINDER *", width / 2, y + 8, rainbow(0));
		g.drawString(font, "1. Drag to pick a color", x, y + 44, 0xFFFFFFFF);
		g.drawString(font, "2. Strength (left = white)", x, y + 70, 0xFFFFFFFF);
		g.drawString(font, "3. Brightness (left = dark)", x, y + 96, 0xFFFFFFFF);
		preview(g, x, y + 132);
		g.drawCenteredString(font, "Saved when you close", width / 2, y + 218, 0xFFAAAAAA);
	}

	/** Live preview: a pearl flying along the trail with its aura. */
	private void preview(GuiGraphics g, int x, int y) {
		int line = Settings.lineColor;
		g.fill(x, y - 3, x + INNER, y + 3, 0x40000000 | line);
		g.fill(x, y - 2, x + INNER, y + 2, 0xFF000000 | line);
		g.fill(x, y - 1, x + INNER, y, 0xC0FFFFFF);

		long time = System.currentTimeMillis();
		int px = x + 10 + (int) (time % 2500 / 2500f * (INNER - 20));
		int glow = Settings.nebula ? 0xB45CFF : Settings.auraColor;
		for (int r = 10; r >= 4; r -= 2) {
			g.fill(px - r, y - r + 3, px + r, y + r - 3, 0x30000000 | glow);
			g.fill(px - r + 3, y - r, px + r - 3, y + r, 0x30000000 | glow);
		}
		g.fill(px - 3, y - 3, px + 3, y + 3, 0xFF146B5C);
	}

	@Override
	public void onClose() {
		Settings.save();
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** A gradient bar: 0 = color, 1 = strength, 2 = brightness. */
	private class Bar extends AbstractSliderButton {
		private final int channel;

		Bar(int x, int y, int channel) {
			super(x, y, INNER, 14, Component.empty(), hsb[channel]);
			this.channel = channel;
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
			for (int i = 0; i < width; i++) {
				float t = i / (float) (width - 1);
				int rgb = Color.HSBtoRGB(
						channel == 0 ? t : hsb[0],
						channel == 1 ? t : channel == 0 ? 1 : hsb[1],
						channel == 2 ? t : channel == 0 ? 1 : hsb[2]);
				g.fill(getX() + i, getY() + 3, getX() + i + 1, getY() + height - 3, 0xFF000000 | rgb);
			}
			int knob = getX() + (int) (value * (width - 3));
			g.fill(knob, getY(), knob + 3, getY() + height, 0xFFFFFFFF);
		}

		@Override
		protected void updateMessage() {
		}

		/** Sliders click when released. */
		@Override
		public void onRelease(MouseButtonEvent event) {
			play("click");
		}

		@Override
		protected void applyValue() {
			hsb[channel] = (float) value;
			int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF;
			if (editingAura) {
				Settings.auraColor = rgb;
				Settings.nebula = false; // picking a color switches to the color ring
			} else {
				Settings.lineColor = rgb;
			}
		}
	}

	/** A flat, see-through button. */
	private class Flat extends AbstractWidget {
		private final Supplier<String> label;
		private final BooleanSupplier selected;
		private final Runnable action;

		Flat(int x, int y, int w, Supplier<String> label, BooleanSupplier selected, Runnable action) {
			super(x, y, w, 18, Component.literal(label.get()));
			this.label = label;
			this.selected = selected;
			this.action = action;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
			int shade = selected.getAsBoolean() ? 0x50FFFFFF : isHovered() ? 0x30FFFFFF : 0x18FFFFFF;
			g.fill(getX(), getY(), getX() + width, getY() + height, shade);
			g.drawCenteredString(font, label.get(), getX() + width / 2, getY() + 5, 0xFFFFFFFF);
		}

		@Override
		public void playDownSound(SoundManager manager) {
			play(label.get().equals("Done") ? "done" : "click");
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			action.run();
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}
}
