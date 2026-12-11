// MangaBall's public reader API. Keep every translation and its individual chapter ID.
const mangaBallOrigin = "https://mangaball.com";

function tocAllLanguages(titleId) {
    const response = fetch(mangaBallOrigin + "/api/v1/chapter/chapter-listing-by-title-id", {
        headers: { "Content-Type": "application/json", "Accept": "application/json" },
        body: JSON.stringify({ title_id: titleId }),
    });
    if (!response.ok) return Response.error("MangaBall HTTP " + response.status);
    const chapters = response.json().data;
    if (!Array.isArray(chapters)) return Response.error("MangaBall không trả mục lục.");
    return Response.success(chapters
        .filter(chapter => chapter && /^[0-9a-f]{24}$/i.test(chapter.id))
        .sort((a, b) => (Number(a.volume) || 0) - (Number(b.volume) || 0) ||
            (Number(a.number) || 0) - (Number(b.number) || 0))
        .map(chapter => {
            const title = String(chapter.name || "").trim() ||
                (chapter.number == null ? "" : "Chương " + chapter.number);
            const language = String(chapter.lang || "").trim().toUpperCase();
            return {
                name: language && title ? title + " · " + language : title,
                url: mangaBallOrigin + "/chapter-detail/" + chapter.id,
            };
        }));
}

function chapterPages(chapterId) {
    const response = fetch(mangaBallOrigin + "/api/v1/chapter-detail", {
        headers: { "Accept": "application/json" },
        queries: { chapter_id: chapterId },
    });
    if (!response.ok) return Response.error("MangaBall HTTP " + response.status);
    const payload = response.json();
    const chapter = payload.data && payload.data.chapter;
    if (!chapter || !Array.isArray(chapter.pages)) return Response.error("MangaBall không trả ảnh chương.");
    return Response.success(chapter.pages.filter(page => typeof page === "string" && page.trim()), chapter.name);
}
