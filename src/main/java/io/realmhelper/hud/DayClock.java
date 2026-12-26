package io.realmhelper.hud;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The top half of a Minecraft clock: the sun crosses it from left to right by day and the moon by night,
 * each touching the edge exactly when night starts or ends. Below it, the time and what is left.
 */
public final class DayClock {
	static final int WIDTH = 76;
	private static final int DAY = 24000;
	/** When beds start and stop working in clear weather, in ticks after 6:00. */
	public static final int NIGHT_START = 12542;
	public static final int NIGHT_END = 23460;
	private static final int TICKS_PER_SECOND = 20;
	private static final int SOON_SECONDS = 60;

	/** The dial is drawn in chunky squares, like the item. Radii are in squares. */
	private static final int PIXEL = 2;
	private static final int RADIUS = 14;
	private static final double RIM = 12.9;
	private static final double FACE = 11.4;
	private static final double ORBIT = 7;
	private static final int DIAL_HEIGHT = (RADIUS + 1) * PIXEL;
	static final int HEIGHT = DIAL_HEIGHT + 21;
	/** Degrees either side of the line between day and night. */
	private static final double TWILIGHT = 9;
	private static final double[][] STARS = {{-6, 2}, {5, 3}, {-3, 9.5}, {4.5, 8.5}, {-8.5, 5.5}, {8.5, 5}, {0, 3}};

	private static final int EDGE = 0xFF5C3A0C;
	private static final int GOLD = 0xFFF2C53D;
	private static final int SKY = 0xFF6FB1FF;
	private static final int DUSK = 0xFFFF8C3A;
	private static final int NIGHT = 0xFF141A45;
	private static final int SUN = 0xFFFFE94F;
	private static final int MOON = 0xFFE8ECF5;
	private static final int CRATER = 0xFFA9B0C6;
	private static final int STAR = 0xFFB8C0E8;

	private DayClock() {
	}

	static void draw(Minecraft minecraft, GuiGraphicsExtractor graphics, int x, int y) {
		long time = minecraft.player.level().getOverworldClockTime();
		int middle = x + WIDTH / 2;
		double angle = Math.toRadians(sunAngle(time));
		for (int row = 0; row <= RADIUS; row++) {
			int start = -RADIUS;
			int color = colorAt(start, row, angle);
			// Neighbouring squares of one colour are drawn as one strip.
			for (int column = -RADIUS + 1; column <= RADIUS; column++) {
				int next = column == RADIUS ? 0 : colorAt(column, row, angle);
				if (next != color || column == RADIUS) {
					if (color != 0) {
						graphics.fill(middle + start * PIXEL, y + row * PIXEL, middle + column * PIXEL, y + (row + 1) * PIXEL, color);
					}
					start = column;
					color = next;
				}
			}
		}

		int seconds = secondsLeft(time);
		String left = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
		boolean soon = !isNight(time) && seconds <= SOON_SECONDS;
		graphics.centeredText(minecraft.font, Hud.clock(time), middle, y + DIAL_HEIGHT + 2, 0xFFFFFFFF);
		graphics.centeredText(minecraft.font, Component.translatable(isNight(time) ? "realmhelper.day.morning" : "realmhelper.day.night", left),
				middle, y + DIAL_HEIGHT + 12, soon ? DUSK : 0xFFC0C0C0);
	}

	public static boolean isNight(long time) {
		int now = Math.floorMod(time, DAY);
		return now >= NIGHT_START && now < NIGHT_END;
	}

	/** Real seconds until night starts or ends, if nobody sleeps. */
	public static int secondsLeft(long time) {
		int change = isNight(time) ? NIGHT_END : NIGHT_START;
		return Math.ceilDiv(Math.floorMod(change - time, DAY), TICKS_PER_SECOND);
	}

	/** Degrees clockwise from the top: -90 at sunrise, 0 in the middle of the day, 90 at sunset, 180 in the middle of the night. */
	public static double sunAngle(long time) {
		if (isNight(time)) {
			return 90 + 180.0 * Math.floorMod(time - NIGHT_START, DAY) / (NIGHT_END - NIGHT_START);
		}
		return -90 + 180.0 * Math.floorMod(time - NIGHT_END, DAY) / (DAY - NIGHT_END + NIGHT_START);
	}

	/** The colour of one square of the dial, or 0 outside it. */
	private static int colorAt(int column, int row, double sunAngle) {
		double x = column + 0.5;
		double up = RADIUS - row - 0.5;
		double distance = Math.hypot(x, up);
		if (distance > RADIUS) {
			return 0;
		}
		if (distance > RIM || row == RADIUS) {
			return EDGE;
		}
		if (distance > FACE) {
			return GOLD;
		}
		// Turned so that the sun is straight up and the moon straight down.
		double across = x * Math.cos(sunAngle) - up * Math.sin(sunAngle);
		double towardSun = x * Math.sin(sunAngle) + up * Math.cos(sunAngle);
		double sunX = x - ORBIT * Math.sin(sunAngle);
		double sunUp = up - ORBIT * Math.cos(sunAngle);
		if (Math.max(Math.abs(sunX), Math.abs(sunUp)) < 2.5) {
			return SUN;
		}
		double moonX = x + ORBIT * Math.sin(sunAngle);
		double moonUp = up + ORBIT * Math.cos(sunAngle);
		if (Math.max(Math.abs(moonX), Math.abs(moonUp)) < 2.5) {
			return Math.hypot(moonX + 1, moonUp - 1) < 0.8 || Math.hypot(moonX - 1, moonUp + 1) < 0.8 ? CRATER : MOON;
		}
		double fromLine = Math.toDegrees(Math.atan2(towardSun, Math.abs(across)));
		if (Math.abs(fromLine) < TWILIGHT) {
			return DUSK;
		}
		if (fromLine > 0) {
			return SKY;
		}
		for (double[] star : STARS) {
			if (Math.max(Math.abs(across - star[0]), Math.abs(-towardSun - star[1])) <= 0.5) {
				return STAR;
			}
		}
		return NIGHT;
	}
}
