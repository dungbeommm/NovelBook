# Phim câm kinh điển – source and rights

The extension only links to six public-domain early film editions held by the Internet Archive; no video/audio payload is redistributed. Each title has explicit Public Domain or Public Domain Mark metadata and silent audio status, was released long before 1929, and the exact MP4 files were verified on 2026-12-28/29 (UTC/local). HEAD returned HTTP 200, `video/mp4`, and `Accept-Ranges: bytes` directly on the declared storage host; byte range GET returned HTTP 206. Each actual MP4's complete `moov` metadata parsed successfully with `vide` track only, H.264 `avc1` sample entry, and no sound track. No modern scores; one candidate with sound was rejected. Storage server URLs are curated snapshots; if Archive migrates a storage server, update the extension's allowed hosts/URLs (preserving film IDs). Device playback not tested.

| Film | Internet Archive item/license | Exact MP4 |
|---|---|---|
| The General (1926) | [Public Domain](https://archive.org/metadata/The_General_Buster_Keaton) | `https://dn800209.us.archive.org/0/items/The_General_Buster_Keaton/The_General.mp4` |
| The Frozen North (1922) | [Public Domain](https://archive.org/metadata/The_Frozen_North) | `https://dn800301.us.archive.org/0/items/The_Frozen_North/The_Frozen_North_512kb.mp4` |
| The Paleface (1922) | [Public Domain](https://archive.org/metadata/ThePaleface) | `https://dn800306.us.archive.org/0/items/ThePaleface/The_Paleface_512kb.mp4` |
| The Black Imp (1905) | [Public Domain](https://archive.org/metadata/The_Black_Imp) | `https://dn801204.us.archive.org/0/items/The_Black_Imp/The_Black_Imp.mp4` |
| Le vitrail diabolique (1911) | [Public Domain](https://archive.org/metadata/The_Diabolical_Church_Window) | `https://dn801209.us.archive.org/0/items/The_Diabolical_Church_Window/The_Diabolical_Church_Window.mp4` |
| A Muddy Romance (1913) | [Public Domain Mark 1.0](https://archive.org/metadata/AMuddyRomance1913) | `https://dn800308.us.archive.org/0/items/AMuddyRomance1913/AMuddyRomance.mp4` |

Original Internet Archive metadata license links for the first five: `http://creativecommons.org/licenses/publicdomain/`; sixth: `http://creativecommons.org/publicdomain/mark/1.0/`. The metadata title/creator and descriptions were used as factual references; descriptions in the plugin are original concise Vietnamese summaries. No user login or cookies.

## Cover thumbnails (v2)

The official Internet Archive item metadata endpoint (`https://archive.org/metadata/{identifier}`) lists the generated `__ia_thumb.jpg` file for each of the six existing curated public-domain silent film editions (the source metadata explicitly declares Public Domain or Public Domain Mark). The cover URL uses the same exact pinned archive storage host and item directory as each existing film; no new origins, fabricated artwork, or metadata guessing.

Verification: direct HTTPS with redirects disabled, HTTP 206 / image/jpeg, JPEG signature from the first 32 bytes only. No video or audio content was fetched, and no image bytes are packaged. The cover field is optional; the original videos, stream URLs, episode IDs and script logic remain unchanged.

| Film ID | Thumbnail | JPEG total bytes (range header) |
|---|---|---:|
| `a-muddy-romance-1913` | [Official image](https://dn800308.us.archive.org/0/items/AMuddyRomance1913/__ia_thumb.jpg) | 7488 |
| `church-window-1911` | [Official image](https://dn801209.us.archive.org/0/items/The_Diabolical_Church_Window/__ia_thumb.jpg) | 9361 |
| `the-black-imp-1905` | [Official image](https://dn801204.us.archive.org/0/items/The_Black_Imp/__ia_thumb.jpg) | 6079 |
| `the-frozen-north-1922` | [Official image](https://dn800301.us.archive.org/0/items/The_Frozen_North/__ia_thumb.jpg) | 7351 |
| `the-general-1926` | [Official image](https://dn800209.us.archive.org/0/items/The_General_Buster_Keaton/__ia_thumb.jpg) | 9633 |
| `the-paleface-1922` | [Official image](https://dn800306.us.archive.org/0/items/ThePaleface/__ia_thumb.jpg) | 3161 |
