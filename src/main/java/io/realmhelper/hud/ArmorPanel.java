package io.realmhelper.hud;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Shows how much life is left in the armour you wear and the shield you hold, on the right of the screen. */
public final class ArmorPanel {
	private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
	private static final List<EquipmentSlot> HANDS = List.of(EquipmentSlot.OFFHAND, EquipmentSlot.MAINHAND);
	private static final int ROW = 17;

	private ArmorPanel() {
	}

	public static void draw(Minecraft minecraft, GuiGraphicsExtractor graphics) {
		List<ItemStack> items = itemsOf(minecraft.player);
		Font font = minecraft.font;
		int right = graphics.guiWidth() - 4;
		// Just above the middle: below the potion icons, and clear of several lines of subtitles.
		int y = Math.max(54, (graphics.guiHeight() - items.size() * ROW) / 2 - 14);
		for (ItemStack stack : items) {
			graphics.item(stack, right - 16, y);
			if (stack.isDamageableItem()) {
				String text = percentLeft(stack.getDamageValue(), stack.getMaxDamage()) + "%";
				graphics.text(font, text, right - 19 - font.width(text), y + 4, 0xFF000000 | stack.getBarColor());
			}
			y += ROW;
		}
	}

	public static List<ItemStack> itemsOf(LocalPlayer player) {
		List<ItemStack> items = new ArrayList<>();
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				items.add(stack);
			}
		}
		for (EquipmentSlot slot : HANDS) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.has(DataComponents.BLOCKS_ATTACKS)) {
				items.add(stack);
			}
		}
		return items;
	}

	/** Rounded up, so it only says 0% when nothing is left. */
	public static int percentLeft(int damage, int max) {
		return Math.ceilDiv((max - damage) * 100, max);
	}
}
