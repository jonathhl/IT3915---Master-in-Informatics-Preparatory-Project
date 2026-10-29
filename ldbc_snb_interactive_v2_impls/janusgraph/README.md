# LDBC SNB Interactive JanusGraph implementation

This directory contains the [JanusGraph](https://janusgraph.org/) implementation of the Interactive workload of the [LDBC SNB benchmark](https://github.com/ldbc/ldbc_snb_docs). The queries are written in Gremlin (`queries/*.gremlin`) and sent to a JanusGraph Server by the LDBC driver.

## Overview

* **JanusGraph 1.1.0** runs in Docker (image `janusgraph/janusgraph:1.1.0`). It stores its data in **BerkeleyDB**, inside the server process, which suits a single VM.
* The database files are stored on the host, in `scratch/data/` (bind mount), not inside Docker. The containers can be stopped and removed without losing data; only `scripts/delete-database.sh` deletes it. A backup is kept in `scratch/backup-data/`.
* The containers run as your own user (`--user $(id -u):$(id -g)`), so the files in `scratch/` belong to you and can be copied or deleted without `sudo`.
* The LDBC driver and the Bash scripts run on the host machine. The driver connects to the server at `ws://localhost:8182`.
* BerkeleyDB can only be opened by one process. The data is therefore loaded by a separate, temporary container while the server is stopped (`scripts/load-data.sh`).

```
CSV files (host) ──read-only──▶ loader container ──┐
                                                    ▼
                               scratch/data/ on the host (bind mount)
                                                    ▲
LDBC driver (host) ──ws://localhost:8182──▶ server container (snb-interactive-janusgraph)
```

## Requirements

* Bash and Docker
* Java 17 or newer (the driver and this implementation are compiled for Java 17)
* Maven 3, for building. If Maven is not installed, see [Building with Docker](#building-with-docker).
* About 4 GB of free memory for the server and 8 GB for the loader (configurable, see [Configuration](#configuration))

## Configuration

All settings are in `scripts/vars.sh`. Each one can be overridden by setting the environment variable before running a script, e.g. `JANUSGRAPH_HEAP_SIZE=16g scripts/start.sh`.

| Variable | Default | Meaning |
|---|---|---|
| `JANUSGRAPH_CONTAINER_ROOT` | `janusgraph/scratch` | Host directory for the database (`data/`) and its backup (`backup-data/`). For SF0.1 the database takes about 350 MB (about 15× the gzipped CSV files), and the backup the same again. |
| `JANUSGRAPH_VERSION` | `1.1.0` | JanusGraph Docker image version |
| `JANUSGRAPH_HEAP_SIZE` | `4g` | Java heap of the server. BerkeleyDB uses 65 % of it as its cache. |
| `JANUSGRAPH_EVALUATION_TIMEOUT` | `600000` | Maximum run time of one query, in ms |
| `JANUSGRAPH_PORT` | `8182` | Port of the server on the host |
| `JANUSGRAPH_LOADER_HEAP_SIZE` | `8g` | Java heap of the loader. Increase it for SF10 and larger. |
| `JANUSGRAPH_LOADER_THREADS` | `8` | Threads used by the loader |
| `JANUSGRAPH_LOADER_BATCH_SIZE` | `10000` | Rows per transaction while loading |
| `JANUSGRAPH_ENV_VARS` | (empty) | Extra `docker run` flags for the server, e.g. `--env gremlinserver.gremlinPool=16` |

If you change the port, also change `endpoint` in the `driver/*.properties` files.

## 1. Building

Build and install the LDBC driver, then build this implementation:

```bash
cd ldbc_snb_interactive_v2_driver
mvn clean install -DskipTests

cd ../ldbc_snb_interactive_v2_impls
mvn clean package -DskipTests -Pjanusgraph
```

This creates `janusgraph/target/janusgraph-2.0.0-SNAPSHOT.jar`, which contains the driver and this implementation and is used by the `driver/*.sh` scripts.

### Building with Docker

If Maven is not installed on the VM, the same build can run in a Maven container. Run this from the repository root (the directory that contains both `ldbc_snb_interactive_v2_driver` and `ldbc_snb_interactive_v2_impls`):

```bash
mkdir -p ~/.m2
docker run --rm --network host \
    --user "$(id -u):$(id -g)" \
    --volume "$(pwd)":"$(pwd)" --workdir "$(pwd)" \
    --volume ~/.m2:/m2 \
    maven:3.9-eclipse-temurin-21 \
    bash -c "cd ldbc_snb_interactive_v2_driver && mvn -Duser.home=/tmp -Dmaven.repo.local=/m2 install -DskipTests \
          && cd ../ldbc_snb_interactive_v2_impls && mvn -Duser.home=/tmp -Dmaven.repo.local=/m2 package -DskipTests -Pjanusgraph"
```

`--network host` is used because Maven could not resolve `repo.maven.apache.org` from Docker's default network on our VM.

## 2. Generating the data

Three inputs are needed. All are generated in the same way as for the Cypher implementation:

| Input | Location | Used by |
|---|---|---|
| Initial data set (CSV) | `ldbc_snb_datagen_spark/out-sf${SF}/graphs/csv/bi/composite-projected-fk/` | the loader |
| Substitution parameters | `ldbc_snb_interactive_v2_impls/parameters-sf${SF}/` | the driver |
| Update streams | `ldbc_snb_interactive_v2_impls/update-streams-sf${SF}/` | the driver |

* **CSV data set:** the loader reads the same files as the Cypher import. Generate them with Datagen as described in [`../cypher/README.md`](../cypher/README.md#generating-the-data-set), i.e. with `--explode-edges --epoch-millis --format-options header=false,quoteAll=true,compression=gzip`. Compressed (`.csv.gz`) and uncompressed files both work.
* **Parameters and update streams:** see "Inputs" in [`../README.md`](../README.md#inputs) (`scripts/generate-all.sh`).

> :warning: Check the generated parameter files before running the driver, see [Known issues](#known-issues).

## 3. Loading the data

1. Point the scripts to the CSV data set:

    * Locally generated data:

        ```bash
       cd ~/IT3915/IT3915---Master-in-Informatics-Preparatory-Project/ldbc_snb_interactive_v2_impls/janusgraph
        export LDBC_SNB_DATAGEN_DIR=~/IT3915/IT3915---Master-in-Informatics-Preparatory-Project/ldbc_snb_datagen_spark
        export SF=0.1
        . scripts/use-datagen-data-set.sh
      
        ```

    * Or the small sample data set (SF0.003):

        ```bash
        scripts/get-sample-data-set.sh
        . scripts/use-sample-data-set.sh
        ```

    Note the `.` in front of `scripts/use-*.sh`: these scripts set `JANUSGRAPH_CSV_DIR` in your current shell.

2. Load the data:

    ```bash
    scripts/load-in-one-step.sh
    ```

    This deletes the old database, starts the server, creates the schema (`ddl/schema.groovy`), stops the server, loads the CSV files (`ddl/load-data.groovy`) and starts the server again. SF0.1 takes about 2 minutes. The loader prints the number of rows and the time for every file.

3. Make a backup of the freshly loaded database:

    ```bash
    scripts/backup-database.sh
    ```

    The benchmark changes the data (inserts and deletes), so every run must start from this backup.

## 4. Running the benchmark

All commands are run from this `janusgraph/` directory, with the server running (`scripts/start.sh`) and the data loaded.

### Choose the scale factor

The driver reads its settings from `driver/*.properties`. The default files (`benchmark.properties`, `create-validation-parameters.properties`) are set to **SF0.1**. For other scale factors there is one file per SF:

```
driver/benchmark-sf{0.1,0.3,1,3,10}.properties
driver/create-validation-parameters-sf{0.1,0.3,1,3,10}.properties
```

Give the file as an argument to the script, e.g. `driver/benchmark.sh driver/benchmark-sf1.properties`. The scale factor of the file must match the loaded data set, and `parameters-sf${SF}/` and `update-streams-sf${SF}/` must exist.

### Validate the results (recommended before benchmarking)

The results of JanusGraph are checked against those of another implementation, e.g. Cypher/Neo4j, on the same data set:

1. In `../cypher/`, with Neo4j loaded with the same SF, create the expected results:

    ```bash
    driver/create-validation-parameters.sh driver/create-validation-parameters-sf0.1.properties
    ```

    This writes `../cypher/validation_params.json`.

2. Copy it here and validate JanusGraph:

    ```bash
    cp ../cypher/validation_params.json .
    scripts/restore-database.sh
    driver/validate.sh
    ```

    The driver prints the result per query. If some queries fail, their expected and actual results are written to `validation_params-failed-expected.json` and `validation_params-failed-actual.json`.

Restore the database after validating; validation also runs the update queries.

### Run the benchmark

```bash
scripts/restore-database.sh
driver/benchmark.sh                                   # SF0.1
driver/benchmark.sh driver/benchmark-sf1.properties   # another SF
```

The results are written to `janusgraph/results/` (the driver's default; add `results_dir=...` to the properties file to change it):

* `LDBC-SNB-results.json`: summary with throughput and latency per operation type
* `LDBC-SNB-results_log.csv`: one line per executed operation

The default files run a short test (`warmup=100`, `operation_count=250`). For a real run, increase `operation_count`. `time_compression_ratio` sets how fast the driver sends operations (lower = faster); `driver/determine-best-tcr.sh` searches for the lowest value the system can sustain.

### Read-only runs

To run only the read queries, disable the inserts and deletes in all properties files (and enable them again afterwards):

```bash
driver/disable-updates.sh
driver/enable-updates.sh
```

## Script reference

| Script | What it does |
|---|---|
| `scripts/start.sh` | Starts the server container (creates `scratch/data/` on first use) and waits until it accepts connections |
| `scripts/stop.sh` | Stops the server cleanly and removes the container; the data stays in `scratch/data/` |
| `scripts/restart.sh` | `stop.sh` + `start.sh`, e.g. after changing settings in `vars.sh` |
| `scripts/delete-database.sh` | Removes the container **and `scratch/data/`** |
| `scripts/create-schema.sh` | Sends `ddl/schema.groovy` to the running server |
| `scripts/load-data.sh` | Stops the server, loads the CSV files with a temporary container, starts the server |
| `scripts/load-in-one-step.sh` | `delete-database` + `start` + `create-schema` + `load-data` |
| `scripts/backup-database.sh` | Stops the server, copies `scratch/data/` to `scratch/backup-data/`, starts the server |
| `scripts/restore-database.sh` | Stops the server, replaces `scratch/data/` with `scratch/backup-data/`, starts the server |
| `scripts/use-datagen-data-set.sh`, `use-sample-data-set.sh` | Set `JANUSGRAPH_CSV_DIR` (run with `.`) |
| `scripts/get-sample-data-set.sh` | Downloads the SF0.003 sample data set |
| `driver/benchmark.sh`, `validate.sh`, `create-validation-parameters.sh` | Run the LDBC driver in the corresponding mode; take a properties file as optional argument |

## Implementation notes

* **Schema** (`ddl/schema.groovy`): JanusGraph allows one label per vertex, so the multi-labels of the Cypher schema are split: `Place` into `Continent`/`Country`/`City`, `Organisation` into `University`/`Company`, and `Message` into `Post`/`Comment`. Edge labels and directions are the same as in Cypher.
* **Ids:** the LDBC id is stored in the property `ldbcId` (the name `id` is used by JanusGraph itself). Every vertex label has a composite index on `ldbcId`.
* **Dates** are stored as `Long` epoch milliseconds, like in the CSV files.
* **Automatic schema creation is off** (`schema.default=none`): a label or property name that is not in the schema gives an error instead of being created.
* **No index on `creationDate`:** range lookups need a mixed index (Lucene/Elasticsearch), which this setup does not use.

## Known issues

* **Parameter files have an extra first column.** `paramgen.py` (`export_parameters` in `ldbc_snb_interactive_v2_driver/paramgen/`) writes an extra column `level_N` at the start of every `interactive-<query>.parquet` file when it is run with pandas 2 or 3. The driver reads the columns by position, so all values are shifted. The driver then stops with `Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]` (or silently uses wrong parameters). This affects every implementation, not only JanusGraph. Check a file with e.g. DuckDB: `DESCRIBE SELECT * FROM 'parameters-sf0.1/interactive-5.parquet'`. The first column must be `personId`.
* **Complex query 13b (shortest path) is slow**: in a test run on SF0.1 one execution took more than 40 s.

## Troubleshooting

* **`start.sh` waits forever or reports that the container stopped:** see `docker logs snb-interactive-janusgraph`.
* **`load-data.sh` says the graph already contains data:** loading only works on an empty database. Use `scripts/load-in-one-step.sh`, which starts from an empty database.
* **The server is stopped after a failed load:** `load-data.sh` stops the server before loading and only starts it again when loading succeeds. Fix the problem and run `scripts/load-in-one-step.sh`, or run `scripts/start.sh`.
* **`Could not connect to JanusGraph Server at ws://localhost:8182`:** the server is not running; run `scripts/start.sh`.
* **Queries time out:** increase `JANUSGRAPH_EVALUATION_TIMEOUT` and run `scripts/restart.sh`.
