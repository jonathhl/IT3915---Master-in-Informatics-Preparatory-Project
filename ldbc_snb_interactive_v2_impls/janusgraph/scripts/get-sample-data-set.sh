#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

# the same SF0.003 sample as the Cypher implementation; the loader reads the .csv.gz files directly
SAMPLE_NAME=social-network-sf0.003-bi-composite-projected-fk-neo4j-compressed-epoch-millis

rm -f ${SAMPLE_NAME}.zip
wget -q https://ldbcouncil.org/ldbc_snb_datagen_spark/${SAMPLE_NAME}.zip
rm -rf ${SAMPLE_NAME}/
unzip -q ${SAMPLE_NAME}.zip
rm -f ${SAMPLE_NAME}.zip
