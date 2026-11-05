package org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers;

import com.vesoft.nebula.client.graph.data.ResultSet;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcNoResult;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphDbConnectionState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.ldbcouncil.snb.impls.workloads.nebulagraph.converter.NebulaGraphConverter.asLong;

/**
 * Runs a delete that removes vertices together with everything below them (DEL 1, 4, 6, 7), the equivalent of
 * Cypher's MATCH ... DETACH DELETE.
 *
 * NebulaGraph cannot pipe the result of a MATCH into DELETE, so this takes two requests:
 *   1. the query (values pasted in, see NebulaGraphUpdateOperationHandler) returns the VIDs to delete in its
 *      first column;
 *   2. DELETE VERTEX <VIDs> WITH EDGE deletes these vertices and all their edges (in both directions).
 * NebulaGraph has no transactions, so the two requests are not atomic (neither are the statements of one request).
 */
public abstract class NebulaGraphCascadeDeleteOperationHandler<TOperation extends Operation<LdbcNoResult>>
        extends NebulaGraphUpdateOperationHandler<TOperation>
{
    @Override
    public void executeOperation( TOperation operation, NebulaGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        final String query = getSubstitutedQuery( state, operation );
        state.logQuery( operation.getClass().getSimpleName(), query );
        final ResultSet resultSet = state.execute( query, Collections.emptyMap() );

        final List<String> vids = new ArrayList<>();
        for ( int i = 0; i < resultSet.rowsSize(); i++ )
        {
            vids.add( Long.toString( asLong( resultSet.rowValues( i ).get( 0 ) ) ) );
        }
        // nothing found (e.g. already deleted): nothing to do, like Cypher's DETACH DELETE of no rows
        if ( !vids.isEmpty() )
        {
            final String delete = "DELETE VERTEX " + String.join( ", ", vids ) + " WITH EDGE";
            state.logQuery( operation.getClass().getSimpleName(), delete );
            state.execute( delete, Collections.emptyMap() );
        }
        resultReporter.report( 0, LdbcNoResult.INSTANCE, operation );
    }
}
