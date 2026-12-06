"""Builds docs/report/DevOpsQuiz-DevOps-Report.pdf.

Terminal outputs come from docs/report/captures/*.txt. Screenshots come from
docs/report/screenshots/<name>.png: drop your PNG/JPG files there with the names listed in
SCREENSHOTS and run again - missing ones are shown as a labelled placeholder box.

    pip install reportlab
    python docs/report/make_report.py
"""
import os
import textwrap
from datetime import date
from xml.sax.saxutils import escape

from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import mm
from reportlab.platypus import (CondPageBreak, Image, KeepTogether, PageBreak, Paragraph,
                                Preformatted, SimpleDocTemplate, Spacer, Table, TableStyle)

HERE = os.path.dirname(os.path.abspath(__file__))
CAPTURES = os.path.join(HERE, "captures")
SHOTS = os.path.join(HERE, "screenshots")
OUT = os.path.join(HERE, "DevOpsQuiz-DevOps-Report.pdf")

# --- edit these -------------------------------------------------------------------------------
GROUP = "Group members: ____________________________________________"
REPO_URL = "https://github.com/MohamadSiyam66/javaqz"
# ----------------------------------------------------------------------------------------------

BLUE = colors.HexColor("#1F4E79")
LIGHT = colors.HexColor("#F2F5F9")
LINE = colors.HexColor("#C8D3E0")
TERM_BG = colors.HexColor("#1E1E1E")
TERM_FG = colors.HexColor("#E6E6E6")
RED = colors.HexColor("#B3261E")
WIDTH = 170 * mm

ss = getSampleStyleSheet()
st_title = ParagraphStyle("title", parent=ss["Title"], textColor=BLUE, fontSize=24, leading=28)
st_sub = ParagraphStyle("sub", parent=ss["Normal"], alignment=1, fontSize=11, textColor=colors.grey)
st_h1 = ParagraphStyle("h1", parent=ss["Heading1"], textColor=BLUE, fontSize=15, spaceBefore=8,
                       spaceAfter=3)
st_h2 = ParagraphStyle("h2", parent=ss["Heading3"], textColor=BLUE, fontSize=11, spaceBefore=4,
                       spaceAfter=2)
st_body = ParagraphStyle("body", parent=ss["Normal"], fontSize=9.6, leading=13.2, spaceAfter=3)
st_bullet = ParagraphStyle("bullet", parent=st_body, leftIndent=11, bulletIndent=2, spaceAfter=1)
st_cap = ParagraphStyle("cap", parent=st_body, fontSize=8.2, textColor=colors.grey, alignment=1,
                        spaceAfter=6)
st_cell = ParagraphStyle("cell", parent=st_body, fontSize=8.4, leading=10.6, spaceAfter=0)
st_cellb = ParagraphStyle("cellb", parent=st_cell, fontName="Helvetica-Bold",
                          textColor=colors.white)
st_term = ParagraphStyle("term", fontName="Courier", fontSize=7.2, leading=8.9, textColor=TERM_FG)
st_ph = ParagraphStyle("ph", parent=st_body, alignment=1, textColor=colors.HexColor("#7A869A"))

figure_no = [0]


def P(text, style=st_body):
    return Paragraph(text, style)


def bullets(items):
    return [Paragraph(i, st_bullet, bulletText="•") for i in items]


def caption(text):
    figure_no[0] += 1
    return Paragraph("Figure %d - %s" % (figure_no[0], text), st_cap)


def terminal(name, text_caption, first=None, last=None, skip_prefix=None, keep=None):
    path = os.path.join(CAPTURES, name)
    if not os.path.exists(path):
        return placeholder("captures/" + name, "Terminal output not captured yet.")
    lines = open(path, encoding="utf-8").read().rstrip("\n").split("\n")
    if skip_prefix:
        lines = [l for l in lines if not l.startswith(skip_prefix)]
    if keep:
        lines = keep(lines)
    if first and last and len(lines) > first + last:
        lines = lines[:first] + ["..."] + lines[-last:]
    elif first and not last and len(lines) > first:
        lines = lines[:first] + ["..."]
    elif last and not first and len(lines) > last:
        lines = ["..."] + lines[-last:]
    wrapped = []
    for line in lines:
        wrapped += textwrap.wrap(line, 104, subsequent_indent="    ", drop_whitespace=False,
                                 replace_whitespace=False) or [""]
    t = Table([[Preformatted("\n".join(wrapped), st_term)]], colWidths=[WIDTH])
    t.setStyle(TableStyle([("BACKGROUND", (0, 0), (-1, -1), TERM_BG),
                           ("LEFTPADDING", (0, 0), (-1, -1), 7),
                           ("RIGHTPADDING", (0, 0), (-1, -1), 7),
                           ("TOPPADDING", (0, 0), (-1, -1), 5),
                           ("BOTTOMPADDING", (0, 0), (-1, -1), 5)]))
    return KeepTogether([t, Spacer(1, 2), caption(text_caption)])


def screenshot(name, text_caption, max_h=65 * mm):
    for ext in (".png", ".jpg", ".jpeg"):
        path = os.path.join(SHOTS, name + ext)
        if os.path.exists(path):
            img = Image(path)
            ratio = min(WIDTH / img.imageWidth, max_h / img.imageHeight)
            img.drawWidth, img.drawHeight = img.imageWidth * ratio, img.imageHeight * ratio
            frame = Table([[img]], colWidths=[WIDTH])
            frame.setStyle(TableStyle([("BOX", (0, 0), (-1, -1), 0.5, LINE),
                                       ("ALIGN", (0, 0), (-1, -1), "CENTER")]))
            return KeepTogether([frame, Spacer(1, 2), caption(text_caption)])
    return KeepTogether([placeholder("screenshots/%s.png" % name, text_caption),
                         caption(text_caption)])


def placeholder(path, what):
    t = Table([[P("<b>Insert screenshot</b><br/>%s<br/><font size='8'>save it as "
                  "docs/report/%s and run make_report.py again</font>" % (what, path), st_ph)]],
              colWidths=[WIDTH], rowHeights=[30 * mm])
    t.setStyle(TableStyle([("BOX", (0, 0), (-1, -1), 0.8, colors.HexColor("#9AA8BC")),
                           ("BACKGROUND", (0, 0), (-1, -1), colors.HexColor("#FAFBFD")),
                           ("VALIGN", (0, 0), (-1, -1), "MIDDLE")]))
    return t


def table(rows, widths, header=True):
    data = [[Paragraph(str(c), st_cellb if (header and r == 0) else st_cell) for c in row]
            for r, row in enumerate(rows)]
    t = Table(data, colWidths=[w * mm for w in widths], repeatRows=1 if header else 0)
    style = [("GRID", (0, 0), (-1, -1), 0.4, LINE), ("VALIGN", (0, 0), (-1, -1), "TOP"),
             ("LEFTPADDING", (0, 0), (-1, -1), 4), ("RIGHTPADDING", (0, 0), (-1, -1), 4),
             ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, LIGHT])]
    if header:
        style.append(("BACKGROUND", (0, 0), (-1, 0), BLUE))
    t.setStyle(TableStyle(style))
    return [t, Spacer(1, 6)]


def section(title, room=45):
    """Starts a new page when less than `room` mm is left, so a heading never ends a page."""
    return [CondPageBreak(room * mm), P(title, st_h1)]


def game_excerpt(lines):
    """Command, startup log, the result block, the high-score table and the end-of-game logs."""
    out, show = [], False
    for line in lines:
        if line.startswith("$") or "[INFO]" in line:
            out.append(line)
            continue
        if "QUIZ RESULT" in line or "HIGH SCORES" in line:
            if out and out[-1] != "...":
                out.append("...")
            show = True
        if show:
            if line.startswith("------------- MENU") or line == "":
                show = False
                continue
            out.append(line)
    return out


S = []

# ---------------------------------------------------------------- title & overview
S += [Spacer(1, 4), P("DevOpsQuiz", st_title),
      P("Report - setting up a DevOps pipeline for a Java console quiz", st_sub), Spacer(1, 4),
      P(GROUP, st_sub),
      P("Repository: %s &nbsp;&nbsp;|&nbsp;&nbsp; %s"
        % (escape(REPO_URL), date.today().strftime("%d %B %Y")), st_sub), Spacer(1, 10)]

S += [P("Introduction", st_h1),
      P("DevOpsQuiz is a Java console game that asks 10 random multiple-choice questions about "
        "Linux, Git/GitHub, DevOps, Jenkins and Docker, gives an explanation after every answer, "
        "computes a score out of 10 and keeps a high-score table. This report shows how the "
        "application is taken through the eight DevOps stages with Git, GitHub, Jenkins, JUnit and "
        "Docker - without Maven: everything is compiled with <font face='Courier'>javac</font> and "
        "tested with JUnit Platform Console Standalone."),
      P("Environment: Ubuntu (WSL 2), OpenJDK 17, Git, Jenkins LTS, Docker. The terminal outputs "
        "in this report are real outputs; build and tests were run on Ubuntu with Temurin 17, the "
        "Docker commands with Docker Desktop.")]
S += table([["Stage", "Tool / artefact", "Result"],
            ["1 PLAN", "GitHub Projects board", "Objectives, features, tasks assigned"],
            ["2 CODE", "Git, GitHub, branches main / develop / feature/*", "Versioned source, .gitignore"],
            ["3 BUILD", "javac, Jenkinsfile, polling / webhook", "build/classes, automatic builds"],
            ["4 TEST", "JUnit 5 + Console Standalone", "6 tests; a failing test blocks deployment"],
            ["5 RELEASE", "Git tags, CHANGELOG.md", "v1.0.0 and v1.1.0"],
            ["6 DEPLOY", "Dockerfile, Docker volume, Jenkins", "Image, health check, container"],
            ["7 OPERATE", "docker ps / stop / start / rm / run", "Scores survive container recreation"],
            ["8 MONITOR", "Application logs, docker logs", "Errors identified and fixed"]],
           [24, 80, 66])

# ---------------------------------------------------------------- 1 PLAN
S += section("1. PLAN - Planning")
S += [P("<b>Objectives.</b> Help students revise the DevOps tool chain with a short game, and use "
        "the game itself to practise a complete pipeline: every change is versioned, built, "
        "tested and delivered automatically."),
      P("<b>Features.</b> 5 categories x 10 questions and a general quiz; 10 random questions per "
        "game; A/B/C/D answers with explanations; score, percentage and feedback; persistent high "
        "scores; input validation; logs; non-interactive health check.")]
S += table([["Task", "Owner", "Status"],
            ["Objectives and features", "Member A", "Done"],
            ["Repository, branches, .gitignore", "Member A", "Done"],
            ["Question bank and categories", "Member B", "Done"],
            ["High scores file", "Member C", "Done"],
            ["javac build, Jenkins job, trigger", "Member B", "Done"],
            ["JUnit tests and Jenkins test stage", "Member C", "Done"],
            ["Release v1.0.0 and CHANGELOG", "Member A", "Done"],
            ["Feature v1.1.0: review of mistakes", "Member B", "Done"],
            ["Dockerfile, volume, deploy stage", "Member C", "Done"],
            ["Operate and monitor report", "Member A", "Done"]], [100, 40, 30])
S += [screenshot("plan-board", "GitHub Projects board with To Do / In Progress / Done columns")]

# ---------------------------------------------------------------- 2 CODE
S += section("2. CODE - Git and GitHub")
S += [P("The project was initialised on Linux with <font face='Courier'>git init -b main</font> and "
        "pushed to GitHub. Work follows a simple branching model:")]
S += table([["Branch", "Purpose"],
            ["main", "Validated releases only, tagged vX.Y.Z"],
            ["develop", "Integration branch, built and tested by Jenkins on every push"],
            ["feature/quiz-game, feature/answer-review", "One branch per feature, merged into develop with --no-ff"]],
           [60, 110])
S += [P("The <font face='Courier'>.gitignore</font> excludes <font face='Courier'>*.class</font>, "
        "<font face='Courier'>build/</font>, <font face='Courier'>out/</font>, "
        "<font face='Courier'>*.log</font>, <font face='Courier'>logs/</font>, the scores folder "
        "<font face='Courier'>data/</font>, the downloaded JUnit JAR and IDE files.")]
if os.path.exists(os.path.join(CAPTURES, "git-log.txt")):
    S += [terminal("git-log.txt", "Commit history and branches (git log --oneline --graph --all)")]
S += [screenshot("github-branches", "GitHub repository with the main, develop and feature branches")]

# ---------------------------------------------------------------- 3 BUILD
S += section("3. BUILD - Automated compilation")
S += [P("The application is compiled with <font face='Courier'>javac</font> into "
        "<font face='Courier'>build/classes</font> and started with <font face='Courier'>java</font>. "
        "The <font face='Courier'>--health</font> option checks the question bank and the scores "
        "folder without user input, which makes it usable in a pipeline.")]
S += [terminal("build.txt", "Compilation on Ubuntu with javac, compiled classes and health check",
               skip_prefix="$ cat /etc/os-release")]
S += [P("<b>Jenkins.</b> A Pipeline job reads the <font face='Courier'>Jenkinsfile</font> from the "
        "GitHub repository (credentials: GitHub user + personal access token). Its stages are "
        "Checkout, Build, Test, Docker image, Health check and Deploy; each stage runs only if the "
        "previous one succeeded. Build stage:")]
build_stage = """stage('Build') {
    steps {
        sh '''
            rm -rf build
            mkdir -p build/classes
            javac --release 17 -d build/classes src/DevOpsQuiz.java
        '''
    }
}"""
t = Table([[Preformatted(build_stage, st_term)]], colWidths=[WIDTH])
t.setStyle(TableStyle([("BACKGROUND", (0, 0), (-1, -1), TERM_BG),
                       ("LEFTPADDING", (0, 0), (-1, -1), 7), ("TOPPADDING", (0, 0), (-1, -1), 5),
                       ("BOTTOMPADDING", (0, 0), (-1, -1), 5)]))
S += [t, Spacer(1, 5),
      P("<b>Automatic triggering.</b> <font face='Courier'>triggers { githubPush(); "
        "pollSCM('H/2 * * * *') }</font>: a GitHub webhook to "
        "<font face='Courier'>/github-webhook/</font> starts a build immediately when Jenkins is "
        "reachable; otherwise Jenkins polls the repository every 2 minutes and builds only when a "
        "new commit is found."),
      screenshot("jenkins-build-success", "Successful Jenkins run (Stage View) started by a push")]

# ---------------------------------------------------------------- 4 TEST
S += section("4. TEST - Automated testing")
S += [P("Tests are written with JUnit 5, compiled with <font face='Courier'>javac</font> against "
        "the JUnit JAR and run by JUnit Platform Console Standalone in the Test stage, which also "
        "publishes the XML report in Jenkins.")]
S += table([["Test", "Requirement"],
            ["correctAnswerIsAccepted", "Correct answer (upper and lower case)"],
            ["incorrectAnswerIsRejected", "Incorrect answer"],
            ["scoreIsCalculated", "Score calculation and percentage"],
            ["validCategoryHasQuestions", "Valid category with enough questions"],
            ["invalidInputIsRejected", "Invalid answers, categories and menu choices"],
            ["questionBankIsConsistent", "Extra: 50 questions, every answer A-D"]], [70, 100])
S += [P("<b>Blocking a deployment.</b> A bug was introduced on purpose in "
        "<font face='Courier'>calculatePercentage</font> (factor 10 instead of 100). The test "
        "<i>scoreIsCalculated</i> failed, the Test stage turned red and the Docker image, Health "
        "check and Deploy stages were skipped: the faulty version never reached a container."),
      terminal("test-fail.txt", "Deliberate bug: 1 of 6 tests fails (expected 70.0 but was 7.0)"),
      screenshot("jenkins-test-failed", "Failed pipeline: Test stage red, deployment stages skipped",
                 max_h=60 * mm),
      P("After restoring the factor 100 and pushing the fix, the pipeline ran green again."),
      terminal("test-pass.txt", "After the fix: 6 of 6 tests pass"),
      screenshot("jenkins-test-passed", "Successful pipeline after the fix, with the JUnit test report",
                 max_h=60 * mm)]

# ---------------------------------------------------------------- 5 RELEASE
S += section("5. RELEASE - Version management")
S += [P("Versions follow semantic versioning. The first validated version on main was tagged "
        "<b>v1.0.0</b> (<font face='Courier'>git tag -a v1.0.0</font>) and published as a GitHub "
        "release. A functional improvement was then developed on "
        "<font face='Courier'>feature/answer-review</font>: at the end of a game the quiz lists every "
        "question answered incorrectly with the right answer and its explanation. After a green "
        "pipeline on develop it was merged into main and tagged <b>v1.1.0</b>. "
        "<font face='Courier'>CHANGELOG.md</font> documents each version (Added / Changed).")]
if os.path.exists(os.path.join(CAPTURES, "git-tags.txt")):
    S += [terminal("git-tags.txt", "Release tags (git tag -n)")]
S += [screenshot("github-releases", "Tags v1.0.0 and v1.1.0 on GitHub, and CHANGELOG.md",
                 max_h=60 * mm)]

# ---------------------------------------------------------------- 6 DEPLOY
S += section("6. DEPLOY - Deployment with Docker")
S += [P("The Dockerfile starts from <font face='Courier'>eclipse-temurin:17-jre</font>, copies "
        "<font face='Courier'>build/classes</font>, runs as a non-root user and declares "
        "<font face='Courier'>/app/data</font> as a volume for the scores "
        "(<font face='Courier'>QUIZ_DATA_DIR=/app/data</font>). A "
        "<font face='Courier'>HEALTHCHECK</font> runs <font face='Courier'>--health</font> every "
        "30 s. In Jenkins, the Docker image, Health check and Deploy stages run only after Build "
        "and Test succeed; Deploy replaces the container with "
        "<font face='Courier'>docker run -dit ... -v devopsquiz-data:/app/data</font>."),
      P("<b>Why a separate health check?</b> A console game needs an interactive terminal for a "
        "real session, which a pipeline does not have. <font face='Courier'>docker run --rm ... "
        "--health</font> verifies the image non-interactively: exit 0 = healthy, 1 = unhealthy."),
      terminal("deploy.txt", "Image build, volume and non-interactive health check"),
      terminal("game.txt", "A game played in the container; the score is saved in the volume",
               keep=game_excerpt)]

# ---------------------------------------------------------------- 7 OPERATE
S += section("7. OPERATE - Operations", room=110)
S += [terminal("operate.txt", "Status, stop, start, restart, then recreation of the container: "
               "the score is still there"),
      P("<i>Exited (143)</i> after <font face='Courier'>docker stop</font> is expected: 143 = "
        "128 + 15, the JVM ended on the SIGTERM signal sent by Docker."),
      P("<b>Image vs container.</b> A Docker <b>image</b> is a read-only, layered template - here "
        "the Java runtime, the compiled classes and the start command - built once from the "
        "Dockerfile and identified by a tag such as <font face='Courier'>devopsquiz:1.0.0</font>. "
        "A <b>container</b> is a running (or stopped) instance of an image with its own writable "
        "layer, process, name and status. Many containers can be created from one image. "
        "Removing a container deletes its writable layer, which is why the scores are stored in a "
        "<b>volume</b> that exists independently of any container.")]

# ---------------------------------------------------------------- 8 MONITOR
S += section("8. MONITOR - Monitoring")
S += [P("The application writes its logs to stderr, so they appear in "
        "<font face='Courier'>docker logs</font> without mixing into the game screen:")]
S += table([["Level", "Event", "Message"],
            ["INFO", "Startup", "Application started (version, number of questions, scores file)"],
            ["INFO", "End of game", "Game finished: user, category, score"],
            ["WARN", "Invalid input", "Invalid category selection / malformed high score record"],
            ["ERROR", "Errors", "No interactive terminal; scores file cannot be read or written"]],
           [18, 30, 122])
S += [terminal("monitor.txt", "Logs of the running container, then two triggered errors",
               first=3, last=9)]
S += [CondPageBreak(40 * mm), P("Incident analysis", st_h2),
      P("<i>Symptom:</i> a container started with <font face='Courier'>docker run --name "
        "quiz-demo-no-tty devopsquiz-demo:latest</font> stops one second after start; nobody can "
        "play. <i>Evidence:</i> <font face='Courier'>docker ps -a</font> shows <i>Exited (2)</i>; "
        "<font face='Courier'>docker logs</font> shows the INFO startup line followed by "
        "<font face='Courier'>[ERROR] Input stream closed - no interactive terminal attached "
        "(NoSuchElementException)</font>. <i>Root cause:</i> the quiz reads answers from standard "
        "input; without <font face='Courier'>-i/-t</font> there is none and the first read fails. "
        "<i>Impact:</i> game unavailable in that container; scores unaffected (volume untouched)."),
      P("<i>Fix:</i> start the game with <font face='Courier'>docker run -it</font> (or "
        "<font face='Courier'>-dit</font> and <font face='Courier'>docker attach</font>), as the "
        "Jenkins Deploy stage and the README do; keep the non-interactive "
        "<font face='Courier'>--health</font> check for automation. Possible improvement: detect "
        "a missing console at startup and print a usage message instead of the menu. The second "
        "error - <font face='Courier'>UNHEALTHY: scores folder is not writable</font> with a "
        "read-only volume (<font face='Courier'>:ro</font>) - is fixed by mounting the volume "
        "read-write; the health check reports it before any score is lost.")]

# ---------------------------------------------------------------- conclusion
S += section("Conclusion")
S += [P("Every change to DevOpsQuiz now goes through the same automated path: it is versioned on "
        "a branch, compiled with javac, tested with JUnit, packaged as a Docker image, verified by "
        "a non-interactive health check and deployed with its scores kept in a volume. The "
        "deliberate failing test showed that the pipeline stops a faulty version before "
        "deployment, and the logs made runtime errors quick to diagnose. Next steps: "
        "build pull requests automatically, push the image to a registry, and detect a missing "
        "terminal at startup.")]


def footer(canvas, doc):
    canvas.saveState()
    canvas.setStrokeColor(LINE)
    canvas.line(20 * mm, 14 * mm, 190 * mm, 14 * mm)
    canvas.setFont("Helvetica", 8)
    canvas.setFillColor(colors.grey)
    canvas.drawString(20 * mm, 10 * mm, "DevOpsQuiz - DevOps pipeline report")
    canvas.drawRightString(190 * mm, 10 * mm, "Page %d" % doc.page)
    canvas.restoreState()


doc = SimpleDocTemplate(OUT, pagesize=A4, leftMargin=20 * mm, rightMargin=20 * mm,
                        topMargin=16 * mm, bottomMargin=20 * mm,
                        title="DevOpsQuiz - DevOps pipeline report", author="DevOpsQuiz group")
doc.build(S, onFirstPage=footer, onLaterPages=footer)
print("written", OUT)
