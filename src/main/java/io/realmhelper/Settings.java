package io.realmhelper;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

import io.realmhelper.hud.Spot;
import io.realmhelper.hud.Widget;
import io.realmhelper.sort.Sorter.Area;
import org.jspecify.annotations.Nullable;

/** The mod's on/off switches, saved in a small text file. */
public final class Settings {
	public enum Option {
		AUTO_SORT_CHESTS("autoSortChests", false),
		AUTO_SORT_INVENTORY("autoSortInventory", false),
		COMPASS("compass", true),
		INFO("info", true),
		CLOCK("clock", true),
		ARMOR("armor", true),
		MOB_WARNING("mobWarning", true);

		private final String key;
		private final boolean initial;

		Option(String key, boolean initial) {
			this.key = key;
			this.initial = initial;
		}

		public static Option autoSort(Area area) {
			return area == Area.CONTAINER ? AUTO_SORT_CHESTS : AUTO_SORT_INVENTORY;
		}
	}

	/** How big the corner map is, in the game's interface pixels. */
	public enum MapSize {
		OFF(0), SMALL(48), MEDIUM(64), LARGE(88);

		public final int pixels;

		MapSize(int pixels) {
			this.pixels = pixels;
		}
	}

	private final Path file;
	private final Properties values = new Properties();

	public Settings(Path file) {
		this.file = file;
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				values.load(reader);
			} catch (IOException | IllegalArgumentException e) {
				RealmHelper.LOGGER.warn("Could not read {}, using defaults", file, e);
			}
		}
	}

	public boolean isOn(Option option) {
		return Boolean.parseBoolean(values.getProperty(option.key, String.valueOf(option.initial)));
	}

	public void toggle(Option option) {
		set(option.key, String.valueOf(!isOn(option)));
	}

	public MapSize mapSize() {
		String saved = values.getProperty("mapSize", "");
		for (MapSize size : MapSize.values()) {
			if (size.name().equalsIgnoreCase(saved)) {
				return size;
			}
		}
		// Version 1.2.0 could only turn the map on or off.
		return values.getProperty("map", "true").equals("false") ? MapSize.OFF : MapSize.SMALL;
	}

	/** Small, medium, large, off, and around again. */
	public void nextMapSize() {
		MapSize[] sizes = MapSize.values();
		set("mapSize", sizes[(mapSize().ordinal() + 1) % sizes.length].name().toLowerCase(Locale.ROOT));
	}

	/** Where a display was put, or its usual spot. Null for the info lines while they follow the map. */
	public @Nullable Spot spot(Widget widget) {
		Spot moved = Spot.parse(values.getProperty("place." + widget.key));
		return moved == null ? widget.initial : moved;
	}

	/** Takes effect at once. Call {@link #save()} when the player lets go. */
	public void move(Widget widget, Spot spot) {
		values.setProperty("place." + widget.key, spot.save());
	}

	public void resetSpots() {
		for (Widget widget : Widget.values()) {
			values.remove("place." + widget.key);
		}
		save();
	}

	private void set(String key, String value) {
		values.setProperty(key, value);
		save();
	}

	public void save() {
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file)) {
				values.store(writer, "Realm Helper");
			}
		} catch (IOException e) {
			RealmHelper.LOGGER.warn("Could not save {}", file, e);
		}
	}
}
