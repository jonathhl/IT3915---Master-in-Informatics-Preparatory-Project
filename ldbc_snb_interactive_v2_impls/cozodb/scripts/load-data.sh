#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# Every ddl/load/<Entity>.cozo template loads the CSV directory initial_snapshot/{static,dynamic}/<Entity>/,
# e.g. ddl/load/Person_knows_Person.cozo. CsvReader reads one file per call, so the template runs once
# per part file, with __FILE__ replaced by that file's file:// URL inside the container
LOAD_DIR=${COZODB_DDL_DIR}/load

shopt -s nullglob
TEMPLATES=("${LOAD_DIR}"/*.cozo)
if [ "${#TEMPLATES[@]}" -eq 0 ]; then
    echo "No load templates found in ${LOAD_DIR}"
    exit 1
fi

for TEMPLATE in "${TEMPLATES[@]}"; do
    ENTITY=$(basename "${TEMPLATE}" .cozo)
    if [ -d "${COZODB_CSV_DIR}/initial_snapshot/static/${ENTITY}" ]; then
        KIND=static
    elif [ -d "${COZODB_CSV_DIR}/initial_snapshot/dynamic/${ENTITY}" ]; then
        KIND=dynamic
    else
        echo "No CSV directory for ${ENTITY} in ${COZODB_CSV_DIR}/initial_snapshot/{static,dynamic}/"
        exit 1
    fi

    FILES=("${COZODB_CSV_DIR}/initial_snapshot/${KIND}/${ENTITY}"/*.csv)
    START=${SECONDS}
    LOADED=0
    for FILE in "${FILES[@]}"; do
        # Empty partitions have nothing to load
        [ -s "${FILE}" ] || continue
        URL="file://${COZODB_CSV_MOUNT}/initial_snapshot/${KIND}/${ENTITY}/$(basename "${FILE}")"
        sed "s#__FILE__#${URL}#g" "${TEMPLATE}" | cozo_query > /dev/null
        LOADED=$((LOADED + 1))
        printf '\rLoading %s: %d/%d files' "${ENTITY}" "${LOADED}" "${#FILES[@]}"
    done
    printf '\rLoading %s: %d/%d files (%ds)\n' "${ENTITY}" "${LOADED}" "${#FILES[@]}" $((SECONDS - START))
done
