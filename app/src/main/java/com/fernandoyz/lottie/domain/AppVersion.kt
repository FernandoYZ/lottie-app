package com.fernandoyz.lottie.domain

/** app-updates: a published Lottie version, "0.4.0" (tag "v0.4.0"). */
data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int = compareValuesBy(this, other, AppVersion::major, AppVersion::minor, AppVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val FORMAT = Regex("""v?(\d+)\.(\d+)\.(\d+)""")

        /** Null for anything else, such as "v0.4.0-beta": only full versions are announced. */
        fun parse(text: String): AppVersion? {
            val (major, minor, patch) = FORMAT.matchEntire(text.trim())?.groupValues?.drop(1)?.map { it.toIntOrNull() ?: return null } ?: return null
            return AppVersion(major, minor, patch)
        }
    }
}
