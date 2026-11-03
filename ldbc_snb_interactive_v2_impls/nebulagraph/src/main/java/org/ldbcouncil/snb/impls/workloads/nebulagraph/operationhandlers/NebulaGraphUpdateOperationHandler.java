package org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcNoResult;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.UpdateOperationHandler;

import java.util.Map;

/**
 * Runs an insert or delete, like CypherUpdateOperationHandler. Unlike Cypher, whose deletes paste the
 * values into the query text (QueryStore.getDeleteN), inserts and deletes here both use server-side parameters.
 */
public abstract class NebulaGraphUpdateOperationHandler<TOperation extends Operation<LdbcNoResult>>
        implements UpdateOperationHandler<TOperation, NebulaGraphDbConnectionState>
{
    public abstract Map<String, Object> getParameters( TOperation operation );

    @Override
    public void executeOperation( TOperation operation, NebulaGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        final String query = getQueryString( state, operation );
        final Map<String, Object> parameters = getParameters( operation );
        state.logQuery( operation.getClass().getSimpleName(), query );

        state.execute( query, parameters );
        resultReporter.report( 0, LdbcNoResult.INSTANCE, operation );
    }
}
