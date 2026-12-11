"""Build the EUW autocomplete seed using official Riot endpoints only.

RIOT_API_KEY is read from the environment, never written to disk.
Run: python tools/seed_euw.py --target 1500
The importer is bounded, resumable and stores only public player identities.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import threading
import json
import os
from pathlib import Path
import sqlite3
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request


def normalized(value):
    return ''.join(c for c in unicodedata.normalize('NFKD', value.lower())
                   if not unicodedata.combining(c))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--target', type=int, default=1500)
    parser.add_argument('--max-requests', type=int, default=400)
    parser.add_argument('--output', type=Path, default=Path(__file__).resolve().parents[1] / 'src/main/resources/data/players-euw.sqlite')
    args = parser.parse_args()
    key = os.environ.get('RIOT_API_KEY', '').strip()
    if not key:
        raise SystemExit('RIOT_API_KEY manquante.')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(args.output)
    db.executescript('''
        CREATE TABLE IF NOT EXISTS players (
          puuid TEXT PRIMARY KEY, game_name TEXT NOT NULL, tag_line TEXT NOT NULL,
          search_name TEXT NOT NULL, region TEXT NOT NULL CHECK(region='EUW'),
          updated_at INTEGER NOT NULL, source TEXT NOT NULL);
        CREATE INDEX IF NOT EXISTS players_search_prefix ON players(search_name COLLATE NOCASE);
        CREATE TABLE IF NOT EXISTS imported_matches (match_id TEXT PRIMARY KEY);
        PRAGMA user_version=1;
    ''')
    requests = 0
    last_request = 0.0
    rate_lock = threading.Lock()

    def request(host, path):
        nonlocal requests, last_request
        for attempt in range(3):
            with rate_lock:
                if requests >= args.max_requests:
                    raise RuntimeError('Budget de requêtes atteint ; relancer pour continuer.')
                # Shared limit even with several requests in flight.
                time.sleep(max(0, 1.6 - (time.monotonic() - last_request)))
                last_request = time.monotonic()
                requests += 1
            req = urllib.request.Request('https://' + host + '.api.riotgames.com' + path,
                                         headers={'X-Riot-Token': key, 'Accept': 'application/json', 'User-Agent': 'RiftTracker/0.1 (+https://developer.riotgames.com)'})
            try:
                with urllib.request.urlopen(req, timeout=25) as response:
                    return json.load(response)
            except urllib.error.HTTPError as error:
                if error.code == 404:
                    return None
                if error.code in (401, 403):
                    raise RuntimeError('Clé Riot refusée ou expirée.') from None
                if error.code == 429 or error.code >= 500:
                    try: wait = float(error.headers.get('Retry-After', '10'))
                    except ValueError: wait = 10
                    if attempt < 2:
                        print(f'HTTP {error.code} : attente {wait:.0f}s.', flush=True)
                        time.sleep(min(max(wait, 1), 120))
                        continue
                raise RuntimeError(f'Riot HTTP {error.code}.') from None
        return None

    def count():
        return db.execute('SELECT count(*) FROM players').fetchone()[0]

    def save(participant, source):
        puuid = participant.get('puuid')
        name = participant.get('riotIdGameName') or participant.get('gameName')
        tag = participant.get('riotIdTagline') or participant.get('tagLine')
        if puuid and name and tag:
            db.execute('''INSERT INTO players VALUES (?,?,?,?,?,?,?)
                ON CONFLICT(puuid) DO UPDATE SET game_name=excluded.game_name,
                tag_line=excluded.tag_line, search_name=excluded.search_name,
                updated_at=excluded.updated_at, source=excluded.source''',
                (puuid, name, tag, normalized(name + '#' + tag), 'EUW', int(time.time()), source))

    try:
        league = request('euw1', '/lol/league/v4/masterleagues/by-queue/RANKED_SOLO_5x5')
        # Spread across the Master population to reduce duplicate Challenger games.
        seeds = sorted((e['puuid'] for e in league['entries'] if e.get('puuid')))
        def recent_match_ids(puuid):
            return request('europe', '/lol/match/v5/matches/by-puuid/' + urllib.parse.quote(puuid, safe='') + '/ids?start=0&count=2') or []
        def match_detail(match_id):
            return match_id, request('europe', '/lol/match/v5/matches/' + urllib.parse.quote(match_id, safe=''))
        with ThreadPoolExecutor(max_workers=4) as pool:
            for offset in range(0, len(seeds), 8):
                if count() >= args.target: break
                ids = set()
                for group in pool.map(recent_match_ids, seeds[offset:offset+8]):
                    ids.update(mid for mid in group if mid.startswith('EUW1_'))
                ids = sorted(mid for mid in ids if not db.execute('SELECT 1 FROM imported_matches WHERE match_id=?', (mid,)).fetchone())
                for match_id, match in pool.map(match_detail, ids):
                    if not match or match.get('info', {}).get('platformId') != 'EUW1': continue
                    for participant in match['info'].get('participants', []):
                        save(participant, 'riot-match-v5')
                    db.execute('INSERT OR IGNORE INTO imported_matches VALUES (?)', (match_id,))
                    db.commit()
                    print(f'{count()} joueurs EUW uniques · {requests} requêtes', flush=True)
        db.execute('PRAGMA optimize')
        db.commit()
        metadata = {
            'region': 'EUW', 'players': count(),
            'matches': db.execute('SELECT count(*) FROM imported_matches').fetchone()[0],
            'source': 'Riot Games API: League-v4 Master EUW and Match-v5 EUW1 participants',
            'collected_at_utc': time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()),
            'contains_api_key': False,
        }
        args.output.with_suffix('.json').write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
        print(f'Terminé : {count()} joueurs, {requests} requêtes.', flush=True)
    finally:
        db.close()


if __name__ == '__main__':
    main()
