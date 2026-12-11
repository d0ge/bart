# ── Stage 1: Build fat JAR ──────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-jammy AS builder

WORKDIR /build

# Copy Gradle wrapper and dependency descriptors first (cache layer)
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle/ gradle/
RUN chmod +x gradlew

# Download dependencies (separate layer for better cache reuse)
RUN ./gradlew dependencies --no-daemon -q || true

# Copy source and build
COPY src/ src/
RUN ./gradlew shadowJar --no-daemon -q

# ── Stage 2: Runtime image ──────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-jammy

ARG CLAUDE_CODE_VERSION=latest

# Install: iptables+ipset (firewall), iproute2+dnsutils+jq+aggregate (firewall deps),
#          nodejs+npm (claude CLI), gosu (privilege drop after firewall init)
RUN apt-get update && apt-get install -y --no-install-recommends \
        ca-certificates curl netcat-openbsd \
        iptables ipset iproute2 dnsutils jq aggregate \
        gosu \
    && curl -fsSL https://deb.nodesource.com/setup_22.x | bash - \
    && apt-get install -y --no-install-recommends nodejs \
    && npm install -g @anthropic-ai/claude-code@${CLAUDE_CODE_VERSION} \
    && apt-get clean && rm -rf /var/lib/apt/lists/*

# Low-privilege user: UID 1000, no login shell
RUN groupadd --gid 1000 bart \
 && useradd --uid 1000 --gid bart --no-create-home --shell /usr/sbin/nologin bart \
 && mkdir -p /home/bart/.claude && chown -R bart:bart /home/bart

# Firewall script (runs as root during container init, before privilege drop)
COPY docker/init-firewall.sh /usr/local/bin/init-firewall.sh
RUN chmod +x /usr/local/bin/init-firewall.sh

WORKDIR /app

# Copy JAR from build stage
COPY --from=builder /build/build/libs/bart.jar /app/bart.jar

# Bake .bart/ config and prompts into image
COPY .bart/ /app/.bart/

# Override .mcp.json inside .bart/ with container-specific URL (host.docker.internal)
COPY mcp.json.docker /app/.bart/.mcp.json

# Dedicated data dir for autonomous.db + symlink from CWD
RUN mkdir -p /data && chown bart:bart /data \
 && ln -s /data/autonomous.db /app/autonomous.db

ENV HOME=/home/bart

# Container starts as root to apply firewall, then drops to bart via gosu
ENTRYPOINT ["bash", "-c", "\
  for svc in proxy:1337 turbo-intruder:31337; do \
    name=${svc%%:*}; port=${svc##*:}; \
    echo Checking MCP server $name at host.docker.internal:$port...; \
    timeout 10 bash -c 'until nc -z host.docker.internal $0; do sleep 1; done' $port \
      || { echo ERROR: MCP server $name not reachable at host.docker.internal:$port; exit 1; }; \
    echo MCP server $name reachable.; \
  done && \
  /usr/local/bin/init-firewall.sh && \
  exec gosu bart java -jar /app/bart.jar"]
