load("films.js");
function execute(query, page) {
    var term = query.trim().toLowerCase();
    return Response.success(films.filter(function (film) {
        return (film.name + " " + film.author + " " + film.description).toLowerCase().indexOf(term) >= 0;
    }));
}
