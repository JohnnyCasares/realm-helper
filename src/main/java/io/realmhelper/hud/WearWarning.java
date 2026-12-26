package io.realmhelper.hud;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Warns once above the hotbar when a tool in use, or armour or elytra being worn, is about to break. */
public final class WearWarning {
	private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
			EquipmentSlot.LEGS, EquipmentSlot.FEET);
	private final Set<EquipmentSlot> warned = EnumSet.noneOf(EquipmentSlot.class);

	public void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			warned.clear();
			return;
		}
		for (EquipmentSlot slot : SLOTS) {
			ItemStack stack = player.getItemBySlot(slot);
			int left = stack.getMaxDamage() - stack.getDamageValue();
			if (!stack.isDamageableItem() || !isLow(left, stack.getMaxDamage())) {
				warned.remove(slot);
			} else if (warned.add(slot)) {
				minecraft.gui.hud.setOverlayMessage(Component.translatable("realmhelper.wear", stack.getHoverName(), left), false);
				player.playSound(SoundEvents.ITEM_BREAK.value(), 0.4F, 1.6F);
			}
		}
	}

	/** The last tenth of its uses, but never more than 50. */
	public static boolean isLow(int left, int max) {
		return left <= Math.min(50, max / 10);
	}
}
