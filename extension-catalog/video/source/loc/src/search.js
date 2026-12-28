load("films.js");
function execute(query, page) {
    if (page && Number(page) !== 1) return Response.success([]);
    var term = normalize(query);
    return Response.success(catalog.filter(function(f) {
        return normalize(f.name + " " + f.author + " " + f.description).indexOf(term) >= 0;
    }).map(publicFilm));
}
