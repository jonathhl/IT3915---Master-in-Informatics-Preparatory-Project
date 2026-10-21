#!/bin/sh

set -eu

if [ $# -ge 1 ]; then
    PARAMS=$1
else
    PARAMS='{}'
fi

RESPONSE=$(jq -Rs --argjson params "${PARAMS}" '{script: ., params: $params}' \
    | curl --silent --show-error -X POST -H 'Content-Type: application/json' --data-binary @- \
        http://127.0.0.1:3000/text-query)

if [ "$(printf '%s' "${RESPONSE}" | jq -r '.ok')" != "true" ]; then
    printf '%s\n' "${RESPONSE}" | jq -r '.display // .message // .' >&2
    exit 1
fi

printf '%s\n' "${RESPONSE}"
