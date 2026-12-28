load("films.js");
function execute(id, episodeId) {
    var film = filmById(id);
    if (!film || episodeId !== "full") return Response.error("Không có tập này");
    return Response.success({streams: [
        {label: "MP4 · Tiết kiệm dữ liệu", format: "mp4", url: streamUrl(film, "mobile")},
        {label: "MP4 · Bản lớn hơn", format: "mp4", url: streamUrl(film, "small")}
    ]});
}
