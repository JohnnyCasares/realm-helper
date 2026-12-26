package io.realmhelper.hud;

import java.util.Locale;

import com.mojang.blaze3d.platform.Window;
import io.realmhelper.RealmHelper;
import io.realmhelper.Settings;
import io.realmhelper.Settings.MapSize;
import io.realmhelper.Settings.Option;
import io.realmhelper.mixin.DebugOverlayAccessor;
import io.realmhelper.places.Places;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Puts the corner map, compass bar, day bar and info lines on screen. F1 hides them; the full F3 screen takes their place. */
public final class Hud {
	private static final int MARGIN = 6;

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
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, original -> graphics -> {
			graphics.pose().pushMatrix();
			if (visible(Minecraft.getInstance()) && settings.isOn(Option.COMPASS)) {
				graphics.pose().translate(0, CompassBar.HEIGHT);
			}
			original.extractRenderState(graphics);
			graphics.pose().popMatrix();
		});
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

	/** Where the left side starts: below any debug lines that are always on, such as FPS or coordinates. */
	private static int top(Minecraft minecraft) {
		if (minecraft.debugEntries.getCurrentlyEnabled().isEmpty()) {
			return MARGIN;
		}
		int height = ((DebugOverlayAccessor) minecraft.getDebugOverlay()).realmhelper$leftColumn().getHeightSoFar();
		return MARGIN + Math.round(height * debugScale(minecraft));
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

	private void draw(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!visible(minecraft)) {
			return;
		}
		// Drawn first, so the glow stays behind everything else.
		mobs.draw(minecraft, graphics);
		graphics.nextStratum();
		if (settings.isOn(Option.ARMOR)) {
			ArmorPanel.draw(minecraft, graphics);
		}
		if (settings.isOn(Option.COMPASS)) {
			compass.draw(minecraft, graphics);
		}
		int y = top(minecraft);
		int size = settings.mapSize().pixels;
		if (size > 0) {
			map.draw(minecraft, graphics, MARGIN, y, size);
			y += size + 5;
		}
		boolean dayBar = settings.isOn(Option.DAY_BAR);
		if (dayBar) {
			DayBar.draw(minecraft, graphics, MARGIN, y, Math.max(size, MapSize.MEDIUM.pixels));
			y += DayBar.HEIGHT;
		}
		if (settings.isOn(Option.INFO)) {
			drawInfo(minecraft, graphics, y, !dayBar);
		}
	}

	private static void drawInfo(Minecraft minecraft, GuiGraphicsExtractor graphics, int y, boolean withClock) {
		LocalPlayer player = minecraft.player;
		BlockPos pos = player.blockPosition();
		graphics.text(minecraft.font, pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), MARGIN, y, 0xFFFFFFFF);
		Component biome = player.level().getBiome(pos).unwrapKey()
				.<Component>map(key -> Component.translatable(key.identifier().toLanguageKey("biome")))
				.orElse(Component.empty());
		graphics.text(minecraft.font, biome, MARGIN, y + 10, 0xFFC0C0C0);
		if (withClock) {
			graphics.text(minecraft.font, clock(player.level().getOverworldClockTime()), MARGIN, y + 20, 0xFFC0C0C0);
		}
	}

	/** Minecraft's day starts at 6:00. */
	public static String clock(long ticks) {
		long ofDay = Math.floorMod(ticks + 6000, 24000L);
		return String.format(Locale.ROOT, "%02d:%02d", ofDay / 1000, ofDay % 1000 * 60 / 1000);
	}
}
