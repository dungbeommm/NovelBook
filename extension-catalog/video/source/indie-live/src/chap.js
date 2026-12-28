load('site.js');
function execute(id, episodeId) { if (episodeId!=='full') return Response.error('Không tìm thấy tập'); try { return Response.success({streams:streams(detail(id))}); } catch(e) { return Response.error(String(e.message || e)); } }
