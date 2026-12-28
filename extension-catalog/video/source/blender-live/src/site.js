// Public original producer account and channel. No third-party federation,
// login, API key, cookie, scraper, bundled movies or copied media files.
var HOST = "video.blender.org";
var BASE = "https://" + HOST;
var LIST = BASE + "/api/v1/video-channels/blender_open_movies/videos";
var COUNT = 100;
var ID = /^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
// A license-only exception list for older *official releases* whose PeerTube
// licence.id is unset. All metadata and media paths still come from the live
// producer API. See SOURCE.md for the producer's own published license evidence.
var KNOWN_OPEN = {
    "bd0084a5-1d26-4816-ab5e-1bad9e2fb990": "CC BY 4.0 · https://studio.blender.org/projects/wing-it/pages/licensing/",
    "04da454b-9893-4184-98f3-248d00625efe": "Phim mở của Blender Studio · https://studio.blender.org/films/charge/",
    "a69d68a5-a0e0-4a80-9d66-49f093c97aaf": "CC BY · https://studio.blender.org/projects/sprite-fright/pages/about/",
    "ff8fe61b-026f-4f07-b66b-2a790d6f6ab1": "CC BY 4.0 · https://studio.blender.org/projects/coffee-run/pages/licensing/",
    "cccc3e60-0291-4ecc-aa56-39b2e2c7d0d5": "CC BY 2.5 · https://orange.blender.org/",
    "bf1f3fb5-b119-4f9f-9930-8e20e892b898": "CC BY 3.0 · https://peach.blender.org/about/",
    "8533ea43-4271-4a57-9694-e9d0b35e1aa1": "CC BY 3.0 · https://studio.blender.org/projects/tears-of-steel/",
    "0eb052d0-fd51-43e6-aa33-ecdbf77a5d40": "CC BY 3.0 · https://durian.blender.org/about/"
};
function getJson(url) {
    var r = fetch(url, { method: "GET", headers: { Accept: "application/json" } });
    if (!r.ok) throw new Error("Nguồn Blender chưa phản hồi.");
    return r.json();
}
function license(v) {
    var id = v.licence && v.licence.id;
    if (id === 1) return "Creative Commons Attribution (CC BY) · theo metadata của kênh chính thức";
    if (id === 2) return "Creative Commons Attribution–ShareAlike (CC BY-SA) · theo metadata của kênh chính thức";
    if (id == null && Object.prototype.hasOwnProperty.call(KNOWN_OPEN, v.uuid)) return KNOWN_OPEN[v.uuid];
    return "";
}
function complete(v) {
    return v && typeof v.uuid === "string" && ID.test(v.uuid) &&
        typeof v.name === "string" && v.name.trim() && v.duration > 0 &&
        v.isLocal === true && v.isLive === false && v.nsfw === false && v.privacy && v.privacy.id === 1 &&
        v.account && v.account.name === "blender" && v.account.host === HOST &&
        v.channel && v.channel.name === "blender_open_movies" && v.channel.host === HOST &&
        !/\b(making[ -]of|teaser|trailer|behind[ -]the[ -]scenes|preview)\b/i.test(v.name) &&
        Boolean(license(v));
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
function title(v) {
    var d = String(v.description || "").trim().slice(0, 3100);
    var s = Math.floor(v.duration), dur = Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");
    var credit = "Nguồn phát chính thức · Blender Foundation / Blender Studio\nThời lượng: " + dur + "\nGiấy phép: " + license(v) + "\n" + BASE + "/videos/watch/" + v.uuid;
    var item = { id: v.uuid, name: v.name.trim().slice(0, 240), author: "Blender Foundation / Blender Studio", description: (d ? d + "\n\n" : "") + credit };
    var cover = coverUrl(v);
    if (cover) item.coverUrl = cover;
    return item;
}
function browse(query, page) {
    page = Math.max(1, Math.min(10, Math.floor(Number(page) || 1)));
    var term = String(query || "").trim().slice(0, 160).toLowerCase();
    // This channel is small (currently 23 items). Use one fresh, bounded
    // channel API request for both home and search; filtering the returned
    // live metadata avoids a slower/separately rate-limited search endpoint.
    var url = LIST + "?count=" + COUNT + "&sort=-publishedAt";
    if (page > 1) url += "&start=" + ((page - 1) * COUNT);
    var o = getJson(url);
    if (!o || !Array.isArray(o.data)) throw new Error("Danh sách nguồn không hợp lệ.");
    var seen = Object.create(null), items = [];
    o.data.forEach(function (v) {
        if (complete(v) && !seen[v.uuid] && (!term || (v.name + " " + String(v.description || "")).toLowerCase().indexOf(term) >= 0)) { seen[v.uuid] = true; items.push(title(v)); }
    });
    return items;
}
function getFilm(id) {
    if (typeof id !== "string" || !ID.test(id)) return null;
    var v = getJson(BASE + "/api/v1/videos/" + id);
    return complete(v) && v.uuid === id ? v : null;
}
function directMedia(url, extension) {
    return typeof url === "string" && url.indexOf(BASE + "/") === 0 &&
        !/[\s\\#]/.test(url) && url.split("?")[0].toLowerCase().endsWith(extension);
}
function fileRows(v) {
    var f = Array.isArray(v.files) ? v.files : [];
    return f.filter(function (x) {return x && x.fps > 0 && x.resolution && x.resolution.id > 0 &&
        typeof x.resolution.label === "string" && x.resolution.label.trim() && directMedia(x.fileUrl, ".mp4"); });
}
function qualityScore(row) {
    var n = parseInt(row.resolution.label, 10) || row.resolution.id;
    // Network-friendly default: 480p, then 360p, 240p, 720p, higher.
    return n <= 480 ? 480 - n : 1000 + n;
}
function streams(v) {
    var out = [], seen = Object.create(null);
    function add(row) { if (!seen[row.url] && out.length < 16) { seen[row.url] = true; out.push(row); } }
    var hls = [];
    (Array.isArray(v.streamingPlaylists) ? v.streamingPlaylists : []).forEach(function (p) {
        if (!p || !directMedia(p.playlistUrl, ".m3u8")) return;
        var video = (Array.isArray(p.files) ? p.files : []).filter(function (f) {return f && f.fps > 0 && f.resolution && f.resolution.id > 0;});
        if (!video.length) return;
        var lightweight = video.some(function (f) { return (parseInt(f.resolution.label,10) || f.resolution.id) <= 720; });
        hls.push({ lightweight: lightweight, row: {format:"hls", label:video.length > 1 ? "HLS · Tự động" : "HLS · " + String(video[0].resolution.label || "Gốc").slice(0,45), url:p.playlistUrl} });
    });
    // Real low-bandwidth HLS first; then genuine MP4 quality choices. If an
    // HLS playlist is high-resolution only, a lighter MP4 has priority.
    hls.filter(function (h) {return h.lightweight;}).forEach(function (h) {add(h.row);});
    fileRows(v).sort(function(a,b) {return qualityScore(a)-qualityScore(b);}).forEach(function(f) {
        add({format:"mp4",label:"MP4 · " + f.resolution.label.slice(0,45), url:f.fileUrl});
    });
    hls.filter(function (h) {return !h.lightweight;}).forEach(function(h){add(h.row);});
    return out;
}
