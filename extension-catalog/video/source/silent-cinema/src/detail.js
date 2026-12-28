load("films.js");
function execute(id) { var f=byId(id); return f?Response.success(publicFilm(f)):Response.error("Không tìm thấy phim"); }
