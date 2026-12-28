// Curated NASA-created films: no arbitrary partner or commercial works.
var nasaFilms = [
  {
    "id": "apollo11-hq194",
    "name": "Apollo 11: The Eagle Has Landed (1969)",
    "author": "NASA · Nguồn công khai",
    "description": "Phim tài liệu HQ-194. Bản gốc dài 29 phút 40 giây theo danh mục NASA; tệp lưu trữ dài hơn. Chuyến bay và cuộc đổ bộ Mặt Trăng lần đầu năm 1969.",
    "nasaId": "KSC-19690716-MH-NAS01-0001-The_Flight_of_Apollo_11_The_Eagle_Has_Landed_HS_from_Film_JSC-DVC_1928"
  },
  {
    "id": "apollo12-hq197",
    "name": "Apollo 12: Pinpoint for Science (1969)",
    "author": "NASA · Nguồn công khai",
    "description": "Phim tài liệu đầy đủ HQ-197 · 28 phút 39 giây. Cuộc đổ bộ thứ hai, thí nghiệm khoa học và thu thập mẫu.",
    "nasaId": "KSC-1969-MH-NAS01-0001-Apollo_12_Pinpoint_for_Science-B_425"
  },
  {
    "id": "apollo11-archive",
    "name": "Apollo 11: Tư liệu lịch sử",
    "author": "NASA · Nguồn công khai",
    "description": "Tuyển tập tư liệu NASA từ chuẩn bị, phóng tàu, quỹ đạo, Mặt Trăng tới trở về và các hoạt động sau chuyến bay.",
    "nasaId": "KSC-19690716-MH-NAS01-0001-Apollo_11_Historical_Footage_and_Broll-DVC_1560"
  },
  {
    "id": "apollo11-launch",
    "name": "Apollo 11: Trước giờ phóng",
    "author": "NASA · Nguồn công khai",
    "description": "Tư liệu sáng ngày phóng, đoàn phi hành gia chuẩn bị, lên tàu và thời điểm cất cánh.",
    "nasaId": "KSC-19690716-MH-NAS01-0001-Apollo_11_Breakfast_C7Exit_Convoy_WhiteRmHatchClosing_Launch-HM_0083"
  },
  {
    "id": "apollo11-mission-control",
    "name": "Apollo 11: Trung tâm điều khiển",
    "author": "NASA · Nguồn công khai",
    "description": "Những cuộn phim lưu trữ của trung tâm điều khiển nhiệm vụ. Không có âm thanh.",
    "nasaId": "KSC-19690716-MH-NAS01-0001-Apollo_11_Mission_Control_Center_Film_Rolls1"
  },
  {
    "id": "saturn-v",
    "name": "Apollo: Saturn V và bệ phóng 39A",
    "author": "NASA · Nguồn công khai",
    "description": "Những thước phim lưu trữ về tên lửa Saturn V, xe vận chuyển và tòa nhà lắp ráp.",
    "nasaId": "KSC-1960s-MH-NAS01-0001-Apollo_Saturn_V_Crawler,_VAB_Pad_Film_To_Tape"
  },
  {
    "id": "skylab",
    "name": "Skylab: Thử nghiệm cháy trong vi trọng lực",
    "author": "NASA · Nguồn công khai",
    "description": "Tư liệu thí nghiệm khoa học, chuyển từ phim 16 mm của NASA Glenn.",
    "nasaId": "GRC-2022-CM-0138"
  }
];
function filmById(id) {
    return nasaFilms.find(function (f) { return f.id === id; });
}
// Official archival thumbnails from exact verified source records; optional fallback if absent.
var coverById = {
  "apollo11-archive": "https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-Apollo_11_Historical_Footage_and_Broll-DVC_1560/KSC-19690716-MH-NAS01-0001-Apollo_11_Historical_Footage_and_Broll-DVC_1560~thumb.jpg",
  "apollo11-hq194": "https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-The_Flight_of_Apollo_11_The_Eagle_Has_Landed_HS_from_Film_JSC-DVC_1928/KSC-19690716-MH-NAS01-0001-The_Flight_of_Apollo_11_The_Eagle_Has_Landed_HS_from_Film_JSC-DVC_1928~thumb.jpg",
  "apollo11-launch": "https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-Apollo_11_Breakfast_C7Exit_Convoy_WhiteRmHatchClosing_Launch-HM_0083/KSC-19690716-MH-NAS01-0001-Apollo_11_Breakfast_C7Exit_Convoy_WhiteRmHatchClosing_Launch-HM_0083~thumb.jpg",
  "apollo11-mission-control": "https://images-assets.nasa.gov/video/KSC-19690716-MH-NAS01-0001-Apollo_11_Mission_Control_Center_Film_Rolls1/KSC-19690716-MH-NAS01-0001-Apollo_11_Mission_Control_Center_Film_Rolls1~thumb.jpg",
  "apollo12-hq197": "https://images-assets.nasa.gov/video/KSC-1969-MH-NAS01-0001-Apollo_12_Pinpoint_for_Science-B_425/KSC-1969-MH-NAS01-0001-Apollo_12_Pinpoint_for_Science-B_425~thumb.jpg",
  "saturn-v": "https://images-assets.nasa.gov/video/KSC-1960s-MH-NAS01-0001-Apollo_Saturn_V_Crawler,_VAB_Pad_Film_To_Tape/KSC-1960s-MH-NAS01-0001-Apollo_Saturn_V_Crawler,_VAB_Pad_Film_To_Tape~thumb.jpg",
  "skylab": "https://images-assets.nasa.gov/video/GRC-2022-CM-0138/GRC-2022-CM-0138~thumb.jpg"
};
function publicFilm(f) {
    return {id: f.id, name: f.name, author: f.author, description: f.description, coverUrl: coverById[f.id]};
}
function normalized(s) {
    return String(s || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d");
}
function streamUrl(f, variant) {
    var id = encodeURIComponent(f.nasaId);
    return "https://images-assets.nasa.gov/video/" + id + "/" + id + "~" + variant + ".mp4";
}
