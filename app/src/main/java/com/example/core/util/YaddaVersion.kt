package com.example.core.util

/**
 * Strict YADDA versioning scheme:
 * - Format: v.MAJOR.MINOR.PATCH (initial: v.1.0.0)
 * - PATCH: 0..12
 * - MINOR: 0..3
 * - At MINOR == 3 and PATCH == 12, MAJOR increments and MINOR/PATCH reset to 0 (e.g. v.1.3.12 -> v.2.0.0).
 */
object YaddaVersion {
    const val MAX_MINOR = 3
    const val MAX_PATCH = 12
    const val INITIAL_TAG = "v.1.0.0"

    private val STRICT_REGEX = Regex("""^v\.(\d+)\.(\d+)\.(\d+)(?:\+(\d+))?$""")

    data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int
    ) : Comparable<SemVer> {
        init {
            require(major >= 1) { "MAJOR must be >= 1, got $major" }
            require(minor in 0..MAX_MINOR) { "MINOR must be in 0..$MAX_MINOR, got $minor" }
            require(patch in 0..MAX_PATCH) { "PATCH must be in 0..$MAX_PATCH, got $patch" }
        }

        override fun compareTo(other: SemVer): Int =
            compareValuesBy(this, other, SemVer::major, SemVer::minor, SemVer::patch)

        fun format(): String = "v.$major.$minor.$patch"

        fun toVersionCode(): Int = (major - 1) * 52 + minor * 13 + patch + 1
    }

    fun parseStrict(raw: String): SemVer? {
        val match = STRICT_REGEX.matchEntire(raw.trim()) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues[3].toIntOrNull() ?: return null
        if (major < 1 || minor !in 0..MAX_MINOR || patch !in 0..MAX_PATCH) return null
        return SemVer(major, minor, patch)
    }

    fun parseCodeSuffix(raw: String): Int? {
        val match = STRICT_REGEX.matchEntire(raw.trim()) ?: return null
        return match.groupValues[4].takeIf { it.isNotEmpty() }?.toIntOrNull()
    }

    fun nextVersion(current: SemVer): SemVer {
        return when {
            current.patch < MAX_PATCH -> SemVer(current.major, current.minor, current.patch + 1)
            current.minor < MAX_MINOR -> SemVer(current.major, current.minor + 1, 0)
            else -> SemVer(current.major + 1, 0, 0)
        }
    }

    fun nextTag(currentTag: String): String {
        val parsed = parseStrict(currentTag)
            ?: throw IllegalArgumentException("Invalid YADDA version format: '$currentTag' (expected v.MAJOR.MINOR.PATCH)")
        return nextVersion(parsed).format()
    }

    fun nextReleaseVersion(existingTags: Iterable<String>): SemVer {
        val parsedExisting = existingTags.mapNotNull { parseStrict(it) }.toSet()
        val highest = parsedExisting.maxOrNull() ?: return SemVer(1, 0, 0)
        var candidate = nextVersion(highest)
        while (candidate in parsedExisting) {
            candidate = nextVersion(candidate)
        }
        return candidate
    }

    fun isNewer(
        remoteVersionName: String,
        localVersionName: String,
        remoteVersionCode: Int = 0,
        localVersionCode: Int = 0
    ): Boolean {
        if (remoteVersionCode > 0 && localVersionCode > 0) {
            if (remoteVersionCode > localVersionCode) return true
            if (remoteVersionCode < localVersionCode) return false
        }
        val remoteSemVer = parseStrict(remoteVersionName)
        val localSemVer = parseStrict(localVersionName)
        if (remoteSemVer != null && localSemVer != null) {
            return remoteSemVer > localSemVer
        }
        val remoteNums = Regex("""\d+""").findAll(remoteVersionName).mapNotNull { it.value.toIntOrNull() }.toList()
        val localNums = Regex("""\d+""").findAll(localVersionName).mapNotNull { it.value.toIntOrNull() }.toList()
        val maxLen = maxOf(remoteNums.size, localNums.size)
        for (i in 0 until maxLen) {
            val r = remoteNums.getOrElse(i) { 0 }
            val l = localNums.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
