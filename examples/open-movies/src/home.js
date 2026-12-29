load("films.js");
function execute(categoryId, page) {
    if (!categoryId) return Response.success(films);
    var ids = { comedy: "bunny", adventure: "sintel", collection: "blender" };
    return Response.success(films.filter(function (film) { return film.id === ids[categoryId]; }));
}
