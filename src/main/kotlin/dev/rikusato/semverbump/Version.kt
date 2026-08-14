package dev.rikusato.semverbump

/** Which part of the version a bump moves. */
enum class Part {
    MAJOR, MINOR, PATCH, BUILD;

    companion object {
        fun from(s: String): Part =
            entries.firstOrNull { it.name.equals(s, ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    "unknown part '$s' (expected ${entries.joinToString("|") { it.name.lowercase() }})"
                )
    }
}

/**
 * A semantic version, optionally carrying the integer build number that Flutter
 * and the app stores use (`1.4.2+37`).
 *
 * Build metadata is restricted to an integer rather than the full semver
 * alphanumeric grammar, because the whole point of the field here is that store
 * submissions compare it numerically.
 */
data class Version(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
    val build: Int? = null,
) {
    init {
        require(major >= 0 && minor >= 0 && patch >= 0) { "version parts cannot be negative" }
        require(build == null || build >= 0) { "build number cannot be negative" }
    }

    override fun toString(): String = buildString {
        append(major).append('.').append(minor).append('.').append(patch)
        preRelease?.let { append('-').append(it) }
        build?.let { append('+').append(it) }
    }

    /**
     * Return this version with [part] advanced.
     *
     * Two rules that are easy to get wrong:
     *
     * 1. **The build number never resets.** App stores reject a build number
     *    lower than one already uploaded, even under a brand new version name,
     *    so a major bump increments it like every other bump.
     * 2. **A pre-release resolves rather than advances.** `1.4.0-beta.3` with a
     *    patch bump becomes `1.4.0`, not `1.4.1` — the release you were staging
     *    is the one that ships. Use an explicit `--set` if you meant otherwise.
     */
    fun bump(part: Part): Version = when (part) {
        Part.MAJOR -> copy(major = major + 1, minor = 0, patch = 0, preRelease = null, build = nextBuild())
        Part.MINOR -> copy(minor = minor + 1, patch = 0, preRelease = null, build = nextBuild())
        Part.PATCH ->
            if (preRelease != null) copy(preRelease = null, build = nextBuild())
            else copy(patch = patch + 1, build = nextBuild())
        Part.BUILD -> copy(build = (build ?: 0) + 1)
    }

    private fun nextBuild(): Int? = build?.plus(1)

    companion object {
        private val PATTERN =
            Regex("""^(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.\-]+))?(?:\+(\d+))?$""")

        fun parse(text: String): Version {
            val m = PATTERN.matchEntire(text.trim())
                ?: throw IllegalArgumentException("cannot parse version '$text' (expected MAJOR.MINOR.PATCH[-pre][+build])")
            val (major, minor, patch, pre, build) = m.destructured
            return Version(
                major = major.toInt(),
                minor = minor.toInt(),
                patch = patch.toInt(),
                preRelease = pre.ifEmpty { null },
                build = build.ifEmpty { null }?.toInt(),
            )
        }
    }
}
