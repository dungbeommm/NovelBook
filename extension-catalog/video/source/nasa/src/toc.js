load("films.js");
function execute(id) {
    var film = filmById(id);
    return film ? Response.success([{id: "full", name: film.name}]) : Response.error("Không có phim này");
}
