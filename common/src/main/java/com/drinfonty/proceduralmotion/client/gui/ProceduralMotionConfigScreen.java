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
		int startY = this.height / 2 - 110;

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

		// Row 2: Animation Style Preset (Default / Realistic / Cartoony)
		this.addRenderableWidget(Button.builder(
				presetText(config),
				btn -> {
					config.animationPreset = config.animationPreset.next();
					btn.setMessage(presetText(config));
				}
		).bounds(leftX, startY + 26, buttonWidth, buttonHeight).build());

		// Row 3: Locomotion + Turning
		this.addRenderableWidget(Button.builder(
				toggleText("Locomotion", config.locomotionEnabled),
				btn -> {
					config.locomotionEnabled = !config.locomotionEnabled;
					btn.setMessage(toggleText("Locomotion", config.locomotionEnabled));
				}
		).bounds(leftX, startY + 52, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Turning", config.turningEnabled),
				btn -> {
					config.turningEnabled = !config.turningEnabled;
					btn.setMessage(toggleText("Turning", config.turningEnabled));
				}
		).bounds(rightX, startY + 52, colWidth, buttonHeight).build());

		// Row 4: Falling & Landing + Damage Flinch
		this.addRenderableWidget(Button.builder(
				toggleText("Falling", config.fallingEnabled),
				btn -> {
					config.fallingEnabled = !config.fallingEnabled;
					btn.setMessage(toggleText("Falling", config.fallingEnabled));
				}
		).bounds(leftX, startY + 78, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Damage", config.damageEnabled),
				btn -> {
					config.damageEnabled = !config.damageEnabled;
					btn.setMessage(toggleText("Damage", config.damageEnabled));
				}
		).bounds(rightX, startY + 78, colWidth, buttonHeight).build());

		// Row 5: Combat + Physics Bounce
		this.addRenderableWidget(Button.builder(
				toggleText("Combat", config.combatEnabled),
				btn -> {
					config.combatEnabled = !config.combatEnabled;
					btn.setMessage(toggleText("Combat", config.combatEnabled));
				}
		).bounds(leftX, startY + 104, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Bounce", config.bounceEnabled),
				btn -> {
					config.bounceEnabled = !config.bounceEnabled;
					btn.setMessage(toggleText("Bounce", config.bounceEnabled));
				}
		).bounds(rightX, startY + 104, colWidth, buttonHeight).build());

		// Row 6: Idle Breathing + Animate Self
		this.addRenderableWidget(Button.builder(
				toggleText("Idle Breath", config.idleBreathingEnabled),
				btn -> {
					config.idleBreathingEnabled = !config.idleBreathingEnabled;
					btn.setMessage(toggleText("Idle Breath", config.idleBreathingEnabled));
				}
		).bounds(leftX, startY + 130, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Self (3rd)", config.animateSelf),
				btn -> {
					config.animateSelf = !config.animateSelf;
					btn.setMessage(toggleText("Self (3rd)", config.animateSelf));
				}
		).bounds(rightX, startY + 130, colWidth, buttonHeight).build());

		// Row 7: Animate Other Players + Limb Collision
		this.addRenderableWidget(Button.builder(
				toggleText("Other Players", config.animateOtherPlayers),
				btn -> {
					config.animateOtherPlayers = !config.animateOtherPlayers;
					btn.setMessage(toggleText("Other Players", config.animateOtherPlayers));
				}
		).bounds(leftX, startY + 156, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("Limb Collide", config.limbCollisionEnabled),
				btn -> {
					config.limbCollisionEnabled = !config.limbCollisionEnabled;
					btn.setMessage(toggleText("Limb Collide", config.limbCollisionEnabled));
				}
		).bounds(rightX, startY + 156, colWidth, buttonHeight).build());

		// Row 8: Real Camera Mode + Touch'n Motion Compat
		this.addRenderableWidget(Button.builder(
				realCameraModeText(config),
				btn -> {
					config.realCameraFollowFace = !config.realCameraFollowFace;
					btn.setMessage(realCameraModeText(config));
				}
		).bounds(leftX, startY + 182, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				toggleText("TouchMotion", config.touchMotionCompatEnabled),
				btn -> {
					config.touchMotionCompatEnabled = !config.touchMotionCompatEnabled;
					btn.setMessage(toggleText("TouchMotion", config.touchMotionCompatEnabled));
				}
		).bounds(rightX, startY + 182, colWidth, buttonHeight).build());

		// Row 9: Done + Reset
		this.addRenderableWidget(Button.builder(
				Component.literal("Done"),
				btn -> this.onClose()
		).bounds(leftX, startY + 208, colWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(
				Component.literal("Reset"),
				btn -> {
					config.resetToDefaults();
					this.rebuildWidgets();
				}
		).bounds(rightX, startY + 208, colWidth, buttonHeight).build());
	}

	private static Component realCameraModeText(ProceduralMotionConfig config) {
		return Component.literal("RealCam: " + (config.realCameraFollowFace ? "Face" : "Stable"));
	}

	private static Component presetText(ProceduralMotionConfig config) {
		return Component.literal("Style Preset: " + config.animationPreset.displayName);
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
