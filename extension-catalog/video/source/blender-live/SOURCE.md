# Blender Open Movies · live PeerTube

This is an independent NovelBook video extension for the producer's own public [Blender Open Movies channel](https://video.blender.org/video-channels/blender_open_movies). The channel is owned by the verified local Blender account (`blender`); its public API provides catalog, search and single-film data. No copied movie file, external streaming aggregator, login, DRM change, cookie, token, or proxy is used.

- `home` and `search`: one GET to `/api/v1/video-channels/blender_open_movies/videos`, with `start` and `count=100`. The current list is under 100 titles/100 kB and is fetched every invocation; search filters the freshly returned metadata instead of calling a separately intermittent search endpoint. No offline title table is shipped inside the ZIP. Only the local public official channel, non-live, non-NSFW full films are shown.
- `detail`: one fresh GET `/api/v1/videos/{uuid}`, revalidating the source/account/channel/rights; no local film cache. `toc` constructs the one complete-film entry from the id after detail has been validated by the app, avoiding an unnecessary duplicate request. `chap`: one fresh detail GET, deriving streams from `files` and `streamingPlaylists` in the official response. Prefer authentic adaptive HLS with a lightweight rendition, then 480p/360p/240p MP4 when available, rather than automatically forcing a full-resolution archival file. Actual choices depend on the live API.
- Only HTTPS `video.blender.org` is declared; remote federation, embedded players, music-only tracks, unrelated sample URLs, or different-origin redirects are not used. API offers MP4/HLS, and NovelBook itself revalidates all redirects and media segment hosts. A media transfer can still be slow on a real connection, and network or upstream availability is not guaranteed.
- UUIDs are stable source identifiers, not filenames or signed URLs. No poster/description snapshots are included. The original film's full credits are not cut; author/source/license information is included in the returned title description. No automatic subtitle translation.

## Rights

New items with explicit local PeerTube license CC BY or CC BY-SA can appear automatically. Several already released official films have the API license field `Unknown`, but the producer separately publishes their actual open-film license. `KNOWN_OPEN` in `src/site.js` is a narrowly scoped mapping from their exact official UUID to license **evidence** (not a movie list or cached data). These exceptions are not used if the API supplies a different license ID. The older film's rights were checked against the official [Blender filmography](https://studio.blender.org/films/), [licensing terms](https://studio.blender.org/terms-and-conditions/), and these producer pages:

- [Wing It!](https://studio.blender.org/projects/wing-it/pages/licensing/) CC BY 4.0.
- [Charge](https://studio.blender.org/films/charge/) an open movie, with producer [open-content policy and full film materials](https://studio.blender.org/remixing/).
- [Sprite Fright](https://studio.blender.org/projects/sprite-fright/pages/about/) Creative Commons Attribution; the released completed film, not unreleased production edits.
- [Coffee Run](https://studio.blender.org/projects/coffee-run/pages/licensing/) CC BY 4.0.
- [Elephants Dream](https://orange.blender.org/page/2/) open movie with attribution.
- [Big Buck Bunny](https://peach.blender.org/about/) CC BY 3.0 and original credit roll.
- [Tears of Steel](https://studio.blender.org/projects/tears-of-steel/) released by Blender Foundation under CC BY 3.0.
- [Sintel](https://durian.blender.org/about/) released with attribution/original credits.

All credit belongs to the Blender Foundation and relevant artists / producers. This plugin is not affiliated with or endorsed by Blender. Unverified releases, teasers, and making-of videos are not listed. License information is not a substitute for checking the original terms and local law. Source metadata and video stream are requested live from the origin.

## Live verification

The API returned 23 uploads (97,423 bytes) on the checked date; 16 passed the independent full/open-film filter. Exact NovelBook `novelbook_core.js` executed all five entry scripts against real live HTTP responses. All 16 detail and chap calls passed; each first/default stream was verified on the producer origin (13 direct MP4 ftyp/HTTP 206, 3 HLS master and rendition manifests HTTP 200; HLS URIs remained local). Search of freshly fetched metadata found Sintel, nonmatching search returned no items, invalid identifiers and episodes failed. Cloud API single detail probes varied ~2.8–9.9 s, the home response ~4–10 s and some gateway 503s were observed. Temporary verification requests retried transient gateway errors; the installed extension does not automatically retry or bypass them. Actual Android start-up latency is unmeasured.
