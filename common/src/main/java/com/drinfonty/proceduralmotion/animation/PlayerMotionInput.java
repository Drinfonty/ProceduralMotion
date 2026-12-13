package com.drinfonty.proceduralmotion.animation;

/**
 * Version-agnostic per-tick snapshot of a player's motion, state flags, combat, and hurt state.
 */
public final class PlayerMotionInput {
	public enum WeaponCategory {
		UNARMED,
		BLADE,
		HEAVY,
		TOOL,
		THRUST
	}

	public enum ArmFreedom {
		/** Empty hand or passive held item — full procedural arm animation allowed. */
		FREE,
		/** Actively blocking with a shield — preserve shield pose, allow subtle bracing. */
		BLOCKING,
		/** Occupied by bow, crossbow, spyglass, trident throw, goat horn, brush, spear use, or eating. */
		OCCUPIED
	}

	public double x;
	public double y;
	public double z;

	public float bodyYaw;
	public float headYaw;
	public float headPitch;

	public boolean onGround;
	public boolean sprinting;
	public boolean crouching;
	public boolean inWater;
	public boolean swimming;
	public boolean fallFlying;
	public boolean climbing;
	public boolean passenger;
	public boolean sleeping;
	public boolean autoSpinAttack;
	public boolean deadOrDying;

	public int hurtTime;
	public int hurtDuration;
	public float hurtDirDegrees;

	public float attackAnim;
	public boolean swinging;
	public boolean swingHandRight = true;
	public boolean mainArmRight = true;
	public WeaponCategory weaponCategory = WeaponCategory.UNARMED;
	public ArmFreedom rightArmFreedom = ArmFreedom.FREE;
	public ArmFreedom leftArmFreedom = ArmFreedom.FREE;

	/** True if special vanilla pose should take full priority over procedural locomotion/turning/falling. */
	public boolean isSpecialVanillaPose() {
		return passenger || sleeping || fallFlying || swimming || climbing || autoSpinAttack || deadOrDying;
	}
}
