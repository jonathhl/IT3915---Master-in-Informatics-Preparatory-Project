package org.ldbcouncil.snb.impls.workloads.nebulagraph;

import com.vesoft.nebula.client.graph.SessionPool;
import com.vesoft.nebula.client.graph.SessionPoolConfig;
import com.vesoft.nebula.client.graph.data.HostAddress;
import com.vesoft.nebula.client.graph.data.ResultSet;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.control.ConsoleAndFileDriverConfiguration;
import org.ldbcouncil.snb.impls.workloads.BaseDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.QueryStore;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

/**
 * Connection to the NebulaGraph query service (graphd).
 * Equivalent of CypherDbConnectionState (Neo4j driver) and JanusGraphDbConnectionState (Gremlin client).
 *
 * One thread-safe SessionPool is shared by all benchmark threads. Its sessions are bound to the graph space
 * and are all opened at startup (min = max = thread_count), so no query waits for a login or a free session.
 * Opening a NebulaGraph session costs an authentication round trip, unlike a Neo4j session, so sessions are
 * reused instead of being opened per query.
 *
 * Properties (driver/*.properties):
 *   endpoint  host:port of graphd, e.g. localhost:9669
 *   user, password
 *   space     the graph space, e.g. ldbc_snb (scripts/vars.sh: NEBULA_SPACE)
 *   timeout   per-query client timeout in ms (default 600000, like the JanusGraph server timeout)
 */
public class NebulaGraphDbConnectionState<TDbQueryStore extends QueryStore> extends BaseDbConnectionState<TDbQueryStore>
{
    private static final int DEFAULT_TIMEOUT_MS = 600_000;

    protected final SessionPool sessionPool;

    public NebulaGraphDbConnectionState( Map<String, String> properties, TDbQueryStore store ) throws DbException
    {
        super( properties, store );

        final String[] endpoint = properties.get( "endpoint" ).split( ":" );
        final HostAddress address = new HostAddress( endpoint[0], Integer.parseInt( endpoint[1] ) );
        final String user = properties.get( "user" );
        final String password = properties.get( "password" );
        final String space = properties.get( "space" );
        final int timeout = properties.containsKey( "timeout" )
                ? Integer.parseInt( properties.get( "timeout" ) )
                : DEFAULT_TIMEOUT_MS;
        // the driver passes thread_count under its short key
        final int threads = Integer.parseInt( properties.getOrDefault( ConsoleAndFileDriverConfiguration.THREADS_ARG, "1" ) );

        final SessionPoolConfig config = new SessionPoolConfig( Collections.singletonList( address ), space, user, password )
                .setMinSessionSize( threads )
                .setMaxSessionSize( threads )
                .setTimeout( timeout );
        sessionPool = new SessionPool( config );
        if ( !sessionPool.init() )
        {
            throw new DbException( "Could not open " + threads + " sessions to NebulaGraph at " + address
                    + ", graph space " + space );
        }
    }

    /**
     * Runs one query with server-side parameters ($name in the query).
     *
     * @throws DbException if the query cannot be sent or NebulaGraph reports an error
     */
    public ResultSet execute( String query, Map<String, Object> parameters ) throws DbException
    {
        final ResultSet resultSet;
        try
        {
            resultSet = sessionPool.execute( query, parameters );
        }
        catch ( Exception e )
        {
            throw new DbException( e );
        }
        if ( !resultSet.isSucceeded() )
        {
            throw new DbException( "NebulaGraph error " + resultSet.getErrorCode() + ": " + resultSet.getErrorMessage()
                    + "\nQuery: " + query + "\nParameters: " + parameters );
        }
        return resultSet;
    }

    @Override
    public void close() throws IOException
    {
        sessionPool.close();
    }
}
