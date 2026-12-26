package io.realmhelper.hud;

import io.realmhelper.hud.Spot.Side;
import org.jspecify.annotations.Nullable;

/** The displays that can be moved around the screen. */
public enum Widget {
	MAP("map", new Spot(Side.START, Side.START, 4, 4)),
	/** Sits under the map until it is moved. */
	INFO("info", null),
	COMPASS("compass", new Spot(Side.CENTER, Side.START, 0, 2)),
	CLOCK("clock", new Spot(Side.END, Side.START, 4, 4)),
	ARMOR("armor", new Spot(Side.END, Side.CENTER, 4, -14));

	public final String key;
	public final @Nullable Spot initial;

	Widget(String key, @Nullable Spot initial) {
		this.key = key;
		this.initial = initial;
	}
}
