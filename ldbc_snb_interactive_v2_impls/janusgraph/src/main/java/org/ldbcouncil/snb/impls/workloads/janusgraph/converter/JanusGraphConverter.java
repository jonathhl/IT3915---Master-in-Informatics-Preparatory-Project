package org.ldbcouncil.snb.impls.workloads.janusgraph.converter;

import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcQuery1Result;
import org.ldbcouncil.snb.impls.workloads.converter.Converter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Helpers that read values out of a Gremlin result row and convert them to the Java types the
 * LDBC result classes expect. Equivalent of CypherConverter.
 *
 * A "row" is the Map<String, Object> produced by project(...) at the end of a .gremlin query,
 * with the column names as keys (e.g. "friendId", "friendLastName").
 *
 * Numbers are read through Number, because Gremlin may return an Integer where the LDBC result
 * wants a long (or the other way round), for example counts and sack() values are Integers.
 */
public class JanusGraphConverter extends Converter
{
    public static long getLong( Map<String, Object> row, String key )
    {
        return asNumber( row, key ).longValue();
    }

    public static int getInt( Map<String, Object> row, String key )
    {
        return asNumber( row, key ).intValue();
    }

    public static String getString( Map<String, Object> row, String key )
    {
        final Object value = row.get( key );
        return value == null ? null : value.toString();
    }

    public static boolean getBoolean( Map<String, Object> row, String key )
    {
        final Object value = row.get( key );
        if ( !( value instanceof Boolean ) )
        {
            throw new IllegalStateException( "Expected a boolean in column '" + key + "' but got: " + value );
        }
        return (Boolean) value;
    }

    /**
     * Reads a list of strings, e.g. emails or languages from values('email').fold().
     * A missing column gives an empty list, like the null checks in the Cypher implementation.
     */
    public static List<String> getStringList( Map<String, Object> row, String key )
    {
        final List<String> result = new ArrayList<>();
        for ( Object value : asCollection( row, key ) )
        {
            result.add( value.toString() );
        }
        return result;
    }

    /**
     * Reads a list of ids, e.g. the person ids of a path in Q14.
     */
    public static List<Long> getLongList( Map<String, Object> row, String key )
    {
        final List<Long> result = new ArrayList<>();
        for ( Object value : asCollection( row, key ) )
        {
            result.add( ( (Number) value ).longValue() );
        }
        return result;
    }

    /**
     * Converts the universities or companies of Q1 into LdbcQuery1Result.Organization objects.
     * In interactive-complex-1.gremlin every organisation is a map, e.g.
     * {universityName, classYear, cityName} or {companyName, workFrom, countryName},
     * so the caller passes in which keys hold the name, year and place.
     */
    public static List<LdbcQuery1Result.Organization> getOrganizations( Map<String, Object> row, String key,
                                                                         String nameKey, String yearKey, String placeKey )
    {
        final List<LdbcQuery1Result.Organization> organizations = new ArrayList<>();
        for ( Object value : asCollection( row, key ) )
        {
            @SuppressWarnings( "unchecked" )
            final Map<String, Object> organization = (Map<String, Object>) value;
            organizations.add( new LdbcQuery1Result.Organization(
                    getString( organization, nameKey ),
                    getInt( organization, yearKey ),
                    getString( organization, placeKey ) ) );
        }
        return organizations;
    }

    private static Number asNumber( Map<String, Object> row, String key )
    {
        final Object value = row.get( key );
        if ( !( value instanceof Number ) )
        {
            // usually means the column name in the .gremlin file does not match the one read in JanusGraphDb
            throw new IllegalStateException( "Expected a number in column '" + key + "' but got: " + value );
        }
        return (Number) value;
    }

    private static Collection<?> asCollection( Map<String, Object> row, String key )
    {
        final Object value = row.get( key );
        if ( value == null )
        {
            return List.of();
        }
        if ( value instanceof Collection )
        {
            return (Collection<?>) value;
        }
        // a property with a single value can come back without a list around it
        return List.of( value );
    }
}
