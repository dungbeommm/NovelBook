// Curated pre-1929 public-domain editions explicitly described as silent by
// Internet Archive metadata. No film bytes are packaged. The exact storage
// hosts were selected so playback does not follow a cross-origin redirect.
var films = [
 {id:"the-general-1926",name:"The General (1926)",author:"Buster Keaton · Clyde Bruckman",year:1926,minutes:79,description:"Hài phiêu lưu về một người lái tàu tìm cách giành lại đầu máy. Bản phim câm đầy đủ.",archiveId:"The_General_Buster_Keaton",url:"https://dn800209.us.archive.org/0/items/The_General_Buster_Keaton/The_General.mp4",rights:"Public Domain"},
 {id:"the-frozen-north-1922",name:"The Frozen North (1922)",author:"Buster Keaton · Edward F. Cline",year:1922,minutes:17,description:"Phim hài ngắn miền Bắc lạnh giá, nhại các mô-típ melodrama phương Tây.",archiveId:"The_Frozen_North",url:"https://dn800301.us.archive.org/0/items/The_Frozen_North/The_Frozen_North_512kb.mp4",rights:"Public Domain"},
 {id:"the-paleface-1922",name:"The Paleface (1922)",author:"Buster Keaton · Edward F. Cline",year:1922,minutes:21,description:"Hài tình huống thời phim câm về một nhà sưu tập bướm và một nhóm đầu cơ dầu mỏ.",archiveId:"ThePaleface",url:"https://dn800306.us.archive.org/0/items/ThePaleface/The_Paleface_512kb.mp4",rights:"Public Domain"},
 {id:"the-black-imp-1905",name:"Le Diable noir (The Black Imp, 1905)",author:"Georges Méliès",year:1905,minutes:4,description:"Phim ảo thuật ngắn về những biến hóa kỳ quái trong một căn phòng. Bản không nhạc.",archiveId:"The_Black_Imp",url:"https://dn801204.us.archive.org/0/items/The_Black_Imp/The_Black_Imp.mp4",rights:"Public Domain"},
 {id:"church-window-1911",name:"Le vitrail diabolique (1911)",author:"Georges Méliès",year:1911,minutes:7,description:"Phim ngắn kỳ ảo The Diabolical Church Window, với các thủ pháp điện ảnh sơ khai. Bản không nhạc.",archiveId:"The_Diabolical_Church_Window",url:"https://dn801209.us.archive.org/0/items/The_Diabolical_Church_Window/The_Diabolical_Church_Window.mp4",rights:"Public Domain"},
 {id:"a-muddy-romance-1913",name:"A Muddy Romance (1913)",author:"Mack Sennett",year:1913,minutes:10,description:"Phim hài ngắn của Keystone tại Echo Park, Los Angeles.",archiveId:"AMuddyRomance1913",url:"https://dn800308.us.archive.org/0/items/AMuddyRomance1913/AMuddyRomance.mp4",rights:"Public Domain Mark 1.0"}
];
function byId(id) { return films.find(function(f) { return f.id === id; }); }
// Official archival thumbnails from exact verified source records; optional fallback if absent.
var coverById = {
  "a-muddy-romance-1913": "https://dn800308.us.archive.org/0/items/AMuddyRomance1913/__ia_thumb.jpg",
  "church-window-1911": "https://dn801209.us.archive.org/0/items/The_Diabolical_Church_Window/__ia_thumb.jpg",
  "the-black-imp-1905": "https://dn801204.us.archive.org/0/items/The_Black_Imp/__ia_thumb.jpg",
  "the-frozen-north-1922": "https://dn800301.us.archive.org/0/items/The_Frozen_North/__ia_thumb.jpg",
  "the-general-1926": "https://dn800209.us.archive.org/0/items/The_General_Buster_Keaton/__ia_thumb.jpg",
  "the-paleface-1922": "https://dn800306.us.archive.org/0/items/ThePaleface/__ia_thumb.jpg"
};
function publicFilm(f) {
 return {id:f.id,name:f.name,author:f.author,description:f.description+" · "+f.minutes+" phút (xấp xỉ) · "+f.rights+" · Nguồn: Internet Archive, "+f.archiveId,coverUrl:coverById[f.id]};
}
