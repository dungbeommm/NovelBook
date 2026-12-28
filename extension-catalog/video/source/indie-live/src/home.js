load('site.js');
function execute() { try { return Response.success(list('')); } catch(e) { return Response.error(String(e.message || e)); } }
