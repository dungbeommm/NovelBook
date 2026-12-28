load("site.js");
function execute(id, episodeId) {
    if (episodeId !== "full") return Response.error("Không tìm thấy tập.");
    try {var v=getFilm(id);var rows=v ? streams(v) : [];
        return rows.length ? Response.success({streams:rows}) : Response.error("Phim không có luồng MP4/HLS công khai phù hợp.");
    } catch(e) {return Response.error("Không lấy được luồng phát từ Blender.");}
}
