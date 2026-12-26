package io.realmhelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import io.realmhelper.hud.ArmorPanel;
import io.realmhelper.hud.Hud;
import io.realmhelper.hud.WearWarning;
import io.realmhelper.places.Place;
import io.realmhelper.places.Places;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlacesTest {
	private static final String OVERWORLD = "minecraft:overworld";

	@Test
	void placesAreKeptForEachWorld(@TempDir Path folder) {
		Places places = new Places(folder);
		places.open("Realm");
		places.save("Home", 1, 64, 2, OVERWORLD);
		places.save("home", 5, 70, 6, OVERWORLD);
		places.save("Alex's home", -300, 64, 900, OVERWORLD);
		places.open("Other");
		assertTrue(places.all().isEmpty());
		places.open("Realm");
		assertEquals(2, places.all().size(), "saving the same name moves it");
		assertEquals(5, places.all().getFirst().x());
		places.delete(places.all().getFirst());
		places.toggleShown(places.all().getFirst());
		places.open("Realm");
		assertEquals("Alex's home", places.all().getFirst().name());
		assertFalse(places.all().getFirst().shown());
	}

	@Test
	void damagedFileIsKeptAside(@TempDir Path folder) throws Exception {
		Files.writeString(folder.resolve("Realm.json"), "[{\"name\": ");
		Places places = new Places(folder);
		places.open("Realm");
		assertTrue(Files.exists(folder.resolve("Realm.json.broken")));
	}

	@Test
	void directionsMatchMinecraft() {
		assertEquals(0, place(0, 100).yawFrom(0.5, 0.5), 0.01, "south");
		assertEquals(-90, place(100, 0).yawFrom(0.5, 0.5), 0.01, "east");
		assertEquals(-180, place(0, -100).yawFrom(0.5, 0.5), 0.01, "north");
		assertEquals(90, Math.floorMod((int) place(-100, 0).yawFrom(0.5, 0.5), 360), "west");
	}

	@Test
	void clockAndWear() {
		assertEquals("06:00", Hud.clock(0));
		assertEquals("12:00", Hud.clock(6000));
		assertEquals("00:30", Hud.clock(18500));
		assertTrue(WearWarning.isLow(5, 59));
		assertFalse(WearWarning.isLow(6, 59));
		assertFalse(WearWarning.isLow(51, 1561));
	}

	@Test
	void armorPercent() {
		assertEquals(100, ArmorPanel.percentLeft(0, 336));
		assertEquals(1, ArmorPanel.percentLeft(335, 336));
		assertEquals(50, ArmorPanel.percentLeft(168, 336));
	}

	private static Place place(int x, int z) {
		return new Place("p", x, 0, z, OVERWORLD, 0, true);
	}
}
