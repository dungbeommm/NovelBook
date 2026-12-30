# Melox player assets and background rendering

NovelBook adapts portions of [Melox playback code at e0437fb](https://github.com/Inefy-03/Melox/tree/e0437fbb91cd4792d06a48d5e85f027349112a07/app/src/main/java/com/melox/player/ui/screen/playback) by Inefy-03 and contributors, under the accompanying GPL-3.0 license. `MusicLyricRaster.kt` uses the raster masks, glow, pulse timing and reveal geometry from `LyricTextRaster.kt`, `LyricsView.kt` and `LyricRenderGeometry.kt`. The integration in `MusicWordSweep.kt` uses NovelBook's timestamps and Compose text layout. The cover transition, header inset and queue header adapt the behavior of `FullPlayerScreen.kt`, `PlayerSheetGeometry.kt` and `QueueSheet.kt` to NovelBook's existing player and overlay host.

The queue actions (`melox_queue_play_next_start.xml`, `melox_queue_play_next_end.xml`), `music_shuffle.xml` and `music_locate.xml` are Melox vectors by Inefy-03 and contributors (GPL-3.0, see LICENSE). The resource names were changed from [ic_queue_play_next_start, ic_queue_play_next_end, ic_player_shuffle and ic_locate_current_track](https://github.com/Inefy-03/Melox/tree/HEAD/app/src/main/res/drawable). The player interactions, timed lyric rendering and queue behavior refer to the [Melox playback UI](https://github.com/Inefy-03/Melox/tree/HEAD/app/src/main/java/com/melox/player/ui/screen/playback).

The `app/src/main/res/drawable/melox_player_*.xml` vector assets come from Melox by Inefy-03 and contributors, from revision `db74e8918d9a8868dc1242be6819ab73a832985c` of the Melox fork. The XML assets are unchanged, with renamed resource files. The accompanying LICENSE contains the Melox GPLv3 terms for these assets.

[Melox drawable source](https://github.com/tuankietcom3130-lgtm/Melox/tree/db74e8918d9a8868dc1242be6819ab73a832985c/app/src/main/res/drawable)

The Dynamic Flow renderer, noise shader, and box blur are adapted from Melox by Inefy-03 and contributors (GPL-3.0), revision [4febe28](https://github.com/Inefy-03/Melox/tree/4febe28c7097589bd6defb500142d7b0e916d9a5). The blurred player background uses that revision's color and motion parameters. See the accompanying LICENSE.

- [Dynamic Flow and blurred artwork source](https://github.com/Inefy-03/Melox/tree/4febe28c7097589bd6defb500142d7b0e916d9a5/app/src/main/java/com/melox/player/ui/component/playback)
