# Phim cổ điển · Library of Congress

The catalog includes only nine titles specifically named on [Public Domain Films from the National Film Registry](https://www.loc.gov/free-to-use/public-domain-films-from-the-national-film-registry), the Library's curated Free to Use and Reuse selection. Its [rights and access statement](https://www.loc.gov/collections/selections-from-the-national-film-registry/about-this-collection/rights-and-access/) says the Library is unaware of US copyright in the collection, and reminds users that foreign laws and non-copyright rights may differ. This extension links to the Library's own digital copies; no movies, subtitles, or audio are bundled. Credit: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division.

All nine exact media paths returned HTTP 200 with Content-Type video/mp4 and Accept-Ranges: bytes on a HEAD request; a separate bounded GET for bytes 0–127 returned HTTP 206 and valid MP4 ftyp headers on each URL, without redirects. Tested 2026-12-28 UTC. Original cdn.loc.gov addresses redirect cross-origin to tile.loc.gov, so chap uses the final verified direct HTTPS location. Item records and the full collection are visible via the official page. The metadata is a rights-vetted static subset rather than a live scrape of the mixed-rights screening room. Source descriptions are brief original Vietnamese descriptions; no external reviews or descriptions copied. Several archive files are large (hundreds of MB to multiple GB) so prefer Wi-Fi. No claim of captions or translated dialogue.

## Records
- [The Hitch-Hiker (1953)](https://www.loc.gov/item/mbrs00047382/)
- [Under Western Stars (1938)](https://www.loc.gov/item/mbrs02023537/)
- [Within Our Gates (1920)](https://www.loc.gov/item/mbrs00046435/)
- [Popeye the Sailor Meets Sindbad the Sailor (1936)](https://www.loc.gov/item/mbrs00068306/)
- [The Memphis Belle: A Story of a Flying Fortress (1944)](https://www.loc.gov/item/mbrs00009301/)
- [Modesta (1956)](https://www.loc.gov/item/mbrs00045468/)
- [The Middleton Family at the New York World's Fair (1939)](https://www.loc.gov/item/mbrs00021068/)
- [Master Hands (1936)](https://www.loc.gov/item/mbrs02297907/)
- [Duck and Cover (1951)](https://www.loc.gov/item/mbrs01836081/)

## Cover thumbnails (v2)

The official Library of Congress Free to Use & Reuse [public-domain National Film Registry gallery](https://www.loc.gov/free-to-use/public-domain-films-from-the-national-film-registry/) directly pairs each of the nine item records with its own JPEG under `/static/portals/free-to-use/public-domain/national-film-registry/`. We use those curator-provided thumbnails (not newly created posters); `www.loc.gov` is explicitly added as an exact official image origin, while the existing `tile.loc.gov` video origin is unchanged.

Verification: direct HTTPS with redirects disabled, HTTP 206 / image/jpeg, JPEG signature from the first 32 bytes only. No video or audio content was fetched, and no image bytes are packaged. The cover field is optional; the original videos, stream URLs, episode IDs and script logic remain unchanged.

| Film ID | Thumbnail | JPEG total bytes (range header) |
|---|---|---:|
| `loc-00009301` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image7.jpg) | 8277 |
| `loc-00021068` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image4.jpg) | 6463 |
| `loc-00045468` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image5.jpg) | 12778 |
| `loc-00046435` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image13.jpg) | 5902 |
| `loc-00047382` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image11.jpg) | 4232 |
| `loc-00068306` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image2.jpg) | 9086 |
| `loc-01836081` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image10.jpg) | 6659 |
| `loc-02023537` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image9.jpg) | 5358 |
| `loc-02297907` | [Official image](https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image6.jpg) | 7483 |
