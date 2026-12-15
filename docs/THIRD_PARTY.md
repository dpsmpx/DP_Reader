# Third-party build tools / Сторонние инструменты сборки

Gradle Wrapper (scripts and JAR) was copied from the upstream Gradle tag `v8.13.0`:
https://github.com/gradle/gradle/tree/v8.13.0

Copyright and notices are retained in the upstream scripts and [upstream license file](licenses/Gradle-LICENSE.txt) (Apache License 2.0 plus upstream third-party notices). The wrapper properties were adapted to the stable 8.13 binary distribution. The wrapper is build tooling, not bundled in the Android APK.

Both SHA-256 values were checked against https://gradle.org/release-checksums/:
- Wrapper JAR: `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f` (local binary hash verified).
- Gradle 8.13 binary distribution: `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78` (pinned in wrapper properties; wrapper and build passed CI #6).

## Android runtime and QA

The CI #6 owner-signed APK was downloaded and its ZIP inventory and SHA-256 checked against the exact artifact. It contained Kotlin builtins/DEX and no packaged license texts. dev.5 adds an offline About dialog and [APK notices](../app/src/main/assets/licenses/NOTICE.txt) with GPLv3 and Kotlin JVM notices, Apache 2.0, ThreeTenBP BSD-3-Clause and Boost BSL-1.0. Kotlin upstream v2.2.21: https://github.com/JetBrains/kotlin/tree/v2.2.21/license (stdlib collections/GWT, time/ThreeTenBP, UnsignedJVM/Guava, MathJVM/Boost); JetBrains annotations Apache 2.0: https://github.com/JetBrains/java-annotations/tree/23.0.0. The source also retains wrapper license separately. No third-party font or text collection bundled. Android platform APIs are not bundled.

The release runtime audit checks pinned module coordinates against an explicit notice allowlist and publishes the resolved list with the signed artifact. The allowlist is a prospective audit, not a claim that every listed module is present. Actual dev.5 runtime inventory and completeness of artifact-specific notices (including any annotations version) await CI and review. Build/test dependencies are not shipped in the APK; all resolved components and artifact digests are recorded in verification-metadata.xml, including AndroidX Test, AGP/Kotlin Gradle plugins, JUnit and build transitives. Their license inventory is distinct from distributed APK notices.

## Dependency verification

CI #6 exact 58d99e7 candidate ZIP artifact 16930697402 yielded verification-metadata.xml SHA-256 `00febefabc9fc7abe43f379f543454311b588d4cc96d76ff99bea2dca76a1827`. Reviewed structure: 352 components, 623 artifacts, each a single well-formed SHA-256; verify-metadata=true; no trusted/ignored artifact exceptions. Signature verification is not configured; hash pinning is strict. Git blob matched the local file. This is a trust-on-first-use baseline from the successful CI build, not independent upstream authentication of every artifact (direct upstream checksum access unavailable). Do not regenerate automatically or weaken verification; independently review any future change. Strict CI now uses committed metadata. 

