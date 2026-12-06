# DevOpsQuiz – DevOps pipeline, step by step

PLAN → CODE → BUILD → TEST → RELEASE → DEPLOY → OPERATE → MONITOR

All commands run in a **Linux terminal** (Ubuntu, or Ubuntu on WSL: `wsl -d Ubuntu`).
The repository is https://github.com/MohamadSiyam66/javaqz. 📸 marks the screenshots to take for each deliverable.

Project layout:

```
DevOpsQuiz/
├── src/DevOpsQuiz.java        application
├── test/DevOpsQuizTest.java   JUnit 5 tests
├── lib/                       JUnit console JAR (downloaded, not committed)
├── build/classes              compiled app      (generated)
├── build/test-classes         compiled tests    (generated)
├── Jenkinsfile  Dockerfile  .dockerignore  .gitignore  CHANGELOG.md  README.md
└── docs/PIPELINE-GUIDE.md
```

---

## 0. One-time setup on Linux

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk git curl
java -version && javac -version && git --version
```

Docker: on WSL, start **Docker Desktop** and enable *Settings → Resources → WSL integration → Ubuntu*.
On native Ubuntu: `sudo apt install -y docker.io && sudo usermod -aG docker $USER` (log out and in).
Check with `docker version`.

---

## Step 1 – PLAN

**Objectives.** A console quiz that helps students revise Linux, Git/GitHub, DevOps, Jenkins and
Docker, and that is itself built, tested and delivered by a DevOps pipeline.

**Features.** 5 categories × 10 questions plus a general quiz · 10 random questions per game ·
A/B/C/D answers with explanations · score, percentage and feedback · persistent high scores ·
input validation · logs · health check.

**Board.** GitHub → your profile → *Projects* → *New project* → **Board** template (columns
*Todo / In Progress / Done*). Link it to the repository (*Projects* tab of the repo). Add one item
per task and assign it to a member:

| Task | Owner | Column at the end |
|---|---|---|
| Write quiz objectives and features | Member A | Done |
| Create repo, branches, .gitignore | Member A | Done |
| Feature: question bank & categories | Member B | Done |
| Feature: high scores file | Member C | Done |
| javac build + Jenkins job + trigger | Member B | Done |
| JUnit tests + Jenkins test stage | Member C | Done |
| Release v1.0.0, CHANGELOG | Member A | Done |
| Feature v1.1.0: answer review | Member B | Done |
| Dockerfile, volume, deploy stage | Member C | Done |
| Operate & monitor report | Member A | Done |

📸 The board with the three columns (take one early, when tasks are spread across columns, and one at the end).

---

## Step 2 – CODE (Git & GitHub)

Create an **empty** repository named `DevOpsQuiz` on GitHub (no README, no .gitignore), then:

```bash
cd ~ && cp -r /mnt/c/Users/user/Downloads/DevOpsQuiz/DevOpsQuiz ~/DevOpsQuiz   # WSL: copy into Linux
cd ~/DevOpsQuiz
rm -rf out src/out src/data data                     # old compiled files and local scores

git init -b main
git config user.name  "Your Name"
git config user.email "you@example.com"

# Commit 1 - project skeleton
git add .gitignore README.md
git commit -m "Initialize DevOpsQuiz project with README and Java .gitignore"
git remote add origin https://github.com/MohamadSiyam66/javaqz.git
git push -u origin main

# develop branch
git switch -c develop
git push -u origin develop

# Feature branch
git switch -c feature/quiz-game
git add src/DevOpsQuiz.java
git commit -m "Add console quiz with 5 categories, scoring and high scores"
git add test/DevOpsQuizTest.java
git commit -m "Add JUnit tests for answers, score, categories and invalid input"
git add Jenkinsfile Dockerfile .dockerignore
git commit -m "Add Jenkins pipeline and Dockerfile"
git add CHANGELOG.md docs/
git commit -m "Add changelog and pipeline guide"
git push -u origin feature/quiz-game

# Merge the feature into develop (or open a Pull Request feature/quiz-game -> develop on GitHub)
git switch develop
git merge --no-ff feature/quiz-game -m "Merge feature/quiz-game into develop"
git push

# After Jenkins validates develop (Step 3/4), integrate into main
git switch main
git merge --no-ff develop -m "Release candidate: integrate validated develop into main"
git push
```

Proof for the deliverable:

```bash
git branch -a
git log --oneline --graph --all --decorate
```

📸 GitHub repo page, *Branches* page, `git log --graph` output.

---

## Step 3 – BUILD

### Compile and run by hand

```bash
mkdir -p build/classes
javac --release 17 -d build/classes src/DevOpsQuiz.java
ls build/classes                       # DevOpsQuiz.class, DevOpsQuiz$Question.class, ...
java -cp build/classes DevOpsQuiz      # play
java -cp build/classes DevOpsQuiz --health
```

📸 The javac command, `ls build/classes`, and the game menu.

### Install Jenkins (Ubuntu / WSL with systemd)

```bash
sudo wget -O /usr/share/keyrings/jenkins-keyring.asc https://pkg.jenkins.io/debian-stable/jenkins.io-2023.key
echo "deb [signed-by=/usr/share/keyrings/jenkins-keyring.asc] https://pkg.jenkins.io/debian-stable binary/" \
  | sudo tee /etc/apt/sources.list.d/jenkins.list > /dev/null
sudo apt update && sudo apt install -y jenkins
# Jenkins needs Java 21+; keep Java 17 as the default for the quiz
sudo apt install -y openjdk-21-jdk-headless
sudo mkdir -p /etc/systemd/system/jenkins.service.d
printf '[Service]
Environment="JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64"
' \n  | sudo tee /etc/systemd/system/jenkins.service.d/override.conf
sudo systemctl daemon-reload
sudo usermod -aG docker jenkins          # let Jenkins run docker
sudo systemctl restart jenkins
sudo cat /var/lib/jenkins/secrets/initialAdminPassword
```

Open <http://localhost:8080>, paste the password, *Install suggested plugins*, create the admin user.
Also install the plugins **GitHub**, **JUnit** and **Timestamper** (*Manage Jenkins → Plugins*).

> WSL: if `systemctl` is not available, add `[boot]\nsystemd=true` to `/etc/wsl.conf` and run
> `wsl --shutdown` from Windows. Check docker works for Jenkins: `sudo -u jenkins docker ps`.

### Give Jenkins access to GitHub

1. GitHub → *Settings → Developer settings → Personal access tokens → Fine-grained*: access to
   `DevOpsQuiz`, *Contents: Read*, *Webhooks: Read & write*.
2. Jenkins → *Manage Jenkins → Credentials → (global) → Add*: **Username with password**,
   username = your GitHub user, password = the token, ID `github-devopsquiz`.

### Create the job

*New Item* → `DevOpsQuiz` → **Pipeline** →
*Pipeline script from SCM* · SCM **Git** · URL `https://github.com/MohamadSiyam66/javaqz.git` ·
credentials `github-devopsquiz` · branch `*/main` (create a second job on `*/develop` if you want
develop validated too) · Script path `Jenkinsfile` → *Save* → **Build Now** once (this registers
the triggers).

### Automatic trigger

The Jenkinsfile declares both:

* `githubPush()` – **webhook**. GitHub must reach Jenkins, so expose it:
  `ngrok http 8080`, then GitHub repo → *Settings → Webhooks → Add webhook*:
  payload URL `https://<ngrok-id>.ngrok-free.app/github-webhook/`, content type `application/json`,
  event *Just the push event*. A green tick on *Recent Deliveries* proves it works.
* `pollSCM('H/2 * * * *')` – **documented equivalent** when Jenkins runs on a laptop behind NAT:
  Jenkins checks GitHub every 2 minutes and builds only if there are new commits.

Test it: change a line, `git commit` and `git push`, and watch a build start by itself
(*Started by GitHub push* or *Started by an SCM change*).

📸 The Jenkinsfile, the Stage View with all stages green, and the build cause.

---

## Step 4 – TEST

Download JUnit Platform Console Standalone once (the Jenkinsfile does this automatically):

```bash
mkdir -p lib
curl -fsSL -o lib/junit-platform-console-standalone-1.11.4.jar \
  https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar
```

Compile and run the tests:

```bash
mkdir -p build/test-classes
javac --release 17 -d build/test-classes \
      -cp build/classes:lib/junit-platform-console-standalone-1.11.4.jar \
      test/DevOpsQuizTest.java

java -jar lib/junit-platform-console-standalone-1.11.4.jar execute \
     --class-path build/classes:build/test-classes \
     --scan-class-path --reports-dir build/test-reports --details tree
```

The tests in `test/DevOpsQuizTest.java`:

| Test | Requirement |
|---|---|
| `correctAnswerIsAccepted` | correct answer |
| `incorrectAnswerIsRejected` | incorrect answer |
| `scoreIsCalculated` | score calculation |
| `validCategoryHasQuestions` | valid category |
| `invalidInputIsRejected` | invalid input |
| `questionBankIsConsistent` | extra: every question has an answer A–D |

### Failing pipeline → deployment blocked

On a branch `bugfix/demo-failing-test`, break the percentage in `src/DevOpsQuiz.java`:

```java
static double calculatePercentage(int score) {
    return score * 10.0 / QUESTIONS_PER_GAME;      // BUG: should be 100.0
}
```

Commit, merge to the branch Jenkins builds, push. Result: the **Test** stage is red
(`scoreIsCalculated ... expected: <70.0> but was: <7.0>`), and *Docker image*, *Health check* and
*Deploy* are **skipped**. Nothing was deployed: `docker ps` still shows the previous build number.

📸 Stage View with the red Test stage and grey skipped stages + the *Test Result* page.

Fix it (`100.0`), commit `Fix percentage calculation`, push → all stages green.

📸 The next, successful run.

---

## Step 5 – RELEASE

```bash
# v1.0.0 from the validated main
git switch main && git pull
# set the date of [1.0.0] in CHANGELOG.md, then:
git commit -am "Prepare release v1.0.0"
git tag -a v1.0.0 -m "DevOpsQuiz v1.0.0 - first stable release"
git push origin main --tags
```

On GitHub: *Releases → Draft a new release → tag v1.0.0*, paste the 1.0.0 section of CHANGELOG.

**v1.1.0 – functional improvement: review of incorrect answers.**

```bash
git switch develop && git pull
git switch -c feature/answer-review
```

In `src/DevOpsQuiz.java`:

1. `static final String VERSION = "1.1.0";`
2. In `startQuiz()`, before the loop: `List<Question> missed = new ArrayList<Question>();`
3. In the `else` branch (incorrect answer): `missed.add(question);`
4. After `displayResult(score);` add `displayReview(missed);` and the method:

```java
private static void displayReview(List<Question> missed) {
    if (missed.isEmpty()) {
        return;
    }
    System.out.println("\n--------- REVIEW YOUR MISTAKES ---------");
    for (Question question : missed) {
        System.out.println("- " + question.text);
        System.out.println("  Correct answer: " + question.correctAnswer + ". "
                + question.choices[question.correctAnswer - 'A']);
        System.out.println("  " + question.explanation);
    }
}
```

```bash
git commit -am "Add review of incorrect answers at the end of a game"
git push -u origin feature/answer-review
git switch develop && git merge --no-ff feature/answer-review && git push
# Jenkins green on develop -> integrate into main
git switch main && git merge --no-ff develop
# set the date of [1.1.0] in CHANGELOG.md
git commit -am "Prepare release v1.1.0"
git tag -a v1.1.0 -m "DevOpsQuiz v1.1.0 - review of incorrect answers"
git push origin main --tags
git tag -n                         # proof
```

📸 `git tag -n`, GitHub *Releases/Tags* page, CHANGELOG.md.

---

## Step 6 – DEPLOY (Docker)

```bash
javac --release 17 -d build/classes src/DevOpsQuiz.java   # the image copies build/classes
docker build -t devopsquiz:1.1.0 -t devopsquiz:latest .
docker images devopsquiz

docker volume create devopsquiz-data
docker run --rm -v devopsquiz-data:/app/data devopsquiz:latest --health     # non-interactive
docker run -it --rm -v devopsquiz-data:/app/data devopsquiz:latest          # play a game
```

* **Scores outside the container**: `/app/data/highscores.txt` lives in the named volume
  `devopsquiz-data` (`docker volume inspect devopsquiz-data`).
* **Health check**: `--health` checks the question bank and that the scores folder is writable,
  prints `HEALTHY: ...` and exits 0, or prints `UNHEALTHY: ...` and exits 1. The Dockerfile's
  `HEALTHCHECK` runs it every 30 s, so `docker ps` shows `(healthy)`.
* **Automated in Jenkins**: stages *Docker image → Health check → Deploy* only run after
  *Build* and *Test* succeed. *Deploy* replaces the `devopsquiz` container with
  `docker run -dit` (kept waiting at the menu, attach with `docker attach devopsquiz`,
  leave without stopping it with `Ctrl+P Ctrl+Q`).

📸 `docker build`, `docker images`, the game in a container, the green pipeline.

---

## Step 7 – OPERATE

```bash
docker ps                                   # running containers + (healthy)
docker ps -a                                # all, including stopped
docker inspect --format '{{.State.Status}} {{.State.Health.Status}}' devopsquiz
docker stop devopsquiz && docker ps -a      # Exited
docker start devopsquiz && docker ps        # Up
docker restart devopsquiz

# Recreate the container and prove the scores survived
docker rm -f devopsquiz
docker run -dit --name devopsquiz -v devopsquiz-data:/app/data devopsquiz:latest
docker exec devopsquiz cat /app/data/highscores.txt
docker attach devopsquiz                    # menu option 3 shows the same high scores
```

**Image vs container.** An *image* is a read-only, layered template (here: Java runtime +
compiled classes + start command) built once from the Dockerfile and identified by a tag such as
`devopsquiz:1.1.0`. A *container* is a running (or stopped) instance of an image with its own
writable layer, process, network and name. Many containers can run from one image. Deleting a
container deletes its writable layer – which is why the scores are kept in a **volume**, which
lives independently of any container.

📸 Each command and its output.

---

## Step 8 – MONITOR

The application writes logs to **stderr** (so they reach `docker logs` without cluttering the
game screen):

| Event | Level | Example |
|---|---|---|
| Startup | INFO | `Application started (version 1.0.0, 50 questions, scores file /app/data/highscores.txt)` |
| End of game | INFO | `Game finished: user=viraj, category=Linux, score=5/10` |
| Invalid input | WARN | `Invalid category selection: '9'` |
| Error | ERROR | `Input stream closed - no interactive terminal attached (NoSuchElementException). Run the container with -it.` |
| Error | ERROR | `Could not save the high score to /app/data/highscores.txt: java.nio.file.AccessDeniedException ...` |

```bash
docker logs devopsquiz
docker logs -f --timestamps devopsquiz
docker logs devopsquiz 2>&1 | grep -E "ERROR|WARN"
```

### Trigger an error

```bash
docker run --name quiz-no-tty devopsquiz:latest       # no -it: there is no keyboard input
docker ps -a --filter name=quiz-no-tty                 # Exited (2)
docker logs quiz-no-tty
```

### Incident analysis (template, filled with what this produces)

* **Symptom.** Container `quiz-no-tty` exits immediately with status 2; nobody can play.
* **Evidence.** `docker ps -a` → `Exited (2)`;
  `docker logs` → `[INFO] Application started ...` then
  `[ERROR] Input stream closed - no interactive terminal attached (NoSuchElementException)`.
* **Root cause.** The quiz reads answers from standard input. Started without `-i`/`-t`, stdin is
  empty, so the first read fails.
* **Impact.** Game unavailable for that container; scores unaffected (volume untouched).
* **Fix.** Immediate: start it interactively, `docker run -it ...` or `docker run -dit ...` and
  `docker attach`. Permanent: (1) document `-it` in README and `docker run` examples, (2) keep the
  pipeline's non-interactive `--health` check for automation, (3) improvement for a next version:
  detect `System.console() == null` at startup and print a clear usage message instead of
  showing the menu.

Second error to try – a read-only scores volume:
`docker run -it --rm -v devopsquiz-data:/app/data:ro devopsquiz:latest` → play a game →
`[ERROR] Could not save the high score ... FileSystemException: ... Read-only file system`. Fix: mount the volume
read-write; the `--health` check reports the same problem before any game is played.

📸 `docker logs` excerpts and the analysis.
