#!/usr/bin/env python3
"""Prepares the LDBC SNB CSV files for NebulaGraph Importer (see scripts/load-data.sh).

Usage: encode-csv.py <csv dir> <output dir>

Input: the composite-projected-fk data set, <csv dir>/initial_snapshot/{static,dynamic}/<Entity>/part-*.csv(.gz).
The files have no header line, use '|' as separator and quote every value. The column order is described
by the Neo4j header files in ../cypher/headers/.

NebulaGraph Importer cannot compute our vertex ids (VIDs) and does not read .gz files, so this script writes
one plain CSV file per entity to <output dir>/{static,dynamic}/<Entity>.csv, with the VIDs added in front:
  vertex files: vid,         <original columns>    (so original column i is now column i + 1)
  edge files:   srcVid, dstVid, <original columns> (so original column i is now column i + 2)
The original id columns are kept, so the Importer can also store the LDBC id as the property `id`.

VID = (type code << 56) | LDBC id. The type codes must match the Java implementation:
  Person=1, Message=2 (Post and Comment), Forum=3, Tag=4, TagClass=5, Place=6, Organisation=7
Python integers have arbitrary precision, so the shift is exact (unlike e.g. awk, which uses doubles).

It also writes <output dir>/expected-counts.json, the number of vertices per tag and edges per edge type,
which load-data.sh compares with the loaded database.
"""

import csv
import glob
import gzip
import json
import os
import re
import sys
from concurrent.futures import ProcessPoolExecutor

TYPE_CODES = {
    'Person': 1,
    'Message': 2,
    'Forum': 3,
    'Tag': 4,
    'TagClass': 5,
    'Place': 6,
    'Organisation': 7,
}

# entity names in the file names -> the type whose code is used in the VID
ENTITY_TYPES = {
    'Person': 'Person',
    'Post': 'Message', 'Comment': 'Message',
    'Forum': 'Forum',
    'Tag': 'Tag',
    'TagClass': 'TagClass',
    'Place': 'Place', 'City': 'Place', 'Country': 'Place', 'Continent': 'Place',
    'Organisation': 'Organisation', 'University': 'Organisation', 'Company': 'Organisation',
}

# column of the LDBC id in the vertex files (dynamic entities start with creationDate)
ID_COLUMN = {'static': 0, 'dynamic': 1}

# vertex files: which tags each row gets (sub-type tags of Place and Organisation depend on the type column)
VERTEX_TAGS = {
    'Person': ['Person'],
    'Forum': ['Forum'],
    'Post': ['Message', 'Post'],
    'Comment': ['Message', 'Comment'],
    'Tag': ['Tag'],
    'TagClass': ['TagClass'],
    'Place': ['Place'],
    'Organisation': ['Organisation'],
}
# column of the type ("City", "Company", ...) in the original Place and Organisation files
SUBTYPE_COLUMN = {'Place': 3, 'Organisation': 1}

MAX_ID = 1 << 56


def vid(entity, ldbc_id):
    value = int(ldbc_id)
    if not 0 <= value < MAX_ID:
        raise ValueError(f'LDBC id {ldbc_id} of {entity} does not fit into 56 bits')
    return (TYPE_CODES[ENTITY_TYPES[entity]] << 56) | value


def edge_type(relation):
    """camelCase relation name from the file name -> edge type, e.g. isLocatedIn -> IS_LOCATED_IN"""
    return re.sub(r'([A-Z])', r'_\1', relation).upper()


def input_files(entity_dir):
    files = sorted(glob.glob(os.path.join(entity_dir, 'part-*.csv.gz')) + glob.glob(os.path.join(entity_dir, 'part-*.csv')))
    if not files:
        raise FileNotFoundError(f'no part-*.csv(.gz) files in {entity_dir}')
    return files


def read_rows(entity_dir):
    for file in input_files(entity_dir):
        opener = gzip.open if file.endswith('.gz') else open
        with opener(file, 'rt', encoding='utf-8', newline='') as f:
            yield from csv.reader(f, delimiter='|')


def encode(part, name, entity_dir, output_dir):
    """Encodes one entity directory. Returns (file name, rows, {tag or edge type: count})."""
    output_file = os.path.join(output_dir, part, name + '.csv')
    rows = 0
    counts = {}
    with open(output_file, 'w', encoding='utf-8', newline='') as out:
        writer = csv.writer(out, delimiter='|', quoting=csv.QUOTE_ALL, lineterminator='\n')
        parts = name.split('_')
        if len(parts) == 1:
            # vertex file
            tags = VERTEX_TAGS[name]
            for row in read_rows(entity_dir):
                writer.writerow([vid(name, row[ID_COLUMN[part]])] + row)
                rows += 1
                for tag in tags:
                    counts[tag] = counts.get(tag, 0) + 1
                if name in SUBTYPE_COLUMN:
                    subtype = row[SUBTYPE_COLUMN[name]]
                    counts[subtype] = counts.get(subtype, 0) + 1
        elif len(parts) == 3:
            # edge file: <Source>_<relation>_<Target>; dynamic edges start with creationDate
            source, relation, target = parts
            first = 0 if part == 'static' else 1
            for row in read_rows(entity_dir):
                writer.writerow([vid(source, row[first]), vid(target, row[first + 1])] + row)
                rows += 1
            counts[edge_type(relation)] = rows
        else:
            raise ValueError(f'unexpected directory name {name}')
    return output_file, rows, counts


def main():
    if len(sys.argv) != 3:
        print(__doc__.split('\n\n')[1], file=sys.stderr)
        sys.exit(2)
    snapshot_dir = os.path.join(sys.argv[1], 'initial_snapshot')
    output_dir = sys.argv[2]

    jobs = []
    for part in ('static', 'dynamic'):
        os.makedirs(os.path.join(output_dir, part), exist_ok=True)
        for entity_dir in sorted(glob.glob(os.path.join(snapshot_dir, part, '*'))):
            if os.path.isdir(entity_dir):
                jobs.append((part, os.path.basename(entity_dir), entity_dir, output_dir))
    if not jobs:
        raise FileNotFoundError(f'no entity directories found in {snapshot_dir}')

    # one process per file; the large files (Comment, Post, likes) dominate the run time
    totals = {'tags': {}, 'edges': {}}
    with ProcessPoolExecutor(max_workers=min(len(jobs), os.cpu_count() or 1)) as pool:
        for (part, name, _, _), (output_file, rows, counts) in zip(jobs, pool.map(encode, *zip(*jobs))):
            print(f'{part}/{name}: {rows} rows')
            kind = 'edges' if '_' in name else 'tags'
            for key, value in counts.items():
                totals[kind][key] = totals[kind].get(key, 0) + value

    with open(os.path.join(output_dir, 'expected-counts.json'), 'w') as f:
        json.dump(totals, f, indent=2, sort_keys=True)


if __name__ == '__main__':
    main()
