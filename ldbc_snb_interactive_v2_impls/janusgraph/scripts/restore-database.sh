#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if ! docker volume inspect ${JANUSGRAPH_BACKUP_VOLUME} > /dev/null 2>&1; then
    echo "No backup found (volume ${JANUSGRAPH_BACKUP_VOLUME}), run scripts/backup-database.sh first" >&2
    exit 1
fi

scripts/stop.sh

# replaces the contents of the data volume with the backup (see backup-database.sh)
docker run --rm \
    --user root \
    --entrypoint bash \
    --volume=${JANUSGRAPH_BACKUP_VOLUME}:/from:ro \
    --volume=${JANUSGRAPH_DATA_VOLUME}:/to \
    ${JANUSGRAPH_IMAGE} \
    -c "find /to -mindepth 1 -delete && cp -a /from/. /to/"
echo "Database restored from volume ${JANUSGRAPH_BACKUP_VOLUME}."

scripts/start.sh
