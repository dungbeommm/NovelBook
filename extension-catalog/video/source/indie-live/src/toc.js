load('site.js');
function execute(id) { if (!idOK(id)) return Response.error('ID phim không hợp lệ'); return Response.success([{id:'full',name:'Xem trọn phim'}]); }
