# DevOpsQuiz

A Java console quiz on **Linux, Git/GitHub, DevOps, Jenkins and Docker**, delivered through a
complete DevOps pipeline:

**PLAN → CODE → BUILD → TEST → RELEASE → DEPLOY → OPERATE → MONITOR**

| | |
|---|---|
| Language | Java 17 (plain `javac` / `java`, no Maven) |
| Tests | JUnit 5 with JUnit Platform Console Standalone |
| CI/CD | Jenkins (declarative `Jenkinsfile`) |
| Delivery | Docker image + Docker volume for the scores |
| Versions | Git tags `v1.0.0`, `v1.1.0` – see [CHANGELOG.md](CHANGELOG.md) |

---

## Features

- 5 categories (Linux, Git/GitHub, DevOps, Jenkins, Docker) × 10 questions, plus a general quiz
- 10 random questions per game, answers A/B/C/D with an explanation after each answer
- Score out of 10, percentage and feedback
- Persistent high scores (`highscores.txt`, folder set by `QUIZ_DATA_DIR`)
- Input validation for menus, categories, usernames and answers
- Logs for startup, end of game, invalid input and errors (on stderr → `docker logs`)
- `--health`: non-interactive health check for the pipeline and Docker
- `--version`: prints the version

## Project structure

```
DevOpsQuiz/
├── src/DevOpsQuiz.java          application (default package)
├── test/DevOpsQuizTest.java     JUnit 5 tests
├── lib/                         JUnit console JAR (downloaded, git-ignored)
├── build/classes/               compiled application   (generated)
├── build/test-classes/          compiled tests         (generated)
├── build/test-reports/          JUnit XML reports      (generated)
├── Jenkinsfile                  CI/CD pipeline
├── Dockerfile, .dockerignore    container image
├── CHANGELOG.md                 release notes
└── docs/                        pipeline guide, steps PDF, report
```

---

## Prerequisites

| Tool | Version | Check |
|---|---|---|
| Linux | Ubuntu 22.04/24.04, or Ubuntu on WSL 2 | `lsb_release -a` |
| JDK | 17 or later | `java -version`, `javac -version` |
| Git | any recent | `git --version` |
| curl | any | `curl --version` |
| Docker | Engine 24+ or Docker Desktop with WSL integration | `docker version` |
| Jenkins | LTS (runs on Java 21+), with plugins *Git*, *GitHub*, *JUnit*, *Pipeline*, *Timestamper* | `http://localhost:8080` |
| GitHub | account + repository `DevOpsQuiz` | – |

## Installation

### 1. Java, Git and curl

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk git curl
```

### 2. Docker

- **Ubuntu:** `sudo apt install -y docker.io && sudo usermod -aG docker $USER`, then log out and in.
- **WSL:** install Docker Desktop on Windows and enable
  *Settings → Resources → WSL integration → Ubuntu*.

### 3. Jenkins

```bash
sudo wget -O /usr/share/keyrings/jenkins-keyring.asc \
  https://pkg.jenkins.io/debian-stable/jenkins.io-2023.key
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
sudo usermod -aG docker jenkins          # Jenkins runs docker in the pipeline
sudo systemctl restart jenkins
sudo cat /var/lib/jenkins/secrets/initialAdminPassword
```

WSL only: Jenkins needs systemd. Add the following to `/etc/wsl.conf`, then run `wsl --shutdown` in
PowerShell and reopen Ubuntu:

```ini
[boot]
systemd=true
```

### 4. Get the project

```bash
git clone https://github.com/MohamadSiyam66/javaqz.git
cd DevOpsQuiz
```

---

## Linux commands

### Build

```bash
mkdir -p build/classes
javac --release 17 -d build/classes src/DevOpsQuiz.java
ls -l build/classes
```

### Run

```bash
java -cp build/classes DevOpsQuiz              # play (interactive)
java -cp build/classes DevOpsQuiz --health     # non-interactive health check, exit 0 = healthy
java -cp build/classes DevOpsQuiz --version
QUIZ_DATA_DIR=/tmp/quiz java -cp build/classes DevOpsQuiz   # keep scores somewhere else
```

### Test

```bash
JAR=junit-platform-console-standalone-1.11.4.jar
mkdir -p lib build/test-classes
curl -fsSL -o lib/$JAR \
  https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/$JAR
javac --release 17 -d build/test-classes -cp build/classes:lib/$JAR test/DevOpsQuizTest.java
java -jar lib/$JAR execute --class-path build/classes:build/test-classes \
     --scan-class-path --reports-dir build/test-reports --details tree
```

| Test | Checks |
|---|---|
| `correctAnswerIsAccepted` | a correct answer scores, in upper or lower case |
| `incorrectAnswerIsRejected` | a wrong answer does not score |
| `scoreIsCalculated` | score counting and percentage |
| `validCategoryHasQuestions` | every category is valid and has enough questions |
| `invalidInputIsRejected` | bad answers, categories and menu choices are refused |
| `questionBankIsConsistent` | 50 questions, every correct answer is A–D |

### Docker

```bash
docker build -t devopsquiz:latest .                                       # after the javac build
docker volume create devopsquiz-data
docker run --rm -v devopsquiz-data:/app/data devopsquiz:latest --health   # health check
docker run -it --rm -v devopsquiz-data:/app/data devopsquiz:latest        # play
```

### Operate and monitor

```bash
docker ps                                    # running containers and health status
docker ps -a                                 # all containers, including stopped
docker stop devopsquiz                       # stop
docker start devopsquiz                      # start again
docker restart devopsquiz                    # restart
docker attach devopsquiz                     # play in the deployed container (leave: Ctrl+P Ctrl+Q)
docker exec devopsquiz cat /app/data/highscores.txt
docker logs -f --timestamps devopsquiz       # INFO / WARN / ERROR logs
docker logs devopsquiz 2>&1 | grep -E "ERROR|WARN"
```

> The quiz is interactive. Always start it with `-it` (or `-dit` + `docker attach`). Without a
> terminal it logs `[ERROR] Input stream closed - no interactive terminal attached` and exits
> with code 2.

---

## Pipeline execution

The `Jenkinsfile` defines these stages. Each runs only if the previous one succeeded, so a failing
test **blocks** the image build and the deployment.

| Stage | What it does |
|---|---|
| Checkout | clones the commit that triggered the build |
| Build | `javac --release 17 -d build/classes src/DevOpsQuiz.java` |
| Test | downloads the JUnit console JAR if missing, compiles and runs the tests, publishes the XML report |
| Docker image | `docker build -t devopsquiz:<build number> -t devopsquiz:latest .` |
| Health check | `docker run --rm ... --health` (non-interactive) |
| Deploy | replaces the `devopsquiz` container with `docker run -dit ... -v devopsquiz-data:/app/data` |

### Set up the job

1. Jenkins → *Manage Jenkins → Credentials*: add a **Username with password** credential with your
   GitHub user and a personal access token (ID `github-devopsquiz`).
2. *New Item* → `DevOpsQuiz` → **Pipeline** → *Pipeline script from SCM* → Git →
   `https://github.com/MohamadSiyam66/javaqz.git`, credentials `github-devopsquiz`,
   branch `*/develop` (a second job can build `*/main`), script path `Jenkinsfile`.
3. **Build Now** once, so Jenkins registers the triggers.

### Automatic triggering

- **Polling (default):** `pollSCM('H/2 * * * *')` – Jenkins checks GitHub every 2 minutes and
  builds only when there are new commits. Works when Jenkins runs on a laptop.
- **Webhook:** `githubPush()` – expose Jenkins (`ngrok http 8080`) and add the GitHub webhook
  `https://<public-url>/github-webhook/` (content type `application/json`, push events).

### Run it

```bash
git commit -am "Describe the change"
git push                       # Jenkins starts within 2 minutes (or instantly with the webhook)
```

The job builds the `develop` branch. Follow the run in *Stage View* (Pipeline Graph View); test results are under *Test Result*. After a green run:

```bash
docker ps --filter name=devopsquiz
docker attach devopsquiz
```

---

## Branches and releases

| Branch | Purpose |
|---|---|
| `main` | validated releases only, tagged `vX.Y.Z` |
| `develop` | integration branch, built by Jenkins on every push |
| `feature/*` | one branch per feature, merged into `develop` |

```bash
git tag -a v1.0.0 -m "DevOpsQuiz v1.0.0 - first stable release"
git push origin --tags
```

Changes per version: [CHANGELOG.md](CHANGELOG.md). Step-by-step walkthrough of all eight stages:
[docs/PIPELINE-GUIDE.md](docs/PIPELINE-GUIDE.md).
