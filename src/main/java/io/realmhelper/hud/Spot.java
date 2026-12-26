package io.realmhelper.hud;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

/**
 * Where a display sits: which side of the screen it belongs to, and how far from it. Measuring from the
 * nearest side keeps it in place when the window or the interface scale changes.
 */
public record Spot(Side across, Side down, int x, int y) {
	private static final int MARGIN = 4;
	private static final int SNAP = 5;

	public enum Side {
		START, CENTER, END;

		private int position(int offset, int length, int screen) {
			int at = switch (this) {
				case START -> offset;
				case CENTER -> (screen - length) / 2 + offset;
				case END -> screen - length - offset;
			};
			return Math.clamp(at, 0, Math.max(0, screen - length));
		}

		private int offset(int at, int length, int screen) {
			return switch (this) {
				case START -> snap(at, MARGIN);
				case CENTER -> snap(at - (screen - length) / 2, 0);
				case END -> snap(screen - length - at, MARGIN);
			};
		}

		private static Side nearest(int at, int length, int screen) {
			int middle = at + length / 2;
			return middle < screen / 3 ? START : middle > screen - screen / 3 ? END : CENTER;
		}

		private static int snap(int value, int to) {
			return Math.abs(value - to) <= SNAP ? to : value;
		}
	}

	/** A rectangle in interface pixels. */
	public record Box(int x, int y, int width, int height) {
		public int right() {
			return x + width;
		}

		public int bottom() {
			return y + height;
		}

		public boolean contains(double px, double py) {
			return px >= x && px < right() && py >= y && py < bottom();
		}

		public boolean touches(int left, int top, int right, int bottom) {
			return x < right && right() > left && y < bottom && bottom() > top;
		}
	}

	/** {@code reserved} is the height taken by debug lines in the top left corner. */
	public Box place(int width, int height, int screenWidth, int screenHeight, int reserved) {
		int top = across == Side.START && down == Side.START ? reserved : 0;
		return new Box(across.position(x, width, screenWidth), down.position(y + top, height, screenHeight), width, height);
	}

	/** The spot that puts a display at this position, lined up with the edges and the middle when close to them. */
	public static Spot at(int x, int y, int width, int height, int screenWidth, int screenHeight, int reserved) {
		int left = Math.clamp(x, 0, Math.max(0, screenWidth - width));
		int top = Math.clamp(y, 0, Math.max(0, screenHeight - height));
		Side across = Side.nearest(left, width, screenWidth);
		Side down = Side.nearest(top, height, screenHeight);
		if (across == Side.START && down == Side.START) {
			top = Math.max(0, top - reserved);
		}
		return new Spot(across, down, across.offset(left, width, screenWidth), down.offset(top, height, screenHeight));
	}

	public String save() {
		return (across + "," + down + "," + x + "," + y).toLowerCase(Locale.ROOT);
	}

	/** Returns null if the text is missing or not a spot. */
	public static @Nullable Spot parse(@Nullable String text) {
		String[] parts = text == null ? new String[0] : text.toUpperCase(Locale.ROOT).split(",");
		try {
			return parts.length != 4 ? null
					: new Spot(Side.valueOf(parts[0]), Side.valueOf(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
