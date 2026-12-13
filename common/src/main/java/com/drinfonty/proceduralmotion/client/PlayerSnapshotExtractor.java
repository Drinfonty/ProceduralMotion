package com.drinfonty.proceduralmotion.client;

import com.drinfonty.proceduralmotion.animation.PlayerMotionInput;
import com.drinfonty.proceduralmotion.animation.PlayerMotionInput.ArmFreedom;
import com.drinfonty.proceduralmotion.animation.PlayerMotionInput.WeaponCategory;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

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

		out.attackAnim = player.attackAnim;
		out.swinging = player.swinging;
		HumanoidArm mainArm = player.getMainArm();
		out.mainArmRight = (mainArm == HumanoidArm.RIGHT);

		InteractionHand swingHand = player.swingingArm != null ? player.swingingArm : InteractionHand.MAIN_HAND;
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
