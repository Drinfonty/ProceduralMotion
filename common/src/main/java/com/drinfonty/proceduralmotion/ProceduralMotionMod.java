package com.drinfonty.proceduralmotion;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ProceduralMotionMod {
	public static final String MOD_ID = "proceduralmotion";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/**
	 * Per-tick animation diagnostics, off unless {@code -Dproceduralmotion.debug=true} is passed.
	 */
	public static final boolean DEBUG = Boolean.getBoolean("proceduralmotion.debug");

	private ProceduralMotionMod() {
	}

	public static void init() {
		LOGGER.info("Initializing ProceduralMotion common entry point!");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
