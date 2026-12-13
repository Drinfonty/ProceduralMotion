package com.drinfonty.proceduralmotion.neoforge;

import com.drinfonty.proceduralmotion.ProceduralMotionMod;
import com.drinfonty.proceduralmotion.client.gui.ProceduralMotionConfigScreen;
import com.drinfonty.proceduralmotion.neoforge.client.ProceduralMotionNeoForgeClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(ProceduralMotionMod.MOD_ID)
public class ProceduralMotionNeoForge {
	public ProceduralMotionNeoForge(ModContainer container) {
		ProceduralMotionMod.init();
		if (FMLEnvironment.getDist() == Dist.CLIENT) {
			container.registerExtensionPoint(IConfigScreenFactory.class, (mc, parent) -> new ProceduralMotionConfigScreen(parent));
			ProceduralMotionNeoForgeClient.init();
		}
	}
}
