package org.ldbcouncil.snb.impls.workloads.janusgraph.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.impls.workloads.janusgraph.JanusGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.ListOperationHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Base class for queries that return a list of rows (most complex reads and short reads 2, 3 and 7).
 * Equivalent of CypherListOperationHandler.
 *
 * Each query class in JanusGraphDb only has to say which query to run (getQueryString), which
 * bindings to send (getParameters) and how one result row becomes an LDBC result object (toResult).
 */
public abstract class JanusGraphListOperationHandler<TOperation extends Operation<List<TOperationResult>>, TOperationResult>
        implements ListOperationHandler<TOperationResult, TOperation, JanusGraphDbConnectionState>
{
    public abstract TOperationResult toResult( Map<String, Object> row );

    public abstract Map<String, Object> getParameters( JanusGraphDbConnectionState state, TOperation operation );

    @Override
    @SuppressWarnings( "unchecked" )
    public void executeOperation( TOperation operation, JanusGraphDbConnectionState state,
                                  ResultReporter resultReporter ) throws DbException
    {
        final String query = getQueryString( state, operation );
        final Map<String, Object> parameters = getParameters( state, operation );

        final List<Object> rows = state.execute( operation.getClass().getSimpleName(), query, parameters );

        final List<TOperationResult> results = new ArrayList<>( rows.size() );
        try
        {
            for ( Object row : rows )
            {
                // every read query ends with project(...), so each row is a Map of column name -> value
                results.add( toResult( (Map<String, Object>) row ) );
            }
        }
        catch ( RuntimeException e )
        {
            throw new DbException( "Could not convert the result of " + operation.getClass().getSimpleName(), e );
        }
        resultReporter.report( results.size(), results, operation );
    }
}
