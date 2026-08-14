package dev.rikusato.semverbump

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TargetsTest {

    private val pubspec = """
        name: my_app
        description: A sample app.
        publish_to: 'none'

        version: 1.4.2+37

        environment:
          sdk: '>=3.3.0 <4.0.0'

        dependencies:
          flutter:
            sdk: flutter
          http:
            version: ^1.2.0
    """.trimIndent()

    private val packageJson = """
        {
          "name": "my-app",
          "version": "1.4.2",
          "private": true,
          "dependencies": {
            "react": "^18.3.1"
          }
        }
    """.trimIndent()

    private val infoPlist = """
        <?xml version="1.0" encoding="UTF-8"?>
        <plist version="1.0">
        <dict>
          <key>CFBundleName</key>
          <string>Runner</string>
          <key>CFBundleShortVersionString</key>
          <string>1.4.2</string>
          <key>CFBundleVersion</key>
          <string>37</string>
        </dict>
        </plist>
    """.trimIndent()

    // --- pubspec.yaml ---

    @Test
    fun `reads the pubspec version`() {
        assertEquals(Version(1, 4, 2, build = 37), Pubspec.read(pubspec))
    }

    @Test
    fun `ignores a version nested under a dependency`() {
        // `version: ^1.2.0` under http: is indented, so the anchored pattern
        // must not see it. Reading the file with the top-level line removed
        // should therefore find nothing at all.
        val withoutTopLevel = pubspec.lineSequence().filterNot { it.startsWith("version:") }.joinToString("\n")
        assertNull(Pubspec.read(withoutTopLevel))
    }

    @Test
    fun `rewrites only the version line`() {
        val out = Pubspec.write(pubspec, Version(1, 4, 3, build = 38))
        assertTrue(out.contains("version: 1.4.3+38"))
        // Everything else is untouched, comments and ordering included.
        assertEquals(
            pubspec.lines().size,
            out.lines().size,
            "rewriting must not add or remove lines",
        )
        assertTrue(out.contains("version: ^1.2.0"), "the dependency constraint must survive")
        assertTrue(out.startsWith("name: my_app"))
    }

    // --- package.json ---

    @Test
    fun `reads the top-level package version not a dependency's`() {
        assertEquals(Version(1, 4, 2), PackageJson.read(packageJson))
    }

    @Test
    fun `rewrites package json preserving formatting`() {
        val out = PackageJson.write(packageJson, Version(2, 0, 0))
        assertTrue(out.contains("""  "version": "2.0.0""""))
        assertTrue(out.contains(""""react": "^18.3.1""""))
        assertEquals(packageJson.lines().size, out.lines().size)
    }

    @Test
    fun `drops build metadata that npm would reject`() {
        val out = PackageJson.write(packageJson, Version(1, 4, 3, build = 38))
        assertTrue(out.contains(""""version": "1.4.3""""))
        assertTrue(!out.contains("+38"), "npm versions cannot carry build metadata")
    }

    // --- Info.plist ---

    @Test
    fun `reads marketing version and build number as one version`() {
        assertEquals(Version(1, 4, 2, build = 37), InfoPlist.read(infoPlist))
    }

    @Test
    fun `writes both plist keys`() {
        val out = InfoPlist.write(infoPlist, Version(1, 5, 0, build = 38))
        assertTrue(out.contains("<key>CFBundleShortVersionString</key>\n  <string>1.5.0</string>"))
        assertTrue(out.contains("<key>CFBundleVersion</key>\n  <string>38</string>"))
        assertTrue(out.contains("<string>Runner</string>"), "unrelated keys must survive")
    }

    @Test
    fun `plist marketing version never carries build metadata`() {
        val out = InfoPlist.write(infoPlist, Version(1, 5, 0, build = 38))
        assertTrue(!out.contains("<string>1.5.0+38</string>"))
    }

    // --- dispatch ---

    @Test
    fun `picks the target from the filename`() {
        assertEquals(Pubspec, Target.forFile(File("pubspec.yaml")))
        assertEquals(PackageJson, Target.forFile(File("package.json")))
        assertEquals(InfoPlist, Target.forFile(File("ios/Runner/Info.plist")))
        assertNull(Target.forFile(File("Cargo.toml")))
    }

    @Test
    fun `writing a file with no version declaration fails loudly`() {
        assertFailsWith<NoVersionException> { Pubspec.write("name: my_app\n", Version(1, 0, 0)) }
    }
}
