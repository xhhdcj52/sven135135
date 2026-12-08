# Sven T5 Helper (Fabric, Minecraft 26.3, Java 25)

Client-side mod for Hypixel SkyBlock. During the Sven Packmaster **Tier V** (Packmaster Soul) fight it outlines
the **currently possessed Alpha Chief** in red and draws a **tracer line** to it, through walls.

## Build
1. Install **JDK 25** and make sure Gradle runs on it (Loom for 26.3 requires a Java 25 Gradle JVM).
2. The Gradle wrapper is included (`gradlew`, `gradlew.bat`, `gradle/wrapper/`), pinned to **Gradle 9.6.0**, the
   version Fabric's 26.3 announcement recommends. It was generated offline and has not been run. If Loom rejects
   that Gradle version, use the version named in its error, or copy the wrapper from the `26.3` branch of
   https://github.com/FabricMC/fabric-example-mod. Do not run a bare `gradle wrapper` with an old system Gradle:
   it would pin that old version, which cannot build 26.x.
3. `./gradlew build` -> `build/libs/sven5helper-1.0.0.jar` (drop in `mods/` with Fabric API).
   `./gradlew runClient` starts a dev client.

Version pins are in `gradle.properties` (Fabric Loader 0.20.1, Loom 1.19-SNAPSHOT, Fabric API 0.166.2+26.3).
* Fabric API `0.166.2+26.3` is confirmed to exist (Modrinth release, published 2026-11-11).
* Loader `0.20.1` and Loom `1.19-SNAPSHOT` could not be confirmed from the build sandbox. Fabric's 26.3
  announcement (2026-09-15) names Loader 0.19.5 and Loom 1.17, so if Gradle can't resolve the newer pins, drop back
  to those. `fabric.mod.json` only requires Loader >= 0.19.5.
* Check https://fabricmc.net/develop for current values.

## How it works
| Piece | Where |
|---|---|
| Hook every particle packet | `mixin/ClientPacketListenerMixin` -> `PossessedTracker.onParticle` |
| Possession signal | `ParticleTypes.ANGRY_VILLAGER` spawning within 2.5 blocks of a wolf that is **not** the boss |
| Boss exclusion | a name tag (or the wolf's own name) containing `packmaster` |
| Outline | `mixin/EntityMixin` forces `isCurrentlyGlowing()` and returns red from `getTeamColor()` |
| Tracer | `Gizmos.line(...).setAlwaysOnTop()` from `LevelRenderEvents.BEFORE_GIZMOS` |
| Expiry | mark clears 1.5 s after the last angry particle, or when the wolf is removed |

## IMPORTANT: confirm the particle first
The angry-villager particle comes from alpha-tester feedback, not from Hypixel documentation, and Hypixel
"tweaked particle effects" after that feedback. Confirm it in a real T5 fight:

1. Launch with `-Dsven5.debug=true` (or env `SVEN5_DEBUG=true`).
2. Fight a Packmaster Soul and look in `logs/latest.log` for lines like
   `[debug] particle=minecraft:angry_villager at (...) nearestWolf=1.0m alreadyMarked=false`
3. If the possessed chief emits a different particle, change `ParticleTypes.ANGRY_VILLAGER` in
   `PossessedTracker.onParticle`.

Also check the boss marker: if the Packmaster Soul's name tag doesn't contain "packmaster", its own particles
could mark it. Change `BOSS_NAME_MARKER`.

## Verification status (read this)
* The logic (detection, boss exclusion, switching, expiry, tracer geometry, hook wiring) was compiled with
  `-Xlint:all` and tested with 20 passing checks, **against hand-written stubs of the Minecraft/Fabric API**, not the real jars.
* It has **not** been compiled against the real 26.3 jars or run in the game: the build sandbox had no network.
  If the first `./gradlew build` fails, the likely culprits are listed below.

### Names to check on the first real build
`Gizmos.line(Vec3, Vec3, int, float).setAlwaysOnTop()`, `LevelRenderEvents.BEFORE_GIZMOS`,
`Minecraft#level` / `#player` / `#isSameThread()` / `#getDeltaTracker().getGameTimeDeltaPartialTick(boolean)`,
`ClientPacketListener#handleParticleEvent`, `ClientboundLevelParticlesPacket#getParticle/getX/getY/getZ`,
`Entity#isCurrentlyGlowing` / `#getTeamColor` / `#getCustomName` / `#getBbHeight` / `#getPosition(float)` /
`#getEyePosition(float)` / `#getViewVector(float)` / `#distanceToSqr(double,double,double)`,
`Level#getEntitiesOfClass(Class, AABB)`, `BuiltInRegistries.PARTICLE_TYPE`.

A mixin target that no longer exists crashes at startup with a clear `InjectionError`; that is intentional
(`defaultRequire: 1`) so a rename is obvious rather than silently doing nothing.

### Known caveats
* Fabric's level render events were reported buggy in 26.3 and are being reworked in 26.4 (the signature of
  `BEFORE_GIZMOS` listeners may change; the lambda in `Sven5HelperClient` ignores its argument so it should survive).
* Mods that cull entities (Sodium extras, EntityCulling) can suppress the glow outline; the tracer still draws.
* If the particle turns out to be unreliable (reports say it can arrive late), a movement-speed fallback like
  SkyHanni's solver would be the next step.
