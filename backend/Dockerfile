# Build context: backend/ (not repository root).
FROM maven:3.9.11-eclipse-temurin-21 AS builder
WORKDIR /workspace
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp package -DskipTests

# yt-dlp needs a maintained JS engine for YouTube challenge solving.
FROM node:22-bookworm-slim AS javascript

# YouTube PO token provider (bgutil) in script mode: yt-dlp runs it on demand with node,
# so no extra long-running process is needed. Keep in sync with the pip plugin version below.
FROM node:22-bookworm-slim AS potprovider
ARG BGUTIL_POT_VERSION=2.0.2
RUN apt-get update \
    && apt-get install -y --no-install-recommends git ca-certificates \
    && rm -rf /var/lib/apt/lists/*
RUN git clone --depth 1 --single-branch --branch "${BGUTIL_POT_VERSION}" \
        https://github.com/Brainicism/bgutil-ytdlp-pot-provider.git /src \
    && cd /src/server \
    && npm ci --no-audit --no-fund \
    && npx tsc \
    && npm prune --omit=dev --no-audit --no-fund \
    && mkdir -p /opt/bgutil/server \
    && cp -r build node_modules package.json /opt/bgutil/server/

FROM eclipse-temurin:21-jre-noble AS runtime
WORKDIR /app
ARG YTDLP_VERSION=2026.11.23
ARG BGUTIL_POT_VERSION=2.0.2
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        ffmpeg \
        curl \
        ca-certificates \
        python3 \
        python3-pip \
        python3-venv \
        libstdc++6 \
    && python3 -m venv /opt/extractor \
    && /opt/extractor/bin/pip install --no-cache-dir "yt-dlp[default]==${YTDLP_VERSION}" \
        "bgutil-ytdlp-pot-provider==${BGUTIL_POT_VERSION}" \
    && ln -sf /opt/extractor/bin/yt-dlp /usr/local/bin/yt-dlp \
    && ln -sf /opt/extractor/bin/yt-dlp /usr/bin/yt-dlp \
    && chmod -R a+rx /opt/extractor \
    && chmod a+rx /usr/local/bin/yt-dlp /usr/bin/yt-dlp \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 mediaforge \
    && useradd --uid 10001 --gid 10001 --home-dir /app --no-create-home --shell /usr/sbin/nologin mediaforge \
    && mkdir -p /app/storage /app/tmp /app/tmp/cache \
    && chown -R mediaforge:mediaforge /app/storage /app/tmp /opt/extractor
COPY --from=javascript /usr/local/bin/node /usr/local/bin/node
COPY --from=potprovider /opt/bgutil/server /opt/bgutil/server
RUN chmod a+rx /usr/local/bin/node && chmod -R a+rX /opt/bgutil
COPY --from=builder /workspace/target/mediaforge-backend-1.0.0.jar /app/mediaforge-backend.jar
ENV PATH="/opt/extractor/bin:/usr/local/bin:${PATH}" \
    PORT=8081 \
    SPRING_PROFILES_ACTIVE=prod \
    STORAGE_LOCAL_PATH=/app/storage \
    UPLOAD_TEMP_PATH=/app/tmp \
    TMPDIR=/app/tmp \
    FFMPEG_PATH=/usr/bin/ffmpeg \
    FFPROBE_PATH=/usr/bin/ffprobe \
    YTDLP_PATH=/usr/local/bin/yt-dlp \
    YTDLP_JS_RUNTIMES=node:/usr/local/bin/node \
    YTDLP_POT_PROVIDER_HOME=/opt/bgutil/server \
    XDG_CACHE_HOME=/app/tmp/cache \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:+ExitOnOutOfMemoryError -Djava.io.tmpdir=/app/tmp" \
    OMP_NUM_THREADS=1
USER 10001:10001
RUN ffmpeg -version && ffprobe -version \
    && yt-dlp --version && /usr/local/bin/yt-dlp --version && /opt/extractor/bin/yt-dlp --version \
    && node --version \
    && test -f /opt/bgutil/server/build/generate_once.js \
    && node /opt/bgutil/server/build/generate_once.js --version \
    && node -e "require('/opt/bgutil/server/node_modules/canvas')" \
    && /opt/extractor/bin/python3 -c "import yt_dlp_plugins.extractor.getpot_bgutil_script" \
    && test -w /app/tmp/cache \
    && test -x /usr/local/bin/yt-dlp && test -x /opt/extractor/bin/yt-dlp \
    && test -x /usr/bin/ffmpeg && test -x /usr/bin/ffprobe \
    && test -x /usr/local/bin/node \
    && test -w /app/storage && test -w /app/tmp
EXPOSE 8081
HEALTHCHECK --interval=30s --timeout=12s --start-period=90s --retries=3 \
    CMD curl --fail --silent --max-time 10 "http://127.0.0.1:${PORT:-8081}/actuator/health" >/dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/mediaforge-backend.jar"]
