package io.realmhelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.realmhelper.hud.Spot;
import io.realmhelper.hud.Spot.Box;
import io.realmhelper.hud.Spot.Side;
import org.junit.jupiter.api.Test;

class SpotTest {
	@Test
	void staysWhereItIsDropped() {
		for (int x = 0; x <= 350; x += 7) {
			for (int y = 0; y <= 190; y += 7) {
				Box box = Spot.at(x, y, 76, 50, 427, 240, 0).place(76, 50, 427, 240, 0);
				// Snapping may move it a few pixels, never more.
				assertEquals(x, box.x(), 5);
				assertEquals(y, box.y(), 5);
			}
		}
	}

	@Test
	void keepsItsSideWhenTheWindowChanges() {
		Spot corner = Spot.at(349, 2, 76, 50, 427, 240, 0);
		assertEquals(new Spot(Side.END, Side.START, 4, 4), corner);
		assertEquals(new Box(720, 4, 76, 50), corner.place(76, 50, 800, 500, 0));
		assertEquals(new Box(4, 34, 76, 50), new Spot(Side.START, Side.START, 4, 4).place(76, 50, 427, 240, 30), "below debug lines");
		assertEquals(0, new Spot(Side.END, Side.END, 900, 900).place(76, 50, 427, 240, 0).x(), "never off the screen");
	}

	@Test
	void savesAndLoads() {
		Spot spot = new Spot(Side.CENTER, Side.END, -12, 40);
		assertEquals(spot, Spot.parse(spot.save()));
		assertNull(Spot.parse(null));
		assertNull(Spot.parse("left,top,1"));
		assertNull(Spot.parse("start,start,x,1"));
	}
}
