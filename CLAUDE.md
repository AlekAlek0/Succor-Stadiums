# Succor Stadiums: instructions for Claude

A Fabric mod for Minecraft 26.4. I work on it on Windows and on a MacBook,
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

## Git: commit and push only when asked
- Never commit or push on your own. Make the change, leave it uncommitted,
  and wait for me to ask for a commit or a push.
- Finishing a change does not count as asking for a commit. Patch notes and
  commit rules below apply only once I ask for the commit.

## Commit messages
- One line per change, starting with `-` and a verb:
  `-Increased dog whistle cooldown to 35 seconds from 10`
- Name the thing being changed (item, mob, trade) so the message makes sense
  on its own in patch notes.

## Versioning
- The mod uses semantic versioning, starting at 2.0.0. `mod_version` in
  `gradle.properties` is `MAJOR.MINOR.PATCH+<Minecraft version>`, such as
  `2.0.0+26.4`.
- Major: something stops being compatible, such as dropping a Minecraft
  version, or existing worlds losing items, mobs or saved data.
- Minor: something new is added and nothing breaks, such as a new item, mob
  or trade.
- Patch: only fixes and small adjustments, such as a bug fix or a balance
  change.
- When a number goes up, the numbers to its right go back to 0. The
  `+26.4` part is only a label and does not count when comparing versions.
- Suggest the next version when a release is being prepared, but only change
  `mod_version` after I agree.

## Patch notes
- Write for players, not for developers. Say what a player will see or feel
  in game, not how the code changed.
- Leave out changes a player can't notice: import sorting, comment edits,
  refactors, renames, datagen plumbing and code cleanup. Keep those in commit
  messages only.
- One line per change, starting with `- ` (dash then a space) and a verb.
  The space makes each line a bullet in Markdown, so the lines don't run
  together when rendered. Use these verbs: Added, Changed, Fixed, Removed.
- New value first, old value second (see "new value first" above).
- Name items, mobs, blocks and trades the way the game shows them
  (the in-game name, such as "Gray Spider"), not the internal ID
  (`gray_spider`).
- Put numbers and units in the line: seconds, percent, hearts, blocks.
  Write `35 seconds`, not `35s`.
- Group lines under the headings Added, Changed, Fixed and Removed, in that
  order. Leave out a heading that has no lines.
- No trailing period, and no code formatting. Keep each line short enough to
  read in one glance.
- Example:
  ```
  Changed
  -Increased dog whistle cooldown to 35 seconds from 10
  -Changed Gray Spider spider carapace drop to 15% 1-4 from 20% 2-4

  Fixed
  -Fixed Mob Arena rewards not showing up after a reload
  ```
- When asked to write patch notes, use the commit messages for the same
  change as the starting point, then remove any lines that a player can't
  notice.
- Start each release section in `PATCHNOTES.md` with a bold header: the mod
  version, the Minecraft version, and the date, such as
  `**Succor Stadiums 1.0.0 for Minecraft 26.2 (2026-12-20)**`. The mod version
  is `mod_version` in `gradle.properties`, without the `+26.4` part.
- Merge commits that change the same thing into one line. Only the final
  values appear, not each tweak along the way.
- Leave out changes that were undone before release, even if their commits
  are still in the history.
- Put anything that affects existing worlds, saved data or config files under
  a `Heads up` heading at the top of the notes, so players see it first.
- For stat changes, show the new value first and the old value second, and
  use the same numbers in in-game tooltips.
- Don't use internal or modding terms in patch notes: Mixin, datagen,
  registry, mixin, and similar. Use the name a player sees in game.
- Keep the tone plain and present tense. No exclamation marks, no "we", and
  no marketing words.
- Use one spelling for each item, mob, block and trade name everywhere. When
  you add a new one, use the exact name the game shows.
- For config changes, name the option exactly as it appears in the config
  file, and give its default value.
- Patch notes live in `PATCHNOTES.md` at the repo root. When a player-visible
  change is made, add its patch note line under **Unreleased** in the same
  change, and commit it only when I ask. When a version ships, rename **Unreleased** to that version's
  header and add a new empty **Unreleased** section above it.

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
