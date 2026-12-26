package com.anarbastanov.adskipper

data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {

    override fun compareTo(other: Version): Int =
        compareValuesBy(this, other, Version::major, Version::minor, Version::patch)

    /** Whether this is a newer major or minor version than [other], and not just a patch. */
    fun hasNewFeaturesSince(other: Version): Boolean = copy(patch = 0) > other.copy(patch = 0)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val pattern = Regex("""v?(\d{1,9})\.(\d{1,9})\.(\d{1,9})""")

        /** Parses a version like `1.2.3` or a tag like `v1.2.3`, or returns null. */
        fun parse(text: String): Version? {
            val (major, minor, patch) = pattern.matchEntire(text)?.destructured ?: return null
            return Version(major.toInt(), minor.toInt(), patch.toInt())
        }
    }
}
