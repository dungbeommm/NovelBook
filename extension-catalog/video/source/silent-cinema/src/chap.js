load("films.js");
function execute(id,episodeId) {
 var f=byId(id);
 if(!f || episodeId!=="full") return Response.error("Không có tập này");
 return Response.success({streams:[{label:"MP4 · Bản lưu trữ",format:"mp4",url:f.url}]});
}
