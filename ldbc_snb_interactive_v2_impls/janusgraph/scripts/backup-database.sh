#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if ! docker volume inspect ${JANUSGRAPH_DATA_VOLUME} > /dev/null 2>&1; then
    echo "Volume ${JANUSGRAPH_DATA_VOLUME} does not exist, nothing to back up" >&2
    exit 1
fi

# stopped, so BerkeleyDB has written everything to its files and they do not change during the copy
scripts/stop.sh

# Copies the data volume into the backup volume with a temporary container. It runs as root, so cp -a can
# keep the owner (the janusgraph user) of the files.
docker run --rm \
    --user root \
    --entrypoint bash \
    --volume=${JANUSGRAPH_DATA_VOLUME}:/from:ro \
    --volume=${JANUSGRAPH_BACKUP_VOLUME}:/to \
    ${JANUSGRAPH_IMAGE} \
    -c "find /to -mindepth 1 -delete && cp -a /from/. /to/"
echo "Database copied to volume ${JANUSGRAPH_BACKUP_VOLUME}."

scripts/start.sh
