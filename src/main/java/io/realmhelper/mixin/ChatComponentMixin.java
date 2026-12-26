package io.realmhelper.mixin;

import io.realmhelper.RealmHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;

/** Sees every message at the moment it appears in the in-game chat, so both show the same thing. */
@Mixin(ChatComponent.class)
public class ChatComponentMixin {
	@Inject(method = "logChatMessage", at = @At("HEAD"))
	private void realmhelper$record(GuiMessage message, CallbackInfo info) {
		RealmHelper.onChat(message.content().getString());
	}
}
