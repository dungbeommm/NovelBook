"""Rebuild the deterministic test catalog without network access."""
import json
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = root / 'examples/open-movies'
# Fixtures only: never repopulate the APK's empty built-in video catalog.
out = root / 'app/src/test/resources/video_catalog'
out.mkdir(parents=True, exist_ok=True)
meta = json.loads((source / 'plugin.json').read_text(encoding='utf-8'))['metadata']
item = {k: v for k, v in meta.items() if k != 'mediaHosts'}
item['path'] = 'https://video.novelbook.invalid/open-movies.zip'
catalog = {'metadata': {'name': 'Video', 'author': 'NovelBook'}, 'data': [item]}
(out / 'plugin.json').write_text(json.dumps(catalog, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
with zipfile.ZipFile(out / 'open-movies.zip', 'w') as archive:
    for path in [source / 'plugin.json', *sorted((source / 'src').glob('*.js'))]:
        archive.writestr(zipfile.ZipInfo(path.relative_to(source).as_posix()), path.read_bytes())
