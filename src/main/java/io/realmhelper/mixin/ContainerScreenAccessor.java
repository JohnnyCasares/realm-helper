package io.realmhelper.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int realmhelper$leftPos();

	@Accessor("topPos")
	int realmhelper$topPos();

	@Accessor("imageWidth")
	int realmhelper$imageWidth();

	@Accessor("inventoryLabelY")
	int realmhelper$inventoryLabelY();

	@Invoker("getHoveredSlot")
	@Nullable SlotWidget realmhelper$hoveredSlot();
}
