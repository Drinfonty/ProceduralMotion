package com.drinfonty.proceduralmotion.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;

public class ProceduralMotionConfig {
	public static final float MIN_INTENSITY = 0.25f;
	public static final float MAX_INTENSITY = 1.50f;

	private static final File DEFAULT_CONFIG_FILE = new File("config", "proceduralmotion.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public boolean enabled = true;
	public AnimationPreset animationPreset = AnimationPreset.DEFAULT;
	public float animationIntensity = 1.0f;
	public boolean locomotionEnabled = true;
	public boolean turningEnabled = true;
	public boolean fallingEnabled = true;
	public boolean damageEnabled = true;
	public boolean combatEnabled = true;
	public boolean bounceEnabled = true;
	public boolean limbCollisionEnabled = true;
	public boolean touchMotionCompatEnabled = true;
	public boolean realCameraCompatEnabled = true;
	public boolean realCameraFollowFace = true;
	public boolean idleBreathingEnabled = true;
	public boolean animateSelf = true;
	public boolean animateOtherPlayers = true;

	private static ProceduralMotionConfig instance;

	public static ProceduralMotionConfig get() {
		if (instance == null) {
			instance = load(DEFAULT_CONFIG_FILE);
		}
		return instance;
	}

	public static ProceduralMotionConfig load() {
		return load(DEFAULT_CONFIG_FILE);
	}

	public static ProceduralMotionConfig load(File file) {
		ProceduralMotionConfig config = new ProceduralMotionConfig();
		if (file != null && file.exists()) {
			try (FileReader reader = new FileReader(file)) {
				JsonElement element = JsonParser.parseReader(reader);
				if (element != null && element.isJsonObject()) {
					JsonObject obj = element.getAsJsonObject();
					if (obj.has("enabled")) config.enabled = obj.get("enabled").getAsBoolean();
					if (obj.has("animationPreset")) config.animationPreset = AnimationPreset.fromName(obj.get("animationPreset").getAsString());
					if (obj.has("animationIntensity")) config.animationIntensity = obj.get("animationIntensity").getAsFloat();
					if (obj.has("locomotionEnabled")) config.locomotionEnabled = obj.get("locomotionEnabled").getAsBoolean();
					if (obj.has("turningEnabled")) config.turningEnabled = obj.get("turningEnabled").getAsBoolean();
					if (obj.has("fallingEnabled")) config.fallingEnabled = obj.get("fallingEnabled").getAsBoolean();
					if (obj.has("damageEnabled")) config.damageEnabled = obj.get("damageEnabled").getAsBoolean();
					if (obj.has("combatEnabled")) config.combatEnabled = obj.get("combatEnabled").getAsBoolean();
					if (obj.has("bounceEnabled")) config.bounceEnabled = obj.get("bounceEnabled").getAsBoolean();
					if (obj.has("limbCollisionEnabled")) config.limbCollisionEnabled = obj.get("limbCollisionEnabled").getAsBoolean();
					if (obj.has("touchMotionCompatEnabled")) config.touchMotionCompatEnabled = obj.get("touchMotionCompatEnabled").getAsBoolean();
					if (obj.has("realCameraCompatEnabled")) config.realCameraCompatEnabled = obj.get("realCameraCompatEnabled").getAsBoolean();
					if (obj.has("realCameraFollowFace")) config.realCameraFollowFace = obj.get("realCameraFollowFace").getAsBoolean();
					if (obj.has("idleBreathingEnabled")) config.idleBreathingEnabled = obj.get("idleBreathingEnabled").getAsBoolean();
					if (obj.has("animateSelf")) config.animateSelf = obj.get("animateSelf").getAsBoolean();
					if (obj.has("animateOtherPlayers")) config.animateOtherPlayers = obj.get("animateOtherPlayers").getAsBoolean();
				}
			} catch (Exception e) {
				System.err.println("[ProceduralMotion] Failed to load config: " + e.getMessage());
			}
		}
		config.validate();
		if (file != null) {
			config.save(file);
		}
		return config;
	}

	public void validate() {
		if (animationPreset == null) {
			animationPreset = AnimationPreset.DEFAULT;
		}
		if (Float.isNaN(animationIntensity) || Float.isInfinite(animationIntensity)) {
			animationIntensity = 1.0f;
		}
		animationIntensity = Math.max(MIN_INTENSITY, Math.min(MAX_INTENSITY, animationIntensity));
	}

	public void save() {
		save(DEFAULT_CONFIG_FILE);
	}

	public void save(File file) {
		validate();
		try {
			File parent = file.getParentFile();
			if (parent != null && !parent.exists()) {
				parent.mkdirs();
			}
			try (FileWriter writer = new FileWriter(file)) {
				GSON.toJson(this, writer);
			}
		} catch (Exception e) {
			System.err.println("[ProceduralMotion] Failed to save config: " + e.getMessage());
		}
	}

	public void resetToDefaults() {
		this.enabled = true;
		this.animationPreset = AnimationPreset.DEFAULT;
		this.animationIntensity = 1.0f;
		this.locomotionEnabled = true;
		this.turningEnabled = true;
		this.fallingEnabled = true;
		this.damageEnabled = true;
		this.combatEnabled = true;
		this.bounceEnabled = true;
		this.limbCollisionEnabled = true;
		this.touchMotionCompatEnabled = true;
		this.realCameraCompatEnabled = true;
		this.realCameraFollowFace = true;
		this.idleBreathingEnabled = true;
		this.animateSelf = true;
		this.animateOtherPlayers = true;
	}
}
