load("films.js");
function execute(id, episodeId) {
    var item = episodes(id).find(function (e) { return e.id === episodeId; });
    if (!item) return Response.error("Không có tập này");
    var streams = episodeId === "bunny" ? [
        {format: "hls", label: "HLS · Tự động", url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"}
    ] : [720, 480, 1080].map(function (h) {
        return {format: "mp4", label: h + "p", url: "https://download.blender.org/durian/trailer/sintel_trailer-" + h + "p.mp4"};
    });
    var lines = ["WEBVTT", "", "00:00:00.300 --> 00:00:04.500", item.name, "",
                 "00:00:05.000 --> 00:00:10.000", "Phim mở của Blender Foundation · CC BY 3.0", "",
                 "00:00:10.500 --> 00:00:15.500", "Phụ đề giới thiệu mẫu của NovelBook", ""];
    return Response.success({streams: streams, subtitles: [
        {label: "Tiếng Việt · Giới thiệu", language: "vi", vtt: lines.join("\n")}
    ]});
}
