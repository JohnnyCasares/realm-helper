package io.realmhelper.window;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.KeyEvent;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * The separate chat window. Runs in its own Java process, started by the mod, and must not use any
 * Minecraft or Fabric class. Talks to the game through standard input and output (see {@link Wire}).
 */
public final class ChatWindow {
	private static final Color BACKGROUND = new Color(0x1E1F22);
	private static final Color FIELD = new Color(0x2B2D31);
	private static final Color TEXT = new Color(0xE3E5E8);
	private static final Color MUTED = new Color(0xA5A9B0);
	/** Minecraft rejects chat messages longer than this. */
	private static final int MAX_MESSAGE = 256;

	private final PrintStream toGame;
	private final File logs;
	private final List<String> lines = new ArrayList<>();
	private final List<String> sent = new ArrayList<>();
	private int sentIndex;

	private final JFrame frame = new JFrame("Realm Helper chat");
	private final JTextArea log = new JTextArea();
	private final JTextField search = new JTextField();
	private final JTextField input = new JTextField();
	private final JLabel status = new JLabel("Not connected");
	private final JLabel counter = new JLabel(" ");
	private final JCheckBox onTop = new JCheckBox("Keep on top");

	private ChatWindow(PrintStream toGame, File logs) {
		this.toGame = toGame;
		this.logs = logs;
	}

	public static void main(String[] args) throws Exception {
		PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
		ChatWindow window = new ChatWindow(out, new File(args[0]));
		SwingUtilities.invokeAndWait(window::build);
		try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
			String line;
			while ((line = in.readLine()) != null) {
				String[] message = Wire.decode(line);
				SwingUtilities.invokeLater(() -> window.receive(message[0], message[1]));
			}
		}
		// The game closed. Everything is already in the log files.
		System.exit(0);
	}

	private void build() {
		log.setEditable(false);
		log.setLineWrap(true);
		log.setWrapStyleWord(true);
		log.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
		log.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
		style(log, BACKGROUND);
		style(search, FIELD);
		style(input, FIELD);
		input.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));

		JButton save = new JButton("Save as…");
		save.addActionListener(e -> save());
		onTop.addActionListener(e -> frame.setAlwaysOnTop(onTop.isSelected()));
		onTop.setOpaque(false);
		onTop.setForeground(TEXT);

		JLabel find = new JLabel("Search ");
		find.setForeground(MUTED);
		JPanel searchBox = panel();
		searchBox.add(find, BorderLayout.WEST);
		searchBox.add(search, BorderLayout.CENTER);
		JPanel buttons = panel();
		JButton folder = new JButton("Saved chats");
		folder.addActionListener(e -> openLogs());
		buttons.add(onTop, BorderLayout.WEST);
		buttons.add(folder, BorderLayout.CENTER);
		buttons.add(save, BorderLayout.EAST);
		JPanel top = panel();
		top.add(searchBox, BorderLayout.CENTER);
		top.add(buttons, BorderLayout.EAST);

		JButton send = new JButton("Send");
		send.addActionListener(e -> send());
		// World names come from other people, so never treat them as HTML.
		status.putClientProperty("html.disable", true);
		status.setForeground(MUTED);
		counter.setForeground(MUTED);
		JPanel info = panel();
		info.add(status, BorderLayout.WEST);
		info.add(counter, BorderLayout.EAST);
		JPanel bottom = panel();
		bottom.add(input, BorderLayout.CENTER);
		bottom.add(send, BorderLayout.EAST);
		bottom.add(info, BorderLayout.SOUTH);

		JScrollPane scroll = new JScrollPane(log);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		JPanel root = panel();
		root.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		root.add(top, BorderLayout.NORTH);
		root.add(scroll, BorderLayout.CENTER);
		root.add(bottom, BorderLayout.SOUTH);

		input.addActionListener(e -> send());
		bind(KeyEvent.VK_UP, -1);
		bind(KeyEvent.VK_DOWN, 1);
		onChange(input, () -> {
			int length = input.getText().length();
			counter.setText(length > MAX_MESSAGE - 56 ? length + " / " + MAX_MESSAGE : " ");
		});
		onChange(search, this::refresh);

		frame.setContentPane(root);
		frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
		frame.setSize(560, 640);
		frame.setLocationByPlatform(true);
		frame.setVisible(true);
		input.requestFocusInWindow();
	}

	private void receive(String type, String text) {
		switch (type) {
			case Wire.LINE -> {
				lines.add(text);
				if (matches(text)) {
					append(text);
				}
			}
			case Wire.STATUS -> status.setText(text);
			case Wire.SHOW -> {
				frame.setExtendedState(frame.getExtendedState() & ~Frame.ICONIFIED);
				frame.toFront();
				input.requestFocusInWindow();
			}
			default -> {
			}
		}
	}

	private void send() {
		String text = input.getText().strip();
		if (text.isEmpty()) {
			return;
		}
		if (text.length() > MAX_MESSAGE) {
			status.setText("Message too long: Minecraft allows " + MAX_MESSAGE + " characters");
			return;
		}
		toGame.println(Wire.encode(Wire.SEND, text));
		sent.add(text);
		sentIndex = sent.size();
		input.setText("");
	}

	private boolean matches(String line) {
		String query = search.getText().strip().toLowerCase(Locale.ROOT);
		return query.isEmpty() || line.toLowerCase(Locale.ROOT).contains(query);
	}

	private void refresh() {
		StringBuilder text = new StringBuilder();
		for (String line : lines) {
			if (matches(line)) {
				text.append(line).append('\n');
			}
		}
		log.setText(text.toString());
		log.setCaretPosition(log.getDocument().getLength());
	}

	private void append(String line) {
		JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, log);
		JScrollBar bar = scroll.getVerticalScrollBar();
		// Only follow new messages if the reader is already at the bottom.
		boolean follow = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 40;
		int position = bar.getValue();
		log.append(line + "\n");
		SwingUtilities.invokeLater(() -> bar.setValue(follow ? bar.getMaximum() : position));
	}

	private void save() {
		JFileChooser chooser = new JFileChooser();
		chooser.setSelectedFile(new File("minecraft-chat-" + LocalDate.now() + ".txt"));
		if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File file = chooser.getSelectedFile();
		if (file.exists() && JOptionPane.showConfirmDialog(frame, "Replace " + file.getName() + "?", "Save chat",
				JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}
		try {
			Files.write(file.toPath(), lines.stream().filter(this::matches).toList(), StandardCharsets.UTF_8);
			status.setText("Saved to " + file);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(frame, "Could not save: " + e.getMessage(), "Save chat", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void openLogs() {
		try {
			Desktop.getDesktop().open(logs);
		} catch (IOException | UnsupportedOperationException e) {
			status.setText("Saved in " + logs);
		}
	}

	private void bind(int key, int step) {
		String name = "history" + step;
		input.getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
		input.getActionMap().put(name, new AbstractAction() {
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				sentIndex = Math.clamp(sentIndex + step, 0, sent.size());
				input.setText(sentIndex < sent.size() ? sent.get(sentIndex) : "");
			}
		});
	}

	private static JPanel panel() {
		JPanel panel = new JPanel(new BorderLayout(6, 6));
		panel.setBackground(BACKGROUND);
		return panel;
	}

	private static void style(javax.swing.text.JTextComponent component, Color background) {
		component.setBackground(background);
		component.setForeground(TEXT);
		component.setCaretColor(TEXT);
		if (component instanceof JTextField) {
			component.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		}
	}

	private static void onChange(JTextField field, Runnable action) {
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				action.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				action.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				action.run();
			}
		});
	}
}
