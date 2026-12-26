package io.realmhelper;

import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import io.realmhelper.chat.ChatBridge;
import io.realmhelper.claude.Assistant;
import io.realmhelper.hud.Hud;
import io.realmhelper.hud.WearWarning;
import io.realmhelper.places.Places;
import io.realmhelper.places.PlacesScreen;
import io.realmhelper.sort.SortControls;
import io.realmhelper.sort.Sorter;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringUtil;

/** Client-side only: works on a Realm without the Realm or its other players installing anything. */
public class RealmHelper implements ClientModInitializer {
	public static final String MOD_ID = "realmhelper";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static @Nullable ChatBridge chat;
	private static @Nullable KeyMapping zoom;
	private @Nullable Places places;
	private boolean wasDead;

	@Override
	public void onInitializeClient() {
		Path folder = FabricLoader.getInstance().getGameDir().resolve("realm-helper");
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		KeyMapping openChat = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.realmhelper.chat", InputConstants.KEY_K, category), KeyMappingContext.IN_GAME);
		KeyMapping sort = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.realmhelper.sort", InputConstants.KEY_Z, category), KeyMappingContext.IN_SCREEN);

		KeyMapping openPlaces = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.realmhelper.places", InputConstants.KEY_M, category), KeyMappingContext.IN_GAME);
		zoom = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.realmhelper.zoom", InputConstants.KEY_V, category), KeyMappingContext.IN_GAME);

		ChatBridge bridge = new ChatBridge(folder.resolve("chat"),
				FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getOrigin().getPaths(),
				text -> Minecraft.getInstance().execute(() -> send(Minecraft.getInstance(), text)));
		chat = bridge;
		Sorter sorter = new Sorter();
		Settings settings = new Settings(folder.resolve("settings.properties"));
		new SortControls(sorter, settings, sort).register();
		Places saved = new Places(folder.resolve("places"));
		places = saved;
		Hud hud = new Hud(settings, saved);
		hud.register();
		WearWarning wear = new WearWarning();
		Assistant assistant = new Assistant();
		assistant.register();

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (openChat.consumeClick()) {
				bridge.open();
			}
			while (openPlaces.consumeClick()) {
				minecraft.gui.setScreen(new PlacesScreen(saved, settings, hud));
			}
			sorter.tick(minecraft);
			hud.tick(minecraft);
			wear.tick(minecraft);
			assistant.tick(minecraft);
			reportDeath(minecraft);
		});
		ClientPlayConnectionEvents.JOIN.register((listener, sender, minecraft) -> {
			bridge.setPlace(placeName(minecraft));
			saved.open(ChatBridge.folderName(worldName(minecraft)));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, minecraft) -> {
			bridge.setPlace("");
			minecraft.execute(saved::close);
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> {
			assistant.close();
			bridge.close();
		});
	}

	public static boolean isZooming() {
		return zoom != null && zoom.isDown();
	}

	public static void onChat(String message) {
		if (chat != null) {
			chat.add(message);
		}
	}

	private static void send(Minecraft minecraft, String text) {
		if (minecraft.player == null) {
			onChat("(Not sent, you are not in a world) " + text);
			return;
		}
		// The same clean-up the vanilla chat screen does.
		String message = StringUtil.trimChatMessage(StringUtils.normalizeSpace(text));
		if (message.startsWith("/")) {
			minecraft.player.connection.sendCommand(message.substring(1));
		} else if (!message.isEmpty()) {
			minecraft.player.connection.sendChat(message);
		}
	}

	private static String placeName(Minecraft minecraft) {
		if (minecraft.isLocalServer()) {
			return "Singleplayer";
		}
		ServerData server = minecraft.getCurrentServer();
		return server == null || server.name.isBlank() ? "Multiplayer" : server.name;
	}

	/** Like {@link #placeName}, but tells singleplayer worlds apart. */
	private static String worldName(Minecraft minecraft) {
		return minecraft.getSingleplayerServer() == null
				? placeName(minecraft)
				: "Singleplayer - " + minecraft.getSingleplayerServer().getWorldData().getLevelName();
	}

	/** Notes where you died in your own chat, and saves it as a place, so you can find your items. */
	private void reportDeath(Minecraft minecraft) {
		boolean dead = minecraft.player != null && minecraft.player.isDeadOrDying();
		if (dead && !wasDead) {
			BlockPos pos = minecraft.player.blockPosition();
			minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable("realmhelper.death",
					pos.getX(), pos.getY(), pos.getZ(), minecraft.player.level().dimension().identifier().getPath()));
			if (places != null) {
				places.saveDeath(I18n.get("realmhelper.places.death"), pos.getX(), pos.getY(), pos.getZ(),
						minecraft.player.level().dimension().identifier().toString());
			}
		}
		wasDead = dead;
	}
}
