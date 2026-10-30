#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

(cd .. && mvn clean package -DskipTests -Pcozodb)

docker build --network=host --build-arg COZO_VERSION=${COZODB_VERSION} -t ${COZODB_IMAGE} scripts/
