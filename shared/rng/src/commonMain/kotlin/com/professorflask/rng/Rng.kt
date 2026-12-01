package com.professorflask.rng

/**
 * Deterministic integer PRNG based on SplitMix64 (Steele, Lea, Flood 2014).
 *
 * The whole state is a single [Long] ([state]), so a snapshot is trivial to save and restore.
 * Uses only `Long`/`Int` arithmetic with wrapping overflow, so output is bit-identical on JVM and Android.
 * Not thread-safe: each instance must be used from one thread.
 *
 * @param state initial 64-bit state; for a stream derived from a match seed use [MatchRng].
 */
public class Rng(state: Long) {
    /** Current 64-bit state. Pass it to [restore] (via [snapshot]) to continue the exact same sequence. */
    public var state: Long = state
        private set

    /** Returns the next 64 uniformly distributed bits and advances the state. */
    public fun nextLong(): Long {
        state += GAMMA
        return mix(state)
    }

    /**
     * Returns a uniformly distributed value in `0 until bound` without modulo bias (rejection sampling).
     * The number of underlying draws depends only on the state, so it is deterministic.
     *
     * @throws IllegalArgumentException if [bound] is not positive.
     */
    public fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive: $bound" }
        val b = bound.toLong()
        // Draw 31 random bits (0 until 2^31); reject the incomplete tail so every residue is equally likely.
        val limit = SPACE - SPACE % b
        while (true) {
            val r = nextLong() ushr 33
            if (r < limit) return (r % b).toInt()
        }
    }

    /** Fisher-Yates in-place shuffle of [list] driven by this generator (deterministic order of draws). */
    public fun <T> shuffle(list: MutableList<T>) {
        for (i in list.size - 1 downTo 1) {
            val j = nextInt(i + 1)
            val t = list[i]
            list[i] = list[j]
            list[j] = t
        }
    }

    /** Returns an immutable snapshot of this generator's state. */
    public fun snapshot(): RngSnapshot = RngSnapshot(state)

    /** Replaces the state with the one from [snapshot]; the sequence continues exactly as at snapshot time. */
    public fun restore(snapshot: RngSnapshot) {
        state = snapshot.state
    }

    public companion object {
        private const val GAMMA: Long = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
        private const val SPACE: Long = 1L shl 31

        /** SplitMix64 output finalizer (a bijective 64-bit mixing function). */
        internal fun mix(z0: Long): Long {
            var z = z0
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EB
            return z xor (z ushr 31)
        }

        /** Creates a generator from a snapshot. */
        public fun fromSnapshot(snapshot: RngSnapshot): Rng = Rng(snapshot.state)
    }
}

/** Immutable saved state of an [Rng]; suitable for state hashing and engine snapshots. */
public data class RngSnapshot(public val state: Long)

/** Names of the independent random streams of a match. */
public enum class RngStream(internal val salt: Long) {
    /** Virus placement. */
    VIRUSES(0x5649_5255_5300_0001L),

    /** Capsule bag shuffling. */
    CAPSULES(0x4341_5053_554C_0002L),

    /** Garbage columns and colors in duels. */
    GARBAGE(0x4741_5242_4147_0003L),
}

/**
 * Independent named streams derived from one match seed.
 *
 * Each stream has its own state, so drawing from one never affects the others.
 * Stream start states are `mix(mix(seed) xor salt)`, which decorrelates them (plain SplitMix64 streams
 * with nearby seeds would be shifted copies of each other, hence the double mixing).
 */
public class MatchRng private constructor(
    /** Virus placement stream. */
    public val viruses: Rng,
    /** Capsule bag stream. */
    public val capsules: Rng,
    /** Garbage stream. */
    public val garbage: Rng,
) {
    /** Creates the three streams from the match [seed]. */
    public constructor(seed: Long) : this(
        Rng(deriveState(seed, RngStream.VIRUSES)),
        Rng(deriveState(seed, RngStream.CAPSULES)),
        Rng(deriveState(seed, RngStream.GARBAGE)),
    )

    /** Returns the generator for [stream]. */
    public operator fun get(stream: RngStream): Rng = when (stream) {
        RngStream.VIRUSES -> viruses
        RngStream.CAPSULES -> capsules
        RngStream.GARBAGE -> garbage
    }

    /** Snapshot of all three streams. */
    public fun snapshot(): MatchRngSnapshot =
        MatchRngSnapshot(viruses.snapshot(), capsules.snapshot(), garbage.snapshot())

    /** Restores all three streams from [snapshot]. */
    public fun restore(snapshot: MatchRngSnapshot) {
        viruses.restore(snapshot.viruses)
        capsules.restore(snapshot.capsules)
        garbage.restore(snapshot.garbage)
    }

    public companion object {
        /** Creates a [MatchRng] from a snapshot. */
        public fun fromSnapshot(snapshot: MatchRngSnapshot): MatchRng =
            MatchRng(
                Rng.fromSnapshot(snapshot.viruses),
                Rng.fromSnapshot(snapshot.capsules),
                Rng.fromSnapshot(snapshot.garbage),
            )

        private fun deriveState(seed: Long, stream: RngStream): Long =
            Rng.mix(Rng.mix(seed) xor stream.salt)
    }
}

/** Immutable snapshot of all streams of a [MatchRng]. */
public data class MatchRngSnapshot(
    public val viruses: RngSnapshot,
    public val capsules: RngSnapshot,
    public val garbage: RngSnapshot,
)
