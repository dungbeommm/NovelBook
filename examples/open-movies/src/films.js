// Only identifiers and credits appear in browse responses. No playback URLs are stored by the app.
var credits = "Blender Foundation · CC BY 3.0";
var films = [
    { id: "blender", name: "Tuyển tập phim mở", author: credits,
      description: "Xem liên tiếp Big Buck Bunny (2008) và trailer Sintel (2010). Phụ đề tiếng Việt minh họa phần giới thiệu, không phải bản dịch phim." },
    { id: "bunny", name: "Big Buck Bunny", author: credits,
      description: "Một chú thỏ hiền lành đối đầu với nhóm sóc tinh nghịch. Phim ngắn của nhóm Peach, phát thích ứng qua Mux." },
    { id: "sintel", name: "Sintel · Trailer", author: credits,
      description: "Đoạn giới thiệu phim phiêu lưu của nhóm Durian. Ba bản MP4 từ Blender." }
];
function episodes(id) {
    return films.slice(1).filter(function (film) { return id === "blender" || film.id === id; })
        .map(function (film) { return { id: film.id, name: film.name }; });
}
