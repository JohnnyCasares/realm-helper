package io.realmhelper.hud;

import java.util.Locale;
import java.util.Map;

import io.realmhelper.Settings;
import io.realmhelper.Settings.Option;
import io.realmhelper.hud.Spot.Box;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Drag the displays to where you want them, and switch them on and off. */
public final class Dashboard extends Screen {
	private static final int WIDTH = 300;
	private static final int COLUMN = 98;
	private static final int ROW = 22;
	private static final int FRAME = 0xFFFFFFFF;
	private static final int FRAME_ACTIVE = 0xFF55FF55;

	private final @Nullable Screen before;
	private final Settings settings;
	private final Hud hud;
	private @Nullable Widget dragging;
	private double grabX;
	private double grabY;
	private double mouseX;
	private double mouseY;

	public Dashboard(@Nullable Screen before, Settings settings, Hud hud) {
		super(Component.translatable("realmhelper.dashboard"));
		this.before = before;
		this.settings = settings;
		this.hud = hud;
	}

	@Override
	protected void init() {
		int top = height / 2 - ROW;
		addRenderableWidget(Button.builder(mapLabel(), button -> {
			settings.nextMapSize();
			button.setMessage(mapLabel());
		}).bounds(column(0), top, COLUMN, 20).build());
		addToggle(Option.COMPASS, "realmhelper.toggle.compass", 1, top);
		addToggle(Option.CLOCK, "realmhelper.toggle.clock", 2, top);
		addToggle(Option.INFO, "realmhelper.toggle.info", 0, top + ROW);
		addToggle(Option.ARMOR, "realmhelper.toggle.armor", 1, top + ROW);
		addToggle(Option.MOB_WARNING, "realmhelper.toggle.mobs", 2, top + ROW);
		addRenderableWidget(Button.builder(Component.translatable("realmhelper.dashboard.reset"), button -> settings.resetSpots())
				.bounds(column(0), top + ROW * 2, 148, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(column(0) + 152, top + ROW * 2, 148, 20).build());
	}

	private int column(int index) {
		return (width - WIDTH) / 2 + index * (COLUMN + 3);
	}

	private Component mapLabel() {
		return Component.translatable("realmhelper.map." + settings.mapSize().name().toLowerCase(Locale.ROOT));
	}

	private void addToggle(Option option, String label, int column, int y) {
		addRenderableWidget(Button.builder(CommonComponents.optionStatus(Component.translatable(label), settings.isOn(option)), button -> {
			settings.toggle(option);
			button.setMessage(CommonComponents.optionStatus(Component.translatable(label), settings.isOn(option)));
		}).bounds(column(column), y, COLUMN, 20).build());
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (!event.isLeftMouse()) {
			return false;
		}
		for (Map.Entry<Widget, Box> shown : hud.layout(minecraft, width, height, true).entrySet()) {
			if (shown.getValue().contains(event.x(), event.y())) {
				dragging = shown.getKey();
				grabX = event.x() - shown.getValue().x();
				grabY = event.y() - shown.getValue().y();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) {
			return super.mouseDragged(event, dx, dy);
		}
		Box box = hud.layout(minecraft, width, height, true).get(dragging);
		if (box != null) {
			settings.move(dragging, Spot.at((int) Math.round(event.x() - grabX), (int) Math.round(event.y() - grabY),
					box.width(), box.height(), width, height, Hud.reserved(minecraft)));
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			settings.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void mouseMoved(double x, double y) {
		mouseX = x;
		mouseY = y;
		super.mouseMoved(x, y);
	}

	/** Only a light shade, so the displays stay readable. */
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		graphics.fill(0, 0, width, height, 0x50000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		hud.layout(minecraft, width, height, true).forEach((widget, box) -> {
			boolean active = widget == dragging || dragging == null && box.contains(mouseX, mouseY);
			graphics.fill(box.x(), box.y(), box.right(), box.bottom(), active ? 0x4055FF55 : 0x20FFFFFF);
			graphics.outline(box.x(), box.y(), box.width(), box.height(), active ? FRAME_ACTIVE : FRAME);
		});
		super.extractRenderState(graphics);
		int top = height / 2 - ROW;
		graphics.centeredText(font, title, width / 2, top - 26, 0xFFFFFFFF);
		graphics.centeredText(font, Component.translatable("realmhelper.dashboard.hint"), width / 2, top - 14, 0xFFD0D0D0);
	}

	@Override
	public void onClose() {
		settings.save();
		minecraft.gui.setScreen(before);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
