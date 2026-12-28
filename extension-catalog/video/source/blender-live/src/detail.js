load("site.js");
function execute(id) {try {var v=getFilm(id);return v ? Response.success(title(v)) : Response.error("Phim không còn công khai hoặc chưa rõ giấy phép.");} catch(e) {return Response.error("Không tải được thông tin phim.");} }
