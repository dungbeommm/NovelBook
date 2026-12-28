load("films.js");
function execute(query, page) {
    if (Number(page || 1) > 1) return Response.success([]);
    var words = normalized(query).trim().split(/\s+/).filter(Boolean);
    return Response.success(nasaFilms.filter(function (f) {
        var text = normalized([f.name, f.author, f.description, f.nasaId].join(" "));
        return words.every(function (word) { return text.indexOf(word) >= 0; });
    }).map(publicFilm));
}
