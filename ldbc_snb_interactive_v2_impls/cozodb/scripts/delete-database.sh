#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${COZODB_CONTAINER_NAME} > /dev/null 2>&1; then
    docker rm --force --volumes ${COZODB_CONTAINER_NAME} > /dev/null
    echo "Container ${COZODB_CONTAINER_NAME} removed."
else
    echo "No container ${COZODB_CONTAINER_NAME} found"
fi

rm -rf "${COZODB_DATA_DIR:?}"
