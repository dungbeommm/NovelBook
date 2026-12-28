# NASA · Phim tư liệu vũ trụ

NASA is the source; this independently maintained extension is not endorsed by NASA. Uses the direct, publicly hosted NASA files; does not rehost video, trademarks or logos.

NASA [Image and Media Usage Guidelines](https://www.nasa.gov/nasa-brand-center/images-and-media/) describe NASA-created media as generally not subject to copyright in the US and available for informational purposes, with restrictions concerning protected third-party content and endorsement. Only NASA-credited records (NASA or GRC) were selected from the official metadata API; records with third-party notices were excluded.

Official catalog records:

- Apollo 11: The Eagle Has Landed (1969) — https://images.nasa.gov/details/KSC-19690716-MH-NAS01-0001-The_Flight_of_Apollo_11_The_Eagle_Has_Landed_HS_from_Film_JSC-DVC_1928
- Apollo 12: Pinpoint for Science (1969) — https://images.nasa.gov/details/KSC-1969-MH-NAS01-0001-Apollo_12_Pinpoint_for_Science-B_425
- Apollo 11: Tư liệu lịch sử — https://images.nasa.gov/details/KSC-19690716-MH-NAS01-0001-Apollo_11_Historical_Footage_and_Broll-DVC_1560
- Apollo 11: Trước giờ phóng — https://images.nasa.gov/details/KSC-19690716-MH-NAS01-0001-Apollo_11_Breakfast_C7Exit_Convoy_WhiteRmHatchClosing_Launch-HM_0083
- Apollo 11: Trung tâm điều khiển — https://images.nasa.gov/details/KSC-19690716-MH-NAS01-0001-Apollo_11_Mission_Control_Center_Film_Rolls1
- Apollo: Saturn V và bệ phóng 39A — https://images.nasa.gov/details/KSC-1960s-MH-NAS01-0001-Apollo_Saturn_V_Crawler%2C_VAB_Pad_Film_To_Tape
- Skylab: Thử nghiệm cháy trong vi trọng lực — https://images.nasa.gov/details/GRC-2022-CM-0138

Test: each mobile and small MP4 returned HTTP 206 video/mp4, exact URL without redirects, MP4 ftyp bytes. The two HQ films are full-length per the NASA metadata; no trailer or synthetic subtitles. Mobile MP4 header duration for Apollo 12: 1720.152s, Apollo 11 archived transfer: 2820.141s (NASA catalog lists original HQ-194 film 29:40). Both contain a near-start moov atom.

## Cover thumbnails (v2)

The official [NASA Image and Video Library asset API](https://images-api.nasa.gov/) returned one original item `~thumb.jpg` link for each of the seven curated NASA-produced films. We upgraded only the scheme in those metadata-advertised links from HTTP to HTTPS and verified the exact image URL; all use the existing `images-assets.nasa.gov` origin. These are official archival thumbnails, not fabricated film posters.

Verification: direct HTTPS with redirects disabled, HTTP 206 / image/jpeg, JPEG signature from the first 32 bytes only. No video or audio content was fetched, and no image bytes are packaged. The cover field is optional; the original videos, stream URLs, episode IDs and script logic remain unchanged.

| Film ID | Thumbnail | JPEG total bytes (range header) |
|---|---|---:|
| `apollo11-archive` | [Official image](https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-Apollo_11_Historical_Footage_and_Broll-DVC_1560/KSC-19690716-MH-NAS01-0001-Apollo_11_Historical_Footage_and_Broll-DVC_1560~thumb.jpg) | 6041 |
| `apollo11-hq194` | [Official image](https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-The_Flight_of_Apollo_11_The_Eagle_Has_Landed_HS_from_Film_JSC-DVC_1928/KSC-19690716-MH-NAS01-0001-The_Flight_of_Apollo_11_The_Eagle_Has_Landed_HS_from_Film_JSC-DVC_1928~thumb.jpg) | 5251 |
| `apollo11-launch` | [Official image](https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-Apollo_11_Breakfast_C7Exit_Convoy_WhiteRmHatchClosing_Launch-HM_0083/KSC-19690716-MH-NAS01-0001-Apollo_11_Breakfast_C7Exit_Convoy_WhiteRmHatchClosing_Launch-HM_0083~thumb.jpg) | 4206 |
| `apollo11-mission-control` | [Official image](https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-Apollo_11_Mission_Control_Center_Film_Rolls1/KSC-19690716-MH-NAS01-0001-Apollo_11_Mission_Control_Center_Film_Rolls1~thumb.jpg) | 7784 |
| `apollo12-hq197` | [Official image](https://images-assets.nasa.gov/video/KSC-1969-MH-NAS01-0001-Apollo_12_Pinpoint_for_Science-B_425/KSC-1969-MH-NAS01-0001-Apollo_12_Pinpoint_for_Science-B_425~thumb.jpg) | 3912 |
| `saturn-v` | [Official image](https://images-assets.nasa.gov/video/KSC-1960s-MH-NAS01-0001-Apollo_Saturn_V_Crawler,_VAB_Pad_Film_To_Tape/KSC-1960s-MH-NAS01-0001-Apollo_Saturn_V_Crawler,_VAB_Pad_Film_To_Tape~thumb.jpg) | 8865 |
| `skylab` | [Official image](https://images-assets.nasa.gov/video/GRC-2022-CM-0138/GRC-2022-CM-0138~thumb.jpg) | 9565 |
