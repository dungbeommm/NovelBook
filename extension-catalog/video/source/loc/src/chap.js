load("films.js");
function execute(id, episodeId) {
    var f = findFilm(id);
    if (!f || episodeId !== "full") return Response.error("Không tìm thấy tập");
    // The older cdn.loc.gov location redirects cross-origin. Use the
    // verified final official origin, compatible with NovelBook's strict host guard.
    return Response.success({streams: [{
        format: "mp4", label: "MP4 · Bản lưu trữ gốc",
        url: "https://tile.loc.gov/storage-services/service/mbrs/ntscrm/" + f.record + "/" + f.record + ".mp4"
    }]});
}
