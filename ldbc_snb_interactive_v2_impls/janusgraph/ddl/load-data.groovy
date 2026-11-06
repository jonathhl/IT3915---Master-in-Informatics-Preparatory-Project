// Bulk loader for the LDBC SNB initial snapshot.
// Usage (inside a container, see scripts/load-data.sh):
//   java -cp "/opt/janusgraph/lib/*" groovy.ui.GroovyMain load-data.groovy <csv dir> <storage dir> <threads> <batch size>
//
// Input: the composite-projected-fk CSV files, the same files the Cypher implementation imports:
//   <csv dir>/initial_snapshot/{static,dynamic}/<Entity>/part-*.csv(.gz)
// They have no header line, use '|' as separator, quote every value and store dates as epoch milliseconds.
// The column order is described by the Neo4j header files in ../cypher/headers/ and repeated below.
//
// The graph is opened directly from the BerkeleyDB files instead of going through the JanusGraph Server:
//   - BerkeleyDB can only be opened by one process, so the server must be stopped while this runs
//   - the transactions are started with enableBatchLoading(), which turns off consistency checks and the
//     "does this vertex exist" reads, which makes loading much faster. This is only safe because nothing else
//     writes to the graph during the load.
//     (The global storage.batch-loading=true option does the same, but it also turns off BerkeleyDB's own
//     transactions, and JanusGraph 1.1 cannot open any transaction in that mode with BerkeleyDB.)

import groovy.transform.CompileStatic
import org.apache.tinkerpop.gremlin.structure.VertexProperty
import org.janusgraph.core.JanusGraphFactory

import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.Semaphore
import java.util.zip.GZIPInputStream

// ---------------------------------------------------------------- CSV parsing

// Splits one line on '|'. Values are in double quotes; a quote inside a value is written as "".
@CompileStatic
static List<String> parseLine(String line) {
    final List<String> fields = new ArrayList<>()
    final StringBuilder value = new StringBuilder()
    boolean inQuotes = false
    for (int i = 0; i < line.length(); i++) {
        final char c = line.charAt(i)
        if (inQuotes) {
            if (c == (char) '"') {
                if (i + 1 < line.length() && line.charAt(i + 1) == (char) '"') {
                    value.append((char) '"')
                    i++
                } else {
                    inQuotes = false
                }
            } else {
                value.append(c)
            }
        } else if (c == (char) '"') {
            inQuotes = true
        } else if (c == (char) '|') {
            fields.add(value.toString())
            value.setLength(0)
        } else {
            value.append(c)
        }
    }
    fields.add(value.toString())
    return fields
}

// Calls rowHandler for every line of every part-*.csv / part-*.csv.gz file in dir.
static void eachRow(File dir, int expectedColumns, Closure rowHandler) {
    if (!dir.isDirectory()) {
        throw new FileNotFoundException("CSV directory not found: ${dir}")
    }
    def files = dir.listFiles().findAll { it.name.startsWith('part-') && (it.name.endsWith('.csv') || it.name.endsWith('.csv.gz')) }
    for (File file : files.sort { it.name }) {
        InputStream input = new FileInputStream(file)
        if (file.name.endsWith('.gz')) {
            input = new GZIPInputStream(input, 1 << 16)
        }
        input.withReader('UTF-8') { reader ->
            int lineNumber = 0
            reader.eachLine { String line ->
                lineNumber++
                if (line.isEmpty()) {
                    return
                }
                def row = parseLine(line)
                if (row.size() != expectedColumns) {
                    throw new IllegalArgumentException("${file}:${lineNumber}: expected ${expectedColumns} columns, " +
                            "found ${row.size()}. Is this the composite-projected-fk data set (without header lines)?")
                }
                rowHandler(row)
            }
        }
    }
}

// ---------------------------------------------------------------- what to load

// Vertex files. 'id' is stored as ldbcId; 'type' is not stored but gives the label of Place
// (Continent/Country/City) and Organisation (University/Company), since JanusGraph allows one label per vertex.
// 'idSpace' is the name the edge files use for these vertices (e.g. Place covers Continent, Country and City).
VERTICES = [
    [dir: 'static/Place',        idSpace: 'Place',        columns: ['id', 'name', 'url', 'type']],
    [dir: 'static/Organisation', idSpace: 'Organisation', columns: ['id', 'type', 'name', 'url']],
    [dir: 'static/TagClass',     idSpace: 'TagClass',     label: 'TagClass', columns: ['id', 'name', 'url']],
    [dir: 'static/Tag',          idSpace: 'Tag',          label: 'Tag',      columns: ['id', 'name', 'url']],
    [dir: 'dynamic/Person',      idSpace: 'Person',       label: 'Person',
     columns: ['creationDate', 'id', 'firstName', 'lastName', 'gender', 'birthday', 'locationIP', 'browserUsed', 'speaks', 'email']],
    [dir: 'dynamic/Forum',       idSpace: 'Forum',        label: 'Forum',    columns: ['creationDate', 'id', 'title']],
    [dir: 'dynamic/Post',        idSpace: 'Post',         label: 'Post',
     columns: ['creationDate', 'id', 'imageFile', 'locationIP', 'browserUsed', 'language', 'content', 'length']],
    [dir: 'dynamic/Comment',     idSpace: 'Comment',      label: 'Comment',
     columns: ['creationDate', 'id', 'locationIP', 'browserUsed', 'content', 'length']],
]

// Edge files. 'from' and 'to' are the LDBC ids of the end points, looked up in the vertices loaded above.
// Edge labels and directions are the same as in the Cypher implementation.
def staticEdge = { String name, String label, String from, String to ->
    [dir: "static/${name}", label: label, from: from, to: to, columns: ['from', 'to']]
}
def dynamicEdge = { String name, String label, String from, String to, List<String> extra = [], Map constants = [:] ->
    [dir: "dynamic/${name}", label: label, from: from, to: to, columns: ['creationDate', 'from', 'to'] + extra,
     constants: constants]
}
EDGES = [
    staticEdge('Place_isPartOf_Place',              'IS_PART_OF',     'Place',        'Place'),
    staticEdge('Organisation_isLocatedIn_Place',    'IS_LOCATED_IN',  'Organisation', 'Place'),
    staticEdge('TagClass_isSubclassOf_TagClass',    'IS_SUBCLASS_OF', 'TagClass',     'TagClass'),
    staticEdge('Tag_hasType_TagClass',              'HAS_TYPE',       'Tag',          'TagClass'),
    dynamicEdge('Person_isLocatedIn_City',          'IS_LOCATED_IN',  'Person',       'Place'),
    dynamicEdge('Person_knows_Person',              'KNOWS',          'Person',       'Person'),
    dynamicEdge('Person_hasInterest_Tag',           'HAS_INTEREST',   'Person',       'Tag'),
    dynamicEdge('Person_studyAt_University',        'STUDY_AT',       'Person',       'Organisation', ['classYear']),
    dynamicEdge('Person_workAt_Company',            'WORK_AT',        'Person',       'Organisation', ['workFrom']),
    dynamicEdge('Person_likes_Post',                'LIKES',          'Person',       'Post'),
    dynamicEdge('Person_likes_Comment',             'LIKES',          'Person',       'Comment'),
    dynamicEdge('Forum_hasModerator_Person',        'HAS_MODERATOR',  'Forum',        'Person'),
    dynamicEdge('Forum_hasMember_Person',           'HAS_MEMBER',     'Forum',        'Person'),
    dynamicEdge('Forum_hasTag_Tag',                 'HAS_TAG',        'Forum',        'Tag'),
    dynamicEdge('Forum_containerOf_Post',           'CONTAINER_OF',   'Forum',        'Post'),
    dynamicEdge('Post_hasCreator_Person',           'HAS_CREATOR',    'Post',         'Person', [], [isPost: true]),
    dynamicEdge('Post_hasTag_Tag',                  'HAS_TAG',        'Post',         'Tag'),
    dynamicEdge('Post_isLocatedIn_Country',         'IS_LOCATED_IN',  'Post',         'Place'),
    dynamicEdge('Comment_hasCreator_Person',        'HAS_CREATOR',    'Comment',      'Person', [], [isPost: false]),
    dynamicEdge('Comment_hasTag_Tag',               'HAS_TAG',        'Comment',      'Tag'),
    dynamicEdge('Comment_isLocatedIn_Country',      'IS_LOCATED_IN',  'Comment',      'Place'),
    dynamicEdge('Comment_replyOf_Post',             'REPLY_OF',       'Comment',      'Post'),
    dynamicEdge('Comment_replyOf_Comment',          'REPLY_OF',       'Comment',      'Comment'),
]

// value types, matching the property keys in schema.groovy; everything else is a String
LONG_COLUMNS = ['id', 'creationDate', 'birthday', 'length', 'classYear', 'workFrom'] as Set
// LIST cardinality in the schema; the CSV separates the values with ';'
LIST_COLUMNS = ['speaks', 'email'] as Set

// ---------------------------------------------------------------- arguments and graph

if (args.length != 4) {
    throw new IllegalArgumentException('Usage: load-data.groovy <csv dir> <storage dir> <threads> <batch size>')
}
def snapshotDir = new File(args[0], 'initial_snapshot')
def storageDir = args[1]
int threads = args[2] as int
int batchSize = args[3] as int

def graph = JanusGraphFactory.build()
        .set('storage.backend', 'berkeleyje')
        .set('storage.directory', storageDir)
        // the id maps below also need heap, so BerkeleyDB gets a smaller share than its default 65 %
        .set('storage.berkeleyje.cache-percentage', 30)
        // same as the server: fail on labels or properties that are not in the schema
        .set('schema.default', 'none')
        .open()

def pool = Executors.newFixedThreadPool(threads)

// Maps LDBC id -> JanusGraph vertex id, one map per idSpace. Edges are added by vertex id, which in
// a batch-loading transaction needs no index lookup or read from disk.
def vertexIds = [:]

// Reads all rows in dir and handles them in batches of batchSize rows on the thread pool.
// Every batch is one transaction. Returns the number of rows.
def loadFile = { String dir, int columns, Closure handleRow ->
    def futures = []
    // at most 2 batches per thread are waiting in memory, so reading does not run far ahead of writing
    def permits = new Semaphore(threads * 2)
    long rows = 0
    def submit = { List<List<String>> batch ->
        permits.acquire()
        futures << pool.submit({
            try {
                def tx = graph.buildTransaction().enableBatchLoading().start()
                try {
                    batch.each { handleRow(tx, it) }
                    tx.commit()
                } catch (Throwable t) {
                    tx.rollback()
                    throw t
                }
            } finally {
                permits.release()
            }
            return null
        } as Callable)
    }
    def batch = []
    eachRow(new File(snapshotDir, dir), columns) { row ->
        batch << row
        rows++
        if (batch.size() == batchSize) {
            submit(batch)
            batch = []
        }
    }
    if (batch) {
        submit(batch)
    }
    // waits for every batch; get() rethrows the error of a failed batch
    futures.each { ((Future) it).get() }
    return rows
}

def timed = { String what, Closure<Long> action ->
    long start = System.nanoTime()
    long rows = action()
    double seconds = (System.nanoTime() - start) / 1e9
    println String.format('  %-36s %,12d rows %8.1f s', what, rows, seconds)
    return rows
}

// ---------------------------------------------------------------- load

long startTime = System.nanoTime()
try {
    def checkTx = graph.newTransaction()
    def hasSchema = checkTx.containsVertexLabel('Person')
    def isEmpty = !checkTx.traversal().V().limit(1).hasNext()
    checkTx.rollback()
    if (!hasSchema) {
        throw new IllegalStateException('No schema found. Run scripts/create-schema.sh before loading.')
    }
    if (!isEmpty) {
        throw new IllegalStateException('The graph already contains data. Run scripts/delete-database.sh and ' +
                'scripts/create-schema.sh first, or use scripts/load-in-one-step.sh.')
    }

    println "Loading ${snapshotDir} with ${threads} threads, ${batchSize} rows per transaction"
    long vertexCount = 0
    long edgeCount = 0

    println 'Vertices:'
    VERTICES.each { spec ->
        List<String> columns = spec.columns
        def ids = vertexIds.computeIfAbsent(spec.idSpace) { new ConcurrentHashMap<Long, Object>() }
        vertexCount += timed(spec.dir) {
            loadFile(spec.dir, columns.size()) { tx, List<String> row ->
                def label = spec.label ?: row[columns.indexOf('type')]
                def vertex = tx.addVertex(label)
                Long ldbcId = null
                for (int i = 0; i < columns.size(); i++) {
                    def column = columns[i]
                    def value = row[i]
                    // empty values are not stored, like the Cypher import (--ignore-empty-strings) and the
                    // insert queries do, e.g. a Post has either content or imageFile
                    if (column == 'type' || value.isEmpty()) {
                        continue
                    }
                    if (column == 'id') {
                        ldbcId = Long.parseLong(value)
                        vertex.property('ldbcId', ldbcId)
                    } else if (LIST_COLUMNS.contains(column)) {
                        value.split(';').each { vertex.property(VertexProperty.Cardinality.list, column, it) }
                    } else if (LONG_COLUMNS.contains(column)) {
                        vertex.property(column, Long.parseLong(value))
                    } else {
                        vertex.property(column, value)
                    }
                }
                // JanusGraph assigns the vertex id when the vertex is created, so it is known before the commit
                if (ids.put(ldbcId, vertex.id()) != null) {
                    throw new IllegalStateException("Duplicate ${spec.idSpace} id ${ldbcId} in ${spec.dir}")
                }
            }
        }
    }

    println 'Edges:'
    EDGES.each { spec ->
        List<String> columns = spec.columns
        int fromColumn = columns.indexOf('from')
        int toColumn = columns.indexOf('to')
        def fromIds = vertexIds[spec.from]
        def toIds = vertexIds[spec.to]
        Map constants = spec.constants ?: [:]
        // all edge properties (creationDate, classYear, workFrom) are Long values
        def propertyColumns = (0..<columns.size()).findAll { it != fromColumn && it != toColumn }
        edgeCount += timed(spec.dir) {
            loadFile(spec.dir, columns.size()) { tx, List<String> row ->
                def fromId = fromIds.get(Long.parseLong(row[fromColumn]))
                def toId = toIds.get(Long.parseLong(row[toColumn]))
                if (fromId == null || toId == null) {
                    throw new IllegalStateException("${spec.dir}: no vertex for edge ${row[fromColumn]} -> ${row[toColumn]}")
                }
                def keyValues = []
                propertyColumns.each { i ->
                    if (!row[i].isEmpty()) {
                        keyValues << columns[i] << Long.parseLong(row[i])
                    }
                }
                constants.each { key, value -> keyValues << key << value }
                tx.getVertex(fromId).addEdge(spec.label, tx.getVertex(toId), *keyValues)
            }
        }
    }

    println String.format('Loaded %,d vertices and %,d edges in %.1f s',
            vertexCount, edgeCount, (System.nanoTime() - startTime) / 1e9)
} finally {
    pool.shutdownNow()
    graph.close()
}
