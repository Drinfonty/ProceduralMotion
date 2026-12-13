package com.drinfonty.proceduralmotion.client.integration;

import com.drinfonty.proceduralmotion.client.gui.ProceduralMotionConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return ProceduralMotionConfigScreen::new;
	}
}
