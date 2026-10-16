package org.ldbcouncil.snb.impls.workloads.tigergraph;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.impls.workloads.BaseDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.QueryStore;
import org.ldbcouncil.snb.impls.workloads.tigergraph.converter.TigerGraphConverter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Runs installed GSQL queries through the TigerGraph REST API (GET /restpp/query/{graph}/{query}).
 */
public class TigerGraphDbConnectionState<TDbQueryStore extends QueryStore> extends BaseDbConnectionState<TDbQueryStore>
{
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {};

    protected final HttpClient client;
    protected final String queryEndpoint;
    protected final String authorization;
    protected final TigerGraphConverter converter = new TigerGraphConverter();

    public TigerGraphDbConnectionState( Map<String, String> properties, TDbQueryStore store ) {
        super(properties, store);

        String endpoint = properties.get( "endpoint" );
        final String username = properties.get( "user" );
        final String password = properties.get( "password" );
        final String graph = properties.get( "graph" );

        // Remove JDBC prefix and trailing slash if present
        if ( endpoint.startsWith( "jdbc:tg:" ) )
        {
            endpoint = endpoint.substring( "jdbc:tg:".length() );
        }
        if ( endpoint.endsWith( "/" ) )
        {
            endpoint = endpoint.substring( 0, endpoint.length() - 1 );
        }

        queryEndpoint = endpoint + "/restpp/query/" + graph + "/";

        if ( username != null && !username.isEmpty() )
        {
            final String credentials = username + ":" + (password == null ? "" : password);
            authorization = "Basic " + Base64.getEncoder().encodeToString( credentials.getBytes( StandardCharsets.UTF_8 ) );
        }
        else
        {
            authorization = null;
        }

        client = HttpClient.newHttpClient();
    }

    /**
     * Runs an installed query and returns its printed output as rows.
     */
    public List<Map<String, Object>> runQuery( String queryName, Map<String, Object> parameters ) throws DbException
    {
        final URI uri = URI.create( queryEndpoint + queryName + converter.toQueryString( parameters ) );
        final HttpRequest.Builder request = HttpRequest.newBuilder( uri ).GET();
        if ( authorization != null )
        {
            request.header( "Authorization", authorization );
        }

        final HttpResponse<String> response;
        try
        {
            response = client.send( request.build(), HttpResponse.BodyHandlers.ofString() );
        }
        catch ( IOException e )
        {
            throw new DbException( "Could not reach TigerGraph at " + uri, e );
        }
        catch ( InterruptedException e )
        {
            Thread.currentThread().interrupt();
            throw new DbException( e );
        }

        final Map<String, Object> json;
        try
        {
            json = MAPPER.readValue( response.body(), JSON_OBJECT );
        }
        catch ( IOException e )
        {
            throw new DbException( "Query " + queryName + " returned HTTP " + response.statusCode() + " without JSON: " + response.body(), e );
        }

        final Object message = json.get( "message" );
        if ( message instanceof String && ((String) message).startsWith( "Failed to convert user vertex id" ) )
        {
            return new ArrayList<>();
        }

        if ( Boolean.TRUE.equals( json.get( "error" ) ) || response.statusCode() >= 400 )
        {
            throw new DbException( "Query " + queryName + " failed (HTTP " + response.statusCode() + "): " + json.get( "message" ) );
        }

        final List<Map<String, Object>> rows = toRows( json.get( "results" ) );
        if ( isPrintResults() )
        {
            System.out.println( rows );
        }
        return rows;
    }

    /**
     * Flattens the "results" array of a REST response. Each PRINT statement adds one object to it
     */
    @SuppressWarnings( "unchecked" )
    protected static List<Map<String, Object>> toRows( Object results )
    {
        final List<Map<String, Object>> rows = new ArrayList<>();
        if ( !(results instanceof List) )
        {
            return rows;
        }
        for ( Object printed : (List<Object>) results )
        {
            if ( !(printed instanceof Map) )
            {
                continue;
            }
            final Map<String, Object> printedObject = (Map<String, Object>) printed;
            final Object onlyValue = printedObject.size() == 1 ? printedObject.values().iterator().next() : null;
            if ( onlyValue instanceof List )
            {
                for ( Object element : (List<Object>) onlyValue )
                {
                    if ( element instanceof Map )
                    {
                        final Map<String, Object> elementObject = (Map<String, Object>) element;
                        final Object attributes = elementObject.get( "attributes" );
                        rows.add( attributes instanceof Map ? (Map<String, Object>) attributes : elementObject );
                    }
                }
            }
            else
            {
                rows.add( printedObject );
            }
        }
        return rows;
    }

    @Override
    public void close() throws IOException{
        // Nothing to close for TigerGraph REST API
    }

}
