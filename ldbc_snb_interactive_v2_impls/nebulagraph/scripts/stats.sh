#!/usr/bin/env bash

# Prints the number of vertices per tag and edges per edge type in the graph space, as rows "Tag|Person|1639".
# NebulaGraph counts them with a background job (SUBMIT JOB STATS); this waits until the job has finished.

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

JOB_ID=$(scripts/console.sh -e "USE ${NEBULA_SPACE}; SUBMIT JOB STATS" 2>&1 | grep -E '^\| *[0-9]+ *\|' | tr -d '| ')
if [ -z "${JOB_ID}" ]; then
    echo "Could not start the STATS job" >&2
    exit 1
fi

until scripts/console.sh -e "USE ${NEBULA_SPACE}; SHOW JOB ${JOB_ID}" 2>&1 | grep -E "^\| *${JOB_ID} " | grep -qE '"FINISHED"|"FAILED"'; do
    sleep 1
done
if scripts/console.sh -e "USE ${NEBULA_SPACE}; SHOW JOB ${JOB_ID}" 2>&1 | grep -E "^\| *${JOB_ID} " | grep -q '"FAILED"'; then
    echo "STATS job ${JOB_ID} failed" >&2
    exit 1
fi

# table rows look like: | "Tag"   | "Person"  | 1639 |
scripts/console.sh -e "USE ${NEBULA_SPACE}; SHOW STATS" 2>&1 \
    | grep -E '^\| "(Tag|Edge|Space)"' \
    | sed -e 's/"//g' -e 's/^| *//' -e 's/ *|$//' -e 's/ *| */|/g'
