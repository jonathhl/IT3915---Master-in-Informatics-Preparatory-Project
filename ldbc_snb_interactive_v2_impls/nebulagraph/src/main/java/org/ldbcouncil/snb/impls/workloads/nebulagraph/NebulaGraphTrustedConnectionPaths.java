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
import java.util.TreeMap;

import static org.ldbcouncil.snb.impls.workloads.nebulagraph.converter.NebulaGraphConverter.asLong;

/**
 * IC14 (trusted connection paths), implemented from its definition in the LDBC SNB Interactive v2 specification:
 *
 *   Given two Persons, find any cheapest path in the interaction subgraph. This graph contains the edges of the
 *   Person-knows-Person graph whose endpoint Persons have exchanged at least one Message (one Person created a
 *   Comment that is a direct reply to a Message of the other Person). The weight of such an edge is the integer
 *   max(round(40 - sqrt(numInteractions)), 1).
 *
 * NebulaGraph has no weighted shortest path, so the search runs here, in the benchmark client, and reads the graph
 * with one nGQL statement per Person it expands (queries/interactive-complex-14.ngql).
 *
 * Algorithm:
 *   - All weights are positive, so Dijkstra's algorithm finds a cheapest path. Both end points are given, so one
 *     search starts at each of them (bidirectional Dijkstra); the two searches meet in the middle and together
 *     expand far fewer Persons than one search that has to reach the other end.
 *   - The weights are not stored anywhere. The edges of a Person (its neighbours in the interaction subgraph and
 *     numInteractions for each) are counted in the database when the search expands that Person, and only for
 *     those Persons. They are kept for the duration of this one execution of IC14, so a Person that both searches
 *     expand is only counted once; nothing is kept between executions.
 *   - Counting the interactions of the Persons is nearly all the work, so the search is built to expand as few
 *     Persons as possible (see chooseForward).
 *
 * "Any cheapest path": if several paths have the smallest weight, the one the search finds first is returned.
 */
public final class NebulaGraphTrustedConnectionPaths
{
    /** one of the two searches: from person1 (forward) or from person2 (backward) */
    private static final class Search
    {
        // weight of the cheapest path found so far from the start of this search to each reached Person
        final Map<Long, Long> dist = new HashMap<>();
        // the Person before each reached Person on that path
        final Map<Long, Long> previous = new HashMap<>();
        // settled Persons: they have been expanded, and their dist is final
        final Set<Long> done = new HashSet<>();
        // entries [dist, vid], smallest dist first. A Person whose dist improves gets a new entry; the old one
        // stays in the queue and is skipped.
        final PriorityQueue<long[]> queue = new PriorityQueue<>( ( x, y ) -> Long.compare( x[0], y[0] ) );
        // dist -> the number of reached Persons with that dist that are not settled yet
        final TreeMap<Long, Integer> open = new TreeMap<>();

        Search( long start )
        {
            reach( start, 0L, null );
        }

        /** a path of weight newDist to Person vid has been found, with the Person `via` before vid */
        void reach( long vid, long newDist, Long via )
        {
            final Long oldDist = dist.put( vid, newDist );
            if ( oldDist != null )
            {
                open.merge( oldDist, -1, Integer::sum );
            }
            open.merge( newDist, 1, Integer::sum );
            if ( via != null )
            {
                previous.put( vid, via );
            }
            queue.add( new long[]{newDist, vid} );
        }

        /** the smallest dist of a Person that is not settled yet, or null if every reached Person is settled */
        Long head()
        {
            while ( !queue.isEmpty() && isStale( queue.peek() ) )
            {
                queue.poll();
            }
            return queue.isEmpty() ? null : queue.peek()[0];
        }

        /** entries of settled Persons, and entries that were replaced by one with a smaller dist */
        boolean isStale( long[] entry )
        {
            return done.contains( entry[1] ) || dist.get( entry[1] ) != entry[0];
        }

        /** removes the Person at the head of the queue and marks it as settled; call head() first */
        long[] settle()
        {
            final long[] entry = queue.poll();
            done.add( entry[1] );
            open.merge( entry[0], -1, Integer::sum );
            return entry;
        }

        /** the number of reached, unsettled Persons with a dist below limit */
        int openBelow( long limit )
        {
            int count = 0;
            for ( int persons : open.headMap( limit ).values() )
            {
                count += persons;
            }
            return count;
        }
    }

    private final NebulaGraphDbConnectionState<?> state;
    private final String neighbourQuery;
    // Person -> its edges in the interaction subgraph (neighbour -> weight), for the Persons expanded so far in
    // this execution
    private final Map<Long, Map<Long, Long>> edges = new HashMap<>();

    private NebulaGraphTrustedConnectionPaths( NebulaGraphDbConnectionState<?> state, String neighbourQuery )
    {
        this.state = state;
        this.neighbourQuery = neighbourQuery;
    }

    /**
     * @param neighbourQuery queries/interactive-complex-14.ngql
     * @return the path as a single result, or no result if the interaction subgraph has no path between the Persons
     */
    public static List<LdbcQuery14Result> find( NebulaGraphDbConnectionState<?> state, String neighbourQuery,
                                                long person1Vid, long person2Vid ) throws DbException
    {
        return new NebulaGraphTrustedConnectionPaths( state, neighbourQuery ).find( person1Vid, person2Vid );
    }

    /** the weight of a KNOWS edge whose Persons have numInteractions >= 1 interactions: an integer in 1..39 */
    private static long weight( long numInteractions )
    {
        return Math.max( Math.round( 40 - Math.sqrt( numInteractions ) ), 1L );
    }

    /**
     * The edges of one Person in the interaction subgraph (neighbour -> weight), read from the database the first
     * time the search asks for them.
     */
    private Map<Long, Long> edgesOf( long personVid ) throws DbException
    {
        Map<Long, Long> weights = edges.get( personVid );
        if ( weights != null )
        {
            return weights;
        }
        weights = new HashMap<>();
        edges.put( personVid, weights );

        // the two statements of the query file, with the VID pasted in
        final String[] statements = NebulaGraphQueryStore.substitute( neighbourQuery,
                Collections.<String, Object>singletonMap( "personVid", personVid ) ).split( ";" );

        // Statement 1: the Persons that the Person knows. The interaction subgraph only has KNOWS edges, so a
        // Person without friends has no edges, and its Messages do not have to be read.
        final ResultSet friends = state.execute( statements[0], Collections.emptyMap() );
        if ( friends.rowsSize() == 0 )
        {
            return weights;
        }

        // Statement 2: numInteractions of the Person and every Person it has exchanged Messages with, in both
        // directions together (Comments of the one that reply directly to Messages of the other, and vice versa)
        final ResultSet interactions = state.execute( statements[1], Collections.emptyMap() );
        final Map<Long, Long> numInteractions = new HashMap<>();
        for ( int i = 0; i < interactions.rowsSize(); i++ )
        {
            final ResultSet.Record record = interactions.rowValues( i );
            numInteractions.put( asLong( record.get( 0 ) ), asLong( record.get( 1 ) ) );
        }

        // A KNOWS edge is in the interaction subgraph if its Persons have exchanged at least one Message: a friend
        // without interactions is not a neighbour, and neither is a Person that is not a friend.
        for ( int i = 0; i < friends.rowsSize(); i++ )
        {
            final long friend = asLong( friends.rowValues( i ).get( 0 ) );
            final Long count = numInteractions.get( friend );
            if ( count != null )
            {
                weights.put( friend, weight( count ) );
            }
        }
        return weights;
    }

    /**
     * Which search settles its next Person. The search is correct whichever side is chosen (see the stop condition
     * in find), so the choice only decides how many Persons are expanded, i.e. how much is read from the database.
     *
     *   - Once a path is known, the search ends when forwardHead + backwardHead >= best. One side could reach that
     *     on its own by settling all its open Persons with a dist below best - (head of the other side). The side
     *     that has fewer of those has less work left, so it goes next.
     *   - Before a path is known, the two searches take turns, so both grow at the same rate.
     *
     * (Always expanding the side with the smaller head would be correct too, but it expands every Person up to the
     * same distance on both sides, even if one side has hundreds of Persons there and the other a handful.)
     */
    private static boolean chooseForward( Search forwardSearch, Search backwardSearch, long forwardHead,
                                          long backwardHead, Long best )
    {
        if ( best == null )
        {
            return forwardSearch.done.size() <= backwardSearch.done.size();
        }
        return forwardSearch.openBelow( best - backwardHead ) <= backwardSearch.openBelow( best - forwardHead );
    }

    private List<LdbcQuery14Result> find( long source, long target ) throws DbException
    {
        // The specification does not say what the result is if the two Persons are the same. The path that consists
        // of that Person has no edges, so its weight is 0.
        if ( source == target )
        {
            return Collections.singletonList(
                    new LdbcQuery14Result( Collections.singletonList( NebulaGraphVid.ldbcId( source ) ), 0L ) );
        }

        final Search forwardSearch = new Search( source );
        final Search backwardSearch = new Search( target );

        Long best = null;      // weight of the cheapest path found so far
        long[] meeting = null; // the edge [a, b] where that path crosses from the forward to the backward search
        while ( true )
        {
            final Long forwardHead = forwardSearch.head();
            final Long backwardHead = backwardSearch.head();
            // One search has settled every Person it can reach. If the other end were among them, the path would
            // have been found; if not, there is no path. Either way the search is complete.
            if ( forwardHead == null || backwardHead == null )
            {
                break;
            }
            // Stop condition: a path that has not been found yet passes through a Person that neither search has
            // settled, so it weighs at least forwardHead + backwardHead. Once that is no less than best, the best
            // path found is a cheapest path.
            if ( best != null && forwardHead + backwardHead >= best )
            {
                break;
            }

            final boolean forward = chooseForward( forwardSearch, backwardSearch, forwardHead, backwardHead, best );
            final Search search = forward ? forwardSearch : backwardSearch;
            final Search other = forward ? backwardSearch : forwardSearch;
            final long[] entry = search.settle();
            final long d = entry[0];
            final long v = entry[1];

            for ( Map.Entry<Long, Long> edge : edgesOf( v ).entrySet() )
            {
                final long u = edge.getKey();
                final long w = edge.getValue();
                // u has been reached by the other search: this edge joins the two searches into a path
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
                final Long oldDist = search.dist.get( u );
                if ( oldDist == null || d + w < oldDist )
                {
                    search.reach( u, d + w, v );
                }
            }
        }

        // no path in the interaction subgraph: no result
        if ( best == null )
        {
            return Collections.emptyList();
        }

        // the Persons of the path: back from the meeting edge to person1, then on from it to person2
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
