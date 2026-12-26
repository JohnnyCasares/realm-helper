package io.realmhelper.places;

import net.minecraft.core.BlockPos;

/** A saved spot. {@code dimension} is an id such as {@code minecraft:overworld}; {@code color} is 0xRRGGBB. */
public record Place(String name, int x, int y, int z, String dimension, int color, boolean shown) {
	public Place withShown(boolean newShown) {
		return new Place(name, x, y, z, dimension, color, newShown);
	}

	public BlockPos pos() {
		return new BlockPos(x, y, z);
	}

	/** Compass direction from a point to this place, as a Minecraft yaw: 0 south, 90 west, 180 north, -90 east. */
	public double yawFrom(double fromX, double fromZ) {
		return Math.toDegrees(Math.atan2(z + 0.5 - fromZ, x + 0.5 - fromX)) - 90;
	}

	public int distanceFrom(double fromX, double fromY, double fromZ) {
		return (int) Math.round(Math.sqrt(Math.pow(x + 0.5 - fromX, 2) + Math.pow(y - fromY, 2) + Math.pow(z + 0.5 - fromZ, 2)));
	}
}
