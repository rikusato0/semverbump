package dev.rikusato.semverbump

import java.io.File
import kotlin.system.exitProcess

private const val VERSION = "0.1.0"

private val USAGE = """
    usage: semverbump <major|minor|patch|build> [options]
           semverbump --set X.Y.Z[+B] [options]

    Bump the version in a pubspec.yaml, package.json or Info.plist without
    reformatting the rest of the file.

    options:
      -f, --file PATH   manifest to edit [default: the first of
                        ${Target.DEFAULT_CANDIDATES.joinToString(", ")} found here]
      -s, --set VER     write an exact version instead of bumping
      -n, --dry-run     print the new version without writing
      -q, --quiet       print only the new version
          --version     print semverbump's own version
      -h, --help        show this help

    examples:
      semverbump patch
      semverbump build -f ios/Runner/Info.plist
      semverbump --set 2.0.0 --dry-run
""".trimIndent()

fun main(args: Array<String>) {
    try {
        exitProcess(run(args))
    } catch (e: Exception) {
        System.err.println("semverbump: ${e.message}")
        exitProcess(1)
    }
}

internal fun run(args: Array<String>): Int {
    var part: Part? = null
    var explicit: Version? = null
    var path: String? = null
    var dryRun = false
    var quiet = false

    var i = 0
    while (i < args.size) {
        when (val arg = args[i]) {
            "-h", "--help" -> { println(USAGE); return 0 }
            "--version" -> { println("semverbump $VERSION"); return 0 }
            "-n", "--dry-run" -> dryRun = true
            "-q", "--quiet" -> quiet = true
            "-f", "--file" -> path = args.getOrNull(++i) ?: error("$arg needs a path")
            "-s", "--set" -> explicit = Version.parse(args.getOrNull(++i) ?: error("$arg needs a version"))
            else -> {
                if (arg.startsWith("-")) error("unknown option $arg (try --help)")
                if (part != null) error("expected one part to bump, got '$part' and '$arg'")
                part = Part.from(arg)
            }
        }
        i++
    }

    if (part == null && explicit == null) {
        System.err.println(USAGE)
        return 2
    }
    if (part != null && explicit != null) {
        error("--set and a bump part are mutually exclusive")
    }

    val file = resolveFile(path)
    val target = Target.forFile(file)
        ?: error("don't know how to version ${file.name} (expected ${Target.DEFAULT_CANDIDATES.joinToString(", ")})")

    val text = file.readText()
    val current = target.read(text) ?: throw NoVersionException(target.displayName)
    val next = explicit ?: current.bump(part!!)

    if (quiet) {
        println(next)
    } else {
        println("${file.path}: $current -> $next" + if (dryRun) "  (dry run, not written)" else "")
    }
    if (!dryRun) {
        file.writeText(target.write(text, next))
    }
    return 0
}

/**
 * Locate the manifest to edit: the one named with --file, or the first known
 * manifest in the working directory.
 */
private fun resolveFile(path: String?): File {
    if (path != null) {
        val f = File(path)
        if (!f.isFile) error("no such file: $path")
        return f
    }
    val found = Target.DEFAULT_CANDIDATES.map(::File).firstOrNull { it.isFile }
    return found ?: error(
        "no manifest here (looked for ${Target.DEFAULT_CANDIDATES.joinToString(", ")}); pass --file"
    )
}

private fun error(message: String): Nothing = throw IllegalArgumentException(message)
