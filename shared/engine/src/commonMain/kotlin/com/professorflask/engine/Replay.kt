package com.professorflask.engine

/**
 * A recorded match: everything needed to reproduce it.
 *
 * @property engineVersion must equal [EngineConfig.ENGINE_VERSION] to be replayable.
 * @property inputs sorted by non-decreasing tick; an input with `tick >= endTick` is a validation error.
 * @property endTick the match is played up to this tick, or less if it ends earlier with Won/Lost.
 */
public data class Replay(
    public val engineVersion: Int,
    public val seed: Long,
    public val level: Int,
    public val speed: Speed,
    public val inputs: List<TickInput>,
    public val endTick: Int,
)

/**
 * Result of replaying a [Replay].
 *
 * @property finalState state after the last simulated tick.
 * @property result outcome at the end.
 * @property stats final statistics.
 * @property finalHash state hash after the last simulated tick.
 * @property hashes `hashes[i]` is the state hash when `tick == (i + 1) * EngineConfig.HASH_INTERVAL_TICKS`.
 */
public data class ReplayResult(
    public val finalState: GameView,
    public val result: GameResult,
    public val stats: MatchStats,
    public val finalHash: Long,
    public val hashes: List<Long>,
)

/**
 * Plays [r] from the start and returns the final state, result, stats and periodic hashes.
 *
 * The match is simulated tick by tick up to [Replay.endTick], or fewer ticks if the game ends with Won/Lost.
 * Inputs with `tick == t` are applied in the step that starts at `GameView.tick == t`, in list order.
 * `hashes[i]` is taken when the tick counter reaches `(i + 1) * EngineConfig.HASH_INTERVAL_TICKS`;
 * hashes for ticks never reached are absent.
 *
 * Invalid replays are rejected by throwing [IllegalArgumentException] before any simulation:
 * - [Replay.engineVersion] differs from [EngineConfig.ENGINE_VERSION];
 * - [Replay.endTick] is negative;
 * - an input has a negative tick, a tick `>= endTick`, or a tick lower than the previous input's tick.
 * The level is validated by [Engine.create].
 */
public fun replay(r: Replay): ReplayResult {
    require(r.engineVersion == EngineConfig.ENGINE_VERSION) {
        "Unsupported engine version ${r.engineVersion}, expected ${EngineConfig.ENGINE_VERSION}"
    }
    require(r.endTick >= 0) { "endTick must be >= 0, was ${r.endTick}" }
    var previous = 0
    for ((index, input) in r.inputs.withIndex()) {
        require(input.tick >= 0) { "Input #$index has negative tick ${input.tick}" }
        require(input.tick < r.endTick) { "Input #$index tick ${input.tick} is not before endTick ${r.endTick}" }
        require(input.tick >= previous) { "Input #$index tick ${input.tick} is lower than previous tick $previous" }
        previous = input.tick
    }

    val engine = Engine.create(r.seed, r.level, r.speed)
    val hashes = ArrayList<Long>()
    var cursor = 0
    while (engine.state.tick < r.endTick && engine.result == GameResult.InProgress) {
        val tick = engine.state.tick
        val tickInputs = ArrayList<Action>()
        while (cursor < r.inputs.size && r.inputs[cursor].tick == tick) {
            tickInputs.add(r.inputs[cursor].action)
            cursor++
        }
        engine.step(tickInputs)
        if (engine.state.tick % EngineConfig.HASH_INTERVAL_TICKS == 0) hashes.add(engine.stateHash())
    }
    val state = engine.state
    return ReplayResult(
        finalState = state,
        result = state.result,
        stats = state.stats,
        finalHash = engine.stateHash(),
        hashes = hashes,
    )
}
