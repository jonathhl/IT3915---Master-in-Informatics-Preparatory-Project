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
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    protected final Map<String, Set<String>> vertexParameters;

    public TigerGraphDbConnectionState( Map<String, String> properties, TDbQueryStore store ) throws DbException {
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
        vertexParameters = loadVertexParameters( URI.create( endpoint + "/restpp/endpoints/" + graph + "?dynamic=true" ) );
    }

    /**
     * Reads the VERTEX parameters of every installed query from the endpoint list of RESTPP.
     */
    @SuppressWarnings( "unchecked" )
    private Map<String, Set<String>> loadVertexParameters( URI uri ) throws DbException
    {
        final Map<String, Object> endpoints = MAPPER.convertValue( send( uri, HttpRequest.newBuilder( uri ).GET() ).get( "body" ), JSON_OBJECT );
        final Map<String, Set<String>> result = new HashMap<>();
        for ( Map.Entry<String, Object> endpoint : endpoints.entrySet() )
        {
            final String key = endpoint.getKey();
            if ( !key.contains( "/query/" ) || !(endpoint.getValue() instanceof Map) )
            {
                continue;
            }
            final String queryName = key.substring( key.lastIndexOf( '/' ) + 1 );
            final Object parameters = ((Map<String, Object>) endpoint.getValue()).get( "parameters" );
            if ( !(parameters instanceof Map) )
            {
                continue;
            }
            final Set<String> names = result.computeIfAbsent( queryName, name -> new HashSet<>() );
            for ( Map.Entry<String, Object> parameter : ((Map<String, Object>) parameters).entrySet() )
            {
                if ( parameter.getValue() instanceof Map
                     && "true".equals( String.valueOf( ((Map<String, Object>) parameter.getValue()).get( "is_id" ) ) ) )
                {
                    names.add( parameter.getKey() );
                }
            }
        }
        return result;
    }

    /**
     * Runs an installed query and returns its printed output as rows.
     * The parameters are sent in the query string, or as JSON when a list is empty, which a query string can't express.
     */
    public List<Map<String, Object>> runQuery( String queryName, Map<String, Object> parameters ) throws DbException
    {
        final boolean hasEmptyCollection = parameters.values().stream()
                .anyMatch( value -> value instanceof Collection && ((Collection<?>) value).isEmpty() );

        final URI uri;
        final HttpRequest.Builder request;
        if ( hasEmptyCollection )
        {
            uri = URI.create( queryEndpoint + queryName );
            request = HttpRequest.newBuilder( uri )
                    .header( "Content-Type", "application/json" )
                    .POST( HttpRequest.BodyPublishers.ofString( toJsonBody( queryName, parameters ), StandardCharsets.UTF_8 ) );
        }
        else
        {
            uri = URI.create( queryEndpoint + queryName + converter.toQueryString( parameters ) );
            request = HttpRequest.newBuilder( uri ).GET();
        }

        final Map<String, Object> response = send( uri, request );
        final int statusCode = (Integer) response.get( "statusCode" );
        final Object body = response.get( "body" );
        if ( !(body instanceof Map) )
        {
            throw new DbException( "Query " + queryName + " returned HTTP " + statusCode + " without a JSON object: " + body );
        }
        @SuppressWarnings( "unchecked" )
        final Map<String, Object> json = (Map<String, Object>) body;

        final Object message = json.get( "message" );
        if ( message instanceof String && ((String) message).startsWith( "Failed to convert user vertex id" ) )
        {
            return new ArrayList<>();
        }

        if ( Boolean.TRUE.equals( json.get( "error" ) ) || statusCode >= 400 )
        {
            throw new DbException( "Query " + queryName + " failed (HTTP " + statusCode + "): " + json.get( "message" ) );
        }

        final List<Map<String, Object>> rows = toRows( json.get( "results" ) );
        if ( isPrintResults() )
        {
            System.out.println( rows );
        }
        return rows;
    }

    private String toJsonBody( String queryName, Map<String, Object> parameters ) throws DbException
    {
        final Set<String> vertices = vertexParameters.getOrDefault( queryName, Set.of() );
        final Map<String, Object> body = new LinkedHashMap<>();
        for ( Map.Entry<String, Object> parameter : parameters.entrySet() )
        {
            final Object value = parameter.getValue();
            if ( value == null )
            {
                body.put( parameter.getKey(), "" );
            }
            else if ( vertices.contains( parameter.getKey() ) )
            {
                body.put( parameter.getKey(), Map.of( "id", String.valueOf( value ) ) );
            }
            else
            {
                body.put( parameter.getKey(), value );
            }
        }
        try
        {
            return MAPPER.writeValueAsString( body );
        }
        catch ( IOException e )
        {
            throw new DbException( "Could not serialize the parameters of " + queryName, e );
        }
    }

    /**
     * Sends a request and returns its status code ("statusCode") and parsed JSON body ("body").
     */
    private Map<String, Object> send( URI uri, HttpRequest.Builder request ) throws DbException
    {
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

        final Object body;
        try
        {
            body = MAPPER.readValue( response.body(), Object.class );
        }
        catch ( IOException e )
        {
            throw new DbException( "Request to " + uri + " returned HTTP " + response.statusCode() + " without JSON: " + response.body(), e );
        }

        final Map<String, Object> result = new HashMap<>();
        result.put( "statusCode", response.statusCode() );
        result.put( "body", body );
        return result;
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
