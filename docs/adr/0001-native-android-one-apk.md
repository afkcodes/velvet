# 0001 Native Kotlin + Jetpack Compose, one APK for TV and phone

Status: Accepted (2026-11-22)

## Context
Dolby Vision (including profile 7 conversion), TrueHD and DD+ Atmos passthrough and frame-rate
matching are hard requirements. Browsers and PWAs can't do them. The owner watches on a Fire TV and
an Android phone; there is no iPhone or web target.

## Decision
One Android application in Kotlin with Jetpack Compose. One APK per ABI contains both a TV UI
(Compose for TV, D-pad first) and a phone UI (touch, adaptive); the form factor is chosen once at
start. No web or iOS client; the PC uses the official Stremio app with the same AIOStreams link.

## Consequences
- Every screen needs two layouts over one ViewModel.
- Fire TV sticks (`armeabi-v7a`, Fire OS 7/8) are the performance reference.
