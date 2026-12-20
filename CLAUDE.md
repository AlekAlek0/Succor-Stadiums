# Succor Stadiums: instructions for Claude

A Fabric mod for Minecraft 26.2. I work on it on Windows and on a MacBook,
so these rules apply on both.

## How to talk to me
- I'm learning modding. With each change, briefly explain what it does and
  why, in plain language (the Fabric/Minecraft idea behind it).
- Help me write commit messages, patch notes and code comments.

## Describing changes: new value first
Always put what we are changing it TO first, and what it was FROM second.
This applies to commit messages, summaries, patch notes and comments.

- Good: `-Changed Gray Spider spider carapace drop to 15% 1-4 from 20% 2-4`
- Bad:  `-Changed Gray Spider spider carapace drop from 20% 2-4 to 15% 1-4`

## Commit messages
- One line per change, starting with `-` and a verb:
  `-Increased dog whistle cooldown to 35 seconds from 10`
- Name the thing being changed (item, mob, trade) so the message makes sense
  on its own in patch notes.

## Java imports
- Group imports in this order, with a blank line between groups:
  1. `net.minecraft.*`
  2. Libraries Minecraft ships with: `com.mojang.*`, `org.joml.*`, `org.lwjgl.*`, `io.netty.*`
  3. Fabric and mod-integration: `net.fabricmc.*`, `me.shedaniel.*`, `com.terraformersmc.*`
  4. `org.spongepowered.*` (Mixin)
  5. General libraries: `org.jspecify.*`, `org.slf4j.*`, `com.google.gson.*`
  6. `java.*`
  7. `net.alek.succorstadiums.*` (the mod's own code)
- Within each group, sort from longest import line to shortest.
- Static imports follow the same length rule within their group.
- Example: `client/SuccorStadiumsClient.java`.

## Generated files
- Never hand-edit anything in `src/main/generated` (loot tables, recipes,
  lang, models, tags, and so on).
- Change the datagen provider in `src/main/java/net/alek/succorstadiums/datagen`
  instead, then run `runDatagen` and check the generated diff.
- Commit the provider change, the regenerated files and the `.cache` file
  together.

## Building
- Gradle needs Java 25. If a build fails with "release version 25 not
  supported", JAVA_HOME is pointing at an older JDK: set it to a Java 25 JDK
  on that machine.
  - Windows: `C:/Users/User/.jdks/temurin-25.0.3`
  - Mac: find it with `/usr/libexec/java_home -v 25`
- Windows: `.\gradlew.bat runDatagen`. Mac: `./gradlew runDatagen`.
