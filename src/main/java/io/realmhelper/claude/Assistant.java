package io.realmhelper.claude;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.mojang.blaze3d.platform.NativeImage;
import io.realmhelper.RealmHelper;
import io.realmhelper.hud.Hud;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

/**
 * Sends "/msg (your own name) question" to Claude, and shows the answer in your own chat.
 *
 * <p>It listens only to commands this game is about to send, never to chat it receives, so no other
 * player can ask it anything. The command is stopped here: the Realm sees neither question nor answer.
 */
public final class Assistant {
	/** Lets the chat screen close before the screenshot. */
	private static final int SCREENSHOT_DELAY = 4;

	private final ClaudeProcess claude = new ClaudeProcess();
	private final Deque<String> waiting = new ArrayDeque<>();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Realm Helper Claude");
		thread.setDaemon(true);
		return thread;
	});
	private int delay;

	public void register() {
		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
			Minecraft minecraft = Minecraft.getInstance();
			String question = minecraft.player == null ? null : Answers.question(command, minecraft.player.getGameProfile().name());
			if (question == null) {
				return true;
			}
			show(minecraft, "realmhelper.claude.question", question, ChatFormatting.GRAY);
			waiting.add(question);
			delay = SCREENSHOT_DELAY;
			return false;
		});
	}

	public void tick(Minecraft minecraft) {
		if (waiting.isEmpty() || --delay > 0) {
			return;
		}
		String question = waiting.remove();
		LocalPlayer player = minecraft.player;
		if (player == null) {
			return;
		}
		String situation = situation(player);
		Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(),
				image -> worker.execute(() -> answer(minecraft, question, situation, image)));
	}

	public void close() {
		worker.shutdownNow();
		claude.stop();
	}

	private void answer(Minecraft minecraft, String question, String situation, NativeImage image) {
		Path file = null;
		try {
			file = save(image);
			String answer = claude.ask(question, situation, file);
			minecraft.execute(() -> show(minecraft, "realmhelper.claude.answer", answer, ChatFormatting.AQUA));
		} catch (IOException e) {
			RealmHelper.LOGGER.warn("Claude could not answer", e);
			minecraft.execute(() -> show(minecraft, "realmhelper.claude.problem", String.valueOf(e.getMessage()), ChatFormatting.RED));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			delete(file);
		}
	}

	private static Path save(NativeImage image) throws IOException {
		try (image) {
			Path file = Files.createTempFile("realm-helper-screen", ".png");
			image.writeToFile(file);
			return file;
		}
	}

	private static void delete(@Nullable Path file) {
		try {
			if (file != null) {
				Files.deleteIfExists(file);
			}
		} catch (IOException e) {
			RealmHelper.LOGGER.warn("Could not delete {}", file, e);
		}
	}

	private static String situation(LocalPlayer player) {
		return "position " + player.blockPosition().toShortString()
				+ ", dimension " + player.level().dimension().identifier().getPath()
				+ ", biome " + player.level().getBiome(player.blockPosition()).unwrapKey().map(key -> key.identifier().getPath()).orElse("unknown")
				+ ", time " + Hud.clock(player.level().getOverworldClockTime())
				+ ", holding " + BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath()
				+ ", health " + Math.round(player.getHealth()) + "/" + Math.round(player.getMaxHealth())
				+ ", food " + player.getFoodData().getFoodLevel() + "/20.";
	}

	private static void show(Minecraft minecraft, String key, String text, ChatFormatting color) {
		minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable(key, text).withStyle(color));
	}
}
