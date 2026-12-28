load("films.js");
function execute() { return Response.success(films.map(publicFilm)); }
