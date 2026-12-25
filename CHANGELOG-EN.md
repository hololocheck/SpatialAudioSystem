# Changelog

> Japanese version: [CHANGELOG.md](CHANGELOG.md)

## [Unreleased]

### Added

- The Sound Handy can be crafted (1 ender pearl, 4 iron ingots, 1 redstone dust, 1 note block).

### Changed

- The in-game wiki is rewritten: short pages that say what to do and under which conditions (English and Japanese). Statements that did not match the mod are corrected.

### Fixed

- A right-click with the Sound Handy on one of your Playback Devices now chooses that device, as its tooltip says. Until now it opened the device's screen. On someone else's device it says that the device is not yours, and no screen opens. In range mode the device's own block can be a corner of the range too.
- In a small window (such as the size the game first opens with), the top of the Sound Handy - its title and × - was above the window's edge. All of it shows now.
- The Sound Handy and its mini HUD, moved in a large window, could stay outside a smaller one. They stay inside now.
- In a small window too, the Sound Handy can be taken by its title in "Layout adjust".

## [1.2.4] - 2026-12-24

### Changed

- **Manta 2.98.0** (embedded Manta updated, required range `[2.98.0,3)`). Update TSU to 1.2.6 at the same time (TSU 1.2.6 embeds the same Manta).
  - Opening the same screen again and a change of what is shown take less work.
  - So that screens draw fast from the first one on, some preparation is now done in the spare time after the game starts. The loading bar can therefore stop for about half a second at the end of the start-up loading screen, and the CPU can be busier for a while after the start. To turn this preparation off, put an empty file named `manta-narwhal-warm.off` in the game's `config` folder and restart.

## [1.2.3] - 2026-12-23

Not released on its own; everything below comes with 1.2.4.

### Changed

- **Manta 2.97.1** (embedded Manta updated, required range `[2.97.1,3)`).
  - Manta keeps the parts of a screen that have not changed and redraws only the parts that have.
  - If a screen is drawn wrongly, put an empty file named `manta-narwhal.off` in the game's `config` folder and restart: Manta then draws the way it did before.
  - Most errors thrown while a screen is drawn now stop that screen alone instead of closing the game (not while `manta-narwhal.off` is in place).

### Fixed

- The game could close at the title screen on PCs where the child processes of the bundled video runtime (CEF) cannot start. Manta tests one first; if it cannot start, video is unavailable and the game carries on.
- If the game is cut off while the video runtime is running (a crash that leaves no Minecraft crash report, or the game being killed), video uses software rendering from the next start on, and if that is cut off too, the runtime is not started until a video is shown. `-Dmanta.video.cef=gpu` goes back to the GPU.
- With both SAS and TSU installed, a hint on one mod's screen could show the other mod's wording.
- Manta's Markdown editor and memo screens were partly in English in Chinese (zh_cn, zh_hk, zh_tw).
- Markdown with a very long run of blank lines, spaces or brackets could take a second or more to load.
- OpenGL errors ("is not a valid texture name") in the log after some screens were closed.

## [1.2.2] - 2026-11-12

### Changed

- **Manta 2.95.1** (embedded Manta updated, required range `[2.95.1,3)`). Update TSU at the same time (TSU 1.2.2 embeds the same Manta).

### Fixed

- A Markdown table whose separator line (`|---|---|`) has very many columns (several hundred or more) failed to load with a StackOverflowError (a Manta fix).

## [1.2.1] - 2026-11-12

### Changed

- **Manta 2.95.0** (embedded Manta updated, required range `[2.95.0,3)`). The wiki's video cards start, play and show captions better:
  - The video runtime (extracting and starting CEF) gets ready while the title screen is up, so a video shows at once even when the wiki is opened right after joining a world. While it is getting ready or loading, the card shows a loading screen with a progress bar (a video that cannot be played shows YouTube's message).
  - A wiki video card draws Manta's own control bar (play/pause, seek bar, time, captions, mute) instead of YouTube's; it goes the moment the pointer leaves the video, and its seek bar can be dragged.
  - Captions are off at first. The bar's CC turns them on; where the video has none in the game's language, its English captions are shown auto-translated.
  - In the panel opened with "Open as Panel", YouTube's progress bar can be dragged.
  Update TSU at the same time (TSU 1.2.1 embeds the same Manta).
- Range outlines no longer look through every block entity around the player each frame (drawing is lighter where other mods' machines are many).

### Fixed

- The first video opened could take a while to show its picture, or not show it until it was pressed.

## [1.2.0] - 2026-11-11

### Changed

- **Manta 2.94.0 (Manta 7.1)** (embedded Manta updated, required range `[2.94.0,3)`). The CEF runtime (Chromium Embedded Framework 122) that plays in-game videos is now **bundled in the jar** and extracted to `<game folder>/mcss-chrome-native` the first time a video plays. Nothing is downloaded, and the jar contains **no executable (.exe)**: CEF's child processes are started by the Java that runs the game (`java.exe` / `javaw.exe`), which loads the bundled DLLs — in Task Manager they show up as Java processes. The jar is now about 140 MB. Videos that need DRM (Widevine) and pop-up windows opened from links inside a video do not open.
  Update TSU at the same time (TSU 1.2.0 embeds the same Manta).
- **F1 hints** read as natural Japanese, and what nine of them said was corrected against the code; English and Chinese say what the code does too.
- UI labels, playlist counts and tooltips are drawn with Manta's raster font. Scrollbar thumbs can be grabbed and dragged.

### Added

- **Chinese UI**: zh_cn, with zh_hk / zh_tw converted from it.
- **Wiki**: a Videos page with the SAS guide (English, Japanese and Chinese).

### Fixed

- The recording device's screen shows a picked or cleared file at once.
- `/clone ... move` moves a playback or recording device's contents instead of doubling them.
- A memory device's medium keeps its length with its sound (on clear, and on a rewrite that cannot be timed).
- A late listener who has played a sound before hears it without a transfer.
- In the schedule popup, releasing a running quick-craft goes through.

### Internal

- Network version 1.8. **Older clients are refused at login** — update the client and the server together.

## [1.1.0] - 2026-09-05

### Changed

- **Manta 2.5.0** (embedded Manta updated to 2.5.0, required range `[2.5.0,3)`; 2.2.0 draws UI text with Manta's own raster at the on-screen pixel size on whole pixels, and 2.5.0 draws tooltips, HUDs and wiki pages the same way).
  Update the other BelugaLab mods (TSU 1.1.0 / ASC 1.2.0) at the same time: a build that embeds Manta 1.x requires `[1.1.74,2)`, and the two required ranges cannot both be satisfied by one Manta.
  Since Manta 2.1, on Windows the UI text is drawn with the system's own fonts (Yu Gothic, Microsoft YaHei, Segoe UI and others; nothing is redistributed) and stays sharp when scaled. `/manta font off` returns to the previous font.

### Added

- **Sound Handy** (new item): a remote for your own Playback Devices. Right-click a device to target it; right-click elsewhere for the handy screen (a small panel in the bottom-right: the list of your devices, and a device page opened by clicking a row).
  Shift + wheel walks through the devices, the middle button plays / stops the target, **Shift + R** shows and edits the target's range board from where you stand, **Shift + H** outlines the target through blocks.
  A mini HUD in the bottom-left names the target, the medium it holds (an icon coloured by format, and the file name), its state, its range and whether the highlight is on; the rows slide when the target changes.
  Test playback from the handy is heard by you alone, where you stand. Playing, stopping and range editing apply to the holder's own devices only.
- **Device names**: name a Playback Device from its screen or from the handy. The name is kept in the device and shown in the handy's list and mini HUD.
- **Wiki**: a Sound Handy page (English and Japanese; six pages in all).
- **Every sound reaches a player who arrives late, from the sound's current position.**
  One-shots are now delivered on joining, on arriving from another dimension, and on walking into range, just like ∞ sounds.
  The listener starts at the position the sound has reached (their own download time is accounted for).
  Listeners who were present from the start are behind that position by their own initial download, so a late arrival can be ahead of them by that much.
  A player who arrives within range after the sound has ended hears nothing, and the sound is retired.
- **∞ button for normal playback** (right of play/stop): the medium in the single slot repeats until stopped.
  Toggling it while playing takes effect on the sound that is playing: OFF lets each listener finish the current pass, ON restarts it as endless.
- The schedule ON/OFF toggle moved into the schedule screen's button row (the main-screen toggle is gone).
- The range-board slot, attenuation, range display and schedule button now share one row.
- **Redstone output**: the red redstone button on the device screen opens up to sixteen rules tying redstone to playback.
  "While playing" outputs for as long as the device plays (a lamp), "On start / On stop / On end" pulse after a delay.
  Power (1-15), delay (0.5 s steps, up to 30 s) and pulse length (0.1 s steps, up to 5 s) are all set by wheel. Overlapping rules output the strongest, as weak power on every face (dust, lamps and repeaters touching the device; not through solid blocks).
  A rule's "Entry" narrows it to one schedule entry (#1-#16); "Any" reacts to whatever plays, the single medium included.
- **Sixteen schedule entries** (six before). The schedule and redstone screens show six rows at a time; the wheel and a scrollbar move through the rest.
  Each row's × became a **stop** button; deleting an entry moved to the **trash can** right of its media slot (the medium comes back to you).
- Turning the schedule on hands the medium left in the single-play slot back to your inventory (or drops it at your feet when it does not fit).
  The default is no rules and output off, so existing devices are unchanged. The device's own output feeding back through adjacent dust does not restart playback.
- **Playback range preset**: without a range board, hover the "Playback range" row on the device screen and scroll to set 1-64 blocks.
  A newly placed device starts at 64 blocks (the jukebox's range); existing devices keep their saved value.
  While a board is inserted its range applies and the row reads "set by the range board". A change takes effect from the next start.
  A range board with corners set but per-face distances never edited used to borrow the device's range for all six faces; it now uses the board's default of 8 blocks.

### Fixed

- The single slot's ∞ playback stopped after 10 minutes (it reached the runaway safety timeout).
- A redstone pulse into an empty slot silently disarmed a running schedule's ∞ entry.
- Removing the medium during ∞ playback left the sound running.
- The range board tooltip and the upload failure messages were English-only.
- A late arrival heard the sound about 7 seconds behind the players present from the start (live test, 2026-09-02).
  The arrival time is now taken when the packet is received, not when the main thread -- stalled while a joining player's terrain loads -- gets to it,
  and the time spent decoding the part being skipped is skipped as well.

### Internal

- Network version 1.5 (`client_play_audio` carries a start offset and a synchronised flag; `client_set_loop` and `catchup_report` added). Older clients are refused at login.
- The server log `SAS-CatchUp` records the start position each client actually applied (the final value, as the first audible byte is written, or once when the line closes if none was reached; the `SAS-Delivery` sweep line shows the tick-derived offset beside the wall-clock `wallMs`).

## [1.0.6] - 2026-08-29

### Added

- **Endless playback (∞)**
  Scroll a schedule entry's play count one step past 10 and it becomes **∞**, which plays until
  you stop it — for continuous ambience such as fluorescent hum, ventilation or machinery, held
  for as long as the server is up. The loop runs on each client, on audio it already holds, so
  **repeating costs no further network traffic** (the file transfers once per listener). The loop
  is restored automatically after a server restart or a chunk reload. An entry set to ∞ is the
  last thing that device plays: the schedule does not advance past it.
- **Players who arrive later now hear an endless sound that is already playing**
  Joining a server, arriving from another dimension, or simply walking into range all start an
  ∞ sound for you, **provided you are somewhere it can be heard**. Players outside the audible
  region are not sent it, so nothing is transferred for a sound nobody could hear.

  (In 1.0.6 this applied to ∞ sounds only. 1.1.0 extends it to one-shots, started from the sound's current position — see below.)
- **`SasApi.playAudio(..., boolean loop)`** added to the public API. The existing five-argument
  form is unchanged and behaves as `loop = false`.

### Bug Fixes

- **Fixed players who joined during playback hearing nothing**
  Audio was sent only to the players who were online at the instant a sound started, and there
  was no path that sent it to anyone afterwards. Players who joined, or who arrived from another
  dimension, received neither the metadata nor the audio, and the failure was silence rather
  than an error, so it was invisible from every other client.
- **Fixed a schedule stopping permanently on an empty server**
  The only thing that advanced a sequence was the end-of-playback report, which is sent by a
  client. With nobody online no report ever arrived and the sequence stayed where it was. The
  block entity's own timeout reset the device without telling the sequence, so the one path that
  could have recovered it did not. Endless playback does not depend on that round trip at all.

### Internal

- The client's volume calculation and the server's range check are now one implementation
  (`SpatialGain`). Two copies would drift into either shipping audio to someone who hears
  silence, or leaving a player inside an audible box with nothing playing — neither of which
  raises an error, so the disagreement is made structurally impossible instead.
- A playback session now records what is playing where and who has not yet been sent it.
- Added `SpatialGainTest`, `PlaybackLoopTest` and delivery coverage in
  `PlaybackSessionRegistryTest`, with mutation controls in `scripts/playback.mutation.py`.

## [1.0.5] - 2026-08-01

### Major Changes

- **Every screen rebuilt on Manta UI**
  The Playback Device and Memory Device screens are now rendered through the BelugaExperience design workflow on the Manta UI runtime. The old GUI textures have been removed.
- **Manta is bundled in the jar (jar-in-jar)**
  Manta 1.1.12 ships embedded and is declared a required dependency. You do not need to install Manta separately.

### Added

- **♪ Schedule (playlist)**
  An editor for playing several recording media in order from a Playback Device. Up to 6 entries, each repeating 1–10 times. Drag a medium from your inventory onto a row's slot, or shift-click to drop it into the first free row. Reorder with ▲ / ▼, preview a row with its ▶, remove it with ✕ (the medium is handed back). **▶ Play All** runs the sequence; the row currently sounding is outlined and the outline moves along as it advances. Change a play count by hovering it and scrolling.
- **In-game wiki**
  The **📖** button on any screen opens the page for that screen. With hints on, hovering an element and pressing **F1** jumps straight to that feature's page. Five pages, in English and Japanese.
- **Hint mode**
  A toggle in the top-right of each screen. With it on, hovering an element shows its description in the lower left.
- **Cover art (jacket) display**
  Artwork embedded in an audio file is shown on the Memory Device and Playback Device screens. JPEG jackets decode through Manta's image decoder.
- **Access mode (public / private)**
  The first player to open a device becomes its owner. The face icon switches between public (green) and private (red); while private, nobody but the owner can open it.
- **Range Board HUD**
  Holding the board shows a HUD at the bottom of the screen. **Alt + wheel** cycles the mode; **Ctrl or Shift + wheel** adjusts the current mode's value (outside Normal range mode). The wheel has a 180 ms cooldown so one flick does not fire repeatedly.
- **Recording error feedback**
  Write failures on the Memory Device are now surfaced on screen.

### Bug Fixes

- **Fixed world assets from 1.0.3 or earlier not being recognized**
  The 1.0.4 rename changed only the namespace, so blocks in chunks, items in inventories, block entity types, menus, and the data components carrying the audio id all still named a mod that no longer existed. Registry aliases now map the legacy id (`stationsoundsystem`) onto the current one, and `AudioStorage` falls back to the old directory (`<world>/stationsoundsystem_audio/`). **Recording media, playback devices, and range boards from 1.0.3 or earlier work as-is** — the 1.0.4 note about needing a fresh world no longer applies.

### Improvements

- Added a playback session registry and scheduler, centralising playback start / stop / completion notification.
- Added playback timeout handling.
- Hardened input validation on playlist command packets.
- General hardening across audio storage, networking, and audio processing.
- Replaced control glyphs with Manta icons.
- Added a unit test suite (52 tests).

## [1.0.4] - 2026-05-05

### Major Change (Mod rename / ID change)

- **Renamed from "Station Sound System" to "Spatial Audio System"**
  Repositioned as a general-purpose spatial audio playback mod rather than a railway-station-specific mod.
  - Mod ID: `stationsoundsystem` → `spatialaudiosystem`
  - Display name: `Station Sound System` → `Spatial Audio System`
  - Java root package: `com.example.stationsoundsystem` → `com.spatialaudiosystem`
  - Main class: `StationSoundSystem` → `SpatialAudioSystem`
  - Resource locations (`assets/`, `data/`) and the GitHub repository have been renamed accordingly.
  - **Recording media, playback devices, and range boards from 1.0.3 or earlier are not recognized in worlds upgraded to 1.0.4. Either start a new world or replace the affected items / blocks.**

### Public API for Integration (for addon mods)

- **New package `belugalab.sas.api`** added as a stable API surface that will not be repackaged across versions. Internal package `com.spatialaudiosystem.*` is subject to repackaging, so addon mods must always reference the `belugalab.sas.api` package.
- **`belugalab.sas.api.SasApi`** — facade class
  - `isInstalled` — whether SAS is loaded
  - `isRecordingMedium`, `isRangeBoard` — item type checks
  - `hasAudio`, `getAudioFileName`, `getAudioFormat`, `getAudioId` — recording medium metadata
  - `hasRange`, `getRangePos1`, `getRangePos2`, `getAttenuationRanges` — range board metadata
  - `loadAudio`, `loadAudioFromMedium` — server-side audio binary loading
  - `playAudio` — server-side broadcast playback
  - `stopAudio` — stop playback at a position
- **`belugalab.sas.api.PlaybackEndedEvent`** (NeoForge event)
  - Fired when playback finishes. Mods implementing chained / sequential playback can hook this without polling.
  - The handler in `PlaybackControlPayload` also posts this event on stop notifications, so it covers `playAudio` calls that bypass `PlaybackDeviceBlockEntity` (e.g. addon-driven dynamic playback).

### Bug Fixes

- **Fixed audio continuing to play on the title screen after leaving a world**
  Added a new `ClientLifecycleHandler` that subscribes to `ClientPlayerNetworkEvent.LoggingOut` and `LevelEvent.Unload`, calling `AudioManager.stopAll()` on either event. In-flight `ClientAudioChunkPayload` chunk sessions are also cleared, so leftover sessions do not bleed into a subsequent login.

## [1.0.3] - 2026-03-23

### Major Changes

- **Implemented chunked audio data transfer**
  Both upload (Client→Server) and playback broadcast (Server→Client) now split audio data into 500 KB chunks. This avoids NeoForge's per-packet size limit (about 1 MB), so large audio files no longer kick the client. Maximum file size raised to 10 MB.

### Improvements

- **Chunk transfer session timeout**
  Incomplete upload / download sessions are auto-discarded after 30 seconds, preventing memory leaks on disconnect.

- **`ClientNotifyPayload` made optional**
  Connection is no longer rejected when the server and client mod versions differ.

- **Lite-inventory construction is now automated**
  `getUpdateTag()`'s component copy switched from a manual list to `copy() + remove(AUDIO_DATA)`, so newly added components no longer get accidentally omitted.

- **Range board notification messages moved to HUD**
  Coordinate set / clear messages are shown below the item name instead of the action bar, eliminating overlap with the panel UI.

### Bug Fixes

- **Fixed the kick when writing large audio files**
  Sending a single audio file larger than the per-packet size limit kicked the client; this has been fixed.

- **Fixed all players being kicked when playing back large audio files**
  The same packet size overflow occurred during server-to-client playback broadcast and has been fixed.

## [1.0.2] - 2026-03-22

### Major Changes

- **Audio data storage migrated to a file-based scheme**
  Audio data is now decoupled from `ItemStack` data components and stored as world data on the server side, in `<world>/stationsoundsystem_audio/<uuid>.audio`. Each `ItemStack` only carries a UUID reference (`AUDIO_ID`), fundamentally resolving data corruption that previously occurred during network sync or creative-mode operations. Recording media from older versions are auto-migrated on first playback.

### Improvements

- **Mod icon added**
  The playback device icon now appears in the mod list.

- **Range board panel localized to Japanese**
  Mode names changed to "通常範囲指定" / "減衰率設定" / "下向き設定". Direction names and descriptions are also localized. Long mode names are now scaled to fit within the panel.

- **Long-range selection on range boards**
  Blocks up to 64 blocks away can now be selected via right-click, even outside arm reach.

- **Range board follow-preview animation**
  When only Pos1 is set, Pos2 now smoothly follows the player's cursor as a preview. Both points unset also shows a 1-block preview box at the cursor.

### Bug Fixes

- **Audio data corruption on version upgrade fundamentally fixed**
  By migrating audio data to file-based storage, the path no longer goes through `ItemStack` network sync, so corruption from creative-mode or container operations no longer occurs.

- **Fixed the bug where audio could play out of range when joining a world**
  Gain updates are now performed per frame from the render thread.

## [1.0.1] - 2026-03-12

### Bug Fixes

- **Fixed attenuation mode being non-functional**
  The background audio thread accessed `ClientLevel`'s player list in a non-thread-safe way, causing `ConcurrentModificationException` to be silently caught internally so the gain stayed at 1.0 (full volume) at all times. Player coordinates are now cached from the main thread per frame, and the audio thread reads from that cache.

- **Improved attenuation gain update timing (fixes the brief full-volume burst when stepping out of the orange box)**
  Previously the audio thread only updated gain every ~260 ms, so leaving the range region briefly played at full volume. Gain updates now happen on the render thread (~60 fps) for a much faster response.

- **Fixed attenuation not applying to other players' playback**
  Thanks to the gain timing fix above, attenuation now correctly applies to playbacks initiated from a recording medium written by another player.

- **Fixed audio not playing on redstone input**
  During the multiplayer refactor, the packet-send path inside `startPlayback()` was lost. The rising edge now correctly broadcasts the playback packet to all clients.

- **Fixed audio data corruption on recording media**
  A creative-mode item-slot sync packet could overwrite real server-side data with a client-side placeholder; this has been fixed. A validation step now skips playback if invalid data is detected.

- **Fixed other clients' audio not stopping when the playback device is destroyed**
  When a playback device is destroyed, `ClientStopAudioPayload` is now broadcast to all players.
