load('site.js');
function execute(query, page) { try { return Response.success(Number(page)>1 ? [] : list(query)); } catch(e) { return Response.error(String(e.message || e)); } }
