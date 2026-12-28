load("films.js");
function execute(id) { return Response.success(films.find(function (f) { return f.id === id; })); }
