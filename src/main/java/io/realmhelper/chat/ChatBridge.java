package io.realmhelper.chat;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import io.realmhelper.RealmHelper;
import io.realmhelper.window.ChatWindow;
import io.realmhelper.window.Wire;
import org.jspecify.annotations.Nullable;

/**
 * Saves chat to daily files and passes it to and from the chat window. All file and pipe work is on
 * one background thread, so a slow disk or a stuck window never freezes the game.
 */
public final class ChatBridge {
	private static final int HISTORY = 5000;
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

	private final Path logs;
	private final List<Path> classPath;
	private final Consumer<String> onSend;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Realm Helper chat");
		thread.setDaemon(true);
		return thread;
	});

	// Only used on the worker thread.
	private final Deque<String> history = new ArrayDeque<>();
	private String place = "";
	private @Nullable Process window;
	private @Nullable BufferedWriter toWindow;

	/** {@code onSend} gets each message typed in the window, on a background thread. */
	public ChatBridge(Path logs, List<Path> classPath, Consumer<String> onSend) {
		this.logs = logs;
		this.classPath = classPath;
		this.onSend = onSend;
	}

	/** Sets where chat is coming from, or an empty string when not in a world. */
	public void setPlace(String name) {
		worker.execute(() -> {
			place = name;
			write(Wire.STATUS, status());
		});
	}

	public void add(String message) {
		LocalDate date = LocalDate.now();
		String line = "[" + LocalTime.now().format(TIME) + "] " + message;
		worker.execute(() -> {
			history.addLast(line);
			if (history.size() > HISTORY) {
				history.removeFirst();
			}
			save(date, line);
			write(Wire.LINE, line);
		});
	}

	/** Opens the window, or brings it to the front. */
	public void open() {
		worker.execute(() -> {
			if (window != null && window.isAlive()) {
				write(Wire.SHOW, "");
				return;
			}
			try {
				start();
			} catch (IOException e) {
				RealmHelper.LOGGER.error("Could not open the chat window", e);
			}
		});
	}

	/** Finishes saving, then closes the window. */
	public void close() {
		worker.execute(this::disconnect);
		worker.shutdown();
		try {
			worker.awaitTermination(2, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void start() throws IOException {
		Files.createDirectories(logs);
		Path java = Path.of(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "javaw.exe" : "java");
		String path = classPath.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
		Process process = new ProcessBuilder(java.toString(), "-Xmx192m", "-cp", path, ChatWindow.class.getName(), logs.toString())
				.redirectError(logs.resolveSibling("chat-window-errors.log").toFile())
				.start();
		window = process;
		toWindow = process.outputWriter(StandardCharsets.UTF_8);
		Thread reader = new Thread(() -> read(process), "Realm Helper chat window reader");
		reader.setDaemon(true);
		reader.start();
		write(Wire.STATUS, status());
		for (String line : history) {
			write(Wire.LINE, line);
		}
	}

	private void read(Process process) {
		try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = in.readLine()) != null) {
				String[] message = Wire.decode(line);
				if (message[0].equals(Wire.SEND)) {
					onSend.accept(message[1]);
				}
			}
		} catch (IOException e) {
			RealmHelper.LOGGER.debug("Chat window closed", e);
		}
	}

	private void write(String type, String text) {
		if (toWindow == null) {
			return;
		}
		try {
			toWindow.write(Wire.encode(type, text));
			toWindow.write('\n');
			toWindow.flush();
		} catch (IOException e) {
			// The player closed the window.
			disconnect();
		}
	}

	private void disconnect() {
		if (toWindow != null) {
			try {
				toWindow.close();
			} catch (IOException e) {
				RealmHelper.LOGGER.debug("Chat window was already closed", e);
			}
		}
		toWindow = null;
		window = null;
	}

	private void save(LocalDate date, String line) {
		try {
			Path folder = logs.resolve(folderName(place));
			Files.createDirectories(folder);
			Files.writeString(folder.resolve(date + ".txt"), line + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException e) {
			RealmHelper.LOGGER.warn("Could not save chat", e);
		}
	}

	private String status() {
		return place.isEmpty() ? "Not in a world" : "Connected to " + place;
	}

	public static String folderName(String place) {
		String name = place.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
		return name.isEmpty() ? "other" : name.substring(0, Math.min(60, name.length())).strip();
	}
}
