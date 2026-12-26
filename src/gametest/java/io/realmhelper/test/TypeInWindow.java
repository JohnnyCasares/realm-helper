package io.realmhelper.test;

import java.awt.Robot;
import java.awt.event.KeyEvent;

/** Run as its own process: types a message into whichever window has the keyboard, and presses Enter. */
public final class TypeInWindow {
	public static void main(String[] args) throws Exception {
		Robot robot = new Robot();
		robot.setAutoDelay(40);
		for (char c : args[0].toCharArray()) {
			int code = KeyEvent.getExtendedKeyCodeForChar(c);
			robot.keyPress(code);
			robot.keyRelease(code);
		}
		robot.keyPress(KeyEvent.VK_ENTER);
		robot.keyRelease(KeyEvent.VK_ENTER);
	}
}
