// Sends a Groovy script file to the JanusGraph Server and prints the result.
// Usage (inside the container): bin/gremlin.sh -e submit-script.groovy <script-file>
// The script runs on the server, where `graph` is bound, instead of opening a second
// JanusGraph instance in the console (which fails with the embedded BerkeleyDB backend).

cluster = Cluster.open('conf/remote.yaml')
client = cluster.connect()
try {
    client.submit(new File(args[0]).text).all().get().each { println it.getString() }
} finally {
    cluster.close()
}
