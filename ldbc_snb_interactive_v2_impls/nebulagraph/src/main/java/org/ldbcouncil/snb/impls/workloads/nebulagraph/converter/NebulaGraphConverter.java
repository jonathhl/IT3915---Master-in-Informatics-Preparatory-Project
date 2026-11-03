package org.ldbcouncil.snb.impls.workloads.nebulagraph.converter;

import com.vesoft.nebula.client.graph.data.ValueWrapper;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcQuery1Result;
import org.ldbcouncil.snb.impls.workloads.converter.Converter;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads values from NebulaGraph results (ValueWrapper), the counterpart of the asLong()/asString()/asList()
 * calls on Neo4j values in CypherDb.
 *
 * NebulaGraph has only 64-bit integers, so asInt() narrows a long like Neo4j's Value.asInt().
 * A NULL string is returned as null; a NULL list as an empty list (like the isNull() checks in CypherDb).
 */
public class NebulaGraphConverter extends Converter
{
    public static long asLong( ValueWrapper value ) throws DbException
    {
        try
        {
            return value.asLong();
        }
        catch ( Exception e )
        {
            throw new DbException( "Expected an integer, got " + value, e );
        }
    }

    public static int asInt( ValueWrapper value ) throws DbException
    {
        return Math.toIntExact( asLong( value ) );
    }

    public static boolean asBoolean( ValueWrapper value ) throws DbException
    {
        try
        {
            return value.asBoolean();
        }
        catch ( Exception e )
        {
            throw new DbException( "Expected a boolean, got " + value, e );
        }
    }

    public static String asString( ValueWrapper value ) throws DbException
    {
        if ( value.isNull() )
        {
            return null;
        }
        try
        {
            return value.asString();
        }
        catch ( Exception e )
        {
            throw new DbException( "Expected a string, got " + value, e );
        }
    }

    public static List<ValueWrapper> asList( ValueWrapper value ) throws DbException
    {
        if ( value.isNull() )
        {
            return new ArrayList<>();
        }
        try
        {
            return value.asList();
        }
        catch ( Exception e )
        {
            throw new DbException( "Expected a list, got " + value, e );
        }
    }

    public static List<String> asStringList( ValueWrapper value ) throws DbException
    {
        final List<String> result = new ArrayList<>();
        for ( ValueWrapper element : asList( value ) )
        {
            result.add( asString( element ) );
        }
        return result;
    }

    public static List<Long> asLongList( ValueWrapper value ) throws DbException
    {
        final List<Long> result = new ArrayList<>();
        for ( ValueWrapper element : asList( value ) )
        {
            result.add( asLong( element ) );
        }
        return result;
    }

    /**
     * IC1 universities/companies: a list of [organisation name, year, place name] lists,
     * as in CypherConverter.asOrganization.
     */
    public static List<LdbcQuery1Result.Organization> asOrganizations( ValueWrapper value ) throws DbException
    {
        final List<LdbcQuery1Result.Organization> result = new ArrayList<>();
        for ( ValueWrapper element : asList( value ) )
        {
            final List<ValueWrapper> organisation = asList( element );
            result.add( new LdbcQuery1Result.Organization(
                    asString( organisation.get( 0 ) ),
                    asInt( organisation.get( 1 ) ),
                    asString( organisation.get( 2 ) ) ) );
        }
        return result;
    }
}
