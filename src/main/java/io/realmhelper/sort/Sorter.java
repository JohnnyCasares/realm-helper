package io.realmhelper.sort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import io.realmhelper.sort.SortPlanner.Stack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;

/** Sorts one area of the open menu, a few moves per tick. */
public final class Sorter {
	public enum Area {
		/** The chest, barrel, ender chest or shulker box that is open. */
		CONTAINER,
		/** The player's 27 main slots. The hotbar, armour and offhand are never touched. */
		INVENTORY
	}

	private record Job(AbstractContainerMenu menu, Area area) {
	}

	/** Up to 9 clicks a tick: a full double chest takes about a second, without flooding the server. */
	private static final int MOVES_PER_TICK = 3;
	/** Gives up rather than fight another player who is using the same chest. */
	private static final int MAX_TICKS = 100;

	private static final Comparator<ItemStack> ORDER = Comparator
			.<ItemStack>comparingInt(stack -> BuiltInRegistries.ITEM.getId(stack.getItem()))
			.thenComparing(stack -> stack.getHoverName().getString())
			.thenComparingInt(ItemStack::getDamageValue)
			.thenComparing(stack -> stack.getComponents().toString());

	private final List<Job> queue = new ArrayList<>();
	private int ticks;

	public static boolean hasContainer(AbstractContainerMenu menu) {
		return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu;
	}

	public void request(AbstractContainerMenu menu, Area area) {
		Job job = new Job(menu, area);
		if (!queue.contains(job)) {
			queue.add(job);
		}
	}

	public boolean isBusy() {
		return !queue.isEmpty();
	}

	public void tick(Minecraft minecraft) {
		if (queue.isEmpty()) {
			return;
		}
		Job job = queue.getFirst();
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.gameMode == null || player.isSpectator() || player.containerMenu != job.menu) {
			queue.clear();
			ticks = 0;
			return;
		}
		// Never act while the player is holding something on the cursor.
		if (!job.menu.getCarried().isEmpty() || ticks++ >= MAX_TICKS) {
			finish();
			return;
		}

		// Planning again from the live contents each tick means changes made by others are respected.
		List<Slot> slots = slots(job, player);
		List<List<Integer>> moves = SortPlanner.plan(describe(slots));
		if (moves.isEmpty()) {
			finish();
			return;
		}
		for (List<Integer> move : moves.subList(0, Math.min(MOVES_PER_TICK, moves.size()))) {
			for (int index : move) {
				minecraft.gameMode.handleContainerInput(job.menu.containerId, slots.get(index).index, 0, ContainerInput.PICKUP, player);
			}
		}
	}

	private void finish() {
		queue.removeFirst();
		ticks = 0;
	}

	private static List<Slot> slots(Job job, LocalPlayer player) {
		List<Slot> slots = new ArrayList<>();
		for (Slot slot : job.menu.slots) {
			boolean mine = slot.container == player.getInventory();
			boolean wanted = job.area == Area.CONTAINER
					? !mine && hasContainer(job.menu)
					: mine && slot.getContainerSlot() >= Inventory.getSelectionSize() && slot.getContainerSlot() < Inventory.INVENTORY_SIZE;
			ItemStack stack = slot.getItem();
			// Clicking a bundle onto an item puts the item inside it, so bundles stay where they are.
			boolean movable = !(stack.getItem() instanceof BundleItem) && (stack.isEmpty() || slot.mayPickup(player) && slot.mayPlace(stack));
			if (wanted && movable) {
				slots.add(slot);
			}
		}
		return slots;
	}

	private static List<Stack> describe(List<Slot> slots) {
		List<ItemStack> kinds = new ArrayList<>();
		for (Slot slot : slots) {
			ItemStack stack = slot.getItem();
			if (!stack.isEmpty() && kindOf(kinds, stack) < 0) {
				kinds.add(stack);
			}
		}
		kinds.sort(ORDER);
		return slots.stream().map(slot -> {
			ItemStack stack = slot.getItem();
			return stack.isEmpty() ? Stack.EMPTY : new Stack(kindOf(kinds, stack), stack.getCount(), slot.getMaxStackSize(stack));
		}).toList();
	}

	private static int kindOf(List<ItemStack> kinds, ItemStack stack) {
		for (int i = 0; i < kinds.size(); i++) {
			if (ItemStack.isSameItemSameComponents(kinds.get(i), stack)) {
				return i;
			}
		}
		return -1;
	}
}
