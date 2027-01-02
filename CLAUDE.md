# Succor Stadiums: instructions for Claude

A Fabric mod for Minecraft 26.4. I work on it on Windows and on a MacBook,
so these rules apply on both.

## How to talk to me
- I'm learning modding. With each change, briefly explain what it does and
  why, in plain language (the Fabric/Minecraft idea behind it).
- Help me write commit messages, changelog entries and code comments.

## Describing changes: new value first
Always put what we are changing it TO first, and what it was FROM second.
This applies to commit messages, summaries, the changelog and comments.

- Good: `-Changed Gray Spider spider carapace drop to 15% 1-4 from 20% 2-4`
- Bad:  `-Changed Gray Spider spider carapace drop from 20% 2-4 to 15% 1-4`

## Git: commit and push only when asked
- Never commit or push on your own. Make the change, leave it uncommitted,
  and wait for me to ask for a commit or a push.
- Finishing a change does not count as asking for a commit. Changelog and
  commit rules below apply only once I ask for the commit.

## Commit messages
- One line per change, starting with `-` and a verb:
  `-Increased dog whistle cooldown to 35 seconds from 10`
- Name the thing being changed (item, mob, trade) so the message makes sense
  on its own in the changelog.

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

## Changelog
- The changelog lives in `CHANGELOG.md` at the repo root. It follows
  [Keep a Changelog](https://keepachangelog.com/en/1.0.0/).
- Write for players, not for developers. Say what a player will see or feel
  in game, not how the code changed.
- Leave out changes a player can't notice: import sorting, comment edits,
  refactors, renames, datagen plumbing and code cleanup. Keep those in commit
  messages only.
- One line per change, starting with `- ` (dash then a space). The space
  makes each line a bullet in Markdown, so the lines don't run together when
  rendered.
- Don't start a line with a verb such as Added, Changed or Fixed, because the
  heading above it already says that. Start with the thing itself and a
  capital letter. Commit messages still start with a verb.
- New value first, old value second (see "new value first" above).
- Name items, mobs, blocks and trades the way the game shows them
  (the in-game name, such as "Gray Spider"), not the internal ID
  (`gray_spider`).
- Put numbers and units in the line: seconds, percent, hearts, blocks.
  Write `35 seconds`, not `35s`.
- Group lines under these headings, in this order, with a blank line before
  and after each heading. Leave out a heading that has no lines.
  1. `### Added`: new features
  2. `### Changed`: changes to something that already exists
  3. `### Fixed`: bug fixes
  4. `### Removed`: things that are gone
  5. `### Deprecated`: things that will be removed in a later version
- Always list deprecations, removals and anything that breaks, even if
  nothing else is listed.
- No trailing period, and no code formatting. Keep each line short enough to
  read in one glance.
- Example:
  ```
  ### Changed

  - Dog whistle cooldown to 35 seconds from 10
  - Gray Spider spider carapace drop to 15% 1-4 from 20% 2-4

  ### Fixed

  - Mob Arena rewards not showing up after a reload
  ```
- When asked to write changelog entries, use the commit messages for the same
  change as the starting point, then drop the verbs and remove any lines that
  a player can't notice.
- Start each release section with a header holding the mod version and the
  release date (year-month-day), such as `## [2.0.0] - 2026-12-30`. The mod
  version is `mod_version` in `gradle.properties`, without the `+26.4` part.
- Every released version gets a section, with the newest at the top.
- Make each version header a link: at the bottom of the file, keep one line
  per version, newest first, that compares it with the version before it. The
  first version links to its release tag instead. Git tags look like
  `v2.0.0+26.4`, and the `+` is written `%2B` in links:
  ```
  [unreleased]: https://github.com/AlekAlek0/Succor-Stadiums/compare/v2.0.0%2B26.4...HEAD
  [2.0.0]: https://github.com/AlekAlek0/Succor-Stadiums/releases/tag/v2.0.0%2B26.4
  ```
- If a release is pulled because of a serious bug, keep its section and add
  `[YANKED]` to its header, such as `## [2.0.0] - 2026-12-30 [YANKED]`.
- Merge commits that change the same thing into one line. Only the final
  values appear, not each tweak along the way.
- Leave out changes that were undone before release, even if their commits
  are still in the history.
- Put warnings about existing worlds, saved data or config files, such as
  backing up worlds, only in the GitHub release notes, under a `**Heads up**`
  heading above the changes. Leave them out of `CHANGELOG.md`.
- GitHub release notes use the same layout as `CHANGELOG.md`: the linked
  version header with its date, then `**Heads up**` if there is a warning,
  then the `###` headings with the same lines. Put the version's link line at
  the bottom so the header is clickable. Optional mods, such as Mod Menu and
  JEI, go as the last line under `### Changed`, only in the release notes.
- For stat changes, show the new value first and the old value second, and
  use the same numbers in in-game tooltips.
- Don't use internal or modding terms in the changelog: Mixin, datagen,
  registry, mixin, and similar. Use the name a player sees in game.
- Keep the tone plain and present tense. No exclamation marks, no "we", and
  no marketing words.
- Use one spelling for each item, mob, block and trade name everywhere. When
  you add a new one, use the exact name the game shows.
- For config changes, name the option exactly as it appears in the config
  file, and give its default value.
- When a player-visible change is made, add its line under `## [Unreleased]`
  in the same change, and commit it only when I ask. When a version ships,
  rename `## [Unreleased]` to that version's header and add a new empty
  `## [Unreleased]` section above it. Update the links at the bottom too.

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
