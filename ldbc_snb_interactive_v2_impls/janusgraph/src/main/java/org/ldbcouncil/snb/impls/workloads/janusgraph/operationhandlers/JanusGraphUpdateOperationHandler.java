package org.ldbcouncil.snb.impls.workloads.janusgraph.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcNoResult;
import org.ldbcouncil.snb.impls.workloads.janusgraph.JanusGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.UpdateOperationHandler;

import java.util.Map;

/**
 * Base class for inserts and deletes. Equivalent of CypherUpdateOperationHandler.
 *
 * The script is executed and its result ignored; the operation is reported as LdbcNoResult.
 * Each script runs in its own transaction on the server, which is committed when the script
 * finishes (and rolled back if it fails), so one script = one atomic update.
 *
 * Difference to Cypher: getParameters also gets the connection state, so the parameter maps can be
 * taken from JanusGraphQueryStore instead of being built inside every insert/delete class.
 */
public abstract class JanusGraphUpdateOperationHandler<TOperation extends Operation<LdbcNoResult>>
        implements UpdateOperationHandler<TOperation, JanusGraphDbConnectionState>
{
    public abstract Map<String, Object> getParameters( JanusGraphDbConnectionState state, TOperation operation );

    @Override
    public void executeOperation( TOperation operation, JanusGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        final String query = getQueryString( state, operation );
        final Map<String, Object> parameters = getParameters( state, operation );

        state.execute( operation.getClass().getSimpleName(), query, parameters );

        resultReporter.report( 0, LdbcNoResult.INSTANCE, operation );
    }
}
