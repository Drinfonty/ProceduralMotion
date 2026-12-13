package com.drinfonty.proceduralmotion.animation;

/**
 * Position (in model pixel units, 1/16 block) and Euler rotation (in radians) for a single
 * humanoid ModelPart.
 */
public final class PartTransform {
	public float x;
	public float y;
	public float z;
	public float xRot;
	public float yRot;
	public float zRot;

	public void zero() {
		x = 0.0f;
		y = 0.0f;
		z = 0.0f;
		xRot = 0.0f;
		yRot = 0.0f;
		zRot = 0.0f;
	}

	public void copyFrom(PartTransform other) {
		this.x = other.x;
		this.y = other.y;
		this.z = other.z;
		this.xRot = other.xRot;
		this.yRot = other.yRot;
		this.zRot = other.zRot;
	}

	public void add(float dx, float dy, float dz, float dxRot, float dyRot, float dzRot) {
		this.x += dx;
		this.y += dy;
		this.z += dz;
		this.xRot += dxRot;
		this.yRot += dyRot;
		this.zRot += dzRot;
	}

	public void addRotation(float dxRot, float dyRot, float dzRot) {
		this.xRot += dxRot;
		this.yRot += dyRot;
		this.zRot += dzRot;
	}

	public void addPosition(float dx, float dy, float dz) {
		this.x += dx;
		this.y += dy;
		this.z += dz;
	}

	public void scale(float factor) {
		this.x *= factor;
		this.y *= factor;
		this.z *= factor;
		this.xRot *= factor;
		this.yRot *= factor;
		this.zRot *= factor;
	}

	public void clamp(float maxPos, float maxRot) {
		this.x = AnimMath.clamp(this.x, -maxPos, maxPos);
		this.y = AnimMath.clamp(this.y, -maxPos, maxPos);
		this.z = AnimMath.clamp(this.z, -maxPos, maxPos);
		this.xRot = AnimMath.clamp(this.xRot, -maxRot, maxRot);
		this.yRot = AnimMath.clamp(this.yRot, -maxRot, maxRot);
		this.zRot = AnimMath.clamp(this.zRot, -maxRot, maxRot);
	}

	public static void lerp(PartTransform a, PartTransform b, float t, PartTransform out) {
		out.x = AnimMath.lerp(a.x, b.x, t);
		out.y = AnimMath.lerp(a.y, b.y, t);
		out.z = AnimMath.lerp(a.z, b.z, t);
		out.xRot = AnimMath.lerp(a.xRot, b.xRot, t);
		out.yRot = AnimMath.lerp(a.yRot, b.yRot, t);
		out.zRot = AnimMath.lerp(a.zRot, b.zRot, t);
	}
}
