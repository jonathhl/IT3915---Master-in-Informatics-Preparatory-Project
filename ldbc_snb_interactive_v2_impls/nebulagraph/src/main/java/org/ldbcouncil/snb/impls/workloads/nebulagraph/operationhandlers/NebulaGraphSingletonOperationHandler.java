package org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers;

import com.vesoft.nebula.client.graph.data.ResultSet;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.SingletonOperationHandler;

import java.util.Map;

/**
 * Runs a query that returns a single result, like CypherSingletonOperationHandler:
 * the first row is reported; if there is none, toResult(null) decides what to report.
 */
public abstract class NebulaGraphSingletonOperationHandler<TOperation extends Operation<TOperationResult>, TOperationResult>
        implements SingletonOperationHandler<TOperationResult, TOperation, NebulaGraphDbConnectionState>
{
    public abstract TOperationResult toResult( ResultSet.Record record ) throws DbException;

    public abstract Map<String, Object> getParameters( NebulaGraphDbConnectionState state, TOperation operation );

    @Override
    public void executeOperation( TOperation operation, NebulaGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        final String query = getQueryString( state, operation );
        final Map<String, Object> parameters = getParameters( state, operation );
        state.logQuery( operation.getClass().getSimpleName(), query );

        final ResultSet resultSet = state.execute( query, parameters );
        if ( resultSet.rowsSize() > 0 )
        {
            resultReporter.report( 1, toResult( resultSet.rowValues( 0 ) ), operation );
        }
        else
        {
            resultReporter.report( 0, toResult( null ), operation );
        }
    }
}
