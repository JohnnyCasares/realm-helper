package io.realmhelper.hud;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.blaze3d.platform.Window;
import io.realmhelper.RealmHelper;
import io.realmhelper.Settings;
import io.realmhelper.Settings.MapSize;
import io.realmhelper.Settings.Option;
import io.realmhelper.hud.Spot.Box;
import io.realmhelper.hud.Spot.Side;
import io.realmhelper.mixin.DebugOverlayAccessor;
import io.realmhelper.places.Places;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Puts the map, compass, clock, armour and info lines on screen, where the player wants them. F1 hides them; the full F3 screen takes their place. */
public final class Hud {
	private static final int MARGIN = 6;
	private static final int INFO_ROW = 10;

	private final Settings settings;
	private final CornerMap map;
	private final CompassBar compass;
	private final MobWarning mobs = new MobWarning();

	public Hud(Settings settings, Places places) {
		this.settings = settings;
		this.map = new CornerMap(places);
		this.compass = new CompassBar(places);
	}

	public void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(RealmHelper.MOD_ID, "hud"), this::draw);
		// Boss bars move below anything at the top middle, and potion icons to the left of anything in their corner.
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, original -> graphics -> {
			int middle = graphics.guiWidth() / 2;
			int down = shown(graphics).stream().filter(box -> box.touches(middle - 91, 0, middle + 91, 19))
					.mapToInt(Box::bottom).max().orElse(0);
			shifted(graphics, 0, down, original);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, original -> graphics -> {
			int width = graphics.guiWidth();
			int left = shown(graphics).stream().filter(box -> box.x() > width / 2 && box.touches(width - 50, 0, width, 52))
					.mapToInt(box -> width - box.x()).max().orElse(0);
			shifted(graphics, -left, 0, original);
		});
	}

	private Collection<Box> shown(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		return visible(minecraft) ? layout(minecraft, graphics.guiWidth(), graphics.guiHeight(), false).values() : List.of();
	}

	private static void shifted(GuiGraphicsExtractor graphics, int x, int y, HudElement original) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		original.extractRenderState(graphics);
		graphics.pose().popMatrix();
	}

	public void tick(Minecraft minecraft) {
		if (settings.mapSize() != MapSize.OFF) {
			map.tick(minecraft);
		}
		if (settings.isOn(Option.MOB_WARNING)) {
			mobs.tick(minecraft);
		} else {
			mobs.clear();
		}
	}

	/** Steps aside for the full F3 screen, but not for single debug lines the player keeps always on. */
	public static boolean visible(Minecraft minecraft) {
		return minecraft.player != null && !minecraft.debugEntries.isOverlayVisible();
	}

	/** The height of any debug lines that are always on in the top left corner, such as FPS or coordinates. */
	static int reserved(Minecraft minecraft) {
		if (minecraft.debugEntries.getCurrentlyEnabled().isEmpty()) {
			return 0;
		}
		int height = ((DebugOverlayAccessor) minecraft.getDebugOverlay()).realmhelper$leftColumn().getHeightSoFar();
		return Math.round(height * debugScale(minecraft));
	}

	/** Debug text can be set smaller than the rest of the interface. This follows the vanilla overlay's own sums. */
	private static float debugScale(Minecraft minecraft) {
		Window window = minecraft.getWindow();
		int normal = window.getGuiScale();
		int chosen = minecraft.options.debugGuiScale().get();
		int debug = switch (chosen) {
			case -1 -> normal;
			case 0 -> window.calculateScale(0, minecraft.isEnforceUnicode()) / 2;
			default -> window.calculateScale(chosen, minecraft.isEnforceUnicode());
		};
		return debug > 0 && debug < normal ? (float) debug / normal : 1;
	}

	/**
	 * Where each display that is switched on goes. {@code preview} includes room for armour that is not
	 * worn right now, so that it can still be moved.
	 */
	Map<Widget, Box> layout(Minecraft minecraft, int width, int height, boolean preview) {
		Map<Widget, Box> boxes = new EnumMap<>(Widget.class);
		int reserved = reserved(minecraft);
		int size = settings.mapSize().pixels;
		if (size > 0) {
			put(boxes, Widget.MAP, size + 4, size + 4, width, height, reserved);
		}
		if (settings.isOn(Option.COMPASS)) {
			put(boxes, Widget.COMPASS, CompassBar.WIDTH, CompassBar.HEIGHT, width, height, reserved);
		}
		if (settings.isOn(Option.CLOCK)) {
			put(boxes, Widget.CLOCK, DayClock.WIDTH, DayClock.HEIGHT, width, height, reserved);
		}
		int items = ArmorPanel.itemsOf(minecraft.player).size();
		if (settings.isOn(Option.ARMOR) && (items > 0 || preview)) {
			put(boxes, Widget.ARMOR, ArmorPanel.WIDTH, ArmorPanel.ROW * (items > 0 ? items : 5), width, height, reserved);
		}
		if (settings.isOn(Option.INFO)) {
			List<Component> lines = info(minecraft);
			int wide = lines.stream().mapToInt(minecraft.font::width).max().orElse(0);
			int high = lines.size() * INFO_ROW;
			if (settings.spot(Widget.INFO) != null) {
				put(boxes, Widget.INFO, wide, high, width, height, reserved);
			} else {
				boxes.put(Widget.INFO, besideMap(boxes.get(Widget.MAP), wide, high, width, height, reserved));
			}
		}
		return boxes;
	}

	private void put(Map<Widget, Box> boxes, Widget widget, int wide, int high, int width, int height, int reserved) {
		boxes.put(widget, settings.spot(widget).place(wide, high, width, height, reserved));
	}

	/** Under the map, or above it when the map is at the bottom, lined up with its outer edge. */
	private static Box besideMap(@Nullable Box map, int wide, int high, int width, int height, int reserved) {
		if (map == null) {
			return new Spot(Side.START, Side.START, MARGIN, MARGIN).place(wide, high, width, height, reserved);
		}
		int x = map.x() + map.width() / 2 > width / 2 ? map.right() - 2 - wide : map.x() + 2;
		int y = map.bottom() + 3 + high > height ? map.y() - 2 - high : map.bottom() + 3;
		return new Box(Math.clamp(x, 0, Math.max(0, width - wide)), y, wide, high);
	}

	private void draw(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!visible(minecraft)) {
			return;
		}
		// Drawn first, so the glow stays behind everything else.
		mobs.draw(minecraft, graphics);
		graphics.nextStratum();
		int width = graphics.guiWidth();
		layout(minecraft, width, graphics.guiHeight(), false).forEach((widget, box) -> {
			boolean onRight = box.x() + box.width() / 2 > width / 2;
			switch (widget) {
				case MAP -> map.draw(minecraft, graphics, box.x() + 2, box.y() + 2, box.width() - 4);
				case INFO -> drawInfo(minecraft, graphics, box, onRight);
				case COMPASS -> compass.draw(minecraft, graphics, box.x(), box.y());
				case CLOCK -> DayClock.draw(minecraft, graphics, box.x(), box.y());
				case ARMOR -> ArmorPanel.draw(minecraft, graphics, box, onRight);
			}
		});
	}

	private List<Component> info(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		BlockPos pos = player.blockPosition();
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
		lines.add(player.level().getBiome(pos).unwrapKey()
				.<Component>map(key -> Component.translatable(key.identifier().toLanguageKey("biome")))
				.orElse(Component.empty()));
		if (!settings.isOn(Option.CLOCK)) {
			lines.add(Component.literal(clock(player.level().getOverworldClockTime())));
		}
		return lines;
	}

	private void drawInfo(Minecraft minecraft, GuiGraphicsExtractor graphics, Box box, boolean onRight) {
		int y = box.y();
		int color = 0xFFFFFFFF;
		for (Component line : info(minecraft)) {
			graphics.text(minecraft.font, line, onRight ? box.right() - minecraft.font.width(line) : box.x(), y, color);
			y += INFO_ROW;
			color = 0xFFC0C0C0;
		}
	}

	/** Minecraft's day starts at 6:00. */
	public static String clock(long ticks) {
		long ofDay = Math.floorMod(ticks + 6000, 24000L);
		return String.format(Locale.ROOT, "%02d:%02d", ofDay / 1000, ofDay % 1000 * 60 / 1000);
	}
}
