load("films.js");
function execute(id) {
    var f = findFilm(id);
    return f ? Response.success(publicFilm(f)) : Response.error("Không tìm thấy phim");
}
