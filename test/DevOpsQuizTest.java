import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DevOpsQuizTest {

    private static final DevOpsQuiz.Question PWD_QUESTION = new DevOpsQuiz.Question(
            "Linux", "Which command displays the current working directory?",
            "ls", "pwd", "cd", "mkdir", 'B', "pwd prints the current directory.");

    private static final DevOpsQuiz.Question GIT_INIT_QUESTION = new DevOpsQuiz.Question(
            "Git/GitHub", "Which command creates a Git repository?",
            "git start", "git create", "git init", "git new", 'C', "git init initializes a repository.");

    // 1. Correct answer
    @Test
    @DisplayName("A correct answer is accepted, in upper or lower case")
    void correctAnswerIsAccepted() {
        assertTrue(DevOpsQuiz.isCorrect(PWD_QUESTION, 'B'));
        assertTrue(DevOpsQuiz.isCorrect(PWD_QUESTION, 'b'));
    }

    // 2. Incorrect answer
    @Test
    @DisplayName("An incorrect answer is rejected")
    void incorrectAnswerIsRejected() {
        assertFalse(DevOpsQuiz.isCorrect(PWD_QUESTION, 'A'));
        assertFalse(DevOpsQuiz.isCorrect(PWD_QUESTION, 'D'));
    }

    // 3. Score calculation
    @Test
    @DisplayName("The score counts only correct answers and converts to a percentage")
    void scoreIsCalculated() {
        List<DevOpsQuiz.Question> questions =
                Arrays.asList(PWD_QUESTION, GIT_INIT_QUESTION, PWD_QUESTION);
        List<Character> answers = Arrays.asList('B', 'A', 'b');

        assertEquals(2, DevOpsQuiz.calculateScore(questions, answers));
        assertEquals(0.0, DevOpsQuiz.calculatePercentage(0), 0.001);
        assertEquals(70.0, DevOpsQuiz.calculatePercentage(7), 0.001);
        assertEquals(100.0, DevOpsQuiz.calculatePercentage(10), 0.001);
    }

    // 4. Valid category
    @Test
    @DisplayName("Every category is valid and has enough questions for a game")
    void validCategoryHasQuestions() {
        for (String category : new String[] {"Linux", "Git/GitHub", "DevOps", "Jenkins", "Docker"}) {
            assertTrue(DevOpsQuiz.isValidCategory(category), category);
            List<DevOpsQuiz.Question> pool = DevOpsQuiz.questionsForCategory(category);
            assertTrue(pool.size() >= DevOpsQuiz.QUESTIONS_PER_GAME, category);
            for (DevOpsQuiz.Question question : pool) {
                assertEquals(category, question.category);
            }
        }
        assertEquals("Docker", DevOpsQuiz.categoryForSelection("5"));
    }

    // 5. Invalid input
    @Test
    @DisplayName("Invalid answers, categories and menu choices are rejected")
    void invalidInputIsRejected() {
        assertNull(DevOpsQuiz.parseAnswer("E"));
        assertNull(DevOpsQuiz.parseAnswer("AB"));
        assertNull(DevOpsQuiz.parseAnswer(""));
        assertNull(DevOpsQuiz.parseAnswer(null));
        assertEquals(Character.valueOf('C'), DevOpsQuiz.parseAnswer("  c "));

        assertFalse(DevOpsQuiz.isValidCategory("Kubernetes"));
        assertNull(DevOpsQuiz.categoryForSelection("7"));
        assertNull(DevOpsQuiz.categoryForSelection("abc"));
        assertThrows(IllegalArgumentException.class,
                () -> DevOpsQuiz.questionsForCategory("Kubernetes"));
    }

    // Extra: the question bank itself
    @Test
    @DisplayName("Every question has a correct answer between A and D")
    void questionBankIsConsistent() {
        assertEquals(50, DevOpsQuiz.QUESTIONS.size());
        for (DevOpsQuiz.Question question : DevOpsQuiz.QUESTIONS) {
            assertTrue("ABCD".indexOf(question.correctAnswer) >= 0, question.text);
        }
    }
}
