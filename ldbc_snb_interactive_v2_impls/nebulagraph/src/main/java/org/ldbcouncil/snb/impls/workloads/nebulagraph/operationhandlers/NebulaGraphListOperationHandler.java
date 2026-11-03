package org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers;

import com.vesoft.nebula.client.graph.data.ResultSet;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.ListOperationHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Runs a query that returns a list of results, like CypherListOperationHandler.
 * toResult() reads one result row by column index, in RETURN order.
 */
public abstract class NebulaGraphListOperationHandler<TOperation extends Operation<List<TOperationResult>>, TOperationResult>
        implements ListOperationHandler<TOperationResult, TOperation, NebulaGraphDbConnectionState>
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
        final List<TOperationResult> results = new ArrayList<>();
        for ( int i = 0; i < resultSet.rowsSize(); i++ )
        {
            results.add( toResult( resultSet.rowValues( i ) ) );
        }
        resultReporter.report( results.size(), results, operation );
    }
}
