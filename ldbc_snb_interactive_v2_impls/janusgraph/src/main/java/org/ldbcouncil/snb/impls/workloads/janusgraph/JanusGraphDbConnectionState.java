package org.ldbcouncil.snb.impls.workloads.janusgraph;

import org.apache.tinkerpop.gremlin.driver.Client;
import org.apache.tinkerpop.gremlin.driver.Cluster;
import org.apache.tinkerpop.gremlin.driver.Result;
import org.apache.tinkerpop.gremlin.util.ser.Serializers;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.impls.workloads.BaseDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.QueryStore;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Holds the connection to the JanusGraph Server (running in Docker) for the whole benchmark run.
 * Equivalent of CypherDbConnectionState (Neo4j driver) and PostgresDbConnectionState (Hikari pool).
 *
 * Connection settings are read from the driver .properties file:
 *   endpoint  - address of the Gremlin Server, e.g. ws://localhost:8182 (port 8182 is the JanusGraph default)
 *   user      - optional, only needed if authentication is enabled on the server
 *   password  - optional, only needed if authentication is enabled on the server
 *
 * Unlike Neo4j, no session is opened per query: the Gremlin Client is thread-safe and pools its own
 * connections, so one Client is created here and shared by all benchmark threads.
 */
public class JanusGraphDbConnectionState<TDbQueryStore extends QueryStore> extends BaseDbConnectionState<TDbQueryStore>
{
    private static final int DEFAULT_PORT = 8182;

    protected final Cluster cluster;
    protected final Client client;

    public JanusGraphDbConnectionState( Map<String, String> properties, TDbQueryStore store ) throws DbException
    {
        super( properties, store );

        final URI endpoint = parseEndpoint( properties.get( "endpoint" ) );
        final String username = properties.get( "user" );
        final String password = properties.get( "password" );

        // GraphBinary is the default serializer of JanusGraph Server 1.x; client and server must use the same one
        final Cluster.Builder builder = Cluster.build()
                .addContactPoint( endpoint.getHost() )
                .port( endpoint.getPort() == -1 ? DEFAULT_PORT : endpoint.getPort() )
                .serializer( Serializers.GRAPHBINARY_V1 );
        if ( username != null && password != null )
        {
            builder.credentials( username, password );
        }
        cluster = builder.create();

        // init() opens the connections right away, so a server that is not running fails here
        // with a clear error instead of on the first query
        try
        {
            client = cluster.connect().init();
        }
        catch ( RuntimeException e )
        {
            cluster.close();
            throw new DbException( "Could not connect to JanusGraph Server at " + endpoint + ". Is the container running?", e );
        }
    }

    /**
     * Accepts "ws://host:port" or just "host:port"; defaults to localhost:8182 when no endpoint is set.
     */
    private static URI parseEndpoint( String endpoint )
    {
        if ( endpoint == null || endpoint.isBlank() )
        {
            endpoint = "ws://localhost:" + DEFAULT_PORT;
        }
        if ( !endpoint.contains( "://" ) )
        {
            endpoint = "ws://" + endpoint;
        }
        return URI.create( endpoint );
    }

    /**
     * Sends a Gremlin script with its parameter bindings to the server and waits for all results.
     * Shared by the list, singleton and update operation handlers, so the error handling is in one place.
     *
     * The parameters are sent as bindings (not pasted into the script text), so the server can cache
     * the compiled script and reuse it for every execution of the same query.
     *
     * @return the result objects; for queries ending in project(...) each object is a Map<String, Object>
     */
    public List<Object> execute( String operationName, String query, Map<String, Object> parameters ) throws DbException
    {
        // the .gremlin files are written one by one, so give a clear error for a query that is still empty
        if ( query == null || query.isBlank() )
        {
            throw new DbException( "No Gremlin query found for " + operationName + " (is its .gremlin file still empty?)" );
        }

        logQuery( operationName, query );
        try
        {
            final List<Result> results = client.submit( query, parameters ).all().get();
            final List<Object> objects = new ArrayList<>( results.size() );
            for ( Result result : results )
            {
                objects.add( result.getObject() );
            }
            return objects;
        }
        catch ( InterruptedException e )
        {
            Thread.currentThread().interrupt();
            throw new DbException( e );
        }
        catch ( ExecutionException | RuntimeException e )
        {
            throw new DbException( "Error executing " + operationName, e );
        }
    }

    @Override
    public void close()
    {
        client.close();
        cluster.close();
    }
}
