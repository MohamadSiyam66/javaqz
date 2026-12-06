import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class DevOpsQuiz {
    static final String VERSION = "1.1.0";
    private static final Scanner INPUT = new Scanner(System.in);
    /** Scores folder: QUIZ_DATA_DIR if set (the Docker image sets /app/data), else ./data. */
    private static final Path DATA_DIR = Paths.get(
            System.getenv("QUIZ_DATA_DIR") != null ? System.getenv("QUIZ_DATA_DIR") : "data");
    private static final Path HIGH_SCORE_FILE = DATA_DIR.resolve("highscores.txt");
    static final int QUESTIONS_PER_GAME = 10;

    private static final String[] CATEGORIES = {
        "Linux", "Git/GitHub", "DevOps", "Jenkins", "Docker"
    };

    static final List<Question> QUESTIONS = createQuestions();

    static class Question {
        final String category;
        final String text;
        final String[] choices;
        final char correctAnswer;
        final String explanation;

        Question(String category, String text, String a, String b, String c, String d,
                 char correctAnswer, String explanation) {
            this.category = category;
            this.text = text;
            this.choices = new String[] { a, b, c, d };
            this.correctAnswer = Character.toUpperCase(correctAnswer);
            this.explanation = explanation;
        }
    }

    private static class HighScore {
        final String username;
        final int score;
        final String date;

        HighScore(String username, int score, String date) {
            this.username = username;
            this.score = score;
            this.date = date;
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && "--health".equals(args[0])) {
            System.exit(healthCheck() ? 0 : 1);
        }
        if (args.length > 0 && "--version".equals(args[0])) {
            System.out.println("DevOpsQuiz " + VERSION);
            return;
        }

        log("INFO", "Application started (version " + VERSION + ", "
                + QUESTIONS.size() + " questions, scores file " + HIGH_SCORE_FILE.toAbsolutePath() + ")");
        try {
            runMenu();
            log("INFO", "Application stopped by the user");
        } catch (NoSuchElementException exception) {
            // Happens when there is no keyboard input, e.g. `docker run` without -it.
            log("ERROR", "Input stream closed - no interactive terminal attached ("
                    + exception.getClass().getSimpleName() + "). Run the container with -it.");
            System.exit(2);
        } catch (RuntimeException exception) {
            log("ERROR", "Unexpected error: " + exception);
            System.exit(1);
        }
    }

    private static void runMenu() {
        System.out.println("=================================");
        System.out.println("          DEVOPS QUIZ");
        System.out.println("=================================");

        boolean running = true;
        while (running) {
            printMainMenu();
            String choice = prompt("Your choice: ");

            switch (choice) {
                case "1":
                    startQuiz();
                    break;
                case "2":
                    displayRules();
                    break;
                case "3":
                    displayHighScores();
                    break;
                case "4":
                    running = false;
                    System.out.println("\nThank you for playing DevOpsQuiz. Goodbye!");
                    break;
                default:
                    System.out.println("Invalid choice. Please enter 1, 2, 3, or 4.");
            }
        }
    }

    private static void printMainMenu() {
        System.out.println("\n------------- MENU -------------");
        System.out.println("DEVOPS QUIZ");
        System.out.println("1. Start a quiz");
        System.out.println("2. View the rules");
        System.out.println("3. Display the high scores");
        System.out.println("4. Exit");
    }

    private static void startQuiz() {
        System.out.println("\n--------- QUIZ CATEGORY ---------");
        System.out.println("1. Linux");
        System.out.println("2. Git/GitHub");
        System.out.println("3. DevOps");
        System.out.println("4. Jenkins");
        System.out.println("5. Docker");
        System.out.println("6. General quiz (all categories)");

        List<Question> pool;
        String categoryName;
        while (true) {
            String selection = prompt("Select a category (1-6): ").trim();
            if ("6".equals(selection)) {
                pool = new ArrayList<Question>(QUESTIONS);
                categoryName = "General";
                break;
            }
            String category = categoryForSelection(selection);
            if (category != null) {
                pool = questionsForCategory(category);
                categoryName = category;
                break;
            }
            log("WARN", "Invalid category selection: '" + selection + "'");
            System.out.println("Invalid selection. Please enter a number from 1 to 6.");
        }

        String username;
        do {
            username = prompt("Enter your username: ").trim();
            if (username.isEmpty()) {
                System.out.println("Username cannot be empty.");
            } else if (username.contains("\t") || username.contains("\n")
                    || username.contains("\r")) {
                System.out.println("Please use a username without tabs or line breaks.");
                username = "";
            }
        } while (username.isEmpty());

        Collections.shuffle(pool);
        List<Question> selectedQuestions = pool.subList(0, QUESTIONS_PER_GAME);
        int score = 0;
        List<Question> missed = new ArrayList<Question>();

        System.out.println("\n========== QUIZ STARTED ==========");
        System.out.println("Answer each question by entering A, B, C, or D.");
        System.out.println("----------------------------------");

        for (int i = 0; i < selectedQuestions.size(); i++) {
            Question question = selectedQuestions.get(i);
            System.out.println("\nQuestion " + (i + 1) + " of " + QUESTIONS_PER_GAME
                    + " [" + question.category + "]");
            System.out.println(question.text);
            System.out.println("A. " + question.choices[0]);
            System.out.println("B. " + question.choices[1]);
            System.out.println("C. " + question.choices[2]);
            System.out.println("D. " + question.choices[3]);

            char answer = readAnswer();
            if (isCorrect(question, answer)) {
                score++;
                System.out.println("Correct! " + question.explanation);
            } else {
                missed.add(question);
                System.out.println("Incorrect. Correct answer: "
                        + question.correctAnswer + ". " + question.explanation);
            }
        }

        displayResult(score);
        displayReview(missed);
        saveHighScore(username, score);
        log("INFO", "Game finished: user=" + username + ", category=" + categoryName
                + ", score=" + score + "/" + QUESTIONS_PER_GAME);
    }

    private static char readAnswer() {
        while (true) {
            Character answer = parseAnswer(prompt("Your answer (A/B/C/D): "));
            if (answer != null) {
                return answer;
            }
            System.out.println("Invalid answer. Please enter A, B, C, or D.");
        }
    }

    private static void displayResult(int score) {
        double percentage = calculatePercentage(score);
        System.out.println("\n=========== QUIZ RESULT ===========");
        System.out.println("Score      : " + score + " / " + QUESTIONS_PER_GAME);
        System.out.printf(Locale.ROOT, "Percentage : %.1f%%%n", percentage);

        if (score == 10) {
            System.out.println("Excellent! Perfect score. You are a DevOps champion!");
        } else if (score >= 8) {
            System.out.println("Great work! You have a strong understanding.");
        } else if (score >= 5) {
            System.out.println("Good effort! Keep practising to improve.");
        } else {
            System.out.println("Keep learning! Review the topics and try again.");
        }
        System.out.println("===================================");
    }

    private static void displayReview(List<Question> missed) {
        if (missed.isEmpty()) {
            return;
        }
        System.out.println("\n=========== ANSWER REVIEW ===========");
        System.out.println("Questions answered incorrectly: " + missed.size());
        for (Question question : missed) {
            System.out.println("\n[" + question.category + "] " + question.text);
            System.out.println("Correct answer: " + question.correctAnswer + ". "
                    + question.choices[question.correctAnswer - 'A']);
            System.out.println(question.explanation);
        }
        System.out.println("=====================================");
    }

    private static void displayRules() {
        System.out.println("\n------------ QUIZ RULES ------------");
        System.out.println("1. Select one category or the general quiz.");
        System.out.println("2. Each game contains 10 questions.");
        System.out.println("3. Every question has four choices: A, B, C, and D.");
        System.out.println("4. Only one answer is correct for each question.");
        System.out.println("5. You receive one point for each correct answer.");
        System.out.println("6. Your final score is displayed out of 10.");
        System.out.println("7. Your username, score, and game date are saved.");
        System.out.println("8. Enter A, B, C, or D when answering a question.");
        System.out.println("------------------------------------");
    }

    private static void displayHighScores() {
        List<HighScore> scores = loadHighScores();
        System.out.println("\n------------- HIGH SCORES -------------");
        if (scores.isEmpty()) {
            System.out.println("No scores recorded yet. Play a quiz to get started!");
            return;
        }

        Collections.sort(scores, new Comparator<HighScore>() {
            @Override
            public int compare(HighScore first, HighScore second) {
                return Integer.compare(second.score, first.score);
            }
        });

        System.out.printf("%-5s %-20s %-8s %-20s%n", "Rank", "Username", "Score", "Game date");
        System.out.println("----------------------------------------------------------");
        int limit = Math.min(10, scores.size());
        for (int i = 0; i < limit; i++) {
            HighScore score = scores.get(i);
            System.out.printf("%-5d %-20s %-8s %-20s%n",
                    i + 1, shorten(score.username, 19),
                    score.score + "/10", score.date);
        }
    }

    private static void saveHighScore(String username, int score) {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        try {
            Files.createDirectories(HIGH_SCORE_FILE.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(
                    HIGH_SCORE_FILE, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                writer.write(username + "\t" + score + "\t" + date);
                writer.newLine();
            }
            System.out.println("Your score has been saved.");
        } catch (IOException exception) {
            log("ERROR", "Could not save the high score to " + HIGH_SCORE_FILE.toAbsolutePath()
                    + ": " + exception);
            System.out.println("Warning: Could not save the high score: " + exception.getMessage());
        }
    }

    private static List<HighScore> loadHighScores() {
        List<HighScore> scores = new ArrayList<HighScore>();
        if (!Files.exists(HIGH_SCORE_FILE)) {
            return scores;
        }

        try (BufferedReader reader = Files.newBufferedReader(HIGH_SCORE_FILE, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.split("\t", 3);
                if (fields.length == 3) {
                    try {
                        int score = Integer.parseInt(fields[1]);
                        if (score >= 0 && score <= 10) {
                            scores.add(new HighScore(fields[0], score, fields[2]));
                        }
                    } catch (NumberFormatException ignored) {
                        log("WARN", "Ignoring malformed high score record: " + line);
                    }
                }
            }
        } catch (IOException exception) {
            log("ERROR", "Could not read high scores: " + exception);
            System.out.println("Warning: Could not read high scores: " + exception.getMessage());
        }
        return scores;
    }

    // ---------- Game rules (package-private so the JUnit tests can call them) ----------

    /** True when the answer letter (any case) is the question's correct answer. */
    static boolean isCorrect(Question question, char answer) {
        return Character.toUpperCase(answer) == question.correctAnswer;
    }

    /** Number of correct answers; answers.get(i) is the answer given to questions.get(i). */
    static int calculateScore(List<Question> questions, List<Character> answers) {
        if (questions.size() != answers.size()) {
            throw new IllegalArgumentException("Expected " + questions.size()
                    + " answers but got " + answers.size());
        }
        int score = 0;
        for (int i = 0; i < questions.size(); i++) {
            Character answer = answers.get(i);
            if (answer != null && isCorrect(questions.get(i), answer)) {
                score++;
            }
        }
        return score;
    }

    /** Score out of QUESTIONS_PER_GAME as a percentage. */
    static double calculatePercentage(int score) {
        return score * 100.0 / QUESTIONS_PER_GAME;
    }

    /** A/B/C/D (any case, surrounding spaces allowed), or null for anything else. */
    static Character parseAnswer(String input) {
        if (input == null) {
            return null;
        }
        String answer = input.trim().toUpperCase(Locale.ROOT);
        if (answer.length() == 1 && "ABCD".indexOf(answer.charAt(0)) >= 0) {
            return answer.charAt(0);
        }
        return null;
    }

    static boolean isValidCategory(String category) {
        for (String known : CATEGORIES) {
            if (known.equals(category)) {
                return true;
            }
        }
        return false;
    }

    /** Menu choice "1".."5" to its category name, or null when the choice is not a category. */
    static String categoryForSelection(String selection) {
        try {
            int index = Integer.parseInt(selection.trim()) - 1;
            return index >= 0 && index < CATEGORIES.length ? CATEGORIES[index] : null;
        } catch (NumberFormatException | NullPointerException exception) {
            return null;
        }
    }

    static List<Question> questionsForCategory(String category) {
        if (!isValidCategory(category)) {
            throw new IllegalArgumentException("Unknown category: " + category);
        }
        List<Question> pool = new ArrayList<Question>();
        for (Question question : QUESTIONS) {
            if (question.category.equals(category)) {
                pool.add(question);
            }
        }
        return pool;
    }

    // ---------- Operations ----------

    /**
     * Non-interactive check for the pipeline and Docker HEALTHCHECK: the question bank is complete
     * and the scores folder is writable. Prints one line and returns true when healthy.
     */
    static boolean healthCheck() {
        try {
            for (String category : CATEGORIES) {
                if (questionsForCategory(category).size() < QUESTIONS_PER_GAME) {
                    System.out.println("UNHEALTHY: not enough questions in category " + category);
                    return false;
                }
            }
            Files.createDirectories(DATA_DIR);
            if (!Files.isWritable(DATA_DIR)) {
                System.out.println("UNHEALTHY: scores folder is not writable: " + DATA_DIR.toAbsolutePath());
                return false;
            }
            System.out.println("HEALTHY: DevOpsQuiz " + VERSION + ", " + QUESTIONS.size()
                    + " questions, scores folder " + DATA_DIR.toAbsolutePath());
            return true;
        } catch (IOException | RuntimeException exception) {
            System.out.println("UNHEALTHY: " + exception);
            return false;
        }
    }

    /** Log line on stderr, so it shows in `docker logs` without mixing into the game's stdout. */
    static void log(String level, String message) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        System.err.println(time + " [" + level + "] DevOpsQuiz - " + message);
    }

    private static String shorten(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength - 3) + "...";
    }

    private static String prompt(String message) {
        System.out.print(message);
        return INPUT.nextLine();
    }

    private static List<Question> createQuestions() {
        List<Question> questions = new ArrayList<Question>();

        // Linux (10)
        questions.add(new Question("Linux", "Which command displays the current working directory?", "ls", "pwd", "cd", "mkdir", 'B', "pwd prints the current directory."));
        questions.add(new Question("Linux", "Which command lists files, including hidden files?", "ls -a", "pwd -a", "show -h", "dir -x", 'A', "The -a option includes hidden entries."));
        questions.add(new Question("Linux", "Which command changes file permissions?", "chown", "chmod", "chgrp", "touch", 'B', "chmod changes permission bits."));
        questions.add(new Question("Linux", "Which command searches for text patterns in files?", "grep", "mv", "date", "who", 'A', "grep searches input for matching patterns."));
        questions.add(new Question("Linux", "Which command displays running processes?", "mkdir", "ps", "cp", "clear", 'B', "ps reports process status."));
        questions.add(new Question("Linux", "Which command is commonly used to install packages on Ubuntu?", "apt", "yum", "pacman", "brew", 'A', "APT is Ubuntu's package management tool."));
        questions.add(new Question("Linux", "What does the symbol ~ usually represent in a shell?", "Root directory", "Current process", "User's home directory", "Temporary directory", 'C', "The tilde expands to the current user's home directory."));
        questions.add(new Question("Linux", "Which command displays the contents of a text file?", "cat", "rm", "kill", "chmod", 'A', "cat outputs file contents."));
        questions.add(new Question("Linux", "Which command is used to create a new directory?", "rmdir", "mkdir", "pwd", "find", 'B', "mkdir creates directories."));
        questions.add(new Question("Linux", "What is the purpose of sudo?", "Delete a user", "Run a command with elevated privileges", "Search the web", "Shut down a process only", 'B', "sudo runs a command with another user's privileges, commonly root."));

        // Git/GitHub (10)
        questions.add(new Question("Git/GitHub", "Which command creates a Git repository in the current directory?", "git start", "git create", "git init", "git new", 'C', "git init initializes a repository."));
        questions.add(new Question("Git/GitHub", "Which command stages all changes in the current directory?", "git add .", "git commit .", "git push .", "git save", 'A', "git add . stages changes under the current directory."));
        questions.add(new Question("Git/GitHub", "Which command records staged changes in the local repository?", "git status", "git commit", "git fetch", "git clone", 'B', "git commit creates a commit from staged changes."));
        questions.add(new Question("Git/GitHub", "Which command displays the working tree status?", "git log", "git status", "git branch", "git diff --cached", 'B', "git status summarizes staged and unstaged changes."));
        questions.add(new Question("Git/GitHub", "Which command downloads a remote repository as a local copy?", "git clone", "git merge", "git reset", "git tag", 'A', "git clone creates a local copy of a repository."));
        questions.add(new Question("Git/GitHub", "What does git pull generally do?", "Deletes local commits", "Fetches and integrates remote changes", "Creates a new branch", "Only displays differences", 'B', "git pull fetches and integrates changes from a remote."));
        questions.add(new Question("Git/GitHub", "What is a Git branch mainly used for?", "Compressing files", "Developing independently from other lines of work", "Encrypting commits", "Installing Git", 'B', "Branches support isolated lines of development."));
        questions.add(new Question("Git/GitHub", "What is a pull request on GitHub?", "A request to download Git", "A proposal to review and merge changes", "A Linux permission", "A Docker image", 'B', "Pull requests enable discussion and review before merging."));
        questions.add(new Question("Git/GitHub", "Which command shows the commit history?", "git history", "git commits", "git log", "git status", 'C', "git log displays commit history."));
        questions.add(new Question("Git/GitHub", "What is the purpose of a .gitignore file?", "Store passwords", "List files Git should intentionally ignore", "Rename the repository", "Automatically push commits", 'B', ".gitignore defines intentionally untracked files."));

        // DevOps (10)
        questions.add(new Question("DevOps", "What is the main goal of DevOps?", "Separate development and operations", "Improve collaboration and software delivery", "Avoid testing", "Replace programming languages", 'B', "DevOps promotes collaboration, automation, and reliable delivery."));
        questions.add(new Question("DevOps", "What does CI stand for?", "Continuous Integration", "Central Installation", "Code Inspection", "Container Initialization", 'A', "CI means Continuous Integration."));
        questions.add(new Question("DevOps", "What does CD commonly stand for in CI/CD?", "Code Design", "Continuous Delivery or Continuous Deployment", "Central Database", "Container Download", 'B', "CD refers to Continuous Delivery or Continuous Deployment."));
        questions.add(new Question("DevOps", "Why are automated tests used in a pipeline?", "To increase manual work", "To detect defects early and consistently", "To remove source code", "To replace version control", 'B', "Automated tests provide repeatable feedback on changes."));
        questions.add(new Question("DevOps", "What is Infrastructure as Code (IaC)?", "Managing infrastructure through machine-readable definitions", "Writing code only on paper", "Manually configuring every server", "A type of database", 'A', "IaC manages infrastructure using versioned configuration/code."));
        questions.add(new Question("DevOps", "Which practice helps teams release small changes frequently?", "Big-bang releases only", "Continuous delivery", "Avoiding version control", "Manual copying to production", 'B', "Continuous delivery keeps software in a releasable state."));
        questions.add(new Question("DevOps", "What is monitoring used for after deployment?", "To remove logs", "To observe system health and detect issues", "To write source code", "To create Git branches", 'B', "Monitoring helps detect and diagnose operational problems."));
        questions.add(new Question("DevOps", "What is a rollback?", "Reverting to a previous known-good version", "Deleting the repository", "Increasing memory", "Creating a new user", 'A', "Rollback restores an earlier working release."));
        questions.add(new Question("DevOps", "Which is an example of feedback in a DevOps workflow?", "Build and test results", "A hidden source folder", "A renamed keyboard", "A disconnected monitor", 'A', "Pipeline results provide rapid feedback to developers."));
        questions.add(new Question("DevOps", "Why should deployment processes be repeatable?", "To make outcomes consistent and reduce human error", "To prevent testing", "To avoid documentation", "To make builds random", 'A', "Repeatability improves consistency and reduces deployment risk."));

        // Jenkins (10)
        questions.add(new Question("Jenkins", "What is Jenkins primarily used for?", "Image editing", "Automation of build, test, and delivery tasks", "Database hosting only", "Operating system installation", 'B', "Jenkins automates software development workflows."));
        questions.add(new Question("Jenkins", "What is a Jenkins Pipeline?", "A sequence of automated stages for a workflow", "A network cable", "A Java package manager", "A Docker registry", 'A', "A pipeline defines automated workflow stages."));
        questions.add(new Question("Jenkins", "Which file commonly defines a Jenkins Pipeline in source control?", "Dockerfile", "Jenkinsfile", "pom.xml", "README.exe", 'B', "A Jenkinsfile stores pipeline-as-code configuration."));
        questions.add(new Question("Jenkins", "What is a Jenkins agent?", "A machine or process that runs build tasks", "A Git commit", "A Java keyword", "A Docker volume", 'A', "Agents execute work assigned by the Jenkins controller."));
        questions.add(new Question("Jenkins", "What can trigger a Jenkins job?", "A source-control change", "Only a keyboard shortcut", "Only a system restart", "A text editor theme", 'A', "Jobs can be triggered by webhooks and other configured events."));
        questions.add(new Question("Jenkins", "What is a Jenkins plugin?", "An extension that adds functionality", "A source-code comment", "A Linux user", "A Git branch", 'A', "Plugins extend Jenkins with integrations and features."));
        questions.add(new Question("Jenkins", "What is the purpose of a build stage?", "Compile or package application code", "Delete Git history", "Change the computer hostname", "Create quiz questions", 'A', "Build stages compile or package software."));
        questions.add(new Question("Jenkins", "Where should credentials used by pipelines be stored?", "Directly in public source code", "Jenkins Credentials store", "Inside application log files", "In a public README", 'B', "Jenkins Credentials provides managed secret storage."));
        questions.add(new Question("Jenkins", "What does a post section in a declarative pipeline define?", "Actions to run after pipeline completion or a condition", "Java class imports", "Docker base images", "Git remote URLs only", 'A', "Post conditions handle actions such as notifications or cleanup."));
        questions.add(new Question("Jenkins", "Why publish JUnit test results in Jenkins?", "To view test reports and trends", "To create Linux users", "To build a Docker network", "To edit Java source", 'A', "Jenkins can display test reports and track test results."));

        // Docker (10)
        questions.add(new Question("Docker", "What is Docker primarily used for?", "Creating and running containers", "Editing spreadsheets", "Managing Git commits", "Compiling only Java code", 'A', "Docker packages and runs applications in containers."));
        questions.add(new Question("Docker", "What is a Docker image?", "A running process", "A template used to create containers", "A physical server", "A GitHub issue", 'B', "Containers are created from images."));
        questions.add(new Question("Docker", "What is a Docker container?", "An instance of an image running as an isolated process", "A source-control branch", "A Jenkins plugin", "A Java interface", 'A', "A container is a runnable instance of an image."));
        questions.add(new Question("Docker", "Which file contains instructions for building a Docker image?", "Jenkinsfile", "Dockerfile", ".gitignore", "Makefile only", 'B', "Docker reads build instructions from a Dockerfile."));
        questions.add(new Question("Docker", "Which command builds an image from a Dockerfile in the current directory?", "docker run .", "docker build -t name .", "docker start image", "docker pull .", 'B', "docker build builds an image using the build context."));
        questions.add(new Question("Docker", "Which command lists running containers?", "docker images", "docker ps", "docker build", "docker login", 'B', "docker ps lists running containers by default."));
        questions.add(new Question("Docker", "Which command displays locally stored Docker images?", "docker images", "docker logs", "docker exec", "docker stop", 'A', "docker images lists local images."));
        questions.add(new Question("Docker", "What is a Docker volume commonly used for?", "Persisting data beyond a container's lifecycle", "Compiling Java", "Creating Git commits", "Replacing a Dockerfile", 'A', "Volumes provide persistent data storage for containers."));
        questions.add(new Question("Docker", "What does port mapping such as -p 8080:80 do?", "Maps host port 8080 to container port 80", "Maps two Git branches", "Changes the image name", "Deletes port 80", 'A', "The host port forwards traffic to the container port."));
        questions.add(new Question("Docker", "What is a container registry?", "A place to store and distribute container images", "A Java testing framework", "A Linux shell", "A Git merge strategy", 'A', "Registries store and distribute container images."));

        return questions;
    }
}
