package org.ldbcouncil.snb.impls.workloads.janusgraph.operationhandlers;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.Operation;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.impls.workloads.janusgraph.JanusGraphDbConnectionState;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.SingletonOperationHandler;

import java.util.List;
import java.util.Map;

/**
 * Base class for queries that return exactly one row (Q13 and short reads 1, 4, 5 and 6).
 * Equivalent of CypherSingletonOperationHandler.
 *
 * As in the Cypher version, toResult(null) is called when the query returns nothing, so each
 * query class decides what an empty result means (e.g. -1 for Q13 when there is no path).
 */
public abstract class JanusGraphSingletonOperationHandler<TOperation extends Operation<TOperationResult>, TOperationResult>
        implements SingletonOperationHandler<TOperationResult, TOperation, JanusGraphDbConnectionState>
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

        try
        {
            if ( rows.isEmpty() )
            {
                resultReporter.report( 0, toResult( null ), operation );
            }
            else
            {
                resultReporter.report( 1, toResult( (Map<String, Object>) rows.get( 0 ) ), operation );
            }
        }
        catch ( RuntimeException e )
        {
            throw new DbException( "Could not convert the result of " + operation.getClass().getSimpleName(), e );
        }
    }
}
