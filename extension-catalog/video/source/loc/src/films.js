// Official curator-approved Free to Use & Reuse collection; only explicitly listed titles.
// See https://www.loc.gov/free-to-use/public-domain-films-from-the-national-film-registry
// No third-party player, cookies, proxies, access controls, or hosted video bytes.
var catalog = [
  {
    "id": "loc-00047382",
    "record": "00047382",
    "name": "The Hitch-Hiker (1953)",
    "author": "Ida Lupino",
    "description": "Phim noir về hai người đi câu cá gặp một kẻ nguy hiểm.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs00047382/"
  },
  {
    "id": "loc-02023537",
    "record": "02023537",
    "name": "Under Western Stars (1938)",
    "author": "Joseph Kane",
    "description": "Phim viễn Tây theo chân một cao bồi tìm cách giải quyết khủng hoảng nước.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs02023537/"
  },
  {
    "id": "loc-00046435",
    "record": "00046435",
    "name": "Within Our Gates (1920)",
    "author": "Oscar Micheaux",
    "description": "Phim câm chính kịch về sự phân biệt đối xử và giáo dục.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs00046435/"
  },
  {
    "id": "loc-00068306",
    "record": "00068306",
    "name": "Popeye the Sailor Meets Sindbad the Sailor (1936)",
    "author": "Fleischer Studios",
    "description": "Hoạt hình ngắn Technicolor, Popeye gặp thủy thủ Sindbad.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs00068306/"
  },
  {
    "id": "loc-00009301",
    "record": "00009301",
    "name": "The Memphis Belle: A Story of a Flying Fortress (1944)",
    "author": "William Wyler",
    "description": "Phim tài liệu lịch sử về phi hành đoàn một máy bay thời Thế chiến II.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs00009301/"
  },
  {
    "id": "loc-00045468",
    "record": "00045468",
    "name": "Modesta (1956)",
    "author": "División de Educación de la Comunidad",
    "description": "Phim chính kịch tiếng Tây Ban Nha về phụ nữ trong cộng đồng ở Puerto Rico.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs00045468/"
  },
  {
    "id": "loc-00021068",
    "record": "00021068",
    "name": "The Middleton Family at the New York World's Fair (1939)",
    "author": "Westinghouse",
    "description": "Phim hư cấu theo một gia đình tham quan hội chợ thế giới ở New York.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs00021068/"
  },
  {
    "id": "loc-02297907",
    "record": "02297907",
    "name": "Master Hands (1936)",
    "author": "Jam Handy Organization",
    "description": "Phim tài liệu về công việc và quy trình tại nhà máy ô tô.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs02297907/"
  },
  {
    "id": "loc-01836081",
    "record": "01836081",
    "name": "Duck and Cover (1951)",
    "author": "Archer Productions",
    "description": "Phim giáo dục lịch sử với nhân vật hoạt hình Bert.\n\nPhạm vi công cộng tại Hoa Kỳ theo Library of Congress (quyền tại các quốc gia có thể khác). Nguồn: Library of Congress, Motion Picture, Broadcasting, and Recorded Sound Division. Hồ sơ: https://www.loc.gov/item/mbrs01836081/"
  }
];
function findFilm(id) { return catalog.find(function (f) { return f.id === id; }); }
// Official archival thumbnails from exact verified source records; optional fallback if absent.
var coverById = {
  "loc-00009301": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image7.jpg",
  "loc-00021068": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image4.jpg",
  "loc-00045468": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image5.jpg",
  "loc-00046435": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image13.jpg",
  "loc-00047382": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image11.jpg",
  "loc-00068306": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image2.jpg",
  "loc-01836081": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image10.jpg",
  "loc-02023537": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image9.jpg",
  "loc-02297907": "https://www.loc.gov/static/portals/free-to-use/public-domain/national-film-registry/image6.jpg"
};
function publicFilm(f) {
    return { id: f.id, name: f.name, author: f.author, description: f.description, coverUrl: coverById[f.id] };
}
function normalize(value) {
    return String(value || "").trim().toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/đ/g, "d");
}
