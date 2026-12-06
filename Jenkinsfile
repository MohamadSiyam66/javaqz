// DevOpsQuiz pipeline: BUILD -> TEST -> RELEASE (image) -> DEPLOY, all without Maven.
// Each stage runs only if the previous one succeeded, so a failing JUnit test blocks the deployment.
pipeline {
    agent any

    environment {
        JUNIT_VERSION = '1.11.4'
        JUNIT_JAR     = "lib/junit-platform-console-standalone-${JUNIT_VERSION}.jar"
        IMAGE         = 'devopsquiz'
        CONTAINER     = 'devopsquiz'
        SCORES_VOLUME = 'devopsquiz-data'
    }

    triggers {
        // GitHub webhook (needs the GitHub plugin and a public Jenkins URL, e.g. through ngrok).
        githubPush()
        // Fallback when GitHub cannot reach Jenkins (Jenkins on a laptop): check Git every 2 minutes.
        pollSCM('H/2 * * * *')
    }

    options {
        timestamps()
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git log -1 --oneline'
            }
        }

        stage('Build') {
            steps {
                sh '''
                    java -version
                    javac -version
                    rm -rf build
                    mkdir -p build/classes
                    javac --release 17 -d build/classes src/DevOpsQuiz.java
                    ls -l build/classes
                '''
            }
        }

        stage('Test') {
            steps {
                sh '''
                    mkdir -p lib build/test-classes build/test-reports
                    if [ ! -f "$JUNIT_JAR" ]; then
                        curl -fsSL -o "$JUNIT_JAR" \
                          "https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/${JUNIT_VERSION}/junit-platform-console-standalone-${JUNIT_VERSION}.jar"
                    fi
                    javac --release 17 -d build/test-classes \
                          -cp "build/classes:$JUNIT_JAR" test/DevOpsQuizTest.java
                    java -jar "$JUNIT_JAR" execute \
                          --class-path "build/classes:build/test-classes" \
                          --scan-class-path \
                          --reports-dir build/test-reports \
                          --details tree
                '''
            }
            post {
                always {
                    junit allowEmptyResults: false, testResults: 'build/test-reports/*.xml'
                }
            }
        }

        stage('Docker image') {
            steps {
                sh '''
                    docker build -t "$IMAGE:$BUILD_NUMBER" -t "$IMAGE:latest" .
                    docker images "$IMAGE"
                '''
            }
        }

        stage('Health check') {
            // Non-interactive: a real game needs a terminal (docker run -it), the health check does not.
            steps {
                sh 'docker run --rm -v "$SCORES_VOLUME:/app/data" "$IMAGE:$BUILD_NUMBER" --health'
            }
        }

        stage('Deploy') {
            steps {
                sh '''
                    docker rm -f "$CONTAINER" 2>/dev/null || true
                    # -dit keeps the game waiting at its menu; play with: docker attach devopsquiz
                    docker run -dit --name "$CONTAINER" --restart unless-stopped \
                        -v "$SCORES_VOLUME:/app/data" "$IMAGE:$BUILD_NUMBER"
                    sleep 3
                    docker ps --filter "name=$CONTAINER"
                    docker logs "$CONTAINER" 2>&1 | grep "Application started"
                '''
            }
        }
    }

    post {
        success { echo "Deployed $IMAGE:$BUILD_NUMBER. Play it with: docker attach $CONTAINER" }
        failure { echo 'Pipeline failed - nothing was deployed. See the failing stage above.' }
    }
}
