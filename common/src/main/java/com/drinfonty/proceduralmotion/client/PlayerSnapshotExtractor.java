package com.drinfonty.proceduralmotion.client;

import com.drinfonty.proceduralmotion.animation.PlayerMotionInput;
import com.drinfonty.proceduralmotion.animation.PlayerMotionInput.ArmFreedom;
import com.drinfonty.proceduralmotion.animation.PlayerMotionInput.WeaponCategory;
import com.drinfonty.proceduralmotion.client.compat.TouchMotionCompat;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Extracts a version-agnostic {@link PlayerMotionInput} snapshot from a client-side player entity.
 */
public final class PlayerSnapshotExtractor {
	private PlayerSnapshotExtractor() {
	}

	public static void extract(AbstractClientPlayer player, PlayerMotionInput out) {
		out.x = player.getX();
		out.y = player.getY();
		out.z = player.getZ();

		out.bodyYaw = player.yBodyRot;
		out.headYaw = player.yHeadRot;
		out.headPitch = player.getXRot();

		out.onGround = player.onGround();
		out.sprinting = player.isSprinting();
		out.crouching = player.isCrouching();
		out.inWater = player.isInWater();
		out.swimming = player.isVisuallySwimming();
		out.fallFlying = player.isFallFlying();
		out.climbing = player.onClimbable();
		out.passenger = player.isPassenger();
		out.sleeping = player.isSleeping();
		out.autoSpinAttack = player.isAutoSpinAttack();
		out.deadOrDying = player.isDeadOrDying();

		out.hurtTime = player.hurtTime;
		out.hurtDuration = player.hurtDuration;
		out.hurtDirDegrees = player.getHurtDir();
		out.health = player.getHealth() + player.getAbsorptionAmount();

		out.attackAnim = player.attackAnim;
		out.swinging = player.swinging;
		HumanoidArm mainArm = player.getMainArm();
		out.mainArmRight = (mainArm == HumanoidArm.RIGHT);

		InteractionHand swingHand = (player.swinging && player.swingingArm != null)
				? player.swingingArm
				: InteractionHand.MAIN_HAND;
		boolean swingingMain = (swingHand == InteractionHand.MAIN_HAND);
		out.swingHandRight = swingingMain ? out.mainArmRight : !out.mainArmRight;

		ItemStack swingStack = swingingMain ? player.getMainHandItem() : player.getOffhandItem();
		out.weaponCategory = classifyWeapon(swingStack);

		ItemStack rightStack = out.mainArmRight ? player.getMainHandItem() : player.getOffhandItem();
		ItemStack leftStack = out.mainArmRight ? player.getOffhandItem() : player.getMainHandItem();
		InteractionHand rightHand = out.mainArmRight ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
		InteractionHand leftHand = out.mainArmRight ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;

		out.rightArmFreedom = classifyArmFreedom(player, rightStack, rightHand);
		out.leftArmFreedom = classifyArmFreedom(player, leftStack, leftHand);

		extractFootGroundDrops(player, out);
		out.waterDistanceBelow = extractWaterDistanceBelow(player);
		extractLimbClearances(player, out);
		out.externalFootIkActive = TouchMotionCompat.isTouchMotionFootIkActive();
	}

	/**
	 * Samples nearby solid block collision shapes in body-local front/back/right/left and overhead
	 * directions so limbs stop or tuck cleanly instead of clipping through walls or ceilings.
	 */
	private static void extractLimbClearances(AbstractClientPlayer player, PlayerMotionInput out) {
		if (player.isPassenger() || player.isSleeping()) {
			out.frontWallClearance = 1.0f;
			out.backWallClearance = 1.0f;
			out.rightWallClearance = 1.0f;
			out.leftWallClearance = 1.0f;
			out.ceilingClearance = 1.0f;
			return;
		}
		Level level = player.level();
		double px = player.getX();
		double py = player.getY();
		double pz = player.getZ();

		float yawRad = player.yBodyRot * (float) (Math.PI / 180.0);
		double sinY = Math.sin(yawRad);
		double cosY = Math.cos(yawRad);
		double fwdX = -sinY;
		double fwdZ = cosY;
		double rightX = -cosY;
		double rightZ = -sinY;

		BlockPos.MutableBlockPos scratch = new BlockPos.MutableBlockPos();
		out.frontWallClearance = sampleHorizontalClearance(level, scratch, px, py, pz, fwdX, fwdZ);
		out.backWallClearance = sampleHorizontalClearance(level, scratch, px, py, pz, -fwdX, -fwdZ);
		out.rightWallClearance = sampleHorizontalClearance(level, scratch, px, py, pz, rightX, rightZ);
		out.leftWallClearance = sampleHorizontalClearance(level, scratch, px, py, pz, -rightX, -rightZ);
		out.ceilingClearance = sampleCeilingClearance(level, scratch, px, py + 1.80, pz);
	}

	private static float sampleHorizontalClearance(
			Level level,
			BlockPos.MutableBlockPos pos,
			double px,
			double py,
			double pz,
			double dirX,
			double dirZ
	) {
		double yLow = py + 0.50;  // knee/leg swing height
		double yHigh = py + 1.25; // torso/arm swing height
		for (int step = 5; step <= 18; step++) {
			double dist = step * 0.05;
			double sx = px + dirX * dist;
			double sz = pz + dirZ * dist;
			if (isPointInsideSolid(level, pos, sx, yLow, sz) || isPointInsideSolid(level, pos, sx, yHigh, sz)) {
				return (float) dist;
			}
		}
		return 1.0f;
	}

	private static float sampleCeilingClearance(
			Level level,
			BlockPos.MutableBlockPos pos,
			double px,
			double headTopY,
			double pz
	) {
		for (int step = 1; step <= 18; step++) {
			double dist = step * 0.05;
			if (isPointInsideSolid(level, pos, px, headTopY + dist, pz)) {
				return (float) dist;
			}
		}
		return 1.0f;
	}

	private static boolean isPointInsideSolid(
			Level level,
			BlockPos.MutableBlockPos pos,
			double wx,
			double wy,
			double wz
	) {
		int bx = (int) Math.floor(wx);
		int by = (int) Math.floor(wy);
		int bz = (int) Math.floor(wz);
		pos.set(bx, by, bz);
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) {
			return false;
		}
		VoxelShape shape = state.getCollisionShape(level, pos);
		if (shape.isEmpty()) {
			return false;
		}
		double lx = wx - bx;
		double ly = wy - by;
		double lz = wz - bz;
		for (AABB box : shape.toAabbs()) {
			if (lx >= box.minX && lx <= box.maxX
					&& ly >= box.minY && ly <= box.maxY
					&& lz >= box.minZ && lz <= box.maxZ) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Scans straight down from the player's feet up to 20 blocks when airborne to detect open water below.
	 * Returns {@code Float.POSITIVE_INFINITY} if solid ground is encountered first or no water lies within 20 blocks.
	 */
	private static float extractWaterDistanceBelow(AbstractClientPlayer player) {
		if (player.onGround() || player.isInWater() || player.isPassenger()) {
			return Float.POSITIVE_INFINITY;
		}
		Level level = player.level();
		int bx = (int) Math.floor(player.getX());
		int bz = (int) Math.floor(player.getZ());
		double py = player.getY();
		int startY = (int) Math.floor(py);
		int minY = Math.max(level.getMinY(), startY - 21);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int y = startY; y >= minY; y--) {
			pos.set(bx, y, bz);
			BlockState state = level.getBlockState(pos);
			FluidState fluid = state.getFluidState();
			if (fluid.is(FluidTags.WATER)) {
				double waterSurfaceY = y + fluid.getHeight(level, pos);
				float dist = (float) Math.max(0.0, py - waterSurfaceY);
				return dist <= 20.0f ? dist : Float.POSITIVE_INFINITY;
			}
			if (!state.isAir() && !state.getCollisionShape(level, pos).isEmpty()) {
				// Solid ground lies between the player and any water underneath.
				return Float.POSITIVE_INFINITY;
			}
		}
		return Float.POSITIVE_INFINITY;
	}

	private static void extractFootGroundDrops(AbstractClientPlayer player, PlayerMotionInput out) {
		if (!player.onGround() || player.isInWater() || player.isPassenger()) {
			out.rightFootDrop = 0.0f;
			out.leftFootDrop = 0.0f;
			out.frontEdgeDrop = 0.0f;
			out.backEdgeDrop = 0.0f;
			return;
		}
		Level level = player.level();
		double px = player.getX();
		double py = player.getY();
		double pz = player.getZ();

		float yawRad = player.yBodyRot * (float) (Math.PI / 180.0);
		double sinY = Math.sin(yawRad);
		double cosY = Math.cos(yawRad);
		double fwdX = -sinY;
		double fwdZ = cosY;
		double rightX = -cosY;
		double rightZ = -sinY;

		// Sample slightly outside each foot (~0.17 blocks) and front/back toes/heels (~0.24 blocks).
		out.rightFootDrop = sampleDropAt(level, px + rightX * 0.17, py, pz + rightZ * 0.17);
		out.leftFootDrop = sampleDropAt(level, px - rightX * 0.17, py, pz - rightZ * 0.17);
		out.frontEdgeDrop = sampleDropAt(level, px + fwdX * 0.24, py, pz + fwdZ * 0.24);
		out.backEdgeDrop = sampleDropAt(level, px - fwdX * 0.24, py, pz - fwdZ * 0.24);
	}

	/**
	 * Returns how far (in blocks, clamped to [0, 1.5]) solid supporting ground lies below {@code (wx, wy, wz)}.
	 * Returns {@code 0.0f} on flat ground, {@code ~0.5f} on a half-slab step-down, and {@code 1.5f} over open air.
	 */
	private static float sampleDropAt(Level level, double wx, double wy, double wz) {
		int bx = (int) Math.floor(wx);
		int bz = (int) Math.floor(wz);
		int startY = (int) Math.floor(wy + 0.05);
		double localX = wx - bx;
		double localZ = wz - bz;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		double bestSurfaceY = Double.NEGATIVE_INFINITY;
		for (int dy = 0; dy >= -1; dy--) {
			pos.set(bx, startY + dy, bz);
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			VoxelShape shape = state.getCollisionShape(level, pos);
			if (shape.isEmpty()) {
				continue;
			}
			for (AABB box : shape.toAabbs()) {
				if (localX >= box.minX - 0.04 && localX <= box.maxX + 0.04
						&& localZ >= box.minZ - 0.04 && localZ <= box.maxZ + 0.04) {
					double topY = pos.getY() + box.maxY;
					if (topY <= wy + 0.35 && topY > bestSurfaceY) {
						bestSurfaceY = topY;
					}
				}
			}
			if (bestSurfaceY > Double.NEGATIVE_INFINITY) {
				break;
			}
		}

		if (bestSurfaceY == Double.NEGATIVE_INFINITY) {
			return 1.5f;
		}
		return (float) Math.max(0.0, Math.min(1.5, wy - bestSurfaceY));
	}

	private static WeaponCategory classifyWeapon(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return WeaponCategory.UNARMED;
		}
		if (stack.is(ItemTags.SPEARS) || stack.is(Items.TRIDENT)) {
			return WeaponCategory.THRUST;
		}
		if (stack.is(ItemTags.SWORDS)) {
			return WeaponCategory.BLADE;
		}
		if (stack.is(ItemTags.AXES) || stack.is(Items.MACE)) {
			return WeaponCategory.HEAVY;
		}
		if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) {
			return WeaponCategory.TOOL;
		}
		return WeaponCategory.UNARMED;
	}

	private static ArmFreedom classifyArmFreedom(AbstractClientPlayer player, ItemStack stack, InteractionHand hand) {
		if (player.isUsingItem() && player.getUsedItemHand() == hand) {
			ItemUseAnimation anim = stack.getUseAnimation();
			if (anim == ItemUseAnimation.BLOCK) {
				return ArmFreedom.BLOCKING;
			}
			if (anim != ItemUseAnimation.NONE) {
				return ArmFreedom.OCCUPIED;
			}
		}
		if (stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack)) {
			return ArmFreedom.OCCUPIED;
		}
		return ArmFreedom.FREE;
	}
}
