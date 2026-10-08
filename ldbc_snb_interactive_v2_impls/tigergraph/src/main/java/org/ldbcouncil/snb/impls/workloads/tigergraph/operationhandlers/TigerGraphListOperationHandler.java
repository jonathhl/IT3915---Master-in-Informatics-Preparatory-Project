package org.ldbcouncil.snb.impls.workloads.tigergraph.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.ListOperationHandler;
import org.ldbcouncil.snb.impls.workloads.tigergraph.TigerGraphDbConnectionState;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class TigerGraphListOperationHandler<TOperation extends Operation<List<TOperationResult>>, TOperationResult>
        implements ListOperationHandler<TOperationResult,TOperation,TigerGraphDbConnectionState>
{

    public abstract TOperationResult toResult( Map<String, Object> row ) throws ParseException;

    public abstract Map<String, Object> getParameters(TigerGraphDbConnectionState state, TOperation operation );

    @Override
    @SuppressWarnings( "unchecked" )
    public void executeOperation( TOperation operation, TigerGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        String query = getQueryString(state, operation);
        final Map<String, Object> parameters = getParameters(state, operation );

        state.logQuery(operation.getClass().getSimpleName(), query);
        final List<Map<String, Object>> rows = state.runQuery( query, parameters );
        final List<TOperationResult> results = new ArrayList<>();
        for ( Map<String, Object> row : rows )
        {
            try
            {
                results.add( toResult( row ) );
            }
            catch ( ParseException e )
            {
                throw new DbException( e );
            }
        }
        resultReporter.report( results.size(), results, operation );
    }
}
