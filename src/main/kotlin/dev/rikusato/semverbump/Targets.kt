package dev.rikusato.semverbump

import java.io.File

/**
 * A manifest semverbump knows how to read and rewrite.
 *
 * Every target edits the **raw text** with a targeted replacement rather than
 * parsing the file into a model and re-serialising it. Round-tripping YAML or
 * JSON reorders keys and eats comments, and nobody wants a one-line version
 * bump to arrive as a 200-line diff.
 */
sealed interface Target {
    val displayName: String

    /** The version currently declared, or null if this file does not declare one. */
    fun read(text: String): Version?

    /** [text] with the version replaced and everything else byte-identical. */
    fun write(text: String, version: Version): String

    companion object {
        /** Pick a target from a filename, or null if it is not one we handle. */
        fun forFile(file: File): Target? = when {
            file.name.equals("pubspec.yaml", true) || file.name.equals("pubspec.yml", true) -> Pubspec
            file.name.equals("package.json", true) -> PackageJson
            file.name.endsWith("Info.plist", true) -> InfoPlist
            else -> null
        }

        /** The manifests semverbump looks for when no --file is given, in order. */
        val DEFAULT_CANDIDATES = listOf("pubspec.yaml", "package.json", "Info.plist")
    }
}

/** `version: 1.4.2+37` in a Flutter/Dart pubspec. */
data object Pubspec : Target {
    override val displayName = "pubspec.yaml"

    // Anchored to the start of a line so a `version:` nested under a dependency
    // is never mistaken for the package's own.
    private val PATTERN = Regex("""(?m)^version:[ \t]*(\S+)[ \t]*$""")

    override fun read(text: String): Version? =
        PATTERN.find(text)?.groupValues?.get(1)?.let(Version::parse)

    override fun write(text: String, version: Version): String {
        val m = PATTERN.find(text) ?: throw NoVersionException(displayName)
        return text.replaceRange(m.range, "version: $version")
    }
}

/** `"version": "1.4.2"` in an npm package manifest. */
data object PackageJson : Target {
    override val displayName = "package.json"

    // Top-level keys sit at exactly one indent level in every formatter npm and
    // yarn ship, which is what keeps a dependency's "version" out of the match.
    private val PATTERN = Regex("""(?m)^(\s{1,4})"version"(\s*):(\s*)"([^"]+)"""")

    override fun read(text: String): Version? =
        PATTERN.find(text)?.groupValues?.get(4)?.let(Version::parse)

    override fun write(text: String, version: Version): String {
        val m = PATTERN.find(text) ?: throw NoVersionException(displayName)
        val (indent, beforeColon, afterColon, _) = m.destructured
        // npm rejects build metadata in a package version, so it is dropped here
        // rather than written out and failing at publish time.
        val plain = Version(version.major, version.minor, version.patch, version.preRelease)
        return text.replaceRange(m.range, """$indent"version"$beforeColon:$afterColon"$plain"""")
    }
}

/**
 * `CFBundleShortVersionString` and `CFBundleVersion` in an Apple property list.
 *
 * The two carry different halves of the version: the short string is the
 * marketing version users see, and `CFBundleVersion` is the build number the
 * store uses to order submissions.
 */
data object InfoPlist : Target {
    override val displayName = "Info.plist"

    private fun keyPattern(key: String) =
        Regex("""(<key>\s*$key\s*</key>\s*<string>)([^<]*)(</string>)""")

    private val SHORT = keyPattern("CFBundleShortVersionString")
    private val BUILD = keyPattern("CFBundleVersion")

    override fun read(text: String): Version? {
        val short = SHORT.find(text)?.groupValues?.get(2)?.trim() ?: return null
        val base = Version.parse(short)
        val build = BUILD.find(text)?.groupValues?.get(2)?.trim()?.toIntOrNull()
        return if (build != null) base.copy(build = build) else base
    }

    override fun write(text: String, version: Version): String {
        val short = SHORT.find(text) ?: throw NoVersionException(displayName)
        val marketing = Version(version.major, version.minor, version.patch, version.preRelease)
        var out = text.replaceRange(short.range, "${short.groupValues[1]}$marketing${short.groupValues[3]}")

        // Re-find after the first edit: the earlier replacement may have shifted
        // every offset after it.
        if (version.build != null) {
            BUILD.find(out)?.let { b ->
                out = out.replaceRange(b.range, "${b.groupValues[1]}${version.build}${b.groupValues[3]}")
            }
        }
        return out
    }
}

class NoVersionException(target: String) :
    IllegalStateException("no version declaration found in $target")
