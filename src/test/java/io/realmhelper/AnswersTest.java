package io.realmhelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.realmhelper.claude.Answers;
import org.junit.jupiter.api.Test;

class AnswersTest {
	@Test
	void onlyMessagesToYourselfAreQuestions() {
		assertEquals("which block?", Answers.question("msg Steve which block?", "Steve"));
		assertEquals("hi there", Answers.question("w steve  hi there ", "Steve"));
		assertEquals("hi", Answers.question("tell Steve hi", "Steve"));
		assertNull(Answers.question("msg Alex hi Steve", "Steve"));
		assertNull(Answers.question("msg Steve2 hi", "Steve"));
		assertNull(Answers.question("msg Steve", "Steve"));
		assertNull(Answers.question("say msg Steve hi", "Steve"));
	}

	@Test
	void answersFitMinecraftChat() {
		assertEquals("Use diorite.\nIt is ugly.", Answers.clean("Use **diorite**.\r\n\n It is §cugly.\n"));
		assertTrue(Answers.clean("x".repeat(5000)).length() < 1300);
	}
}
