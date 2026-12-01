package com.professorflask.engine

/**
 * All engine timing constants in one place. Units are ticks (60 per second) unless stated otherwise.
 * Values come from `docs/decisions/stage-1.md`; changing any of them changes the game and
 * requires bumping [ENGINE_VERSION].
 */
public object EngineConfig {
    /** Engine/rules version stored in replays. Bump on any change of observable behaviour. */
    public const val ENGINE_VERSION: Int = 1

    /** Fixed simulation rate. */
    public const val TICKS_PER_SECOND: Int = 60

    /** The state hash is taken every this many ticks. */
    public const val HASH_INTERVAL_TICKS: Int = 60

    /** Row of both spawn cells. */
    public const val SPAWN_ROW: Int = 0

    /** Column of the left spawn cell; the right one is `SPAWN_COL + 1`. */
    public const val SPAWN_COL: Int = 3

    /** Number of ordered colour pairs in one capsule bag (3 x 3). */
    public const val BAG_SIZE: Int = 9

    /** Initial gravity interval (ticks per row) for [Speed.LOW]. */
    public const val LOW_INTERVAL: Int = 40

    /** Initial gravity interval for [Speed.MED]. */
    public const val MED_INTERVAL: Int = 25

    /** Initial gravity interval for [Speed.HI]. */
    public const val HI_INTERVAL: Int = 15

    /** Lowest gravity interval reachable by speed-up for [Speed.LOW]. */
    public const val LOW_MIN_INTERVAL: Int = 6

    /** Lowest gravity interval reachable by speed-up for [Speed.MED]. */
    public const val MED_MIN_INTERVAL: Int = 5

    /** Lowest gravity interval reachable by speed-up for [Speed.HI]. */
    public const val HI_MIN_INTERVAL: Int = 4

    /** The interval shrinks by 1 tick every this many capsules used. */
    public const val CAPSULES_PER_SPEEDUP: Int = 10

    /** Ticks a grounded capsule waits before it locks. */
    public const val LOCK_DELAY: Int = 15

    /** How many times a shift or rotation may restart the lock delay. */
    public const val MAX_LOCK_RESETS: Int = 5

    /** Duration of the clearing phase. */
    public const val CLEAR_TICKS: Int = 20

    /** Ticks a loose half needs to fall one row. */
    public const val FALL_TICKS_PER_ROW: Int = 4

    /** Ticks between the board becoming stable and the next capsule spawning. */
    public const val SPAWN_DELAY: Int = 10

    /** Tick at which sudden death starts (3 minutes). */
    public const val SUDDEN_DEATH_START_TICK: Int = 10_800

    /** At the start of sudden death the gravity interval is divided by this. */
    public const val SUDDEN_DEATH_DIVISOR: Int = 2

    /** Gravity interval floor during sudden death. */
    public const val SUDDEN_DEATH_MIN_INTERVAL: Int = 2

    /** During sudden death the interval shrinks by 1 every this many capsules used. */
    public const val SUDDEN_DEATH_CAPSULES_PER_SPEEDUP: Int = 5

    /** Initial gravity interval (ticks per row) of [speed], before any speed-up. */
    public fun initialInterval(speed: Speed): Int = when (speed) {
        Speed.LOW -> LOW_INTERVAL
        Speed.MED -> MED_INTERVAL
        Speed.HI -> HI_INTERVAL
    }

    /** Lowest gravity interval of [speed] outside sudden death. */
    public fun minInterval(speed: Speed): Int = when (speed) {
        Speed.LOW -> LOW_MIN_INTERVAL
        Speed.MED -> MED_MIN_INTERVAL
        Speed.HI -> HI_MIN_INTERVAL
    }
}
