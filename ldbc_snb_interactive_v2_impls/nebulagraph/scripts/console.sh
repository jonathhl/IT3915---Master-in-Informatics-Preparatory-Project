#!/usr/bin/env bash

# Runs the NebulaGraph console in a temporary container on the cluster's network.
#   scripts/console.sh                         interactive console
#   scripts/console.sh -e 'SHOW HOSTS'         run one statement
#   scripts/console.sh -f /path/to/file.ngql   run a file (the file's directory is mounted read-only)

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

DOCKER_ARGS=()
CONSOLE_ARGS=()
while [ $# -gt 0 ]; do
    if [ "$1" == "-f" ] && [ $# -gt 1 ]; then
        FILE=$(realpath "$2")
        DOCKER_ARGS+=(--volume "$(dirname "${FILE}")":/tmp/ngql:ro)
        CONSOLE_ARGS+=(-f "/tmp/ngql/$(basename "${FILE}")")
        shift 2
    else
        CONSOLE_ARGS+=("$1")
        shift
    fi
done

# -t only when run from a terminal, so the script also works from other scripts
TTY_ARGS=(-i)
[ -t 0 ] && [ -t 1 ] && TTY_ARGS=(-it)

docker run --rm "${TTY_ARGS[@]}" \
    --network ${NEBULA_NETWORK} \
    "${DOCKER_ARGS[@]}" \
    ${NEBULA_CONSOLE_IMAGE} \
    -addr graphd -port 9669 -u ${NEBULA_USER} -p ${NEBULA_PASSWORD} \
    "${CONSOLE_ARGS[@]}"
