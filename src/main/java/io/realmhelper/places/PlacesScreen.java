package io.realmhelper.places;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import io.realmhelper.Settings;
import io.realmhelper.Settings.Option;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Save where you are standing, manage saved places, and switch the on-screen displays on and off. */
public final class PlacesScreen extends Screen {
	private static final int WIDTH = 300;
	private static final int ROW = 22;
	private static final int LIST_TOP = 62;
	private static final int MAX_NAME = 32;

	private final Places places;
	private final Settings settings;
	private @Nullable EditBox name;
	private String typed = "";
	private int page;
	/** Delete asks twice: the first press only arms the button. */
	private @Nullable Place deleting;

	public PlacesScreen(Places places, Settings settings) {
		super(Component.translatable("realmhelper.places"));
		this.places = places;
		this.settings = settings;
	}

	@Override
	protected void init() {
		int left = left();
		name = addRenderableWidget(new EditBox(font, left, 30, WIDTH - 84, 20, Component.translatable("realmhelper.places.name")));
		name.setMaxLength(MAX_NAME);
		name.setHint(Component.translatable("realmhelper.places.hint"));
		name.setValue(typed);
		name.setResponder(text -> typed = text);
		addRenderableWidget(Button.builder(Component.translatable("realmhelper.places.save"), button -> saveHere())
				.bounds(left + WIDTH - 80, 30, 80, 20).build());

		List<Place> shown = visible();
		for (int i = 0; i < shown.size(); i++) {
			Place place = shown.get(i);
			int y = LIST_TOP + i * ROW;
			addRenderableWidget(Button.builder(Component.translatable(place.shown() ? "realmhelper.places.hide" : "realmhelper.places.show"), button -> {
				places.toggleShown(place);
				rebuildWidgets();
			}).bounds(left + WIDTH - 98, y, 40, 18).build());
			addRenderableWidget(Button.builder(Component.translatable(place.equals(deleting) ? "realmhelper.places.sure" : "realmhelper.places.delete"), button -> {
				if (place.equals(deleting)) {
					places.delete(place);
					deleting = null;
				} else {
					deleting = place;
				}
				rebuildWidgets();
			}).bounds(left + WIDTH - 54, y, 54, 18).build());
		}

		if (pages() > 1) {
			int y = height - 72;
			addRenderableWidget(Button.builder(Component.literal("<"), button -> turn(-1)).bounds(width / 2 - 50, y, 20, 18).build()).active = page > 0;
			addRenderableWidget(Button.builder(Component.literal(">"), button -> turn(1)).bounds(width / 2 + 30, y, 20, 18).build()).active = page < pages() - 1;
		}

		addRenderableWidget(Button.builder(mapLabel(), button -> {
			settings.nextMapSize();
			button.setMessage(mapLabel());
		}).bounds(left, height - 26, 72, 20).build());
		addToggle(Option.COMPASS, "realmhelper.toggle.compass", left + 76, height - 26, 72);
		addToggle(Option.INFO, "realmhelper.toggle.info", left + 152, height - 26, 72);
		addToggle(Option.ARMOR, "realmhelper.toggle.armor", left, height - 48, 98);
		addToggle(Option.MOB_WARNING, "realmhelper.toggle.mobs", left + 101, height - 48, 98);
		addToggle(Option.DAY_BAR, "realmhelper.toggle.day", left + 202, height - 48, 98);
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + 228, height - 26, 72, 20).build());
	}

	@Override
	protected void setInitialFocus() {
		if (name != null) {
			setInitialFocus(name);
		}
	}

	private Component mapLabel() {
		return Component.translatable("realmhelper.map." + settings.mapSize().name().toLowerCase(Locale.ROOT));
	}

	private void addToggle(Option option, String label, int x, int y, int buttonWidth) {
		addRenderableWidget(Button.builder(CommonComponents.optionStatus(Component.translatable(label), settings.isOn(option)), button -> {
			settings.toggle(option);
			button.setMessage(CommonComponents.optionStatus(Component.translatable(label), settings.isOn(option)));
		}).bounds(x, y, buttonWidth, 20).build());
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (name != null && name.isFocused() && event.isConfirmation()) {
			saveHere();
			return true;
		}
		return super.keyPressed(event);
	}

	private void saveHere() {
		String wanted = typed.strip();
		if (wanted.isEmpty() || minecraft.player == null) {
			return;
		}
		BlockPos pos = minecraft.player.blockPosition();
		places.save(wanted, pos.getX(), pos.getY(), pos.getZ(), minecraft.player.level().dimension().identifier().toString());
		typed = "";
		deleting = null;
		rebuildWidgets();
	}

	private void turn(int step) {
		page += step;
		deleting = null;
		rebuildWidgets();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		graphics.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
		if (minecraft.player == null) {
			return;
		}
		int left = left();
		List<Place> shown = visible();
		if (shown.isEmpty()) {
			graphics.centeredText(font, Component.translatable("realmhelper.places.none"), width / 2, LIST_TOP + 10, 0xFFA0A0A0);
		}
		String here = minecraft.player.level().dimension().identifier().toString();
		for (int i = 0; i < shown.size(); i++) {
			Place place = shown.get(i);
			int y = LIST_TOP + i * ROW;
			graphics.fill(left, y + 1, left + 4, y + 17, 0xFF000000 | place.color());
			graphics.text(font, font.plainSubstrByWidth(place.name(), WIDTH - 112), left + 9, y, place.shown() ? 0xFFFFFFFF : 0xFF808080);
			String where = place.x() + ", " + place.y() + ", " + place.z() + "  ";
			where += place.dimension().equals(here)
					? place.distanceFrom(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ()) + "m"
					: place.dimension().substring(place.dimension().indexOf(':') + 1);
			graphics.text(font, where, left + 9, y + 10, 0xFFA0A0A0);
		}
		if (pages() > 1) {
			graphics.centeredText(font, (page + 1) + " / " + pages(), width / 2, height - 67, 0xFFFFFFFF);
		}
	}

	/** Places on this page, alphabetically. */
	private List<Place> visible() {
		page = Math.clamp(page, 0, pages() - 1);
		return places.all().stream().sorted(Comparator.comparing(Place::name, String.CASE_INSENSITIVE_ORDER))
				.skip((long) page * rows()).limit(rows()).toList();
	}

	private int rows() {
		return Math.max(1, (height - 76 - LIST_TOP) / ROW);
	}

	private int pages() {
		return Math.max(1, Math.ceilDiv(places.all().size(), rows()));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
