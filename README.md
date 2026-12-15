# BMX Build Agent

An AI agent web application that helps riders plan, check, price and visualize a custom BMX build. A rider can describe the bike they want in plain language and the agent plans a complete build by searching the parts catalog, adding parts, checking compatibility and fixing anything that doesn't fit, then explains its choices. Riders can also build manually, compare store prices, optimize for a budget, ask BMX questions and get a riding style recommendation.

EECS3311 Software Design course project, Fall 2026.

- **Stage 1 design report:** [docs/Stage1-Report.md](docs/Stage1-Report.md)
- **Stage 2 implementation report:** [`docs/stage2-report.pdf`](docs/stage2-report.pdf) (also as [Markdown](docs/stage2-report.md))
- **Demo videos:** [GUI walkthrough](https://youtu.be/-6DjryrGpz4) and [CLI walkthrough](https://youtu.be/P5qlGrulmjk) (every feature, timestamps in section 7 of the report), and [one task in the GUI, then with the standalone CLI](https://youtu.be/VYXfDxXvPKg).
- **UML diagrams (UMLet sources and images):** [docs/diagrams/](docs/diagrams/)

## Features

| ID | Feature | AI | GUI | CLI |
|---|---|---|---|---|
| F01 | Rider profile and style recommendation | Hybrid | My Profile | `recommend` |
| F02 | AI build planner | AI agent | AI Planner | `plan` |
| F03 | Parts catalog search and filter | Deterministic | Catalog | `search` |
| F04 | Interactive build configurator | Deterministic | Build | `new`, `use`, `add`, `remove`, `show` |
| F05 | Compatibility checker | Deterministic | Build | `check`, `fits` |
| F06 | Price comparison | Deterministic | Catalog, Build | `prices`, `buildprices` |
| F07 | Budget optimizer | Hybrid | Build | `optimize` |
| F08 | Live 2D build preview | Deterministic | Build | (GUI only) |
| F09 | BMX Q&A assistant | AI agent (retrieval) | Ask | `ask` |
| F10 | Saved builds and side-by-side comparison | Deterministic | My Builds | `builds`, `compare`, `rename`, `copy`, `delete` |
| F11 | Upgrade path advisor | Hybrid | Upgrade | `upgrade` |

## Stack

- **Back end:** Java 21, Spring Boot 4 (REST API, JPA/Hibernate), PostgreSQL
- **AI:** Groq-hosted `openai/gpt-oss-120b` (set with `groq.model`) through a custom tool-calling agent loop. Groq shut down the originally planned `llama-3.3-70b-versatile` in August 2026
- **GUI:** React 18 + Vite, built into the Spring Boot app and served at `http://localhost:8080`
- **CLI:** Spring Boot `CommandLineRunner`, enabled with the `cli` profile
- **Tests:** JUnit 5 and Mockito

## Prerequisites

- **JDK 21 or newer** (the Maven wrapper is included, so Maven itself isn't needed)
- **PostgreSQL** running locally on port 5432
- **A Groq API key** (free at <https://console.groq.com>, under API Keys). Without one the app still runs and the AI features fall back to their non-AI behaviour.
- **Node 18+** only if you want to change the GUI. The built GUI is already committed.

## Setup

1. **Create the database** (in psql, pgAdmin or IntelliJ's Database tool):
   ```sql
   CREATE DATABASE bmx_builder;
   ```

2. **Create your local config.** Copy the example file and fill in your own values:
   ```bash
   cd backend
   cp .env.example .env          # Windows PowerShell: Copy-Item .env.example .env
   ```
   Then edit `backend/.env`:
   ```
   DB_USERNAME=postgres
   DB_PASSWORD=your_local_postgres_password
   GROQ_API_KEY=your_groq_api_key
   ```
   `.env` is gitignored, so real credentials are never committed. Only `.env.example`, which holds placeholders, is in the repository.

Tables are created automatically on first start (`spring.jpa.hibernate.ddl-auto=update`) and the sample parts catalog is loaded by `SampleDataLoader`.

## Running

All commands run from the `backend` folder.

### GUI

```bash
./mvnw spring-boot:run            # Windows: .\mvnw.cmd spring-boot:run
```

Then open **http://localhost:8080**.

### CLI

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=cli
# Windows PowerShell:
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=cli"
```

The CLI starts an interactive prompt (no web server). Type `help` for every command. An example session:

```
bmx> recommend --height 175 --spots street --goals grind ledges and rails
bmx> plan street bike under 2000, no brakes
bmx> show
bmx> check
bmx> ask could I use a spanish bottom bracket with this frame?
bmx> buildprices
bmx> copy
bmx> optimize 1500 --lock FRAME
bmx> optimize 1500 --lock FRAME --apply
bmx> compare 1 2
bmx> upgrade 400 --style STREET
bmx> upgrade 400 --style STREET --apply-stage 1
bmx> upgrade 300 --describe Fit Begin frame, stock complete with plastic pedals
bmx> search odyssey --category FORK --max 200
bmx> prices 4
bmx> quit
```

In IntelliJ you can also make a Maven run configuration with the command `spring-boot:run -Dspring-boot.run.profiles=cli` and the working directory set to `backend`.

### Standalone CLI agent (jar)

The agent can also run directly from a terminal as a single jar, without Maven. Build it once:

```bash
./mvnw package -DskipTests        # Windows: .\mvnw.cmd package -DskipTests
```

This creates `backend/target/bmx-agent.jar`. Run it from the `backend` folder, so it finds your `.env` (database login and Groq key). PostgreSQL must be running, as for the GUI.

```bash
java -jar target/bmx-agent.jar -LLMAPI <your groq key> -input examples/plan-task.txt
```

The agent reads the task in the file, runs it, prints the result and exits.

| Option | What it does |
|---|---|
| `-input <file>` | Task file to run. The agent runs it and exits (exit code 0 if every step worked, 1 if a step failed, 2 if the file can't be read). |
| `-LLMAPI <key>` | Groq API key for this run. Optional: if left out, `GROQ_API_KEY` from `.env` or the environment is used. A key typed on the command line can end up in your shell history, so `.env` is the safer place for it. |
| `-model <id>` | Groq model for this run (default `openai/gpt-oss-120b`). |
| `-mode <mode>` | How to read the task file: `auto` (default), `plan`, `ask` or `commands`. `auto` treats the file as a list of commands if its first line is a CLI command, otherwise as a plain-language build request. |
| `-output <file>` | Also save the agent's output to this file. |
| `-cli` | Start the interactive shell (the same as the Maven CLI above). |
| `-help` | Print the options. |
| (none) | `java -jar target/bmx-agent.jar` with no options starts the web GUI on http://localhost:8080. |

Options work with one or two dashes (`-input` or `--input`), and with a space or `=` before the value.

**Task files.** Lines starting with `#` are comments. Three examples are in [`backend/examples/`](backend/examples/):

- [`plan-task.txt`](backend/examples/plan-task.txt): a plain-language request, so the AI planner (F02) builds a bike
  ```
  Street bike under $1500, no brakes. I'm learning to grind.
  ```
- [`ask-task.txt`](backend/examples/ask-task.txt): a question for the BMX assistant (F09), run with `-mode ask`
- [`commands-task.txt`](backend/examples/commands-task.txt): one CLI command per line, the same commands as the interactive shell, so any feature can be scripted

```bash
java -jar target/bmx-agent.jar -input examples/plan-task.txt
java -jar target/bmx-agent.jar -mode ask -input examples/ask-task.txt
java -jar target/bmx-agent.jar -input examples/commands-task.txt -output result.txt
```

Example output for `plan-task.txt` from a real run (the AI's explanation is cut for length):

```
BMX Build Agent: running task (plan mode)

Task: Street bike under $1500, no brakes. I'm learning to grind.

Planning... (the agent is searching and checking parts)
  > search_catalog {max_price=1500, style=STREET} -> ok
  > add_part_to_build {build_id=16, parts=[{part_id=2, slot=FRAME}, {part_id=20, slot=FORK}, ...]} -> ok
  > add_part_to_build {build_id=16, parts=[{part_id=1, slot=FRAME}]} -> ok

Total price: $1,119.86 CAD
(one line per part on why the agent picked it, then trade-offs)

Build 16: AI build
  FRAME           [1] Cult Hawk                         $449.99 CAD
  FORK            [20] Salt Pro Fork                      $99.99 CAD
  ...
  SEAT            [31] Salt Pivotal Seat                  $24.99 CAD
  Total: $1119.86 CAD, 9910g
  Complete!
  Compatibility: PASS
    PASS     Bottom bracket shell   frame and bottom bracket match (MID)
    PASS     Crank spindle          bottom bracket and cranks match (19mm)
    PASS     Sprocket bore          cranks and sprocket match (19mm)
    PASS     Head tube              frame and fork match (1-1/8)
    PASS     Front axle             fork and front hub match (10mm)
    PASS     Rear axle              frame and rear hub match (14mm)
    PASS     Tire clearance         2.35" tires clear the frame and fork
  (10622 tokens used)
Build 16 is now selected, so you can tweak it with add/remove.
Task finished.
```

On Windows, run `chcp 65001` first so PowerShell shows the AI's punctuation correctly. If `java -jar` says "UnsupportedClassVersionError", your `java` is older than 21; `$env:Path = "$env:JAVA_HOME\bin;$env:Path"` points the terminal at the Java 21 that Maven uses.


### Tests

```bash
./mvnw test                       # Windows: .\mvnw.cmd test
```

The unit tests need no database or API key: repositories are mocked and the LLM is replaced by a scripted fake (`ScriptedLLMClient`). `BackendApplicationTests` starts the full app, so it needs PostgreSQL running. The `eval` package tests cover the KUMA entry point: request routing (`EvalRouterTest`), session state across Inputs (`EvalSessionTest`) and the JSON-line protocol (`EvalMainTest`).

### Changing the GUI

```bash
cd frontend
npm install
npm run dev      # GUI on http://localhost:5173, calls forwarded to the backend on :8080
npm run build    # rebuilds the GUI into backend/src/main/resources/static
```

## Stage 3: KUMA evaluation

The agent has an evaluation mode for the course's KUMA runner:

```bash
java -jar bmx-agent.jar --eval-session
```

It reads one JSON line per Input on stdin (`{"id":"1","input":"...","otlp":{...}}`) and writes one JSON line per reply on stdout (`{"id":"1","output":"...","telemetry_export_ok":false}`) until EOF. All Inputs in one Case share one session: the same conversation and the same "current build". Logs and diagnostics go to stderr.

How it works (`backend/src/main/java/com/salvador/bmxbuilder/eval/`):

- `EvalMain` starts Spring with the `eval` profile (no web server, in-memory H2 instead of Postgres, see `application-eval.properties`) and runs the JSON-line loop. Each Input gets a 95 second budget for Groq calls, because the runner stops waiting after 120 seconds. If the budget runs out, the agent returns its partial result instead of being killed.
- `EvalRouter` sends build requests ("build me a street bike under 2000") to the planner (F02), change requests ("make it cheaper") to `BuildService.reviseBuild` when a build exists, and everything else to the Q&A assistant (F09). It matches whole words only and ignores quoted blocks.
- `EvalSession` keeps the current build, so follow-ups like "is that build compatible?" see the build the planner just made. Replies include the agent's tool-call log.
- `telemetry_export_ok` is always false: `GroqClient` makes its own HTTP calls, so there is no automatic OpenTelemetry capture.

The runner files are in `kuma-eval/` (from the course template, with the Dockerfile changed to Java 21). `kuma-eval/requirement.md` is the agent profile KUMA generates Cases from.

### Build and preflight (Windows PowerShell)

Docker must be running. From the repo root:

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd package -DskipTests
cd ..\kuma-eval
Copy-Item ..\backend\target\bmx-agent.jar my-agent.jar
New-Item -ItemType Directory -Path results -Force | Out-Null
docker build -t java-agent-eval:course .

$groqSecure = Read-Host 'Groq API key' -AsSecureString
$env:GROQ_API_KEY = [System.Net.NetworkCredential]::new('', $groqSecure).Password
$env:PREFLIGHT_INPUTS = '["Build me a street bike under 2000 CAD with no brakes", "Is that build compatible, and what is the most expensive part?", "What is the difference between a freecoaster and a cassette?"]'
docker run --rm -e PREFLIGHT_INPUTS -e GROQ_API_KEY --mount "type=bind,source=$($PWD.Path)/results,target=/results" java-agent-eval:course python preflight.py
```

Expected ending: `Preflight: execution PASS; 3 Inputs in one Java session`. The capture notes about missing model and tool records are expected (no OTel instrumentation).

### Official evaluation (one Case per run)

```powershell
$kumaSecure = Read-Host 'KUMA API key' -AsSecureString
$env:KUMA_API_KEY = [System.Net.NetworkCredential]::new('', $kumaSecure).Password
$env:KUMA_MAX_STEPS = '3'
docker run --rm -e KUMA_API_KEY -e GROQ_API_KEY -e KUMA_MAX_STEPS --mount "type=bind,source=$($PWD.Path)/results,target=/results" java-agent-eval:course
Remove-Item Env:KUMA_API_KEY
```

Each run ends with `Run state: report_ready` and saves `results/run_<id>-case.json` (the generated Case) and `results/run_<id>.json` (the Judge report). Step submissions and evidence are in `results/.kuma/`.

On macOS/Linux, use the Bash forms in the course's READ-ME-FIRST.txt with `-e GROQ_API_KEY` added.

## REST API

| Method | Path | Feature |
|---|---|---|
| GET | `/api/parts?keyword=&category=&minPrice=&maxPrice=&style=` | F03 |
| GET | `/api/parts/{id}`, `/api/parts/{id}/prices?refresh=` | F03, F06 |
| POST / GET | `/api/builds?name=`, `/api/builds` | F04, F10 |
| GET / PATCH / DELETE | `/api/builds/{id}` (`PATCH ?name=` renames) | F04, F10 |
| PUT / DELETE | `/api/builds/{id}/parts/{SLOT}?partId=` | F04 |
| GET | `/api/builds/{id}/compatibility`, `/api/builds/{id}/compatible-parts?slot=` | F05 |
| GET | `/api/builds/{id}/prices` | F06 |
| POST | `/api/builds/{id}/optimize?target=&locked=&style=`, `/api/builds/{id}/apply-swaps?swaps=FORK:20,...` | F07 |
| POST | `/api/builds/{id}/duplicate`; GET `/api/builds/compare?ids=1,2` | F10 |
| POST | `/api/agent/plan?request=&name=` | F02 |
| POST | `/api/agent/ask?question=&conversationId=&buildId=` | F09 |
| POST | `/api/agent/recommend-style?heightCm=&experience=&spots=&goals=&budget=&wantsBrakes=` | F01 |
| POST | `/api/agent/upgrade?buildId=&description=&budget=&style=` | F11 |

Errors come back as JSON, e.g. `{"error": "Build 9 not found"}`, with status 400, 404 or 503.

## How the agent works

`AgentOrchestrator` runs a tool-calling loop. It sends the conversation and the tools allowed for the task to the LLM, runs any tools the model asks for through `ToolRegistry`, feeds the results back, and repeats until the model answers or a step limit is reached. The LLM only decides; every action goes through deterministic code (catalog search, `BikeBuild.setPart`, `CompatibilityChecker`, knowledge retrieval), and finished builds are re-checked without the LLM. `ConversationMemory` keeps recent turns so follow-up questions work. Every AI feature has a non-AI fallback if Groq can't be reached.

Groq's free tier allows about 8,000 tokens a minute. When the agent goes over it, `GroqClient` waits as long as Groq asks and retries, and older tool results are shortened before each call. The planner searches every slot in one call and adds all its parts in one call. On a free key a full AI plan can still take a minute or two.

## Design patterns

| Pattern | Where | Classes |
|---|---|---|
| Composite | Bike made of assemblies and parts; totals by recursion | `BikeComponent`, `Part` (leaf), `Assembly` (composite), `BikeBuild` |
| Observer | Compatibility re-checked whenever a build changes | `BikeBuild` (subject), `BuildChangeListener`, `CompatibilityMonitor` |
| Facade | One entry point for the GUI controllers and the CLI | `BuildService` |
| Adapter | Groq's API adapted to the agent's LLM interface | `LLMClient` (target), `GroqClient` (adapter) |
| Command | Each agent tool is a command the LLM can invoke | `AgentTool`, `ToolRegistry` (invoker), the tools |
| Strategy | Part ranking per riding style, used by the budget optimizer and upgrade advisor | `PartRankingStrategy`, `StreetRankingStrategy` and others, `PartRecommender` |
| Decorator | Caching added around any price source | `PriceSource`, `CachingPriceSource` |

## Sample data

The parts catalog and store prices are **sample data** for demonstration. Brand names are used to make the catalog realistic, but models, prices and specs are illustrative, not real listings. The three stores are labelled "Sample" and their prices are derived from each part's MSRP. A real store API would be one more `PriceSource`.

## Project structure

```
backend/
  src/main/java/com/salvador/bmxbuilder/
    domain/         Part, BikeBuild, Assembly, Money, compatibility rules
    data/           repositories and the sample data loader
    service/        BuildService (facade) and result types
    agent/          orchestrator, memory, prompts, tools, LLM client, knowledge base
    pricing/        price sources, caching decorator, PriceService
    recommend/      ranking strategies, budget optimizer, style recommender, upgrade advisor
    web/            REST controllers and error handling
    cli/            BmxCli
  src/main/resources/static/   built GUI
frontend/           React source for the GUI
docs/               reports and UML diagrams
```
