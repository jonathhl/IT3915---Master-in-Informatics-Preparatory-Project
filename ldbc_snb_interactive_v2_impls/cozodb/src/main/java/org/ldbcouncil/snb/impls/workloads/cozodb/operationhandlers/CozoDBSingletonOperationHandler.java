package org.ldbcouncil.snb.impls.workloads.cozodb.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.SingletonOperationHandler;
import org.ldbcouncil.snb.impls.workloads.cozodb.CozoDBConnectionState;

import java.text.ParseException;
import java.util.List;
import java.util.Map;

public abstract class CozoDBSingletionOperationHandler<TOperation extends Operation<TOperationResult>, TOperationResult>
        implements SingletonOperationHandler<TOperationResult,TOperation,CozoDBConnectionState>
{
    public abstract TOperationResult toResult( Map<String, Object> row ) throws ParseException;

    public abstract Map<String, Object> getParameters(CozoDBConnectionState state, TOperation operation );

    @Override
    @SuppressWarnings( "unchecked" )
    public void executeOperation( TOperation operation, CozoDBConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        String query = getQueryString(state, operation);
        final Map<String, Object> parameters = getParameters(state, operation );

        state.logQuery(operation.getClass().getSimpleName(), query);
        final List<Map<String, Object>> rows = state.runQuery( query, parameters );
        try
        {
            if ( !rows.isEmpty() )
            {
                resultReporter.report( 1, toResult( rows.get( 0 ) ), operation );
            }
            else
            {
                resultReporter.report( 0, toResult( null ), operation );
            }
        }
        catch ( ParseException e )
        {
            throw new DbException( e );
        }
    }
}
