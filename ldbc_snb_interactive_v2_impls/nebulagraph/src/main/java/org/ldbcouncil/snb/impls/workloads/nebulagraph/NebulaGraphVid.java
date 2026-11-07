package org.ldbcouncil.snb.impls.workloads.nebulagraph;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Converts LDBC ids into NebulaGraph vertex ids (VIDs).
 *
 * LDBC ids are only unique per entity type (e.g. Tag 0, Place 0 and Forum 0 all exist), but in NebulaGraph
 * vertices with the same VID are the same vertex. The VID therefore holds a type code in the top 8 bits:
 *
 *   VID = (type code << 56) | LDBC id
 *
 * The type codes must match scripts/encode-csv.py, which encodes the ids of the loaded data the same way.
 * Post and Comment share the Message code (their LDBC ids never collide), so a query that receives a
 * messageId does not need to know whether it is a Post or a Comment. The sub-types of Place
 * (City, Country, Continent) and Organisation (University, Company) share their parent's code.
 *
 * The LDBC id is also stored as the property `id` on every vertex, so results never decode a VID.
 */
public final class NebulaGraphVid
{
    public static final long PERSON = 1;
    public static final long MESSAGE = 2;
    public static final long FORUM = 3;
    public static final long TAG = 4;
    public static final long TAG_CLASS = 5;
    public static final long PLACE = 6;
    public static final long ORGANISATION = 7;

    private static final int SHIFT = 56;
    private static final long MAX_ID = 1L << SHIFT;

    private NebulaGraphVid()
    {
    }

    public static long encode( long typeCode, long ldbcId )
    {
        if ( ldbcId < 0 || ldbcId >= MAX_ID )
        {
            throw new IllegalArgumentException( "LDBC id " + ldbcId + " does not fit into 56 bits" );
        }
        return ( typeCode << SHIFT ) | ldbcId;
    }

    /**
     * The LDBC id of a VID (the lower 56 bits). Only used by IC14, whose search works on VIDs and returns
     * the persons of the path; reading the id property instead would cost one more query.
     */
    public static long ldbcId( long vid )
    {
        return vid & ( MAX_ID - 1 );
    }

    public static List<Long> encode( long typeCode, List<Long> ldbcIds )
    {
        return ldbcIds.stream().map( id -> encode( typeCode, id ) ).collect( Collectors.toList() );
    }

    public static long person( long ldbcId )
    {
        return encode( PERSON, ldbcId );
    }

    /** Post or Comment */
    public static long message( long ldbcId )
    {
        return encode( MESSAGE, ldbcId );
    }

    public static long forum( long ldbcId )
    {
        return encode( FORUM, ldbcId );
    }

    public static long tag( long ldbcId )
    {
        return encode( TAG, ldbcId );
    }

    public static List<Long> tags( List<Long> ldbcIds )
    {
        return encode( TAG, ldbcIds );
    }

    /** City, Country or Continent */
    public static long place( long ldbcId )
    {
        return encode( PLACE, ldbcId );
    }

    /** University or Company */
    public static long organisation( long ldbcId )
    {
        return encode( ORGANISATION, ldbcId );
    }
}
