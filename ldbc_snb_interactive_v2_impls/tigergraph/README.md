# LDBC SNB Interactive TigerGraph/GSQL implementation

This directory contains the [TigerGraph/GSQL](https://www.tigergraph.com) implementation of the Interactive workload of the [LDBC SNB benchmark](https://github.com/ldbc/ldbc_snb_docs).

This extension has been developed as a part of a preparatory project for a master thesis in the subject IT3915 at the Norwegian University of Science and Technology, and has been based on the existing implementation of Neo4j/Cypher. Necessary changes due to differences in architecture have been accounted for, and the following documentation should guide you through running a comparable benchmark of TigerGraph.

## Setup

The recommended environment is that the benchmark scripts (Bash) and the LDBC driver (Java 17) run on the host machine, while the TigerGraph database must run in a Docker container. Therefore, the requirements are as follows:

* Bash
* Java 17 (the TigerGraph connector uses `java.net.http` and is compiled with `--release 17`)
* Docker 19+
* Enough free space in the directory `${TIGERGRAPH_CONTAINER_ROOT}` (its default value is specified in `scripts/vars.sh`)
* Enough free space in the Docker directory `var/lib/docker`
* Enough free space in the directory `ldbc_snb_datagen_spark` for generated uncompressed CSVs

## Configuration

The default environment variables (e.g. TigerGraph version, container name, etc.) are stored in `scripts/vars.sh`. Adjust these as you see fit.

## Generating the data set

The TigerGraph implementation expects the data to be in `composite-projected-fk-uncompressed` (the `composite-projected-fk` CSV layout, uncompressed), without headers and with quoted fields, with the datetimes serialized as epoch milliseconds.
The simplest way to produce it, together with the substitution parameters and update streams, is the repository-wide `scripts/generate-all.sh`, which writes it to `out-sf${SF}/graphs/csv/bi/composite-projected-fk-uncompressed/`.
To generate data that conforms to this requirement, run Datagen with the `--explode-edges`, `--epoch-millis`, and the `--format-options header=false,quoteAll=true` options.
TigerGraph cannot load gzip-compressed files, so the initial load needs uncompressed CSV. Batches will be generated and loaded continously from generated parquet files.

In Datagen's directory (`ldbc_snb_datagen_spark`), issue the following commands. We assume that the Datagen project is built and `sbt` is available.

```bash
export SF=desired_scale_factor
export LDBC_SNB_DATAGEN_MAX_MEM=available_memory
export LDBC_SNB_DATAGEN_JAR=$(sbt -batch -error 'print assembly / assemblyOutputPath')
```

```bash
rm -rf out-sf${SF}/graphs/parquet/raw
tools/run.py \
    --cores $(nproc) \
    --memory ${LDBC_SNB_DATAGEN_MAX_MEM} \
    -- \
    --mode bi \
    --format csv \
    --scale-factor ${SF} \
    --output-dir out-sf${SF}/ \
    --explode-edges \
    --epoch-millis \
    --format-options header=false,quoteAll=true
mv out-sf${SF}/graphs/csv/bi/composite-projected-fk out-sf${SF}/graphs/csv/bi/composite-projected-fk-uncompressed
```

## Loading the data

1. Set the `${TIGERGRAPH_CSV_DIR}` environment variable.

    * To use a locally generated data set, set the `${LDBC_SNB_DATAGEN_DIR}` and `${SF}` environment variables and run:

        ```bash
        export TIGERGRAPH_CSV_DIR=${LDBC_SNB_DATAGEN_DIR}/out-sf${SF}/graphs/csv/bi/composite-projected-fk-uncompressed/
        ```

        Or, simply run:

        ```bash
        . scripts/use-datagen-data-set.sh
        ```

    * To download and use the sample data set, run:

        ```bash
        scripts/get-sample-data-set.sh
        . scripts/use-sample-data-set.sh
        ```

2. Load the data:

    ```bash
    scripts/load-in-one-step.sh
    ```

3. The substitution parameters should be generated using the [`paramgen`](https://github.com/ldbc/ldbc_snb_interactive_v2_driver/tree/main/paramgen).

## Running the benchmark

To run the scripts of benchmark framework, edit the `driver/{create-validation-parameters,validate,benchmark}.properties` files, then run their script, one of:

```bash
driver/create-validation-parameters.sh
driver/validate.sh
driver/benchmark.sh
```

:warning: The default workload contains updates which change the state of the database. Therefore, **the database needs to be reloaded or restored from backup before each run**. Use the provided `scripts/backup-database.sh` and `scripts/restore-database.sh` scripts to achieve this.

## Predefined scripts (optional)

The previously mentioned steps guide you through generating the data, building the database and running the benchmark from scratch with your preferred configurations. If you want to just run a single predefined script, then first run `setup-ldbc-native.sh`, then generate the data with `scripts/generate-all.sh` (see `setup-ldbc-native-commands.txt`), and finally run `setup-tigergraph-gsql-native.sh`. The latter builds the connector, loads the data, smoke-tests the REST endpoint and takes a backup. Its scale factor (SF) is set at the top of the script and defaults to 3, matching `setup-neo4j-cypher-native.sh`, so the two systems are benchmarked on the same data set.

## Notes

Occasionally, `driver/validate.sh` and `driver/benchmark.sh` fail because of operations timing out. This is likely because TigerGraph has a standard timeout-value of 16 seconds, and interactive complex query 14 often uses more than 16 seconds. A workaround for this error is to use these commands:

```bash
. scripts/vars.sh
tg_gadmin config set RESTPP.Factory.DefaultQueryTimeoutSec 60
tg_gadmin config apply -y
tg_gadmin restart restpp -y
tg_gadmin config get RESTPP.Factory.DefaultQueryTimeoutSec
```

This will set the timeout to 60 seconds, which we experienced as being a "sweet spot" during testing. Alternatively, `setup-tigergraph-gsql-native.sh` can be updated to include this change. We did not implement this as a permanent fix because of reservations for "band-aid" fixes.