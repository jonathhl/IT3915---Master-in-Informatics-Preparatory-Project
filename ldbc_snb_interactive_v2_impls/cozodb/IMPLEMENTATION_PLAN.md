# Implementation plan: CozoDB for LDBC SNB Interactive v2

## Context
The repo benchmarks Neo4j (`cypher/`) and TigerGraph (`tigergraph/`) on LDBC SNB Interactive v2. CozoDB (a Datalog database written in Rust, queried with CozoScript) is added as a third system in the module `ldbc_snb_interactive_v2_impls/cozodb/`. The module copies the layout and conventions of the TigerGraph module.

Decisions:
- **Deployment:** `cozo server` (RocksDB engine) runs in a Docker container built from `scripts/Dockerfile`, because Cozo has no official image. The driver calls it over HTTP: `POST http://localhost:9070/text-query` with the body `{"script": ..., "params": {...}}`.
- **Data source:** the `composite-projected-fk-uncompressed` CSVs that TigerGraph also uses (headerless, quoted, `|`-separated, epoch millis, exploded edges). `generate-all.sh` needs no changes.
- **Query files:** `queries/*.cozo`. Cozo's `$param` syntax matches the default `QueryStore` prefix. The script text and the params are sent separately, so no string substitution is needed.
- **Version:** Cozo 0.7.6, the latest release. The Linux x86_64 binary comes from the GitHub releases page.

### Server quirk in 0.7.6 (verified in `cozo-bin/src/server.rs`)
- The released 0.7.6 binaries ignore `--bind`/`--port` and always listen on `127.0.0.1:3000`. The upstream fix ([cozodb/cozo#222](https://github.com/cozodb/cozo/issues/222), January 2024) was never released.
- Auth is skipped only when the server runs with `--bind 127.0.0.1`.
- The container's workaround:
  - Cozo runs with `--bind 127.0.0.1 --port 3000`, so no auth token is needed.
  - `socat` forwards container port 9070 → `127.0.0.1:3000`.
  - The port is published on loopback only (`127.0.0.1:9070`), so nothing outside the VM can reach the unauthenticated server.

## Status

| Step | Status |
|---|---|
| 1. `pom.xml` (module + root profile) | Done |
| 2. `.gitignore` | Done |
| 3. `scripts/` | Written, not yet run on the Linux VM |
| 4. `src/` | To do |
| 5. `ddl/` | To do |
| 6. `queries/` | To do |
| 7. `driver/` | To do |

---

## 1. pom.xml
- `cozodb/pom.xml` is a copy of `tigergraph/pom.xml` with the artifact ID `cozodb`. It uses Java 17 (`java.net.http`), the shade plugin, and `common` as its only dependency; Jackson comes in transitively.
- The root `pom.xml` has `cozodb` in the `all` profile plus its own `cozodb` profile.
- The build output is `cozodb/target/cozodb-2.0.0-SNAPSHOT.jar`.

## 2. .gitignore
- `cozodb/.gitignore` is a copy of `tigergraph/.gitignore` (target, validation files, `*.report`, `scratch/`) plus `*.cozo_auth`.

## 3. scripts/
Every script starts with the same `cd` + `. scripts/vars.sh` preamble as TigerGraph. The host only needs Docker (without sudo) and bash; `curl` and `jq` run inside the container.

| File | Contents |
|---|---|
| `Dockerfile` | `debian:bookworm-slim` + `ca-certificates curl jq socat`. Downloads `cozo-${COZO_VERSION}-x86_64-unknown-linux-gnu.gz` (aarch64 when `TARGETARCH=arm64`). Packages are installed inside the image, so no sudo or apt rights are needed on the VM |
| `docker-entrypoint.sh` | Starts `socat` on 9070, then `exec cozo server --engine rocksdb --path /data/cozo.db --bind 127.0.0.1 --port 3000` |
| `cozo-query.sh` | Runs inside the container. Reads a script from stdin, takes optional params JSON as `$1`, posts it to `127.0.0.1:3000/text-query`. Exits 1 and prints `display` when the response has `"ok": false` |
| `vars.sh` | `COZODB_CONTAINER_NAME`, `COZODB_VERSION`, `COZODB_IMAGE`, `COZODB_PORT`, `COZODB_CONTAINER_ROOT=scratch`, `COZODB_DATA_DIR`, `COZODB_BACKUP_DIR`, `COZODB_DATA_MOUNT=/data`, `COZODB_CSV_MOUNT=/csv`, `COZODB_DDL_DIR`. Helpers: `cozo_query [params-json] < script` and `cozo_query_file <file> [params-json]` (both through `docker exec`) |
| `build.sh` | `mvn clean package -DskipTests -Pcozodb` from the impls root, plus `docker build` of `cozodb/scripts/` |
| `start.sh` | `docker start` if the container exists. Otherwise `docker run` as the host user, publishing `127.0.0.1:${COZODB_PORT}:9070`, with `scratch/data` on `/data` and the CSV dir read-only on `/csv`. Then waits until `?[x] := x = 1` answers, and prints the container log if it dies |
| `stop.sh`, `restart.sh`, `delete-database.sh` | Same as TigerGraph without gadmin. `delete-database.sh` removes the container and `scratch/data` |
| `create-schema.sh` | Sends `ddl/schema-nodes.cozo`, `ddl/schema-edges.cozo` and `ddl/indices.cozo`, one request per file |
| `load-data.sh` | Runs every `ddl/load/<Entity>.cozo` once per CSV part file in `initial_snapshot/{static,dynamic}/<Entity>/`, with `__FILE__` replaced by that file's `file:///csv/...` URL. Prints progress and time per entity |
| `load-in-one-step.sh` | Checks that the CSV dir exists and has no `.gz` files, then stop → delete → start → create-schema → load-data |
| `backup-database.sh` / `restore-database.sh` | Stop the container, copy `scratch/data` ↔ `scratch/backup-data`, start again |
| `use-datagen-data-set.sh`, `use-sample-data-set.sh`, `get-sample-data-set.sh` | TigerGraph versions, using `COZODB_CSV_DIR` |

**Contract for `ddl/`:**
- Each ddl file is sent as one script. A file with several statements wraps each one in `{ }`; this works for `:create` and for `{::index create ...}` alike.
- Load templates are named after their CSV folder (e.g. `Person_knows_Person.cozo`) and read the file with `CsvReader(url: '__FILE__', has_headers: false, delimiter: '|', types: [...])`.

## 4. src/
Package `org.ldbcouncil.snb.impls.workloads.cozodb`. Each class mirrors its TigerGraph counterpart.

- **`CozoDbConnectionState`:** reads `endpoint` (`http://localhost:9070`). There is no auth token. It has one shared `HttpClient` and the method `runQuery(String script, Map<String,Object> params)`:
  - POSTs JSON `{"script","params"}` to `/text-query`, using Jackson's `ObjectMapper`.
  - The response is `{"ok":true,"headers":[...],"rows":[[...]]}`. Rows are zipped with headers into `List<Map<String,Object>>`, so `toResult(Map row)` works like in the TigerGraph handlers.
  - When `ok` is false, throws `DbException` with `message`/`display`.
  - Honors `isPrintResults()`.
- **`CozoDbQueryStore`:** `super(path, ".cozo")` and a `getConverter()` override. Copy the param maps from `TigerGraphQueryStore` (dates as epoch millis via `getTime()`, the same param names). Insert1/4/6/7 need list params:
  - Tag lists → `List<Long>`.
  - University/company lists → `List<List<Long>>` (`[orgId, year]`), unpacked with `x in $studyAt, o = get(x,0), y = get(x,1)`.
  - Emails and languages → `List<String>`.
- **`converter/CozoDbConverter`:** extends `Converter`; makes sure dates and lists serialize as JSON numbers and arrays.
- **`operationhandlers/CozoDb{List,Singleton,Update}OperationHandler`:** copies of the TigerGraph ones with the state type swapped. The singleton handler passes `null` on an empty result, so Q13 returns -1.
- **`CozoDb`:** extends `BaseDb<CozoDbQueryStore>`.
  - `getQueryString` returns `state.getQueryStore().getParameterizedQuery(QueryType.X)`, as in `CypherDb`.
  - Copy the row helpers `asLong/asInt/asString/asBoolean/asStringList/asLongList/asOrganizations` and the `toResult` bodies from `TigerGraphDb`.
  - Column names come from the CozoScript head `?[friendId, friendLastName, ...]`, so each query head must use the names that `toResult` reads.
- **`interactive/CozoDbInteractiveDb`:** copy `TigerGraphInteractiveDb`, registering the same 40 handlers.

## 5. ddl/
CozoScript stored relations (`:create name {key cols => value cols}`). Dates and ids are `Int`.
- **`schema-nodes.cozo`:**
  - `place` (with `type`), `organisation` (with `type`), `tag`, `tagclass`.
  - `person {id => firstName, lastName, gender, birthday, creationDate, locationIP, browserUsed, speaks: [String], email: [String]}`.
  - `forum`, `post {id => ..., imageFile: String?, language: String?, content: String?, length}`, `comment`.
- **`schema-edges.cozo`:** one relation per projected-fk edge file, keyed by both endpoints, e.g. `knows {p1, p2 => creationDate}`, `post_hasCreator {post => person}`, `comment_replyOf_post {comment => post}`, `likes_post {person, post => creationDate}`, `forum_hasMember {forum, person => creationDate}`, `person_studyAt {person, org => classYear}`.
  - `knows` is stored in **both directions** at load time, so traversals never need a union.
- **`indices.cozo`:** reverse indices (`{::index create rel:rev {b, a}}`) on every edge that queries traverse backwards: hasCreator, replyOf, containerOf, hasTag, likes, hasMember, isLocatedIn. Also `person:firstName` for IC1.
- **`load/<Entity>.cozo` templates**, e.g.:
  ```
  ?[creationDate, id, firstName, ...] <~ CsvReader(url: '__FILE__', types: ['Int','Int','String',...,'String?'], has_headers: false, delimiter: '|')
  ?[...] := *raw..., speaks = split(speaksRaw, ';')   # chained
  :put person {id => ...}
  ```
  The column order of each file is listed in the `DEFINE HEADER` lines of `tigergraph/ddl/load.gsql`.

## 6. queries/
40 files, `interactive-{complex-1..14, short-1..7, update-1..8, delete-1..8}.cozo`, ported from `cypher/queries/*.cypher`. The TigerGraph port is a second reference for the result column names.
- **Patterns:**
  - Variable-length paths use recursive rules: IC1 (knows up to depth 3, minimum distance via `min()`), IC12 (tagclass hierarchy), IS2/IS6/IS7 (replyOf chains).
  - Sorting and limits use `:order -col, col` and `:limit $limit`.
- **IC13:** the built-in `ShortestPathBFS(*knows[], start[], goal[])`. An empty result becomes -1 through the singleton handler.
- **IC14a/b:**
  - Weighted edges come from an inline rule: interaction count over replyOf between creators, then `max(1, round(40 - sqrt(n)))`.
  - The path itself comes from `ShortestPathDijkstra(weighted[], start[], goal[], undirected: true)`.
  - Check what 14a and 14b each expect: 14b may need all cheapest paths (`KShortestPathYen` or a custom approach). Compare against Cypher/TigerGraph.
- **Updates:** chained `{ ... :put ... } { ... :put ... }` blocks, which Cozo runs as one transaction. IU8 writes `knows` in both directions.
- **Deletes:**
  - Cozo has no cascade, so each delete must `:rm` from **every** relation that touches the deleted node.
  - DEL1 collects messages with a recursive replyOf rule (see `cypher/queries/interactive-delete-1.cypher`), plus the Album/Wall forums the person moderates and their threads.
  - DEL4/6/7 reuse the same subthread rule.
- **Order:** short reads first (they validate the schema), then updates and deletes (so the update streams run), then the complex queries.

## 7. driver/
Copy the 17 files from `tigergraph/driver/`:
- In the `.properties` files:
  - Replace the TigerGraph connection block with `endpoint=http://localhost:9070` and `queryDir=queries/`. No user, password or token is needed.
  - Set `db=org.ldbcouncil.snb.impls.workloads.cozodb.interactive.CozoDbInteractiveDb`.
- In `benchmark.sh`, `validate.sh` and `create-validation-parameters.sh`, use `target/cozodb-2.0.0-SNAPSHOT.jar`.
- Copy the enable/disable and `determine-best-tcr.sh` scripts unchanged.
- Leave out the duplicated short/insert/delete block at the end of `tigergraph/driver/benchmark.properties`.

## Afterwards (optional)
- `cozodb/README.md`, modeled on `tigergraph/README.md`.
- A root `setup-cozodb-native.sh` modeled on `setup-tigergraph-gsql-native.sh`: Docker check, Java 17/Maven, copy the SF property files, build, set the CSV dir, load, smoke check, backup.

## Verification
1. `scripts/build.sh`: the jar and the Docker image build.
2. Sample data: `scripts/get-sample-data-set.sh && . scripts/use-sample-data-set.sh && scripts/load-in-one-step.sh`.
3. Smoke check:
   - From the container: `. scripts/vars.sh && echo '?[count(id)] := *person{id}' | cozo_query`.
   - From the host, the path the driver uses: `curl -s -d '{"script":"?[x] := x = 1"}' -H 'Content-Type: application/json' localhost:9070/text-query`.
   - IS1 for one Person id from the CSV.
4. `scripts/backup-database.sh`.
5. Cross-validate against Neo4j: `cp ../cypher/validation_params.json . && driver/validate.sh`. Fix queries until every check passes, then `scripts/restore-database.sh`.
6. SF3 run: `scripts/restore-database.sh && driver/benchmark.sh`, then compare `results/` with the TigerGraph and Neo4j runs.
