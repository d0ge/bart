# BART Burp Suite Extension

This is a research tool that uses an AI agent loop to analyze the Organizer items.
Full details about the research are available at https://portswigger.net/research/pwned-as-intended
This tool should only be run in a sandboxed environment.

This repo contains two things:
1. **Burp Suite extension** — exposes Burp capabilities over MCP (port 1337)
2. **BART docker worker** — autonomous AI security tester that connects to Burp via MCP

---

## Prerequisites

- Java 21+ (for local build)
- Burp Suite Pro
- Turbo Intruder MCP: Extensions → BApp Store → Turbo Intruder → Settings → "Enable unsafe MCP server"
- Docker Desktop
- Anthropic API key (`sk-ant-...`)

---

## Part 1: Build and Install the Burp Extension

### Step 1 — Build the JAR

```bash
./gradlew shadowJar
```

Output: `build/libs/bart.jar`

### Step 2 — Load the extension in Burp Suite

1. Open Burp Suite
2. Go to **Extensions** tab → **Extensions** sub-tab
3. Click **Add**
4. Set **Extension type** to `Java`
5. Click **Select file** and choose `build/libs/bart.jar`
6. Click **Next**

The extension loads successfully when you see no errors in the output tab and two new tabs appear: **Issues** and **MCP/Repeater**.

### Step 3 — Verify the MCP server is running

The extension starts an SSE server on port 1337. Verify:

```bash
curl -N http://127.0.0.1:1337/sse
```

You should see an open SSE stream (no connection refused).

### Step 4 — Add items to Burp Organizer

The BART worker fetches targets from the Burp **Organizer** tab. Add HTTP requests you want tested:

1. Right-click any request in Burp → **Send to Organizer**
2. Or use the Organizer tab directly

---

## Run the BART Docker Worker

### Step 1 — Set your Anthropic API key

```bash
export ANTHROPIC_API_KEY=sk-ant-your-key-here
```

### Step 2 — Build the Docker image

The Gradle build runs inside Docker — no local Java is needed for this step.

```bash
docker compose build
```

This will:
- Compile the Java app inside a Gradle container
- Install Node.js 22 + `claude` CLI
- Configure the egress firewall scripts

First build takes ~5 minutes. Subsequent builds use the layer cache.

### Step 3 — Run the worker

```bash
docker compose up
```

The worker stops automatically when all items are processed.
Debug mode is enabled by default; change it in the `config.json` file.

Request history will appear in the Burp Suite "BART" tab. Issues will be added to the "Issues" Tab.

---
