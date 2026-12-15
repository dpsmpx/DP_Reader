# 0.1.0-dev.1 bootstrap

Toolchain from DP Launcher: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK17, SDK36. CI uses pinned setup-gradle distribution with cache; wrapper and dependency verification metadata are pending (do not claim installed/verified). API26 minimum; device matrix 26/35, add 36 once validated. Native Views + platform Material theme chosen as reversible bootstrap baseline to avoid Compose dependencies; Material 3 evaluation pending. 
Initial Classic player holds up to 100k lexical tokens in memory; million-word lazy tokenizer test does not establish million-word end-to-end support. Markdown supports subset, not CommonMark. File import reads strict UTF-8 on worker; editor and player session not persisted. No advanced modes, adaptive timing, gesture customization, statistics, sharing, permanent signing or release publication yet. 
UI reads at 150 WPM with ±5; configurable step and adaptive default will be implemented alongside advanced modes. Clock is monotonic, late ticks retain all words and do not catch up by skipping; measured display jitter and vsync alignment still pending. Intro has a real demo text. Unit and instrumented smoke tests defined, actual CI status must be checked at exact SHA.

Review: corrected Markdown fence literal and disabled playback controls while a new import is pending. No runtime tests claimed before CI results.
