package io.realmhelper.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.mojang.blaze3d.platform.InputConstants;
import io.realmhelper.hud.ArmorPanel;
import io.realmhelper.hud.Dashboard;
import io.realmhelper.hud.DayClock;
import io.realmhelper.hud.Hud;
import io.realmhelper.hud.MobWarning;
import io.realmhelper.places.PlacesScreen;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.waypoints.TrackedWaypoint;
import net.minecraft.world.waypoints.Waypoint;

/** Checks the map, compass, places, zoom and warnings in a flat creative world. */
public class MapAndPlacesGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("gamemode creative @a");
			int y = context.computeOnClient(client -> client.player.getBlockY());
			String g = " " + (y - 1) + " ";
			server.runCommand("tp @a 0.5 " + y + " 0.5 180 0");
			// A lake to the east, a red house to the north-west and a hill to the south.
			server.runCommand("fill 10" + g + "-12 25" + g + "12 water");
			server.runCommand("fill -24 " + y + " -24 -14 " + (y + 4) + " -14 red_wool");
			server.runCommand("fill -8 " + y + " 14 8 " + (y + 2) + " 26 stone");
			server.runCommand("fill -4 " + (y + 3) + " 17 4 " + (y + 5) + " 23 snow_block");
			context.waitTicks(40);

			save(context, "Home");
			server.runCommand("tp @a -40.5 " + y + " -60.5 180 0");
			context.waitTicks(10);
			save(context, "Alex's home");
			server.runCommand("tp @a 0.5 " + y + " 0.5 180 0");
			server.runCommand("bossbar add test \"Boss\"");
			server.runCommand("bossbar set test players @a");
			// Another player, as the server would announce one for the vanilla locator bar.
			context.runOnClient(client -> client.player.connection.getWaypointManager()
					.trackWaypoint(TrackedWaypoint.setPosition(new UUID(1, 2), new Waypoint.Icon(), new Vec3i(30, y, -40))));
			context.waitTicks(10);
			context.runOnClient(client -> client.gui.toastManager().clear());
			context.waitTicks(5);
			context.takeScreenshot("hud-north");
			server.runCommand("bossbar remove test");

			server.runCommand("tp @a 0.5 " + y + " 0.5 146 0");
			context.waitTicks(10);
			context.takeScreenshot("hud-facing-place");
			float normal = context.computeOnClient(client -> client.gameRenderer.mainCamera().getFov());
			context.getInput().holdKey(InputConstants.KEY_V);
			context.waitTicks(5);
			float zoomed = context.computeOnClient(client -> client.gameRenderer.mainCamera().getFov());
			context.takeScreenshot("zoom");
			context.getInput().releaseKey(InputConstants.KEY_V);
			check(zoomed < normal / 3, "zoom narrows the view");

			server.runCommand("item replace entity @a weapon.mainhand with diamond_pickaxe[damage=1530]");
			context.waitTicks(10);
			context.takeScreenshot("wear-warning");

			context.getInput().pressKey(InputConstants.KEY_M);
			context.waitForScreen(PlacesScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("places-screen");
			for (String size : new String[] {"medium", "large", "off", "small"}) {
				click(context, "Dashboard...");
				context.waitForScreen(Dashboard.class);
				click(context, "Map: ");
				check(Files.readString(FabricLoader.getInstance().getGameDir().resolve("realm-helper/settings.properties"))
						.contains("mapSize=" + size), "map size " + size + " is remembered");
				context.runOnClient(client -> client.gui.setScreen(null));
				context.waitTicks(5);
				context.takeScreenshot("map-" + size);
				context.getInput().pressKey(InputConstants.KEY_M);
				context.waitForScreen(PlacesScreen.class);
				context.waitTicks(2);
			}
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);

			dashboard(context, server);
			dayClock(context, server);
			debugLines(context);
			armorAndMobs(context, server, y);
			server.runCommand("kill @a");
			context.waitTicks(20);
			String saved = savedPlaces();
			System.out.println(saved);
			check(saved.contains("\"Home\"") && saved.contains("Alex"), "typed places were saved");
			check(saved.contains("Last death"), "death was saved as a place");
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	/** Drags the clock to the bottom left and the map to the right, then puts everything back. */
	private static void dashboard(ClientGameTestContext context, TestServerContext server) throws IOException {
		server.runCommand("effect give @a speed 60");
		server.runCommand("effect give @a slowness 60");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.takeScreenshot("clock-with-effects");
		context.getInput().pressKey(InputConstants.KEY_M);
		context.waitForScreen(PlacesScreen.class);
		click(context, "Dashboard...");
		context.waitForScreen(Dashboard.class);
		context.waitTicks(2);
		context.takeScreenshot("dashboard");
		int[] size = context.computeOnClient(client -> new int[] {client.gui.screen().width, client.gui.screen().height});
		drag(context, size[0] - 40, 20, 41, size[1] - 40);
		drag(context, 20, 20, size[0] - 30, 30);
		context.takeScreenshot("dashboard-moved");
		Path file = FabricLoader.getInstance().getGameDir().resolve("realm-helper/settings.properties");
		String saved = Files.readString(file);
		check(saved.contains("place.clock=start,end,4,") && saved.contains("place.map=end,start,"), "dragged displays are remembered");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(3);
		context.takeScreenshot("displays-moved");
		context.getInput().pressKey(InputConstants.KEY_M);
		context.waitForScreen(PlacesScreen.class);
		click(context, "Dashboard...");
		click(context, "Reset positions");
		check(!Files.readString(file).contains("place."), "positions can be reset");
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runCommand("effect clear @a");
		context.waitTicks(2);
	}

	private static void drag(ClientGameTestContext context, int fromX, int fromY, int toX, int toY) {
		int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos(fromX * scale, fromY * scale);
		context.waitTick();
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		for (int step = 1; step <= 4; step++) {
			context.getInput().setCursorPos((fromX + (toX - fromX) * step / 4) * scale, (fromY + (toY - fromY) * step / 4) * scale);
			context.waitTick();
		}
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	private static void click(ClientGameTestContext context, String label) {
		double[] at = context.computeOnClient(client -> {
			AbstractWidget button = Screens.getWidgets(client.gui.screen()).stream()
					.filter(widget -> widget.getMessage().getString().startsWith(label)).findFirst().orElseThrow();
			double scale = client.getWindow().getGuiScale();
			return new double[] {(button.getX() + 10) * scale, (button.getY() + 10) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	/** The clock's night must be the game's own night, which is when beds work. */
	private static void dayClock(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> client.gui.setScreen(null));
		int[] times = {6000, DayClock.NIGHT_START - 150, DayClock.NIGHT_START + 100, 18000, DayClock.NIGHT_END - 150, DayClock.NIGHT_END + 100};
		for (int time : times) {
			server.runCommand("time set " + time);
			context.waitTicks(25);
			boolean[] night = context.computeOnClient(client -> new boolean[] {
					DayClock.isNight(client.level.getOverworldClockTime()), client.level.isDarkOutside()});
			check(night[0] == night[1] && night[0] == (time > DayClock.NIGHT_START && time < DayClock.NIGHT_END), "clock agrees with the game at " + time);
			context.takeScreenshot("clock-" + time);
		}
		server.runCommand("time set 1000");
		context.waitTicks(5);
	}

	/** Always-on debug lines must not hide the displays; the full F3 screen must. */
	private static void debugLines(ClientGameTestContext context) {
		List<ResourceKey<DebugScreenEntry>> lines = List.of(DebugScreenEntries.FPS, DebugScreenEntries.PLAYER_POSITION, DebugScreenEntries.BIOME);
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			lines.forEach(line -> client.debugEntries.setStatus(line, DebugScreenEntryStatus.ALWAYS_ON));
		});
		context.waitTicks(5);
		check(context.computeOnClient(Hud::visible), "displays stay on with always-on debug lines");
		context.takeScreenshot("debug-lines-always-on");
		context.runOnClient(client -> client.debugEntries.setOverlayVisible(true));
		context.waitTicks(2);
		check(!context.computeOnClient(Hud::visible), "displays step aside for the full F3 screen");
		context.runOnClient(client -> {
			client.debugEntries.setOverlayVisible(false);
			lines.forEach(line -> client.debugEntries.setStatus(line, DebugScreenEntryStatus.IN_OVERLAY));
		});
		context.waitTicks(2);
	}

	private static void armorAndMobs(ClientGameTestContext context, TestServerContext server, int y) {
		server.runCommand("difficulty easy");
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 " + y + " 0.5 180 0");
		server.runCommand("item replace entity @a armor.head with iron_helmet[damage=20]");
		server.runCommand("item replace entity @a armor.chest with diamond_chestplate[damage=250]");
		server.runCommand("item replace entity @a armor.legs with iron_leggings[damage=200]");
		server.runCommand("item replace entity @a armor.feet with golden_boots");
		server.runCommand("item replace entity @a weapon.offhand with shield[damage=150]");
		context.waitTicks(10);
		check(context.computeOnClient(client -> ArmorPanel.itemsOf(client.player).size()) == 5, "armour and shield are listed");
		check(threats(context).isEmpty(), "no warning without mobs");

		// Behind: a creeper, a cow, a calm enderman, and a husk hidden by a wall. The player faces north.
		server.runCommand("summon creeper 1.5 " + y + " 6.5 {NoAI:1b}");
		server.runCommand("summon cow -1.5 " + y + " 4.5 {NoAI:1b}");
		server.runCommand("summon enderman -3.5 " + y + " 6.5 {NoAI:1b}");
		server.runCommand("fill -9 " + y + " 5 -6 " + (y + 3) + " 5 stone");
		server.runCommand("summon husk -8.5 " + y + " 8.5 {NoAI:1b}");
		context.waitTicks(10);
		check(threats(context).equals(List.of("Creeper")), "only the visible hostile mob counts, got " + threats(context));
		context.takeScreenshot("mob-behind");
		server.runCommand("summon husk 9.5 " + y + " 0.5 {NoAI:1b}");
		server.runCommand("kill @e[type=creeper]");
		context.waitTicks(30);
		check(threats(context).equals(List.of("Husk")), "warning moves on to the next mob");
		context.takeScreenshot("mob-right");
		server.runCommand("gamemode creative @a");
		context.waitTicks(5);
		check(threats(context).isEmpty(), "no warning in creative");
		server.runCommand("gamemode survival @a");
		context.waitTicks(2);
	}

	private static List<String> threats(ClientGameTestContext context) {
		return context.computeOnClient(client -> MobWarning.threatsTo(client.player).stream()
				.map(mob -> mob.getType().getDescription().getString()).toList());
	}

	private static void save(ClientGameTestContext context, String name) {
		context.getInput().pressKey(InputConstants.KEY_M);
		context.waitForScreen(PlacesScreen.class);
		context.getInput().typeChars(name);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
	}

	private static String savedPlaces() throws IOException {
		StringBuilder text = new StringBuilder();
		try (Stream<Path> files = Files.list(FabricLoader.getInstance().getGameDir().resolve("realm-helper/places"))) {
			for (Path file : files.toList()) {
				text.append(file.getFileName()).append('\n').append(Files.readString(file)).append('\n');
			}
		}
		return text.toString();
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Failed: " + what);
		}
		System.out.println("PASSED: " + what);
	}
}
