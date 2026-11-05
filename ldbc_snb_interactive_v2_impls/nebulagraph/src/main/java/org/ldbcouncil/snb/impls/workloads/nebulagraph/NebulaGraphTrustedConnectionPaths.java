package org.ldbcouncil.snb.impls.workloads.nebulagraph;

import com.vesoft.nebula.client.graph.data.ResultSet;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcQuery14Result;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import static org.ldbcouncil.snb.impls.workloads.nebulagraph.converter.NebulaGraphConverter.asLong;

/**
 * IC14 (trusted connection paths): the weighted shortest path between two persons over KNOWS.
 *
 * The Cypher version uses Dijkstra from the Neo4j Graph Data Science library; NebulaGraph has no weighted shortest
 * path. This is a line-by-line port of the JanusGraph version (janusgraph/queries/interactive-complex-14.gremlin),
 * which runs the same search in Groovy on the Gremlin server; here it runs in the benchmark client, and every
 * step that needs the graph is one nGQL query (queries/interactive-complex-14.ngql).
 *
 * The weight of a KNOWS edge between persons a and b is max(round(40 - sqrt(interactions)), 1), where interactions
 * is the number of messages of one of them that reply to a message of the other. Like the GDS projection in Cypher,
 * a KNOWS edge without interactions is not part of the graph. Weights are only computed for the persons the search
 * actually settles: one query per settled person returns its friends with interactions and their counts.
 *
 * The search is a bidirectional Dijkstra: one search starts at person1, one at person2, and the side with the
 * smaller distance at the head of its queue is expanded next. It stops when the two queue heads together are at
 * least the weight of the best path found where the searches meet. The result (path weight) is the same as a
 * one-sided Dijkstra; the edges are undirected and their weight is symmetric, so the search from person2 uses the
 * same weights.
 */
public final class NebulaGraphTrustedConnectionPaths
{
    /** state of one of the two searches */
    private static final class Search
    {
        final Map<Long, Long> dist = new HashMap<>();
        final Map<Long, Long> previous = new HashMap<>();
        final Set<Long> done = new HashSet<>();
        // entries [distance, vid], smallest distance first
        final PriorityQueue<long[]> queue = new PriorityQueue<>( ( x, y ) -> Long.compare( x[0], y[0] ) );

        Search( long start )
        {
            dist.put( start, 0L );
            queue.add( new long[]{0L, start} );
        }

        /** smallest distance in the queue that is not settled yet (entries of settled persons are skipped), or null */
        Long head()
        {
            while ( !queue.isEmpty() && done.contains( queue.peek()[1] ) )
            {
                queue.poll();
            }
            return queue.isEmpty() ? null : queue.peek()[0];
        }
    }

    private final NebulaGraphDbConnectionState state;
    private final String neighbourQuery;
    // interactions of a person with each of its friends; cached, so a person settled by both searches is only
    // queried once
    private final Map<Long, Map<Long, Long>> interactionCache = new HashMap<>();

    private NebulaGraphTrustedConnectionPaths( NebulaGraphDbConnectionState state, String neighbourQuery )
    {
        this.state = state;
        this.neighbourQuery = neighbourQuery;
    }

    /**
     * @param neighbourQuery queries/interactive-complex-14.ngql
     * @return the path as a single result, or no result if there is no path (like the Cypher query)
     */
    public static List<LdbcQuery14Result> find( NebulaGraphDbConnectionState state, String neighbourQuery,
                                                long person1Vid, long person2Vid ) throws DbException
    {
        return new NebulaGraphTrustedConnectionPaths( state, neighbourQuery ).find( person1Vid, person2Vid );
    }

    private static long weight( long interactions )
    {
        return Math.max( Math.round( 40 - Math.sqrt( interactions ) ), 1L );
    }

    /** friend VID -> number of interactions, for the friends of the person that have interactions with it */
    private Map<Long, Long> interactionsOf( long personVid ) throws DbException
    {
        Map<Long, Long> interactions = interactionCache.get( personVid );
        if ( interactions == null )
        {
            final Map<String, Object> parameters = new NebulaGraphQueryStore.Parameters()
                    .put( "personVid", personVid )
                    .build();
            final ResultSet resultSet = state.execute( neighbourQuery, parameters );
            interactions = new HashMap<>();
            for ( int i = 0; i < resultSet.rowsSize(); i++ )
            {
                final ResultSet.Record record = resultSet.rowValues( i );
                interactions.put( asLong( record.get( 0 ) ), asLong( record.get( 1 ) ) );
            }
            interactionCache.put( personVid, interactions );
        }
        return interactions;
    }

    private List<LdbcQuery14Result> find( long source, long target ) throws DbException
    {
        if ( source == target )
        {
            return Collections.singletonList(
                    new LdbcQuery14Result( Collections.singletonList( NebulaGraphVid.ldbcId( source ) ), 0L ) );
        }

        final Search forwardSearch = new Search( source );
        final Search backwardSearch = new Search( target );

        Long best = null;     // weight of the shortest path found so far
        long[] meeting = null; // the edge [a, b] where that path crosses from the forward to the backward search
        while ( true )
        {
            final Long forwardHead = forwardSearch.head();
            final Long backwardHead = backwardSearch.head();
            // one side has settled everything it can reach: every path has been considered
            if ( forwardHead == null || backwardHead == null )
            {
                break;
            }
            // no path through unsettled persons can be shorter than the best one found
            if ( best != null && forwardHead + backwardHead >= best )
            {
                break;
            }

            final boolean forward = forwardHead <= backwardHead;
            final Search search = forward ? forwardSearch : backwardSearch;
            final Search other = forward ? backwardSearch : forwardSearch;
            final long[] entry = search.queue.poll();
            final long d = entry[0];
            final long v = entry[1];
            search.done.add( v );

            // only friends with interactions are returned (no interactions: no edge, see above)
            for ( Map.Entry<Long, Long> neighbour : interactionsOf( v ).entrySet() )
            {
                final long u = neighbour.getKey();
                final long w = weight( neighbour.getValue() );
                // u has been reached by the other search: this edge connects the two searches
                final Long otherDist = other.dist.get( u );
                if ( otherDist != null && ( best == null || d + w + otherDist < best ) )
                {
                    best = d + w + otherDist;
                    meeting = forward ? new long[]{v, u} : new long[]{u, v};
                }
                if ( search.done.contains( u ) )
                {
                    continue;
                }
                final long newDist = d + w;
                final Long oldDist = search.dist.get( u );
                if ( oldDist == null || newDist < oldDist )
                {
                    search.dist.put( u, newDist );
                    search.previous.put( u, v );
                    search.queue.add( new long[]{newDist, u} );
                }
            }
        }

        // no path: empty result, like the Cypher query
        if ( best == null )
        {
            return Collections.emptyList();
        }

        // walk back from the meeting edge to person1, then forward from it to person2
        final LinkedList<Long> path = new LinkedList<>();
        Long current = meeting[0];
        while ( current != null )
        {
            path.addFirst( current );
            current = forwardSearch.previous.get( current );
        }
        current = meeting[1];
        while ( current != null )
        {
            path.addLast( current );
            current = backwardSearch.previous.get( current );
        }
        final List<Long> personIds = new ArrayList<>();
        for ( long vid : path )
        {
            personIds.add( NebulaGraphVid.ldbcId( vid ) );
        }
        return Collections.singletonList( new LdbcQuery14Result( personIds, best ) );
    }
}
