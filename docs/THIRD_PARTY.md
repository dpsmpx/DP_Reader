# Third-party build tools / Сторонние инструменты сборки

Gradle Wrapper (scripts and JAR) was copied from the upstream Gradle tag `v8.13.0`:
https://github.com/gradle/gradle/tree/v8.13.0

Copyright and notices are retained in the upstream scripts and [upstream license file](licenses/Gradle-LICENSE.txt) (Apache License 2.0 plus upstream third-party notices). The wrapper properties were adapted to the stable 8.13 binary distribution. The wrapper is build tooling, not bundled in the Android APK.

Both SHA-256 values were checked against https://gradle.org/release-checksums/:
- Wrapper JAR: `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f` (local binary hash verified).
- Gradle 8.13 binary distribution: `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78` (pinned in wrapper properties; runtime download verification pending CI).

APK and instrumentation dependency license inventory still requires a separate complete audit before public release; this file is not that inventory.
