#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${COZODB_CONTAINER_NAME} > /dev/null 2>&1; then
    docker stop --time 60 ${COZODB_CONTAINER_NAME} > /dev/null
    echo "Container ${COZODB_CONTAINER_NAME} stopped."
else
    echo "No container ${COZODB_CONTAINER_NAME} found"
fi
