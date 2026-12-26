package io.realmhelper.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;

@Mixin(DebugScreenOverlay.class)
public interface DebugOverlayAccessor {
	@Accessor("leftColumn")
	DebugColumn realmhelper$leftColumn();
}
