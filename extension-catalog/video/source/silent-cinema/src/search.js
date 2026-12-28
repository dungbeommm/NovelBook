load("films.js");
function normalized(s) { return String(s || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().replace(/đ/g, "d").trim(); }
function execute(query, page) {
 if (Number(page || 1) > 1) return Response.success([]);
 var words = normalized(query).split(/\s+/).filter(Boolean);
 return Response.success(films.filter(function(f) {
  var text=normalized(f.name+" "+f.author+" "+f.description+" "+f.year+" "+f.archiveId);
  return words.every(function(w){return text.indexOf(w)>=0;});
 }).map(publicFilm));
}
