package com.professorflask.engine

import com.professorflask.rng.MatchRng

/**
 * The full single-player engine: capsule control ([CapsuleLogic]) plus the clear/fall/chain cycle.
 *
 * Phase flow: CONTROL -> (lock) -> settle. Settle looks at the board in this order:
 * 1. unsupported halves exist -> FALLING (first row step [EngineConfig.FALL_TICKS_PER_ROW] ticks later);
 * 2. lines of 4+ exist -> CLEARING for [EngineConfig.CLEAR_TICKS] ticks, chain + 1;
 * 3. otherwise SPAWN_DELAY for [EngineConfig.SPAWN_DELAY] ticks, then the next capsule.
 * When CLEARING ends the cells are removed, orphaned links are broken, no viruses left means Won,
 * otherwise settle runs again. Stats follow events: `virusesCleared` and `maxChain` are updated when the
 * Cleared event is emitted; Won is decided when the cells are actually removed.
 */
internal class EngineImpl private constructor(private var s: EngineState, private val speed: Speed) : Engine {
    private var view: GameView = s.toView()

    override val state: GameView get() = view

    override val result: GameResult get() = s.result

    override fun stateHash(): Long = StateCodec.hash(s)

    override fun step(inputs: List<Action>): List<GameEvent> {
        if (s.phase == Phase.ENDED) return emptyList()
        val events = ArrayList<GameEvent>()
        val cur = s.copy(tick = s.tick + 1, stats = s.stats.copy(ticks = s.stats.ticks + 1))
        s = when (cur.phase) {
            Phase.CONTROL -> {
                val out = CapsuleLogic.control(cur, inputs)
                events.addAll(out.events)
                if (out.events.contains(GameEvent.CapsuleLocked)) settle(out.state, events) else out.state
            }
            Phase.CLEARING -> stepClearing(cur, events)
            Phase.FALLING -> stepFalling(cur, events)
            Phase.SPAWN_DELAY -> stepSpawnDelay(cur, events)
            Phase.ENDED -> cur
        }
        view = s.toView()
        return events
    }

    private fun stepClearing(st: EngineState, events: MutableList<GameEvent>): EngineState {
        val left = st.phaseTimer - 1
        if (left > 0) return st.copy(phaseTimer = left)
        val board = BoardRules.breakOrphanLinks(BoardRules.remove(st.board, st.clearing))
        val removed = st.copy(board = board, clearing = emptyList(), phaseTimer = 0)
        if (board.virusCount() == 0) {
            events.add(GameEvent.Won)
            return removed.copy(phase = Phase.ENDED, result = GameResult.Won)
        }
        return settle(removed, events)
    }

    private fun stepFalling(st: EngineState, events: MutableList<GameEvent>): EngineState {
        if (st.phaseTimer > 0) return st.copy(phaseTimer = st.phaseTimer - 1)
        val board = BoardRules.fallOneRow(st.board)
        if (BoardRules.hasUnsupported(board)) {
            return st.copy(board = board, phaseTimer = EngineConfig.FALL_TICKS_PER_ROW - 1)
        }
        return settle(st.copy(board = board), events)
    }

    private fun stepSpawnDelay(st: EngineState, events: MutableList<GameEvent>): EngineState {
        val left = st.phaseTimer - 1
        if (left > 0) return st.copy(phaseTimer = left)
        val out = CapsuleLogic.spawn(st, speed)
        events.addAll(out.events)
        return out.state
    }

    /** Decides what happens next on a board that just changed; see the class comment. */
    private fun settle(st: EngineState, events: MutableList<GameEvent>): EngineState {
        if (BoardRules.hasUnsupported(st.board)) {
            return st.copy(
                capsule = null,
                phase = Phase.FALLING,
                phaseTimer = EngineConfig.FALL_TICKS_PER_ROW - 1,
            )
        }
        val lines = BoardRules.findLines(st.board)
        if (lines.isNotEmpty()) {
            val chain = st.chain + 1
            val viruses = lines.count { st.board[it] is Cell.Virus }
            events.add(GameEvent.Cleared(chain = chain, cells = lines, viruses = viruses))
            return st.copy(
                capsule = null,
                phase = Phase.CLEARING,
                phaseTimer = EngineConfig.CLEAR_TICKS,
                chain = chain,
                clearing = lines,
                stats = st.stats.copy(
                    virusesCleared = st.stats.virusesCleared + viruses,
                    maxChain = maxOf(st.stats.maxChain, chain),
                ),
            )
        }
        return st.copy(
            capsule = null,
            phase = Phase.SPAWN_DELAY,
            phaseTimer = EngineConfig.SPAWN_DELAY,
            chain = 0,
        )
    }

    companion object {
        /** See [Engine.create]. */
        fun create(seed: Long, level: Int, speed: Speed): Engine {
            val rng = MatchRng(seed)
            val board = placeViruses(rng.viruses, level)
            return EngineImpl(CapsuleLogic.initial(board, rng, speed).state, speed)
        }

        /** Test hook: an engine starting from a prepared [state]. */
        fun fromState(state: EngineState, speed: Speed): EngineImpl = EngineImpl(state, speed)
    }
}
