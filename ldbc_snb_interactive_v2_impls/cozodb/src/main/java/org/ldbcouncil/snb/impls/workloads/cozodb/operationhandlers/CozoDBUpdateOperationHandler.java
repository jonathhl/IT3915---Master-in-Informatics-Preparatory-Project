package org.ldbcouncil.snb.impls.workloads.cozodb.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.LdbcNoResult;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.UpdateOperationHandler;
import org.ldbcouncil.snb.impls.workloads.cozodb.CozoDBConnectionState;

import java.util.Map;

public abstract class CozoDBUpdateOperationHandler<TOperation extends Operation<LdbcNoResult>>
        implements UpdateOperationHandler<TOperation,CozoDBConnectionState>
{

    public abstract Map<String, Object> getParameters(TOperation operation );

    @Override
    public void executeOperation( TOperation operation, CozoDBConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        String query = getQueryString(state, operation);
        final Map<String, Object> parameters = getParameters( operation );

        state.logQuery(operation.getClass().getSimpleName(), query);
        state.runQuery( query, parameters );

        resultReporter.report( 0, LdbcNoResult.INSTANCE, operation );
    }
}
