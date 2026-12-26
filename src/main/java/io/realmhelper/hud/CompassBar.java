package io.realmhelper.hud;

import java.util.UUID;

import io.realmhelper.places.Place;
import io.realmhelper.places.Places;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.WaypointStyle;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.waypoints.TrackedWaypoint;

/**
 * A compass strip with your places on it, and the same players the vanilla
 * locator bar shows. It uses only what the server already sends for that bar, so hidden players stay hidden.
 */
public final class CompassBar {
	private static final int HALF_WIDTH = 100;
	static final int WIDTH = HALF_WIDTH * 2;
	/** The strip, the pins hanging from it and the name below. */
	static final int HEIGHT = 30;
	private static final double HALF_RANGE = 80;
	private static final String[] DIRECTIONS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

	private final Places places;

	public CompassBar(Places places) {
		this.places = places;
	}

	/** The marker nearest the middle gets its name written below. */
	private static final class Label {
		private double angle = 12;
		private String text = "";
		private int color;

		void offer(double newAngle, String newText, int newColor) {
			if (Math.abs(newAngle) < angle) {
				angle = Math.abs(newAngle);
				text = newText;
				color = newColor;
			}
		}
	}

	public void draw(Minecraft minecraft, GuiGraphicsExtractor graphics, int left, int y) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			return;
		}
		int middle = left + HALF_WIDTH;
		int top = y + 2;
		float yaw = minecraft.gameRenderer.mainCamera().yaw();
		graphics.fill(middle - HALF_WIDTH, top, middle + HALF_WIDTH, top + 13, 0x90000000);
		for (int degrees = 0; degrees < 360; degrees += 15) {
			double angle = Mth.degreesDifference(yaw, degrees);
			if (Math.abs(angle) >= HALF_RANGE - 4) {
				continue;
			}
			int x = middle + offset(angle);
			if (degrees % 45 == 0) {
				graphics.centeredText(minecraft.font, DIRECTIONS[degrees / 45], x, top + 3, degrees % 90 == 0 ? 0xFFFFFFFF : 0xFFB0B0B0);
			} else {
				graphics.fill(x, top + 5, x + 1, top + 9, 0xFF909090);
			}
		}

		graphics.nextStratum();
		Label label = new Label();
		drawPlaces(minecraft, graphics, player, yaw, middle, top, label);
		drawPlayers(minecraft, graphics, player, middle, top, label);
		graphics.fill(middle, top - 2, middle + 1, top + 2, 0xFFFFFFFF);
		if (!label.text.isEmpty()) {
			graphics.centeredText(minecraft.font, label.text, middle, top + 19, label.color);
		}
	}

	private void drawPlaces(Minecraft minecraft, GuiGraphicsExtractor graphics, LocalPlayer player, float yaw, int middle, int top, Label label) {
		Vec3 eye = minecraft.gameRenderer.mainCamera().position();
		String dimension = player.level().dimension().identifier().toString();
		for (Place place : places.all()) {
			if (!place.shown() || !place.dimension().equals(dimension)) {
				continue;
			}
			double angle = Mth.degreesDifference(yaw, (float) place.yawFrom(eye.x, eye.z));
			if (Math.abs(angle) < HALF_RANGE) {
				int x = middle + offset(angle);
				int color = 0xFF000000 | place.color();
				// A small downward pin hanging from the strip.
				for (int row = 0; row < 4; row++) {
					graphics.fill(x - 3 + row, top + 12 + row, x + 4 - row, top + 13 + row, color);
				}
				label.offer(angle, place.name() + "  " + place.distanceFrom(player.getX(), player.getY(), player.getZ()) + "m", color);
			}
		}
	}

	private void drawPlayers(Minecraft minecraft, GuiGraphicsExtractor graphics, LocalPlayer player, int middle, int top, Label label) {
		float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(true);
		player.connection.getWaypointManager().forEachWaypoint(player, waypoint -> {
			UUID id = waypoint.id().left().orElse(null);
			if (player.getUUID().equals(id)) {
				return;
			}
			double angle = waypoint.yawAngleToCamera(player.level(), minecraft.gameRenderer.mainCamera(), entity -> partial);
			// Not a number when the server gave no direction, which also fails this test.
			if (!(Math.abs(angle) < HALF_RANGE)) {
				return;
			}
			float distance = Mth.sqrt((float) waypoint.distanceSquared(player));
			WaypointStyle style = minecraft.gui.hud.getWaypointStyles().get(waypoint.icon().style);
			int color = ARGB.opaque(waypoint.icon().color.orElseGet(() -> defaultColor(waypoint)));
			graphics.blitSprite(GuiPipeline.TEXTURED, style.sprite(distance), middle + offset(angle) - 4, top + 11, 9, 9, color);
			PlayerInfo info = id == null ? null : player.connection.getPlayerInfo(id);
			if (info != null) {
				String far = Float.isInfinite(distance) ? "" : "  " + Math.round(distance) + "m";
				label.offer(angle, info.getProfile().name() + far, color);
			}
		});
	}

	/** The colour the vanilla locator bar gives a player. */
	private static int defaultColor(TrackedWaypoint waypoint) {
		return ARGB.setBrightness(ARGB.color(255, waypoint.id().map(UUID::hashCode, String::hashCode)), 0.9F);
	}

	private static int offset(double angle) {
		return (int) Math.round(angle / HALF_RANGE * HALF_WIDTH);
	}
}
