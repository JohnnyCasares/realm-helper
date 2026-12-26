package io.realmhelper.hud;

import java.util.ArrayList;
import java.util.List;

import io.realmhelper.hud.Spot.Box;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Shows how much life is left in the armour you wear and the shield you hold. */
public final class ArmorPanel {
	private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
	private static final List<EquipmentSlot> HANDS = List.of(EquipmentSlot.OFFHAND, EquipmentSlot.MAINHAND);
	static final int ROW = 17;
	/** An icon and "100%". */
	static final int WIDTH = 44;

	private ArmorPanel() {
	}

	static void draw(Minecraft minecraft, GuiGraphicsExtractor graphics, Box box, boolean onRight) {
		List<ItemStack> items = itemsOf(minecraft.player);
		Font font = minecraft.font;
		// Icons go on the side nearest the edge of the screen.
		int icon = onRight ? box.right() - 16 : box.x();
		int y = box.y();
		for (ItemStack stack : items) {
			graphics.item(stack, icon, y);
			if (stack.isDamageableItem()) {
				String text = percentLeft(stack.getDamageValue(), stack.getMaxDamage()) + "%";
				graphics.text(font, text, onRight ? icon - 3 - font.width(text) : icon + 19, y + 4, 0xFF000000 | stack.getBarColor());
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
