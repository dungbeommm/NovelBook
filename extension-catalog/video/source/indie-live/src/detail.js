load('site.js');
function execute(id) { try { return Response.success(row(detail(id))); } catch(e) { return Response.error(String(e.message || e)); } }
