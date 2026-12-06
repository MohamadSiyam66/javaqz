# DevOpsQuiz runtime image. The classes are compiled by the pipeline (javac -d build/classes)
# before this build, so the image only needs a Java runtime.
#   javac --release 17 -d build/classes src/DevOpsQuiz.java
#   docker build -t devopsquiz:latest .
FROM eclipse-temurin:17-jre

WORKDIR /app

# Run as a normal user; /app/data holds the scores and is mounted as a Docker volume.
RUN useradd --system --uid 1001 quiz \
    && mkdir -p /app/data \
    && chown quiz:quiz /app/data

COPY build/classes/ /app/classes/

ENV QUIZ_DATA_DIR=/app/data
VOLUME ["/app/data"]
USER quiz

# Non-interactive check: question bank loaded and scores folder writable.
HEALTHCHECK --interval=30s --timeout=10s --start-period=5s --retries=3 \
    CMD ["java", "-cp", "/app/classes", "DevOpsQuiz", "--health"]

# Play interactively: docker run -it --rm -v devopsquiz-data:/app/data devopsquiz:latest
ENTRYPOINT ["java", "-cp", "/app/classes", "DevOpsQuiz"]
