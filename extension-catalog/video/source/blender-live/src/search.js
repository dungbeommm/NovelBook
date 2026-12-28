load("site.js");
function execute(query, page) {try {return Response.success(browse(query,page));} catch(e) {return Response.error("Không tìm được phim từ nguồn Blender.");} }
