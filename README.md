# Professor Flask

<p align="center">
  <img src="assets/characters/professor_flask.png" alt="Professor Flask" height="220">
  &nbsp;&nbsp;
  <img src="assets/characters/lab_assistant.png" alt="Lab assistant" height="220">
</p>

**Professor Flask** is a mobile falling-block puzzle game for Android with two-colored capsules
and planned online 1-vs-1 duels. You play in a laboratory: drop reagent capsules, line up four
cells of the same color, and wipe out the "bugs" (viruses) on the board.

It is also an **experiment**: the game is built by a **team of AI agents** (Claude Code subagents),
each with its own role, module ownership and rules, while a single human acts as product owner
and DevOps. The repository shows what that workflow looks like on a real, non-trivial codebase:
a deterministic game engine shared between an Android client and a Kotlin server.

> Status: **Stage 1 of 5 complete** — the engine and single-player campaign (levels 0–20) work on a
> real phone. Server, duels and online play are scaffolded but not implemented yet.

---

## Table of contents

1. [The game](#the-game)
2. [Technologies](#technologies)
3. [Architecture](#architecture)
4. [The agent team](#the-agent-team)
5. [How the game was built: step by step](#how-the-game-was-built-step-by-step)
6. [Specification (summary)](#specification-summary)
7. [Building and running](#building-and-running)
8. [Repository layout](#repository-layout)
9. [License and legal note](#license-and-legal-note)

---

## The game

### Rules

- The board is **8 × 16** cells, with **3 colors**: red, yellow, blue.
- At the start, viruses sit in the lower part of the board:
  `count = min(4 × (level + 1), 84)`.
- A capsule made of **two halves** falls from the top. You can move it left/right, rotate it,
  soft-drop or hard-drop it. The next capsule is always shown.
- **4 or more** cells of one color in a row (horizontally or vertically) disappear. Unsupported
  capsule halves then fall; a new clear after the fall is a **chain**.
- **Win:** all viruses are destroyed. **Lose:** a new capsule does not fit at the spawn point.
- Falling speed: Low / Med / Hi, and it increases every 10 capsules.

### Modes

| Mode | Goal | Needs server | Stage |
|---|---|---|---|
| Campaign | Clear levels 0–20 | No | 1 ✅ |
| Daily challenge | Same seed for everyone, best time on the leaderboard | Yes (REST) | 2 |
| Duel vs bot | Clear your board before the bot | No | 3 |
| Online 1 vs 1 | Clear your board before your opponent, or outlive them | Yes (WebSocket) | 4 |
| Private room | Duel a friend by code | Yes | 5 |

### Duels and garbage

- A chain of **2+ clears** sends the opponent the same number of garbage halves (max 4).
- Columns and colors of the garbage come from the **shared match RNG**, so both players see
  exactly the same thing.
- A round lasts at most 5 minutes; after 3 minutes both players speed up (sudden death).
  A match is best of 3 rounds.

### Controls

Swipe left/right to move, tap to rotate, swipe down to drop (slow swipe = soft drop, fast flick =
hard drop). Alternatives: on-screen buttons and a gamepad, with DAS/ARR auto-repeat.
An optional color-blind mode adds shapes (circle / triangle / square) to the colors.

---

## Technologies

| Area | Technology |
|---|---|
| Language | Kotlin 2.4 (JVM toolchain 21) |
| Build | One Gradle monorepo, Kotlin DSL, version catalog, convention plugins in `build-logic` |
| Shared engine | Kotlin Multiplatform (JVM + Android), **zero external dependencies** |
| Randomness | Own **SplitMix64** RNG with named streams (`viruses`, `capsules`, `garbage`) and snapshots |
| Android client | Android 8.0+ (minSdk 26), portrait, Jetpack Compose, Material 3, Hilt, Navigation Compose |
| Rendering | Compose Canvas (LibGDX kept as a fallback if FPS benchmarks fail) |
| Local storage | DataStore (progress, settings), Room (planned: replay cache) |
| Network (planned) | Ktor Client / Ktor Server (Netty), WebSocket + REST, kotlinx.serialization JSON |
| Server (planned) | PostgreSQL + Exposed + Flyway, Redis, JWT, Glicko-2 rating, replays in S3/MinIO |
| Testing | kotlin-test, JUnit 5, Kotest assertions, golden replay tests on JVM **and** Android device |
| Quality gates | Kover (coverage ≥ 80% in engine), detekt with custom **determinism** rules, architecture checks |
| Performance | Jetpack Macrobenchmark (`FrameTimingMetric`) on a real phone |
| AI tooling | Claude Code with project-level subagents (`.claude/agents/`) and `CLAUDE.md` rules |

### Determinism — the core technical idea

The same engine code runs on the phone and (later) on the server, and both must reach
**bit-for-bit identical** states. A game is fully described by `seed + list of (tick, input)`:
that list is the replay, a few kilobytes per match.

- Fixed tick: **60 ticks per second**. The engine never reads the system clock.
- **Integers only**: no `Float`/`Double`, no `kotlin.random`, no `Math.random()`, no logic that
  depends on `HashMap` iteration order. A custom detekt rule set fails the build if any appear.
- All randomness comes from `:shared:rng`, seeded by the match.
- A **state hash** (FNV-1a 64 over a hand-written canonical serialization) is taken every 60 ticks.
  Online, it will be used to detect desyncs; in tests, it proves JVM ↔ Android equality.

---

## Architecture

```
            ┌──────────── client (Android) ─────────────┐     ┌──────────── server (Ktor) ────────────┐
            │ :app  :client:ui  :client:render           │     │ :server:gateway  :server:auth          │
            │ :client:input  :client:data  :client:net   │     │ :server:matchmaking  :server:match     │
            │ :client:audio                              │     │ :server:rating  :server:daily          │
            └─────────────────────┬──────────────────────┘     │ :server:storage  :server:admin         │
                                  │                            └───────────────────┬────────────────────┘
                                  ▼                                                ▼
            ┌──────────────────────────────── shared ────────────────────────────────────────────────────┐
            │ :shared:engine  :shared:rng  :shared:replay  :shared:protocol  :shared:bot                  │
            └─────────────────────────────────────────────────────────────────────────────────────────────┘
```

- Dependencies go **only downward**: `client` and `server` depend on `shared`; `shared` knows
  nothing about them.
- Client and server never depend on each other — they talk only through `:shared:protocol`.
- The server will be **authoritative**: clients send inputs only; the server replays them in the
  same `:shared:engine` and decides who cleared what and who receives garbage.
- These rules are enforced by Gradle convention plugins, not just by convention.

---

## The agent team

The project is developed by **one human + six AI agents**. Each agent is a Claude Code subagent
defined in [`.claude/agents/`](.claude/agents) with a role, the modules it may change, its tools,
model and a "definition of done". Shared rules for everyone live in [`CLAUDE.md`](CLAUDE.md).
(The agent prompts and internal docs are in Russian — the working language of the owner.)

| Member | Model | Owns | Responsibilities |
|---|---|---|---|
| **Owner** (human) | — | CI/CD, Docker, deploy, secrets | Product owner and DevOps: sets tasks, answers open questions, makes decisions, accepts PRs, tests on a real device |
| **team-lead** | Opus | — (read-only, no Edit/Write tools) | Splits a stage into small tasks (one agent, one PR each), checks architecture boundaries, reviews branches: APPROVE / REQUEST CHANGES |
| **engine-dev** | Sonnet | `:shared:engine`, `:shared:rng`, `:shared:replay`, `:shared:bot` | Board, capsules, gravity, matching, chains, garbage, tick simulation, deterministic RNG, replays, AI bot |
| **android-dev** | Sonnet | `:app`, `:client:*`, `:benchmark` | Screens, navigation, Compose Canvas rendering, gestures/buttons/gamepad, local storage, network client |
| **backend-dev** | Sonnet | `:server:*` | Ktor server: auth (Google + JWT, guest), daily challenge, storage, matchmaking, match rooms, Glicko-2, anti-cheat |
| **protocol-keeper** | Sonnet | `:shared:protocol` | Every client–server DTO and message; protocol versioning; round-trip serialization tests |
| **qa** | Sonnet | test code in any module | Rule tests, golden replay tests, coverage, branch verification; finds bugs by writing failing tests, never fixes production code |

### Team rules (from `CLAUDE.md`)

- **An agent changes only its own modules.** If it needs a change elsewhere, it describes it in its
  report and the owner of that module does it.
- `.github/`, `docker/`, `deploy/` and secrets belong to the human owner only (also enforced by
  Claude Code permission deny rules).
- One task = one branch `feat/<module>-<short>` (or a separate git worktree) = one small PR.
- Read existing code and tests before changing anything; all new logic comes with tests.
- `./gradlew :<module>:check` must be green before handing work over.
- **Don't invent requirements.** If something is unclear, stop and ask in the report.
- Every task ends with a report: what was done, which files, how to verify, open questions.
- Code, identifiers and commits in English (Conventional Commits); reports and docs in Russian.

---

## How the game was built: step by step

Stage 1 ("engine and single-player game") was built in about two days of calendar time.
The process below is the actual sequence visible in the project's history and in
[`docs/plan/stage-1.md`](docs/plan/stage-1.md), [`docs/decisions/stage-1.md`](docs/decisions/stage-1.md)
and [`docs/reports/stage-1-acceptance.md`](docs/reports/stage-1-acceptance.md).

1. **Specification.** The owner wrote a 12-page spec ([`docs/spec.pdf`](docs/spec.pdf)): concept,
   rules, modes, module map, protocol, server design, non-functional requirements, 5 stages and
   risks (summarized [below](#specification-summary)).
2. **Rules for agents.** The spec was condensed into [`CLAUDE.md`](CLAUDE.md) (stack, inviolable
   architecture and determinism rules, team rules, forbidden things) and six agent definitions in
   [`.claude/agents/`](.claude/agents).
3. **Skeleton (T01).** The owner and team-lead created the Gradle monorepo with **all** modules from
   the spec (future ones as empty shells), convention plugins (`pf.kmp.library`,
   `pf.android.*`, `pf.jvm.library`, `pf.kover`, `pf.detekt.determinism`), architecture checks and
   a `benchmark` build type.
4. **Planning.** `team-lead` broke Stage 1 into tasks **T01–T19**, each with an owner agent,
   allowed files, acceptance criteria and dependencies. Contracts first: the RNG and the public
   engine API, then implementations.
5. **Owner decisions.** The plan surfaced open questions (rotation rules, lock delay, timings,
   virus placement, replay format, gesture thresholds…). The owner answered them in
   `docs/decisions/stage-1.md`; that file is updated after every review wave and overrides the plan.
6. **Wave 1 — contracts (parallel).** `engine-dev`: SplitMix64 RNG with named streams and snapshots;
   public engine API (models, `EngineConfig`, `LevelTable`, replay signature).
   `android-dev`, in parallel: gesture recognizer and a static Compose Canvas board renderer.
   `team-lead` reviewed the engine API before anything was built on it.
7. **Wave 2 — features (parallel, in git worktrees).** Virus placement; canonical state
   serialization + FNV-1a state hash; capsule spawn, 9-pair bag, controls, gravity and lock delay;
   button auto-repeat and gamepad mapping; DataStore progress and settings; clear/fall/flash
   animations; game screen with a fixed-step 60 Hz loop and replay recording.
8. **Wave 3 — game loop.** Clearing, falling, chains, win/lose and the full `step()` loop;
   replay playback; a text replay file format (`PFREPLAY 1`) with checksum; menu, campaign 0–20,
   free play and settings wired to the real engine.
9. **Determinism proof.** Golden replay files (generated by a simple bot) with expected hashes every
   60 ticks, stored as shared test resources and run on **both** JVM and an Android device.
10. **Performance.** A Macrobenchmark plays the level-20 golden replay on a real phone; targets:
    `frameDurationCpuMs` P95 ≤ 16 ms, P99 ≤ 20 ms.
11. **Review and merge.** Every branch went through `team-lead` review (`git diff main...branch`,
    `./gradlew check`, module ownership, dependency direction, no floats or clocks in the engine,
    tests present, no future-stage features) and was merged by the owner.
12. **Acceptance (T19).** `qa` wrote an end-to-end recorded-game test, measured coverage and checked
    the code against every owner decision. Result: no blocking defects.
13. **Device testing by the human.** The app installed and ran on a Samsung Galaxy; the engine's
    golden tests passed on the device with the same hashes as on the JVM. One real-device issue was
    found and fixed: test names with spaces are not allowed in DEX below version 040.

### Results of Stage 1

| Metric | Value |
|---|---|
| Kotlin source files | 95 (≈ 8.6k lines, 44 of them test files) |
| Coverage `:shared:engine` | 99.2% lines, 94.5% branches |
| Coverage `:shared:rng` | 100% lines, 90.9% branches |
| Coverage `:shared:replay` | 100% lines, 93.8% branches |
| JVM ↔ Android determinism | Confirmed on a real device (identical hashes) |
| FPS benchmark | Pending a measurement on the target phone |

### Lessons from the experiment

- **Contracts before code** made parallel work possible: once the engine API was reviewed,
  four agents could work at the same time in separate worktrees with few conflicts.
- **"Don't invent, ask"** plus a decisions file kept the agents from silently guessing game rules;
  the questions they asked were exactly the gaps in the spec.
- **Hard boundaries beat good intentions:** module ownership, a read-only team lead, deny rules for
  CI/deploy, and build-time determinism and architecture checks caught mistakes automatically.
- **A human is still needed** for decisions, for real-device testing, and for things the agents'
  environment cannot reach (devices, signing, deployment).

---

## Specification (summary)

The full spec (in Russian) is [`docs/spec.pdf`](docs/spec.pdf). Its main points:

**Goal.** A mobile falling-capsule puzzle with online 1v1 duels that a single developer can
realistically release on Google Play. The mechanics of the genre are reused; no names, music,
graphics or fonts of existing commercial games. Own setting: a laboratory where the player destroys
"bugs" with reagents. Differentiators: online duels with garbage attacks, a daily challenge with a
shared seed, rating. Monetization (not in MVP): no pay-to-win; cosmetics or a one-time ad-free
purchase.

**Network protocol.** Server-authoritative; WebSocket + JSON with a `v` protocol-version field.
Messages: `Hello`, `QueueJoin`/`QueueLeave`, `MatchFound`, `Ready`, `Start`, `Input` (batches of
tick + `LEFT`/`RIGHT`/`ROT_CW`/`ROT_CCW`/`SOFT`/`HARD`), `OpponentInput`, `Garbage`, `StateHash`,
`Snapshot`, `RoundEnd`/`MatchEnd`, `Ping`/`Pong`, `Error`. The client predicts its own board
locally; on a hash mismatch the server sends a snapshot. On disconnect the match is held for 15 s.
REST: `POST /auth/google`, `GET /me`, `GET /daily`, `POST /daily/replay`,
`GET /leaderboard/{type}`, `GET /matches/{id}/replay`, `POST /rooms`.

**Server.** One Ktor instance + PostgreSQL + Redis in Docker Compose on a VPS to start with.
Guest accounts by device id, Google sign-in → own JWT (access 1 h, refresh 30 days).
Matchmaking on a Redis sorted set (±100 rating window, widening every 10 s, bot offered after 60 s).
Glicko-2 rating starting at 1500, 10 calibration games, 2-month seasons. Anti-cheat: the server
computes results from inputs, validates input rate and tick order, and accepts daily-challenge
records only with a replay it re-simulates. Only the Google `sub` and nickname are stored.

**Non-functional targets** (mid-range phone, Galaxy A15 class): 60 FPS (never below 50), cold
start ≤ 2 s, APK/AAB ≤ 30 MB, playable at RTT ≤ 150 ms (possible up to 300 ms), ≤ 200 KB traffic
per 5-minute match, 1,000 concurrent matches on a 2 vCPU / 4 GB VPS, median matchmaking ≤ 20 s,
99.5% availability. Campaign and bot duel work offline.

**Stages.**

| # | Stage | Done when |
|---|---|---|
| 1 ✅ | Core and single player: engine, RNG, rendering, controls, campaign 0–20 | Level 20 can be finished, 60 FPS, replay reproduces the same result |
| 2 | Daily challenge: auth, daily, storage, leaderboard | Server re-simulates replays and rejects forged results; build in Play internal testing |
| 3 | Bot and duel mechanics: bot, garbage, rounds, sudden death, two-board screen | Medium bot beats a beginner and loses to an experienced player; best-of-3 works offline |
| 4 | Online 1v1: gateway, match, matchmaking, rating, client networking, reconnect | 20 testers play 100+ matches with no desync; load test meets targets |
| 5 | Release: private rooms, seasons, Play Integrity, sound, tutorial, store page | Public release, 99%+ crash-free sessions |

**Main risks.** Too few players online (mitigated by bots, async daily challenge, private rooms);
simulation desync (integer-only logic, state hashes, golden tests in CI); IP claims (own name,
setting, art and music); high ping (local prediction, ping-aware matchmaking); content slowing
development; server costs.

---

## Building and running

Requirements: JDK 21, Android SDK (API 26+). The Gradle wrapper is included.

```bash
# Build and run all checks (tests, detekt determinism rules, coverage, architecture)
./gradlew check

# Install the debug app on a connected phone
./gradlew :app:installDebug

# Engine tests on the JVM
./gradlew :shared:engine:jvmTest

# Same golden replays on a connected Android device (must produce identical hashes)
./gradlew :shared:engine:connectedAndroidDeviceTest

# Coverage reports
./gradlew :shared:engine:koverXmlReport :shared:rng:koverXmlReport :shared:replay:koverXmlReport
```

---

## Repository layout

```
.claude/agents/     AI agent definitions (role, owned modules, rules, definition of done)
CLAUDE.md           Rules shared by all agents
build-logic/        Gradle convention plugins (KMP, Android, Kover, detekt determinism, architecture)
config/detekt/      Determinism rule set for the engine
shared/             engine, rng, replay, protocol, bot — platform-independent Kotlin
client/             Android libraries: ui, render, input, data, net, audio
app/                Android application module
server/             Ktor server modules (scaffolded for stages 2–5)
benchmark/          Macrobenchmark for frame timing
assets/characters/  Mascots: the professor and the lab assistant
docs/               Spec, stage plan, owner decisions, acceptance report (Russian)
```

---

## License and legal note

Code is released under the [MIT License](LICENSE). The license requires keeping the copyright
notice, which includes a link to this repository, in all copies or substantial portions.

**Attribution.** If you use this code, the agent setup or the workflow described here, please
credit the original project:

> Based on [Professor Flask](https://github.com/sikm31/professor-flask) by Yurii Voitovych (sikm31).

Professor Flask is an original project. Its name, characters and art are its own; it is not
affiliated with, endorsed by, or based on the assets of any existing commercial game.
