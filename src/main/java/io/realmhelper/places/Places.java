package io.realmhelper.places;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import io.realmhelper.RealmHelper;
import org.jspecify.annotations.Nullable;

/** The saved places of the world or Realm being played, kept in one file for each. */
public final class Places {
	public static final int DEATH_COLOR = 0xFF5555;
	private static final int[] COLORS = {0x55FF55, 0x55FFFF, 0xFFFF55, 0xFF55FF, 0xFFAA00, 0x7F9FFF, 0xFFFFFF};
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path folder;
	private final List<Place> places = new ArrayList<>();
	private @Nullable Path file;

	public Places(Path folder) {
		this.folder = folder;
	}

	/** Loads the places of a world. {@code name} must already be safe to use as a file name. */
	public void open(String name) {
		places.clear();
		file = folder.resolve(name + ".json");
		if (!Files.exists(file)) {
			return;
		}
		try {
			List<Place> loaded = GSON.fromJson(Files.readString(file), new TypeToken<List<Place>>() { }.getType());
			if (loaded != null) {
				loaded.stream().filter(place -> place != null && place.name() != null && place.dimension() != null).forEach(places::add);
			}
		} catch (IOException | JsonParseException e) {
			RealmHelper.LOGGER.error("Could not read {}. Keeping it as a .broken file", file, e);
			try {
				Files.move(file, file.resolveSibling(name + ".json.broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException moveError) {
				// Do not risk writing over places that could not be read.
				file = null;
			}
		}
	}

	public void close() {
		places.clear();
		file = null;
	}

	public List<Place> all() {
		return Collections.unmodifiableList(places);
	}

	/** Adds a place, or moves the one that already has this name. */
	public void save(String name, int x, int y, int z, String dimension) {
		int old = indexOf(name);
		int color = old >= 0 ? places.get(old).color() : COLORS[places.size() % COLORS.length];
		put(old, new Place(name, x, y, z, dimension, color, true));
	}

	public void saveDeath(String name, int x, int y, int z, String dimension) {
		put(indexOf(name), new Place(name, x, y, z, dimension, DEATH_COLOR, true));
	}

	public void toggleShown(Place place) {
		int index = places.indexOf(place);
		if (index >= 0) {
			put(index, place.withShown(!place.shown()));
		}
	}

	public void delete(Place place) {
		places.remove(place);
		write();
	}

	private int indexOf(String name) {
		for (int i = 0; i < places.size(); i++) {
			if (places.get(i).name().equalsIgnoreCase(name)) {
				return i;
			}
		}
		return -1;
	}

	private void put(int index, Place place) {
		if (index >= 0) {
			places.set(index, place);
		} else {
			places.add(place);
		}
		write();
	}

	private void write() {
		if (file == null) {
			return;
		}
		try {
			Files.createDirectories(folder);
			// Written beside the real file first, so a crash cannot leave it half written.
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temporary, GSON.toJson(places));
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			RealmHelper.LOGGER.error("Could not save {}", file, e);
		}
	}
}
