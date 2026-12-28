load("films.js");
function execute(id) {
    var film = filmById(id);
    return film ? Response.success(publicFilm(film)) : Response.error("Không có phim này");
}
