package io.realmhelper.window;

/** One-line text protocol between the game and the chat window: TYPE, a tab, then the escaped text. */
public final class Wire {
	public static final String LINE = "LINE";
	public static final String STATUS = "STATUS";
	public static final String SHOW = "SHOW";
	public static final String SEND = "SEND";

	private Wire() {
	}

	public static String encode(String type, String text) {
		return type + "\t" + text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "");
	}

	/** Returns {type, text}. */
	public static String[] decode(String line) {
		int tab = line.indexOf('\t');
		if (tab < 0) {
			return new String[] {line, ""};
		}
		String raw = line.substring(tab + 1);
		StringBuilder out = new StringBuilder(raw.length());
		for (int i = 0; i < raw.length(); i++) {
			char c = raw.charAt(i);
			if (c == '\\' && i + 1 < raw.length()) {
				char next = raw.charAt(++i);
				out.append(next == 'n' ? '\n' : next);
			} else {
				out.append(c);
			}
		}
		return new String[] {line.substring(0, tab), out.toString()};
	}
}
