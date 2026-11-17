package org.ldbcouncil.snb.impls.workloads.cozodb;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.impls.workloads.BaseDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.QueryStore;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

public class CozoDBConnectionState<TDbQueryStore extends QueryStore> extends BaseDbConnectionState<TDbQueryStore>
{
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {};
    private static final Pattern TEMP_RELATION = Pattern.compile("(?<![A-Za-z0-9_])_([A-Za-z][A-Za-z0-9_]*)");
    private static final AtomicLong SCRIPT_COUNTER = new AtomicLong();
    private static final int MAX_ATTEMPTS = 10;

    protected final HttpClient client;
    protected final URI queryEndpoint;

    public CozoDBConnectionState( Map<String, String> properties, TDbQueryStore store ) {
        super(properties, store);

        String endpoint = properties.get("endpoint");

        if(endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length()-1);
        }
        queryEndpoint = URI.create(endpoint + "/text-query");

        // HTTP/1.1, as the default HTTP/2 makes the client try an h2c upgrade on plain http
        client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    public List<Map<String, Object>> runQuery(String script, Map<String, Object> parameters) throws DbException {
        final Map<String, Object> payload = new HashMap<>();
        payload.put("script", TEMP_RELATION.matcher(script).replaceAll("_$1_" + SCRIPT_COUNTER.incrementAndGet()));
        payload.put("params", parameters);

        final String body;
        try {
            body = MAPPER.writeValueAsString(payload);
        } catch(JsonProcessingException e) {
            throw new DbException("Could not serialize the query parameters "+parameters, e);
        }

        final HttpRequest request = HttpRequest.newBuilder(queryEndpoint)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();

        Map<String, Object> json = send(request);
        for (int attempt = 1; attempt < MAX_ATTEMPTS && isConflict(json); attempt++) {
            json = send(request);
        }

        if (!Boolean.TRUE.equals(json.get("ok"))) {
            throw new DbException("Query failed: " + errorText(json) + "\n" + script);
        }

        final List<Map<String, Object>> rows = toRows(json.get("headers"), json.get("rows"));
        if(isPrintResults()) {
            System.out.println(rows);
        }
        return rows;
    }

    private Map<String, Object> send(HttpRequest request) throws DbException {
        final HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new DbException("Could not reach CozoDB at "+queryEndpoint, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DbException(e);
        }

        try {
            return MAPPER.readValue(response.body(), JSON_OBJECT);
        } catch (IOException e) {
            throw new DbException("CozoDB returned HTTP "+response.statusCode()+" without JSON: "+response.body(), e);
        }
    }

    private static String errorText(Map<String, Object> json) {
        final Object display = json.get("display");
        return String.valueOf(display != null ? display : json.get("message"));
    }

    private static boolean isConflict(Map<String, Object> json) {
        if (Boolean.TRUE.equals(json.get("ok"))) {
            return false;
        }
        final String error = errorText(json);
        return error.contains("rocksdb::kBusy") || error.contains("rocksdb::kTimedOut");
    }

    @SuppressWarnings("unchecked")
    protected static List<Map<String, Object>> toRows(Object headers, Object rows) {
        final List<Map<String, Object>> result = new ArrayList<>();
        if (!(headers instanceof List) || !(rows instanceof List)) {
            return result;
        }
        final List<String> columns = (List<String>) headers;
        for (Object row : (List<Object>) rows) {
            final List<Object> values = (List<Object>) row;
            final Map<String, Object> namedRow = new LinkedHashMap<>();
            for (int i = 0; i < columns.size(); i++) {
                namedRow.put(columns.get(i), values.get(i));
            } 
            result.add(namedRow);
        }
        return result;
    }

    @Override
    public void close() throws IOException {
        // Nothing to close for HTTP API
    }
}
