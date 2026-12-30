# Third-party build tools / Сторонние инструменты сборки

Gradle Wrapper (scripts and JAR) was copied from the upstream Gradle tag `v8.13.0`:
https://github.com/gradle/gradle/tree/v8.13.0

Copyright and notices are retained in the upstream scripts and [upstream license file](licenses/Gradle-LICENSE.txt) (Apache License 2.0 plus upstream third-party notices). The wrapper properties were adapted to the stable 8.13 binary distribution. The wrapper is build tooling, not bundled in the Android APK.

Both SHA-256 values were checked against https://gradle.org/release-checksums/:
- Wrapper JAR: `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f` (local binary hash verified).
- Gradle 8.13 binary distribution: `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78` (pinned in wrapper properties; wrapper and build passed CI #6).

## Android runtime and QA

The CI #6 owner-signed APK was downloaded and its ZIP inventory and SHA-256 checked against the exact artifact. It contained Kotlin builtins/DEX and no packaged license texts. dev.5 adds an offline About dialog and [APK notices](../app/src/main/assets/licenses/NOTICE.txt) with GPLv3 and Kotlin JVM notices, Apache 2.0, ThreeTenBP BSD-3-Clause and Boost BSL-1.0. Kotlin upstream v2.2.21: https://github.com/JetBrains/kotlin/tree/v2.2.21/license (stdlib collections/GWT, time/ThreeTenBP, UnsignedJVM/Guava, MathJVM/Boost); JetBrains annotations Apache 2.0: https://github.com/JetBrains/java-annotations/tree/23.0.0. The source also retains wrapper license separately. No third-party font or text collection was bundled in dev.5. Android platform APIs are not bundled.

The release runtime audit checks pinned module coordinates against an explicit notice allowlist and publishes the resolved list with the signed artifact. The allowlist is a prospective audit, not a claim that every listed module is present. Actual dev.5 runtime inventory and completeness of artifact-specific notices (including any annotations version) await CI and review. Build/test dependencies are not shipped in the APK; all resolved components and artifact digests are recorded in verification-metadata.xml, including AndroidX Test, AGP/Kotlin Gradle plugins, JUnit and build transitives. Their license inventory is distinct from distributed APK notices.

## Dependency verification

CI #6 exact 58d99e7 candidate ZIP artifact 16930697402 yielded verification-metadata.xml SHA-256 `00febefabc9fc7abe43f379f543454311b588d4cc96d76ff99bea2dca76a1827`. Reviewed structure: 352 components, 623 artifacts, each a single well-formed SHA-256; verify-metadata=true; no trusted/ignored artifact exceptions. Signature verification is not configured; hash pinning is strict. Git blob matched the local file. This is a trust-on-first-use baseline from the successful CI build, not independent upstream authentication of every artifact (direct upstream checksum access unavailable). Do not regenerate automatically or weaken verification; independently review any future change. Strict CI now uses committed metadata. 


### CI #7 repair — 2026-12-16
The strict CI run exposed three missing metadata entries due to incomplete initial candidate coverage, not changed checksums. The following three files were independently downloaded from repo.maven.apache.org and maven-central.storage-download.googleapis.com and were byte-identical:
- com.google.guava:guava-parent:33.3.1-jre POM — `55441db27e8869dfefe053059bdf478bdc7e95585642bf391f0023345fd56287`
- org.junit:junit-bom:5.10.2 module — `de23b114b3e4119a8fe6eb17bed5a3852816698bace67071579d6d927ebb080a`
- org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.8.0 POM — `1239e9dbe1397cd5971342956b2511bc3ace7b641842e4372a088dcfa8b9ad55`

Recorded those three only; original 623 SHA-256 entries untouched (626 total). Updated metadata SHA-256: `da59e84decf431766204df28749ca5dfdbd918134a1f251ab3c314adc2689ec6`. The two BOM hashes also match the existing DPmetaApp and DPpass inventories. This verifies the three added entries, not all prior TOFU pins. No change to strict verification or repository policy.

CI #8 resolved release runtime inventory: `org.jetbrains.kotlin:kotlin-stdlib:2.2.21`, `org.jetbrains:annotations:13.0` only. Runtime audit succeeded; signed APK packaging and final notice check were not reached because instrumentation compilation failed. The remaining original dependency pins are TOFU; strict checks passed for executed configurations.

## Сверка для dev.6

В подписанном артефакте CI #9 на `250cd05` подтверждены Kotlin stdlib 2.2.21 и JetBrains annotations 13.0. Оба POM указывают Apache 2.0. В APK есть текст Apache 2.0, лицензии исходных фрагментов Kotlin и GPLv3. Уточнены версия и [источник annotations](https://repo.maven.apache.org/maven2/org/jetbrains/annotations/13.0/annotations-13.0.pom). Список разрешённых runtime-зависимостей ограничен этими двумя координатами.

Заново загружены 626 файлов из Google Maven и Maven Central с учётом путей вариантов из Gradle Module Metadata. Для каждого файла вычислен SHA-256 и проверен по `gradle/verification-metadata.xml` с контрольной суммой `da59e84decf431766204df28749ca5dfdbd918134a1f251ab3c314adc2689ec6`. Все 626 совпали. Совпадение с репозиториями пакетов подтверждает содержимое на момент проверки. Подписи авторов отдельно не проверялись.

[Инвентаризация](licenses/dependencies.tsv) охватывает все 354 координаты из файла верификации, включая инструменты, тестовые зависимости и родительские POM. Столбец POM source указывает, где объявлена лицензия. Использованы 295 закреплённых POM и 59 дополнительно полученных POM для компонентов с метаданными Gradle. Для четырёх родительских POM (jvnet-parent 1 и 3, oss-parent 7 и 9) декларация отсутствует. По этим четырём координатам в инвентаре есть только POM. Состав поставляемого приложения определяется отдельно по releaseRuntimeClasspath и содержимому APK.

## Fonts in 0.2.0-dev.3

Unmodified TTF files in `app/src/main/res/font`. Both upstream licenses are Apache 2.0. Copyright notices and the license text are included in [APK notices](../app/src/main/assets/licenses/NOTICE.txt). The Git object IDs identify the exact upstream files.

| File | Source and upstream license | Git blob | SHA-256 |
| --- | --- | --- | --- |
| roboto.ttf | [Roboto Regular](https://github.com/googlefonts/roboto/blob/main/src/hinted/Roboto-Regular.ttf), [LICENSE](https://github.com/googlefonts/roboto/blob/main/LICENSE) | ddee473e02035bfce6244746d5d2a281616f7ff8 | 56a45233d29f11b4dfb86d248e921939d115778f87325e7ae8cc108383d6664d |
| roboto_slab.ttf | [Roboto Slab](https://github.com/google/fonts/blob/main/apache/robotoslab/RobotoSlab%5Bwght%5D.ttf), [LICENSE.txt](https://github.com/google/fonts/blob/main/apache/robotoslab/LICENSE.txt) | 1c46b300eda3677f604575ede4cd80f0d139c3be | 786ae192477447d33c6672c3055fba7cbfe45184c9a79e77a14f15716ca05b16 |
