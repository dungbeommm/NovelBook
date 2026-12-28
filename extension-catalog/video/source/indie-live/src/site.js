// Live public PeerTube API of the archive operator. Never federated or authenticated.
// The archive also holds mixed-rights copies; only its clearly credited CC BY-SA
// restorations of silent-era films pass this independent conservative filter.
var HOST = 'vod.newellijay.tv';
var API = 'https://' + HOST + '/api/v1';
var UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
function str(v) { return typeof v === 'string' ? v : ''; }
function idOK(id) { return typeof id === 'string' && UUID.test(id); }
function clip(s, n) { return str(s).replace(/[\x00-\x08\x0b\x0c\x0e-\x1f]/g,'').trim().slice(0,n); }
function eligible(v) {
  if (!v || !idOK(v.uuid) || v.isLocal !== true || v.nsfw !== false || v.isLive !== false || !v.privacy || v.privacy.id !== 1 ||
      !v.licence || v.licence.id !== 2 || !v.account || v.account.host !== HOST || v.account.name !== 'video' ||
      !v.channel || v.channel.host !== HOST || v.channel.name !== 'archives' || !v.category || [2,10].indexOf(v.category.id) < 0 ||
      typeof v.duration !== 'number' || v.duration < 120 || !str(v.name).trim() || /\btrailer\b/i.test(v.name)) return false;
  var name = str(v.name);
  var desc = str(v.description || v.truncatedDescription);
  var old = /\b(?:18[9][0-9]|19[012][0-9])\b/.test(name) || /^Filibus\s*-.*\bS01E[0-9]{2}\b/i.test(name);
  if (!old) return false;
  // Individually verified full edition with New Ellijay TV/Doctor Deathray credit,
  // whose public list summary is truncated before the attribution.
  var verifiedEdition = ['b28e3086-f598-4da8-b141-722dc16fdeb4','efc6f8e9-b70a-46f5-8752-700bb11efbae'].indexOf(v.uuid) >= 0;
  return verifiedEdition || /\b(restored|re-scored)\b/i.test(name) ||
      /brand-new restoration|cc[ -]by[ -]sa|doctor deathray|new ellijay television/i.test(desc);
}
function get(path) {
  var res = fetch(API + path, {headers:{'Accept':'application/json'}});
  if (!res.ok) throw new Error('Kho phim trả HTTP ' + res.status);
  return res.json();
}
// Optional producer-supplied film thumbnail. No guessed path, query, credentials,
// redirects, external host, or additional request is needed to obtain the URL.
function coverUrl(v) {
    var base = "https://" + HOST;
    function safe(raw) {
        if (typeof raw !== "string") return "";
        var path = raw.indexOf(base + "/") === 0 ? raw.slice(base.length) : raw;
        if (!/^\/(?:lazy-static|static)\/thumbnails\/[A-Za-z0-9_\-]+\.(?:jpe?g|png|webp|avif)$/i.test(path)) return "";
        return base + path;
    }
    // Prefer a source-declared mid-size thumbnail (not the large preview),
    // then the standard thumbnail from the same public API row.
    var candidates = Array.isArray(v.thumbnails) ? v.thumbnails.filter(function (t) {
        return t && typeof t.width === "number" && typeof t.height === "number" &&
            t.width > 0 && t.height > 0 && t.width <= 960 && t.height <= 960 && safe(t.fileUrl);
    }) : [];
    candidates.sort(function (a, b) {
        return Math.abs(Math.max(a.width, a.height) - 850) - Math.abs(Math.max(b.width, b.height) - 850);
    });
    return candidates.length ? safe(candidates[0].fileUrl) : (safe(v.thumbnailUrl) || safe(v.thumbnailPath));
}
function row(v) {
  var desc = clip(v.description || v.truncatedDescription, 3500);
  var info = 'Phục dựng · CC BY-SA · New Ellijay Television.\n' +
    'Thời lượng: ' + Math.ceil(v.duration / 60) + ' phút.\nNguồn: https://' + HOST + '/videos/watch/' + v.uuid + '\nGiấy phép: Attribution–ShareAlike (theo nguồn)';
  var item = {id:v.uuid, name:clip(v.name,240), author:'New Ellijay Television', description:(desc ? desc+'\n\n' : '')+info};
    var cover = coverUrl(v);
    if (cover) item.coverUrl = cover;
    return item;
}
function normalized(s) {return str(s).normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/[đĐ]/g,'d').toLowerCase().trim();}
function list(query) {
  // Bounded one live request. No per-result detail requests or video prefetching.
  var data = get('/video-channels/archives/videos?count=100&start=0&licenceOneOf=2').data;
  if (!Array.isArray(data)) throw new Error('Kho phim không trả danh mục');
  var q=normalized(query), seen={};
  return data.filter(function(v){
    if (!eligible(v) || seen[v.uuid]) return false;
    if (q && normalized(v.name+' '+str(v.description || v.truncatedDescription)).indexOf(q)<0) return false;
    seen[v.uuid]=true; return true;
  }).slice(0,100).map(row);
}
function detail(id) {
  if (!idOK(id)) throw new Error('ID phim không hợp lệ');
  var v=get('/videos/'+id);
  if (!eligible(v) || v.uuid!==id) throw new Error('Phim không thuộc bộ sưu tập phục dựng CC BY-SA đã chọn');
  return v;
}
function streams(v) {
  var result=[], seen={};
  function push(url,label,format) { if (!seen[url] && result.length<16) { seen[url]=true; result.push({url:url,label:label,format:format}); } }
  // All files from the broadcaster, exact host/path; no magnets, alternate hosts,
  // redirected downloads, authentication tricks, or guessed CDN URLs.
  var mp4=/^https:\/\/vod\.newellijay\.tv\/static\/web-videos\/[0-9a-f-]+-[0-9]+\.mp4$/;
  var hls=new RegExp('^https://vod\\.newellijay\\.tv/static/streaming-playlists/hls/'+v.uuid+'/[0-9a-f-]+-master\\.m3u8$');
  var files=(Array.isArray(v.files)?v.files:[]).filter(function(f){return f&&mp4.test(str(f.fileUrl))&&f.resolution&&Number.isInteger(f.resolution.id)&&f.resolution.id>0;});
  // Prefer a modest progressive rendition for short startup time; adaptive HLS is optional.
  files.sort(function(a,b){return Math.abs(a.resolution.id-360)-Math.abs(b.resolution.id-360);});
  if (files.length) push(files[0].fileUrl,files[0].resolution.id+'p · MP4','mp4');
  (Array.isArray(v.streamingPlaylists)?v.streamingPlaylists:[]).forEach(function(p){if (p&&hls.test(str(p.playlistUrl))) push(p.playlistUrl,'HLS · Tự động','hls');});
  files.forEach(function(f){push(f.fileUrl,f.resolution.id+'p · MP4','mp4');});
  if (!result.length) throw new Error('Không có luồng MP4/HLS trực tiếp tương thích');
  return result;
}
