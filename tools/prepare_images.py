"""Bundle official Data Dragon images for offline display. No Riot API key needed."""
from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/riot-assets'
BASE = 'https://ddragon.leagueoflegends.com'


def fetch(path):
    request = urllib.request.Request(BASE + path, headers={'User-Agent': 'RiftTracker/0.1'})
    with urllib.request.urlopen(request, timeout=25) as response:
        return response.read()


def main():
    version = json.loads(fetch('/api/versions.json'))[0]
    jobs = set()
    for kind in ('champion', 'item', 'summoner'):
        path = f'/cdn/{version}/data/fr_FR/{kind}.json'
        data = fetch(path)
        target = ROOT / path.lstrip('/')
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        folder = 'spell' if kind == 'summoner' else kind
        for entry in json.loads(data)['data'].values():
            jobs.add(f'/cdn/{version}/img/{folder}/{entry["image"]["full"]}')
    # Profile icons observed in the real API check are useful before the first launch.
    observed = ROOT.parents[4] / 'outputs/live-match-check.json'
    if observed.exists():
        for participant in json.loads(observed.read_text('utf-8-sig'))['info']['participants']:
            if participant.get('profileIcon') is not None:
                jobs.add(f'/cdn/{version}/img/profileicon/{participant["profileIcon"]}.png')

    def download(path):
        target = ROOT / path.lstrip('/')
        if target.exists() and target.read_bytes().startswith(b'\x89PNG\r\n\x1a\n'):
            return True
        for attempt in range(3):
            try:
                data = fetch(path)
                if not data.startswith(b'\x89PNG\r\n\x1a\n'):
                    raise ValueError('Not a PNG')
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(data)
                return True
            except Exception:
                if attempt < 2: time.sleep(0.5)
        return False

    with ThreadPoolExecutor(max_workers=24) as executor:
        results = []
        for index, result in enumerate(executor.map(download, sorted(jobs)), 1):
            results.append(result)
            if index % 100 == 0: print(f'{index}/{len(jobs)} images vérifiées', flush=True)
    failed = [path for path, ok in zip(sorted(jobs), results) if not ok]
    (ROOT / 'manifest.json').write_text(json.dumps({'version': version, 'images': sum(results), 'failed': failed}, indent=2), 'utf-8')
    print(f'Patch {version}: {sum(results)} images locales, {len(failed)} indisponibles.', flush=True)
    if failed: print('\n'.join(failed), flush=True)


if __name__ == '__main__':
    main()
