load("site.js");
function execute(id) {
    // The app always calls live detail first; each complete upload is a single
    // film. No duplicate network fetch is needed just to construct one entry.
    return typeof id === "string" && ID.test(id) ? Response.success([{id:"full", name:"Phim đầy đủ"}]) : Response.error("Không tìm thấy phim.");
}
