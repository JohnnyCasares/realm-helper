package io.realmhelper.hud;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** One whole day as a strip, with a sun or moon where the time is now, and how long until it changes. */
public final class DayBar {
	public static final int HEIGHT = 23;
	private static final int STRIP = 7;
	private static final int DAY = 24000;
	/** When beds start and stop working in clear weather, in ticks after 6:00. */
	public static final int NIGHT_START = 12542;
	public static final int NIGHT_END = 23460;
	private static final int TWILIGHT = 900;
	private static final int TICKS_PER_SECOND = 20;
	private static final int SOON_SECONDS = 60;

	private static final int BORDER = 0xFF202020;
	private static final int SKY = 0xFF6FB1FF;
	private static final int DUSK = 0xFFFF8C3A;
	private static final int NIGHT = 0xFF141A45;
	private static final int SUN = 0xFFFFE24A;
	private static final int MOON = 0xFFE8ECF5;
	private static final int CRATER = 0xFFA9B0C6;

	private DayBar() {
	}

	static void draw(Minecraft minecraft, GuiGraphicsExtractor graphics, int x, int y, int width) {
		long time = minecraft.player.level().getOverworldClockTime();
		int now = Math.floorMod(time, DAY);
		graphics.fill(x - 1, y, x + width + 1, y + STRIP + 2, BORDER);
		for (int i = 0; i < width; i++) {
			graphics.fill(x + i, y + 1, x + i + 1, y + 1 + STRIP, colorAt(i * DAY / width));
		}
		int marker = x + Math.min(width - STRIP, now * width / DAY);
		graphics.fill(marker - 1, y, marker + STRIP + 1, y + STRIP + 2, BORDER);
		graphics.fill(marker, y + 1, marker + STRIP, y + 1 + STRIP, isNight(time) ? MOON : SUN);
		if (isNight(time)) {
			// Two craters, so the square reads as Minecraft's moon.
			graphics.fill(marker + 1, y + 2, marker + 3, y + 4, CRATER);
			graphics.fill(marker + 4, y + 5, marker + 6, y + 7, CRATER);
		}

		int seconds = secondsLeft(time);
		String left = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
		Component text = Component.translatable(isNight(time) ? "realmhelper.day.morning" : "realmhelper.day.night", Hud.clock(time), left);
		graphics.text(minecraft.font, text, x, y + STRIP + 5, !isNight(time) && seconds <= SOON_SECONDS ? DUSK : 0xFFFFFFFF);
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

	private static int colorAt(int ticks) {
		if (Math.abs(ticks - NIGHT_START) < TWILIGHT || Math.abs(ticks - NIGHT_END) < TWILIGHT) {
			return DUSK;
		}
		return isNight(ticks) ? NIGHT : SKY;
	}
}
