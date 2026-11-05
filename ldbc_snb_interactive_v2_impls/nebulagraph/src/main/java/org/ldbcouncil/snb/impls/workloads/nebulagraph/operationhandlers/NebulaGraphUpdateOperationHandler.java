package org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcNoResult;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphQueryStore;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.UpdateOperationHandler;

import java.util.Collections;
import java.util.Map;

/**
 * Runs an insert or delete, like CypherUpdateOperationHandler.
 *
 * NebulaGraph does not accept server-side parameters as VIDs in INSERT and DELETE, so the values of
 * getParameters() are pasted into the query text (NebulaGraphQueryStore.substitute), like Cypher's deletes
 * (QueryStore.getDeleteN). The query may consist of several statements, which are sent as one request.
 */
public abstract class NebulaGraphUpdateOperationHandler<TOperation extends Operation<LdbcNoResult>>
        implements UpdateOperationHandler<TOperation, NebulaGraphDbConnectionState>
{
    public abstract Map<String, Object> getParameters( TOperation operation );

    /** the query of getQueryString() with the values of getParameters() pasted in */
    protected String getSubstitutedQuery( NebulaGraphDbConnectionState state, TOperation operation )
    {
        return NebulaGraphQueryStore.substitute( getQueryString( state, operation ), getParameters( operation ) );
    }

    @Override
    public void executeOperation( TOperation operation, NebulaGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        final String query = getSubstitutedQuery( state, operation );
        state.logQuery( operation.getClass().getSimpleName(), query );

        state.execute( query, Collections.emptyMap() );
        resultReporter.report( 0, LdbcNoResult.INSTANCE, operation );
    }
}
