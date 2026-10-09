cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

export JANUSGRAPH_CONTAINER_NAME=${JANUSGRAPH_CONTAINER_NAME:-snb-interactive-janusgraph}
export JANUSGRAPH_CONTAINER_ROOT=`pwd`/scratch
export JANUSGRAPH_VERSION=${JANUSGRAPH_VERSION:-1.1.0}
export JANUSGRAPH_IMAGE=${JANUSGRAPH_IMAGE:-janusgraph/janusgraph:${JANUSGRAPH_VERSION}}
export JANUSGRAPH_HOME=/opt/janusgraph
export JANUSGRAPH_DDL_DIR=`pwd`/ddl
export JANUSGRAPH_DDL_MOUNT=/tmp/ddl
