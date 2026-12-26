package io.realmhelper.sort;

import io.realmhelper.Settings;
import io.realmhelper.Settings.Option;
import io.realmhelper.mixin.ContainerScreenAccessor;
import io.realmhelper.sort.Sorter.Area;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Adds the sort buttons, the sort key and sorting on open to the inventory, chest and shulker screens. */
public final class SortControls {
	private final Sorter sorter;
	private final Settings settings;
	private final KeyMapping key;
	private @Nullable Screen autoSorted;

	public SortControls(Sorter sorter, Settings settings, KeyMapping key) {
		this.sorter = sorter;
		this.settings = settings;
		this.key = key;
	}

	public void register() {
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (screen instanceof InventoryScreen || screen instanceof ContainerScreen || screen instanceof ShulkerBoxScreen) {
				attach(minecraft, (AbstractContainerScreen<?>) screen);
			}
		});
	}

	private void attach(Minecraft minecraft, AbstractContainerScreen<?> screen) {
		boolean chest = Sorter.hasContainer(screen.getMenu());
		SortButton inventory = new SortButton(screen, Area.INVENTORY);
		Screens.getWidgets(screen).add(inventory);
		SortButton container = chest ? new SortButton(screen, Area.CONTAINER) : null;
		if (container != null) {
			Screens.getWidgets(screen).add(container);
		}

		ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
			if (screen.isInputCaptured() || !KeyMappingHelper.isActiveAndMatches(key, event)) {
				return true;
			}
			sorter.request(screen.getMenu(), areaUnderMouse(minecraft, screen, chest));
			return false;
		});

		ScreenEvents.beforeTick(screen).register(current -> {
			// The recipe book slides the inventory sideways.
			inventory.place();
			// A chest's contents arrive just after its screen opens; the state id is 0 until then.
			if (autoSorted != screen && (!chest || screen.getMenu().getStateId() != 0)) {
				autoSorted = screen;
				if (chest && settings.isOn(Option.autoSort(Area.CONTAINER))) {
					sorter.request(screen.getMenu(), Area.CONTAINER);
				}
				if (settings.isOn(Option.autoSort(Area.INVENTORY))) {
					sorter.request(screen.getMenu(), Area.INVENTORY);
				}
			}
		});
		ScreenEvents.remove(screen).register(current -> autoSorted = null);
	}

	private static Area areaUnderMouse(Minecraft minecraft, AbstractContainerScreen<?> screen, boolean chest) {
		SlotWidget hovered = ((ContainerScreenAccessor) screen).realmhelper$hoveredSlot();
		boolean overInventory = hovered != null && minecraft.player != null && hovered.slot().container == minecraft.player.getInventory();
		return chest && !overInventory ? Area.CONTAINER : Area.INVENTORY;
	}

	private final class SortButton extends Button.Plain {
		private static final int WIDTH = 34;
		private static final int HEIGHT = 12;
		private final AbstractContainerScreen<?> screen;
		private final Area area;

		SortButton(AbstractContainerScreen<?> screen, Area area) {
			super(0, 0, WIDTH, HEIGHT, Component.empty(), button -> { }, DEFAULT_NARRATION);
			this.screen = screen;
			this.area = area;
			place();
			describe();
		}

		void place() {
			ContainerScreenAccessor position = (ContainerScreenAccessor) screen;
			int top = area == Area.CONTAINER ? 4 : position.realmhelper$inventoryLabelY() - 1;
			setX(position.realmhelper$leftPos() + position.realmhelper$imageWidth() - 7 - WIDTH);
			setY(position.realmhelper$topPos() + top);
		}

		private void describe() {
			boolean auto = settings.isOn(Option.autoSort(area));
			setMessage(Component.translatable(auto ? "realmhelper.sort.auto" : "realmhelper.sort"));
			setTooltip(Tooltip.create(Component.translatable(auto ? "realmhelper.sort.tooltip.on" : "realmhelper.sort.tooltip.off",
					key.getTranslatedKeyMessage())));
		}

		@Override
		public void onPress(InputWithModifiers input) {
			boolean toggle = Minecraft.getInstance().hasShiftDown();
			if (toggle) {
				settings.toggle(Option.autoSort(area));
				describe();
			}
			if (!toggle || settings.isOn(Option.autoSort(area))) {
				sorter.request(screen.getMenu(), area);
			}
			// Otherwise the next press of Space or Enter would sort again.
			screen.clearFocus();
		}
	}
}
