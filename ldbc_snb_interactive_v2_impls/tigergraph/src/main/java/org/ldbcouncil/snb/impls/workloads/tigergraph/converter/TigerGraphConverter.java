package org.ldbcouncil.snb.impls.workloads.tigergraph.converter;

import org.ldbcouncil.snb.impls.workloads.converter.Converter;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Map;
import java.util.StringJoiner;

public class TigerGraphConverter extends Converter {

    /**
     * Converts query parameters to the query string of a REST call to an installed query
     *
     * @param parameters Parameter names (as in the CREATE QUERY signature) and values
     * @return Query string including the leading '?', or an empty string without parameters
     */
    public String toQueryString(Map<String, Object> parameters) {
        final StringJoiner joiner = new StringJoiner("&", "?", "");
        joiner.setEmptyValue("");
        for (Map.Entry<String, Object> parameter : parameters.entrySet()) {
            final Object value = parameter.getValue();
            if (value == null) {
                joiner.add(encode(parameter.getKey()) + "=");
            } else if (value instanceof Collection) {
                for (Object element : (Collection<?>) value) {
                    joiner.add(encode(parameter.getKey()) + "=" + encode(String.valueOf(element)));
                }
            } else {
                joiner.add(encode(parameter.getKey()) + "=" + encode(String.valueOf(value)));
            }
        }
        return joiner.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
