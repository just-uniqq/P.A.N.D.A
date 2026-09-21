# AGENTS.md: P.A.N.D.A (Personal Assistant aNd Digital Automation)

## Product

Offline, private, teachable voice agent for Android (target: iQOO devices).
Prototype test device: POCO X7 Pro (HyperOS).

## Hard rules (never violate)

- Release build must NOT declare android.permission.INTERNET
- No analytics, crash-reporting or network SDKs in any dependency
- Add no dependency without stating its reason and network behaviour
- No hardcoded strings; all user-facing text in string resources
- Commands and languages are config packs (JSON), not code branches

## Stack

Kotlin, Jetpack Compose, Hilt, Room (encrypted), Coroutines/Flow

## Working rules

- Small commits; one feature per task
- Every feature ships with unit tests for its logic
- Run ./gradlew assembleDebug and tests before saying "done"
- Record anything simulated or unverified in docs/LIMITATIONS.md
- Accessibility UI recipes live in config, since labels differ per OEM
- Ask me before making architecture changes
