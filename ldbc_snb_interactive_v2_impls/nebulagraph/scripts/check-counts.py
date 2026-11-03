#!/usr/bin/env python3
"""Compares the loaded database with the CSV files (see scripts/load-data.sh).

Usage: scripts/stats.sh | check-counts.py <expected-counts.json>

expected-counts.json is written by encode-csv.py. stats.sh prints rows like "Tag|Person|1639" and "Edge|KNOWS|14368".
Exits with status 1 if any count differs.
"""

import json
import sys


def main():
    if len(sys.argv) != 2:
        print(__doc__.split('\n\n')[1], file=sys.stderr)
        sys.exit(2)
    with open(sys.argv[1]) as f:
        expected = json.load(f)

    actual = {'Tag': {}, 'Edge': {}}
    for line in sys.stdin:
        kind, name, count = line.strip().split('|')
        if kind in actual:
            actual[kind][name] = int(count)

    ok = True
    print(f'{"":5} {"name":15} {"CSV rows":>10} {"database":>10}')
    for kind, key in (('Tag', 'tags'), ('Edge', 'edges')):
        for name in sorted(set(expected[key]) | set(actual[kind])):
            want = expected[key].get(name, 0)
            have = actual[kind].get(name, 0)
            mark = '' if want == have else '   <-- differs'
            ok = ok and want == have
            print(f'{kind:5} {name:15} {want:>10} {have:>10}{mark}')
    if not ok:
        print('The database does not match the CSV files.', file=sys.stderr)
        sys.exit(1)
    print('All counts match the CSV files.')


if __name__ == '__main__':
    main()
