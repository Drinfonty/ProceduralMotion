package com.drinfonty.proceduralmotion.client.gui;

import com.drinfonty.proceduralmotion.config.ProceduralMotionConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ProceduralMotionConfigScreen extends Screen {
	private final Screen parent;

	public ProceduralMotionConfigScreen(Screen parent) {
		super(Component.literal("ProceduralMotion Configuration"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		ProceduralMotionConfig config = ProceduralMotionConfig.get();

		int buttonWidth = 236;
		int buttonHeight = 20;
		int colWidth = 115;
		int leftX = (this.width - buttonWidth) / 2;
		int rightX = leftX + colWidth + 6;
		int startY = this.height / 2 - 86;

		// Row 1: Master Toggle + Intensity Slider
		this.addRenderableWidget(Button.builder(
				toggleText("Mod", config.enabled),
				btn -> {
					config.enabled = !config.enabled;
					btn.setMessage(toggleText("Mod", config.enabled));
				}
		).bounds(leftX, startY, colWidth, buttonHeight).build());

		float range = ProceduralMotionConfig.MAX_INTENSITY - ProceduralMotionConfig.MIN_INTENSITY;
		double initialSlider = (config.animationIntensity - ProceduralMotionConfig.MIN_INTENSITY) / range;
		this.addRenderableWidget(new AbstractSliderButton(
				rightX, startY, colWidth, buttonHeight,
				Component.empty(),
				initialSlider
		) {
			{
				this.updateMessage();
			}

			@Override
			protected void updateMessage() {
				int pct = Math.round(config.animationIntensity * 100.0f);
				this.setMessage(Component.literal("Intensity: " + pct + "%"));
			}

			@Override
			protected void applyValue() {
				float raw = ProceduralMotionConfig.MIN_INTENSITY + (float) this.value * range;
				config.animationIntensity = Math.round(raw * 20.0f) / 20.0f;
				config.validate();
				this.updateMessage();
			}
		});

		// Row 2: Locomotion + Turning
		this.addRenderableWidget(Button.builder(
				toggleText("Locomotion", config.locomotionEnabled),
				btn -> {
					config.locomotionEnabled = !config.locomotionEnabled;
					btn.setMessage(toggleText("Locomotion", config.locomotionEnabled));
				}
		).bounds(leftX, startY + 26, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Turning", config.turningEnabled),
				btn -> {
					config.turningEnabled = !config.turningEnabled;
					btn.setMessage(toggleText("Turning", config.turningEnabled));
				}
		).bounds(rightX, startY + 26, colWidth, buttonHeight).build());

		// Row 3: Falling & Landing + Damage Flinch
		this.addRenderableWidget(Button.builder(
				toggleText("Falling", config.fallingEnabled),
				btn -> {
					config.fallingEnabled = !config.fallingEnabled;
					btn.setMessage(toggleText("Falling", config.fallingEnabled));
				}
		).bounds(leftX, startY + 52, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Damage", config.damageEnabled),
				btn -> {
					config.damageEnabled = !config.damageEnabled;
					btn.setMessage(toggleText("Damage", config.damageEnabled));
				}
		).bounds(rightX, startY + 52, colWidth, buttonHeight).build());

		// Row 4: Combat + Idle Breathing
		this.addRenderableWidget(Button.builder(
				toggleText("Combat", config.combatEnabled),
				btn -> {
					config.combatEnabled = !config.combatEnabled;
					btn.setMessage(toggleText("Combat", config.combatEnabled));
				}
		).bounds(leftX, startY + 78, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Idle Breath", config.idleBreathingEnabled),
				btn -> {
					config.idleBreathingEnabled = !config.idleBreathingEnabled;
					btn.setMessage(toggleText("Idle Breath", config.idleBreathingEnabled));
				}
		).bounds(rightX, startY + 78, colWidth, buttonHeight).build());

		// Row 5: Animate Self + Animate Other Players
		this.addRenderableWidget(Button.builder(
				toggleText("Self (3rd)", config.animateSelf),
				btn -> {
					config.animateSelf = !config.animateSelf;
					btn.setMessage(toggleText("Self (3rd)", config.animateSelf));
				}
		).bounds(leftX, startY + 104, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Others", config.animateOtherPlayers),
				btn -> {
					config.animateOtherPlayers = !config.animateOtherPlayers;
					btn.setMessage(toggleText("Others", config.animateOtherPlayers));
				}
		).bounds(rightX, startY + 104, colWidth, buttonHeight).build());

		// Row 6: Done + Reset
		this.addRenderableWidget(Button.builder(
				Component.literal("Done"),
				btn -> this.onClose()
		).bounds(leftX, startY + 142, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				Component.literal("Reset"),
				btn -> {
					config.resetToDefaults();
					this.rebuildWidgets();
				}
		).bounds(rightX, startY + 142, colWidth, buttonHeight).build());
	}

	private static Component toggleText(String label, boolean value) {
		return Component.literal(label + ": " + (value ? "ON" : "OFF"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
		this.extractTransparentBackground(extractor);
		extractor.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFF);
		super.extractRenderState(extractor, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		ProceduralMotionConfig.get().save();
		if (this.minecraft != null) {
			this.minecraft.setScreenAndShow(this.parent);
		}
	}
}
