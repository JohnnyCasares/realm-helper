package io.realmhelper.claude;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/** The text rules for questions and answers. */
public final class Answers {
	private static final int MAX_ANSWER = 1200;
	private static final Pattern PRIVATE_MESSAGE = Pattern.compile("^\\s*(?:msg|tell|w)\\s+(\\S+)\\s+(.*\\S)\\s*$",
			Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

	private Answers() {
	}

	/** The question in a command (without its slash) that messages yourself, or null for any other command. */
	public static @Nullable String question(String command, String ownName) {
		Matcher message = PRIVATE_MESSAGE.matcher(command);
		return message.matches() && message.group(1).equalsIgnoreCase(ownName) ? message.group(2) : null;
	}

	/** Removes what does not belong in Minecraft chat. */
	public static String clean(String answer) {
		String text = answer.replaceAll("§.?|[\\p{Cntrl}&&[^\\n]]|\\*\\*|`", "").replaceAll("\\s*\\n\\s*", "\n").strip();
		return text.length() > MAX_ANSWER ? text.substring(0, MAX_ANSWER).strip() + "…" : text;
	}
}
