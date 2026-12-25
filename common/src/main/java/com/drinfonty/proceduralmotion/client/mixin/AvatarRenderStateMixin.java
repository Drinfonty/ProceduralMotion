package com.drinfonty.proceduralmotion.client.mixin;

import com.drinfonty.proceduralmotion.animation.ProceduralPose;
import com.drinfonty.proceduralmotion.client.render.ProceduralRenderStateAccess;
import java.util.UUID;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements ProceduralRenderStateAccess {
	@Unique
	private final ProceduralPose proceduralmotion$pose = new ProceduralPose();

	@Unique
	private boolean proceduralmotion$active = false;

	@Unique
	private UUID proceduralmotion$playerUuid = null;

	@Override
	public ProceduralPose proceduralmotion$getPose() {
		return this.proceduralmotion$pose;
	}

	@Override
	public boolean proceduralmotion$isActive() {
		return this.proceduralmotion$active;
	}

	@Override
	public void proceduralmotion$setActive(boolean active) {
		this.proceduralmotion$active = active;
	}

	@Override
	public UUID proceduralmotion$getPlayerUuid() {
		return this.proceduralmotion$playerUuid;
	}

	@Override
	public void proceduralmotion$setPlayerUuid(UUID uuid) {
		this.proceduralmotion$playerUuid = uuid;
	}
}
