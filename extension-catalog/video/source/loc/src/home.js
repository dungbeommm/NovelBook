load("films.js");
function execute() { return Response.success(catalog.map(publicFilm)); }
