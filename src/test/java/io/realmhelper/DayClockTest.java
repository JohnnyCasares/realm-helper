package io.realmhelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.realmhelper.hud.DayClock;
import org.junit.jupiter.api.Test;

class DayClockTest {
	@Test
	void countsDownToTheNextChange() {
		assertEquals(628, DayClock.secondsLeft(0));
		assertEquals(1, DayClock.secondsLeft(DayClock.NIGHT_START - 1));
		assertEquals(546, DayClock.secondsLeft(DayClock.NIGHT_START));
		// Just after sunrise the next night is on the following day.
		assertEquals(655, DayClock.secondsLeft(DayClock.NIGHT_END));
		assertEquals(628, DayClock.secondsLeft(24000L * 500));
	}

	@Test
	void sunAndMoonMeetTheEdgeOnTime() {
		assertEquals(-90, DayClock.sunAngle(DayClock.NIGHT_END), 0.1);
		assertEquals(90, DayClock.sunAngle(DayClock.NIGHT_START), 0.1);
		assertEquals(0, DayClock.sunAngle(6000), 1);
		assertEquals(180, DayClock.sunAngle(18000), 1);
		assertEquals(270, DayClock.sunAngle(DayClock.NIGHT_END - 1), 0.1);
	}

	@Test
	void knowsNight() {
		assertFalse(DayClock.isNight(24000L * 3 + 6000));
		assertTrue(DayClock.isNight(24000L * 3 + 18000));
	}
}
