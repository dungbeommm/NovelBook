load("films.js");
function execute(id) { var f=byId(id); return f?Response.success([{id:"full",name:"Phim đầy đủ"}]):Response.error("Không tìm thấy phim"); }
