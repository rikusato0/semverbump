# semverbump

Bump the version in a `pubspec.yaml`, `package.json` or `Info.plist` without
reformatting the rest of the file.

Every release script eventually grows a `sed -i` that works until someone
reindents the manifest. `semverbump` knows the three files a mobile release
actually touches, edits only the version, and gets the build-number rules right.

```
$ semverbump patch
pubspec.yaml: 1.4.2+37 -> 1.4.3+38

$ semverbump build -f ios/Runner/Info.plist
ios/Runner/Info.plist: 1.4.3+38 -> 1.4.3+39
```

## Install

```sh
git clone https://github.com/rikusato0/semverbump
cd semverbump
./gradlew installDist
./build/install/semverbump/bin/semverbump --help
```

Requires a JDK 21 toolchain; Gradle will fetch one if you don't have it.

## Usage

```
usage: semverbump <major|minor|patch|build> [options]
       semverbump --set X.Y.Z[+B] [options]

options:
  -f, --file PATH   manifest to edit [default: the first of
                    pubspec.yaml, package.json, Info.plist found here]
  -s, --set VER     write an exact version instead of bumping
  -n, --dry-run     print the new version without writing
  -q, --quiet       print only the new version
      --version     print semverbump's own version
  -h, --help        show this help
```

`--quiet` prints just the resulting version, which is what you want in a script:

```sh
git tag "v$(semverbump patch --quiet)"
```

## The two rules worth knowing

**The build number never resets.** App Store Connect and Play both reject a
build number lower than one already uploaded — *even under a brand new version
name*. So a major bump increments it like every other bump:

```
1.4.2+37  --major-->  2.0.0+38
1.4.2+37  --minor-->  1.5.0+38
1.4.2+37  --patch-->  1.4.3+38
1.4.2+37  --build-->  1.4.2+38
```

**A pre-release resolves rather than advances.** `1.4.0-beta.3` was staging
`1.4.0`, so shipping it means `1.4.0`, not `1.4.1`:

```
1.4.0-beta.3  --patch-->  1.4.0
1.4.0-beta.3  --minor-->  1.5.0
```

If you meant something else, `--set` is explicit and always wins.

## Per-file behaviour

| File | Reads | Writes |
|---|---|---|
| `pubspec.yaml` | `version: 1.4.2+37` | same line, same place |
| `package.json` | top-level `"version"` | same, **without** build metadata — npm rejects it |
| `Info.plist` | `CFBundleShortVersionString` + `CFBundleVersion` | marketing version and build number to their own keys |

Each target edits the raw text with a targeted replacement rather than parsing
the file and re-serialising it. Round-tripping YAML or JSON reorders keys and
eats comments, and nobody wants a one-line version bump to land as a 200-line
diff.

For `pubspec.yaml` the pattern is anchored to the start of a line, so a
`version:` nested under a dependency is never mistaken for the package's own.
For `package.json` it matches an indented top-level key, which is how every
formatter npm and yarn ship writes it.

## Exit codes

| Code | Meaning |
|---|---|
| 0 | Version written (or printed, under `--dry-run`) |
| 1 | Bad arguments, unreadable file, or no version declaration found |
| 2 | Nothing to do — no part given and no `--set` |

## License

MIT — see [LICENSE](LICENSE).
