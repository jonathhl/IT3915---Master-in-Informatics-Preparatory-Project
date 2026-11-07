package org.ldbcouncil.snb.impls.workloads.nebulagraph;

import com.vesoft.nebula.client.graph.data.ResultSet;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.ResultReporter;
import org.ldbcouncil.snb.driver.control.LoggingService;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.*;
import org.ldbcouncil.snb.impls.workloads.QueryType;
import org.ldbcouncil.snb.impls.workloads.db.BaseDb;
import org.ldbcouncil.snb.impls.workloads.operationhandlers.ListOperationHandler;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphQueryStore.Parameters;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.NebulaGraphQueryStore.Rows;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers.NebulaGraphCascadeDeleteOperationHandler;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers.NebulaGraphListOperationHandler;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers.NebulaGraphSingletonOperationHandler;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.operationhandlers.NebulaGraphUpdateOperationHandler;

import java.util.List;
import java.util.Map;

import static org.ldbcouncil.snb.impls.workloads.nebulagraph.converter.NebulaGraphConverter.*;

/**
 * The operation handlers of the NebulaGraph implementation, one per LDBC operation, ported from CypherDb:
 * same queries per handler, same parameter names, and results read by column index in the same order.
 *
 * Differences from CypherDb:
 *   - parameters additionally contain the VIDs of the LDBC ids (personId -> personVid, see NebulaGraphQueryStore)
 *   - inserts and deletes paste all values into the query text (NebulaGraphQueryStore.substitute), because
 *     NebulaGraph rejects server-side parameters as VIDs in INSERT and DELETE (Cypher does this for its deletes)
 *   - DEL 1, 4, 6, 7 first find the vertices and then delete them (NebulaGraphCascadeDeleteOperationHandler)
 *   - IC14 runs a bidirectional Dijkstra in the client (NebulaGraphTrustedConnectionPaths), like JanusGraph
 *   - results are NebulaGraph values, read with the helpers in NebulaGraphConverter
 */
public class NebulaGraphDb extends BaseDb<NebulaGraphQueryStore>
{
    @Override
    protected void onInit( Map<String, String> properties, LoggingService loggingService ) throws DbException
    {
        dcs = new NebulaGraphDbConnectionState<>( properties, new NebulaGraphQueryStore( properties.get( "queryDir" ) ) );
    }

    // Interactive complex reads

    public static class InteractiveQuery1 extends NebulaGraphListOperationHandler<LdbcQuery1, LdbcQuery1Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery1 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery1 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery1 operation )
        {
            return state.getQueryStore().getQuery1Map( operation );
        }

        @Override
        public LdbcQuery1Result toResult( ResultSet.Record record ) throws DbException
        {
            final long friendId = asLong( record.get( 0 ) );
            final String friendLastName = asString( record.get( 1 ) );
            final int distanceFromPerson = asInt( record.get( 2 ) );
            final long friendBirthday = asLong( record.get( 3 ) );
            final long friendCreationDate = asLong( record.get( 4 ) );
            final String friendGender = asString( record.get( 5 ) );
            final String friendBrowserUsed = asString( record.get( 6 ) );
            final String friendLocationIp = asString( record.get( 7 ) );
            final List<String> emails = asStringList( record.get( 8 ) );
            final List<String> languages = asStringList( record.get( 9 ) );
            final String friendCityName = asString( record.get( 10 ) );
            final List<LdbcQuery1Result.Organization> universities = asOrganizations( record.get( 11 ) );
            final List<LdbcQuery1Result.Organization> companies = asOrganizations( record.get( 12 ) );
            return new LdbcQuery1Result(
                    friendId,
                    friendLastName,
                    distanceFromPerson,
                    friendBirthday,
                    friendCreationDate,
                    friendGender,
                    friendBrowserUsed,
                    friendLocationIp,
                    emails,
                    languages,
                    friendCityName,
                    universities,
                    companies );
        }
    }

    public static class InteractiveQuery2 extends NebulaGraphListOperationHandler<LdbcQuery2, LdbcQuery2Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery2 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery2 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery2 operation )
        {
            return state.getQueryStore().getQuery2Map( operation );
        }

        @Override
        public LdbcQuery2Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final long messageId = asLong( record.get( 3 ) );
            final String messageContent = asString( record.get( 4 ) );
            final long messageCreationDate = asLong( record.get( 5 ) );
            return new LdbcQuery2Result(
                    personId,
                    personFirstName,
                    personLastName,
                    messageId,
                    messageContent,
                    messageCreationDate );
        }
    }

    public static class InteractiveQuery3a extends NebulaGraphListOperationHandler<LdbcQuery3a, LdbcQuery3Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery3a operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery3 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery3a operation )
        {
            return state.getQueryStore().getQuery3Map( operation );
        }

        @Override
        public LdbcQuery3Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final int xCount = asInt( record.get( 3 ) );
            final int yCount = asInt( record.get( 4 ) );
            final int count = asInt( record.get( 5 ) );
            return new LdbcQuery3Result(
                    personId,
                    personFirstName,
                    personLastName,
                    xCount,
                    yCount,
                    count );
        }
    }

    public static class InteractiveQuery3b extends NebulaGraphListOperationHandler<LdbcQuery3b, LdbcQuery3Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery3b operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery3 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery3b operation )
        {
            return state.getQueryStore().getQuery3Map( operation );
        }

        @Override
        public LdbcQuery3Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final int xCount = asInt( record.get( 3 ) );
            final int yCount = asInt( record.get( 4 ) );
            final int count = asInt( record.get( 5 ) );
            return new LdbcQuery3Result(
                    personId,
                    personFirstName,
                    personLastName,
                    xCount,
                    yCount,
                    count );
        }
    }

    public static class InteractiveQuery4 extends NebulaGraphListOperationHandler<LdbcQuery4, LdbcQuery4Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery4 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery4 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery4 operation )
        {
            return state.getQueryStore().getQuery4Map( operation );
        }

        @Override
        public LdbcQuery4Result toResult( ResultSet.Record record ) throws DbException
        {
            final String tagName = asString( record.get( 0 ) );
            final int postCount = asInt( record.get( 1 ) );
            return new LdbcQuery4Result(
                    tagName,
                    postCount );
        }
    }

    public static class InteractiveQuery5 extends NebulaGraphListOperationHandler<LdbcQuery5, LdbcQuery5Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery5 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery5 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery5 operation )
        {
            return state.getQueryStore().getQuery5Map( operation );
        }

        @Override
        public LdbcQuery5Result toResult( ResultSet.Record record ) throws DbException
        {
            final String forumTitle = asString( record.get( 0 ) );
            final int postCount = asInt( record.get( 1 ) );
            return new LdbcQuery5Result(
                    forumTitle,
                    postCount );
        }
    }

    public static class InteractiveQuery6 extends NebulaGraphListOperationHandler<LdbcQuery6, LdbcQuery6Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery6 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery6 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery6 operation )
        {
            return state.getQueryStore().getQuery6Map( operation );
        }

        @Override
        public LdbcQuery6Result toResult( ResultSet.Record record ) throws DbException
        {
            final String tagName = asString( record.get( 0 ) );
            final int postCount = asInt( record.get( 1 ) );
            return new LdbcQuery6Result(
                    tagName,
                    postCount );
        }
    }

    public static class InteractiveQuery7 extends NebulaGraphListOperationHandler<LdbcQuery7, LdbcQuery7Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery7 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery7 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery7 operation )
        {
            return state.getQueryStore().getQuery7Map( operation );
        }

        @Override
        public LdbcQuery7Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final long likeCreationDate = asLong( record.get( 3 ) );
            final long messageId = asLong( record.get( 4 ) );
            final String messageContent = asString( record.get( 5 ) );
            final int minutesLatency = asInt( record.get( 6 ) );
            final boolean isNew = asBoolean( record.get( 7 ) );
            return new LdbcQuery7Result(
                    personId,
                    personFirstName,
                    personLastName,
                    likeCreationDate,
                    messageId,
                    messageContent,
                    minutesLatency,
                    isNew );
        }
    }

    public static class InteractiveQuery8 extends NebulaGraphListOperationHandler<LdbcQuery8, LdbcQuery8Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery8 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery8 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery8 operation )
        {
            return state.getQueryStore().getQuery8Map( operation );
        }

        @Override
        public LdbcQuery8Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final long commentCreationDate = asLong( record.get( 3 ) );
            final long commentId = asLong( record.get( 4 ) );
            final String commentContent = asString( record.get( 5 ) );
            return new LdbcQuery8Result(
                    personId,
                    personFirstName,
                    personLastName,
                    commentCreationDate,
                    commentId,
                    commentContent );
        }
    }

    public static class InteractiveQuery9 extends NebulaGraphListOperationHandler<LdbcQuery9, LdbcQuery9Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery9 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery9 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery9 operation )
        {
            return state.getQueryStore().getQuery9Map( operation );
        }

        @Override
        public LdbcQuery9Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final long messageId = asLong( record.get( 3 ) );
            final String messageContent = asString( record.get( 4 ) );
            final long messageCreationDate = asLong( record.get( 5 ) );
            return new LdbcQuery9Result(
                    personId,
                    personFirstName,
                    personLastName,
                    messageId,
                    messageContent,
                    messageCreationDate );
        }
    }

    public static class InteractiveQuery10 extends NebulaGraphListOperationHandler<LdbcQuery10, LdbcQuery10Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery10 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery10 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery10 operation )
        {
            return state.getQueryStore().getQuery10Map( operation );
        }

        @Override
        public LdbcQuery10Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final int commonInterestScore = asInt( record.get( 3 ) );
            final String personGender = asString( record.get( 4 ) );
            final String personCityName = asString( record.get( 5 ) );
            return new LdbcQuery10Result(
                    personId,
                    personFirstName,
                    personLastName,
                    commonInterestScore,
                    personGender,
                    personCityName );
        }
    }

    public static class InteractiveQuery11 extends NebulaGraphListOperationHandler<LdbcQuery11, LdbcQuery11Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery11 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery11 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery11 operation )
        {
            return state.getQueryStore().getQuery11Map( operation );
        }

        @Override
        public LdbcQuery11Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final String organizationName = asString( record.get( 3 ) );
            final int organizationWorkFromYear = asInt( record.get( 4 ) );
            return new LdbcQuery11Result(
                    personId,
                    personFirstName,
                    personLastName,
                    organizationName,
                    organizationWorkFromYear );
        }
    }

    public static class InteractiveQuery12 extends NebulaGraphListOperationHandler<LdbcQuery12, LdbcQuery12Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery12 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery12 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery12 operation )
        {
            return state.getQueryStore().getQuery12Map( operation );
        }

        @Override
        public LdbcQuery12Result toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String personFirstName = asString( record.get( 1 ) );
            final String personLastName = asString( record.get( 2 ) );
            final List<String> tagNames = asStringList( record.get( 3 ) );
            final int replyCount = asInt( record.get( 4 ) );
            return new LdbcQuery12Result(
                    personId,
                    personFirstName,
                    personLastName,
                    tagNames,
                    replyCount );
        }
    }

    public static class InteractiveQuery13a extends NebulaGraphSingletonOperationHandler<LdbcQuery13a, LdbcQuery13Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery13a operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery13 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery13a operation )
        {
            return state.getQueryStore().getQuery13Map( operation );
        }

        @Override
        public LdbcQuery13Result toResult( ResultSet.Record record ) throws DbException
        {
            // no row: no path between the two persons (as in CypherDb)
            if ( record == null )
            {
                return new LdbcQuery13Result( -1 );
            }
            return new LdbcQuery13Result( asInt( record.get( 0 ) ) );
        }
    }

    public static class InteractiveQuery13b extends NebulaGraphSingletonOperationHandler<LdbcQuery13b, LdbcQuery13Result>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery13b operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery13 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcQuery13b operation )
        {
            return state.getQueryStore().getQuery13Map( operation );
        }

        @Override
        public LdbcQuery13Result toResult( ResultSet.Record record ) throws DbException
        {
            // no row: no path between the two persons (as in CypherDb)
            if ( record == null )
            {
                return new LdbcQuery13Result( -1 );
            }
            return new LdbcQuery13Result( asInt( record.get( 0 ) ) );
        }
    }

    /** IC14: bidirectional Dijkstra in the client, see NebulaGraphTrustedConnectionPaths */
    public static class InteractiveQuery14a implements ListOperationHandler<LdbcQuery14Result, LdbcQuery14a, NebulaGraphDbConnectionState>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery14a operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery14 );
        }

        @Override
        public void executeOperation( LdbcQuery14a operation, NebulaGraphDbConnectionState state,
                                      ResultReporter resultReporter ) throws DbException
        {
            final String query = getQueryString( state, operation );
            state.logQuery( operation.getClass().getSimpleName(), query );
            final List<LdbcQuery14Result> results = NebulaGraphTrustedConnectionPaths.find( state, query,
                    NebulaGraphVid.person( operation.getPerson1IdQ14StartNode() ),
                    NebulaGraphVid.person( operation.getPerson2IdQ14EndNode() ) );
            resultReporter.report( results.size(), results, operation );
        }
    }

    /** IC14: bidirectional Dijkstra in the client, see NebulaGraphTrustedConnectionPaths */
    public static class InteractiveQuery14b implements ListOperationHandler<LdbcQuery14Result, LdbcQuery14b, NebulaGraphDbConnectionState>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcQuery14b operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery14 );
        }

        @Override
        public void executeOperation( LdbcQuery14b operation, NebulaGraphDbConnectionState state,
                                      ResultReporter resultReporter ) throws DbException
        {
            final String query = getQueryString( state, operation );
            state.logQuery( operation.getClass().getSimpleName(), query );
            final List<LdbcQuery14Result> results = NebulaGraphTrustedConnectionPaths.find( state, query,
                    NebulaGraphVid.person( operation.getPerson1IdQ14StartNode() ),
                    NebulaGraphVid.person( operation.getPerson2IdQ14EndNode() ) );
            resultReporter.report( results.size(), results, operation );
        }
    }

    // Interactive short reads

    public static class ShortQuery1PersonProfile extends NebulaGraphSingletonOperationHandler<LdbcShortQuery1PersonProfile, LdbcShortQuery1PersonProfileResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery1PersonProfile operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery1 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery1PersonProfile operation )
        {
            return state.getQueryStore().getShortQuery1PersonProfileMap( operation );
        }

        @Override
        public LdbcShortQuery1PersonProfileResult toResult( ResultSet.Record record ) throws DbException
        {
            if ( record == null )
            {
                return null;
            }
            final String firstName = asString( record.get( 0 ) );
            final String lastName = asString( record.get( 1 ) );
            final long birthday = asLong( record.get( 2 ) );
            final String locationIP = asString( record.get( 3 ) );
            final String browserUsed = asString( record.get( 4 ) );
            final long cityId = asLong( record.get( 5 ) );
            final String gender = asString( record.get( 6 ) );
            final long creationDate = asLong( record.get( 7 ) );
            return new LdbcShortQuery1PersonProfileResult(
                    firstName,
                    lastName,
                    birthday,
                    locationIP,
                    browserUsed,
                    cityId,
                    gender,
                    creationDate );
        }
    }

    public static class ShortQuery2PersonPosts extends NebulaGraphListOperationHandler<LdbcShortQuery2PersonPosts, LdbcShortQuery2PersonPostsResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery2PersonPosts operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery2 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery2PersonPosts operation )
        {
            return state.getQueryStore().getShortQuery2PersonPostsMap( operation );
        }

        @Override
        public LdbcShortQuery2PersonPostsResult toResult( ResultSet.Record record ) throws DbException
        {
            final long messageId = asLong( record.get( 0 ) );
            final String messageContent = asString( record.get( 1 ) );
            final long messageCreationDate = asLong( record.get( 2 ) );
            final long originalPostId = asLong( record.get( 3 ) );
            final long originalPostAuthorId = asLong( record.get( 4 ) );
            final String originalPostAuthorFirstName = asString( record.get( 5 ) );
            final String originalPostAuthorLastName = asString( record.get( 6 ) );
            return new LdbcShortQuery2PersonPostsResult(
                    messageId,
                    messageContent,
                    messageCreationDate,
                    originalPostId,
                    originalPostAuthorId,
                    originalPostAuthorFirstName,
                    originalPostAuthorLastName );
        }
    }

    public static class ShortQuery3PersonFriends extends NebulaGraphListOperationHandler<LdbcShortQuery3PersonFriends, LdbcShortQuery3PersonFriendsResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery3PersonFriends operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery3 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery3PersonFriends operation )
        {
            return state.getQueryStore().getShortQuery3PersonFriendsMap( operation );
        }

        @Override
        public LdbcShortQuery3PersonFriendsResult toResult( ResultSet.Record record ) throws DbException
        {
            final long personId = asLong( record.get( 0 ) );
            final String firstName = asString( record.get( 1 ) );
            final String lastName = asString( record.get( 2 ) );
            final long friendshipCreationDate = asLong( record.get( 3 ) );
            return new LdbcShortQuery3PersonFriendsResult(
                    personId,
                    firstName,
                    lastName,
                    friendshipCreationDate );
        }
    }

    public static class ShortQuery4MessageContent extends NebulaGraphSingletonOperationHandler<LdbcShortQuery4MessageContent, LdbcShortQuery4MessageContentResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery4MessageContent operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery4 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery4MessageContent operation )
        {
            return state.getQueryStore().getShortQuery4MessageContentMap( operation );
        }

        @Override
        public LdbcShortQuery4MessageContentResult toResult( ResultSet.Record record ) throws DbException
        {
            if ( record == null )
            {
                return null;
            }
            // as in CypherDb: the query returns creationDate first, the result class takes content first
            final long messageCreationDate = asLong( record.get( 0 ) );
            final String messageContent = asString( record.get( 1 ) );
            return new LdbcShortQuery4MessageContentResult(
                    messageContent,
                    messageCreationDate );
        }
    }

    public static class ShortQuery5MessageCreator extends NebulaGraphSingletonOperationHandler<LdbcShortQuery5MessageCreator, LdbcShortQuery5MessageCreatorResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery5MessageCreator operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery5 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery5MessageCreator operation )
        {
            return state.getQueryStore().getShortQuery5MessageCreatorMap( operation );
        }

        @Override
        public LdbcShortQuery5MessageCreatorResult toResult( ResultSet.Record record ) throws DbException
        {
            if ( record == null )
            {
                return null;
            }
            final long personId = asLong( record.get( 0 ) );
            final String firstName = asString( record.get( 1 ) );
            final String lastName = asString( record.get( 2 ) );
            return new LdbcShortQuery5MessageCreatorResult(
                    personId,
                    firstName,
                    lastName );
        }
    }

    public static class ShortQuery6MessageForum extends NebulaGraphSingletonOperationHandler<LdbcShortQuery6MessageForum, LdbcShortQuery6MessageForumResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery6MessageForum operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery6 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery6MessageForum operation )
        {
            return state.getQueryStore().getShortQuery6MessageForumMap( operation );
        }

        @Override
        public LdbcShortQuery6MessageForumResult toResult( ResultSet.Record record ) throws DbException
        {
            if ( record == null )
            {
                return null;
            }
            final long forumId = asLong( record.get( 0 ) );
            final String forumTitle = asString( record.get( 1 ) );
            final long moderatorId = asLong( record.get( 2 ) );
            final String moderatorFirstName = asString( record.get( 3 ) );
            final String moderatorLastName = asString( record.get( 4 ) );
            return new LdbcShortQuery6MessageForumResult(
                    forumId,
                    forumTitle,
                    moderatorId,
                    moderatorFirstName,
                    moderatorLastName );
        }
    }

    public static class ShortQuery7MessageReplies extends NebulaGraphListOperationHandler<LdbcShortQuery7MessageReplies, LdbcShortQuery7MessageRepliesResult>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcShortQuery7MessageReplies operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery7 );
        }

        @Override
        public Map<String, Object> getParameters( NebulaGraphDbConnectionState state, LdbcShortQuery7MessageReplies operation )
        {
            return state.getQueryStore().getShortQuery7MessageRepliesMap( operation );
        }

        @Override
        public LdbcShortQuery7MessageRepliesResult toResult( ResultSet.Record record ) throws DbException
        {
            final long commentId = asLong( record.get( 0 ) );
            final String commentContent = asString( record.get( 1 ) );
            final long commentCreationDate = asLong( record.get( 2 ) );
            final long replyAuthorId = asLong( record.get( 3 ) );
            final String replyAuthorFirstName = asString( record.get( 4 ) );
            final String replyAuthorLastName = asString( record.get( 5 ) );
            final boolean replyAuthorKnowsOriginalMessageAuthor = asBoolean( record.get( 6 ) );
            return new LdbcShortQuery7MessageRepliesResult(
                    commentId,
                    commentContent,
                    commentCreationDate,
                    replyAuthorId,
                    replyAuthorFirstName,
                    replyAuthorLastName,
                    replyAuthorKnowsOriginalMessageAuthor );
        }
    }

    // Interactive inserts

    /** HAS_TAG edges from a forum or message to the tags, for the $hasTagRows placeholder of an insert */
    static Rows hasTagRows( long sourceVid, List<Long> tagIds, long creationDate )
    {
        final Rows rows = new Rows();
        for ( long tagId : tagIds )
        {
            rows.edge( sourceVid, NebulaGraphVid.tag( tagId ), creationDate );
        }
        return rows;
    }

    static String emptyToNull( String value )
    {
        return value == null || value.isEmpty() ? null : value;
    }

    public static class Insert1AddPerson extends NebulaGraphUpdateOperationHandler<LdbcInsert1AddPerson>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert1AddPerson operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert1 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert1AddPerson operation )
        {
            // The list parameters become edge rows of the INSERT EDGE statements (see interactive-update-1.ngql).
            // The new edges get the person's creationDate, like the edges in the LDBC data set.
            final long personVid = NebulaGraphVid.person( operation.getPersonId() );
            final long creationDate = operation.getCreationDate().getTime();
            final Rows hasInterestRows = new Rows();
            for ( long tagId : operation.getTagIds() )
            {
                hasInterestRows.edge( personVid, NebulaGraphVid.tag( tagId ), creationDate );
            }
            final Rows studyAtRows = new Rows();
            for ( LdbcInsert1AddPerson.Organization university : operation.getStudyAt() )
            {
                studyAtRows.edge( personVid, NebulaGraphVid.organisation( university.getOrganizationId() ),
                        creationDate, (long) university.getYear() );
            }
            final Rows workAtRows = new Rows();
            for ( LdbcInsert1AddPerson.Organization company : operation.getWorkAt() )
            {
                workAtRows.edge( personVid, NebulaGraphVid.organisation( company.getOrganizationId() ),
                        creationDate, (long) company.getYear() );
            }
            return new Parameters()
                    .putId( LdbcInsert1AddPerson.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonId() )
                    .put( LdbcInsert1AddPerson.PERSON_FIRST_NAME, operation.getPersonFirstName() )
                    .put( LdbcInsert1AddPerson.PERSON_LAST_NAME, operation.getPersonLastName() )
                    .put( LdbcInsert1AddPerson.GENDER, operation.getGender() )
                    .put( LdbcInsert1AddPerson.BIRTHDAY, operation.getBirthday().getTime() )
                    .put( LdbcInsert1AddPerson.CREATION_DATE, operation.getCreationDate().getTime() )
                    .put( LdbcInsert1AddPerson.LOCATION_IP, operation.getLocationIp() )
                    .put( LdbcInsert1AddPerson.BROWSER_USED, operation.getBrowserUsed() )
                    .putId( LdbcInsert1AddPerson.CITY_ID, NebulaGraphVid.PLACE, operation.getCityId() )
                    .put( LdbcInsert1AddPerson.LANGUAGES, operation.getLanguages() )
                    .put( LdbcInsert1AddPerson.EMAILS, operation.getEmails() )
                    // Person.speaks and Person.email are stored as ';'-joined strings (as in the loaded CSV files,
                    // where an empty list is an empty value and loaded as NULL)
                    .put( "speaks", joinedOrNull( operation.getLanguages() ) )
                    .put( "email", joinedOrNull( operation.getEmails() ) )
                    .put( LdbcInsert1AddPerson.TAG_IDS, operation.getTagIds() )
                    .put( "hasInterestRows", hasInterestRows )
                    .put( "studyAtRows", studyAtRows )
                    .put( "workAtRows", workAtRows )
                    .build();
        }

        private static String joinedOrNull( List<String> values )
        {
            return values.isEmpty() ? null : String.join( ";", values );
        }
    }

    public static class Insert2AddPostLike extends NebulaGraphUpdateOperationHandler<LdbcInsert2AddPostLike>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert2AddPostLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert2 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert2AddPostLike operation )
        {
            return new Parameters()
                    .putId( LdbcInsert2AddPostLike.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonId() )
                    .putId( LdbcInsert2AddPostLike.POST_ID, NebulaGraphVid.MESSAGE, operation.getPostId() )
                    .put( LdbcInsert2AddPostLike.CREATION_DATE, operation.getCreationDate().getTime() )
                    .build();
        }
    }

    public static class Insert3AddCommentLike extends NebulaGraphUpdateOperationHandler<LdbcInsert3AddCommentLike>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert3AddCommentLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert3 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert3AddCommentLike operation )
        {
            return new Parameters()
                    .putId( LdbcInsert3AddCommentLike.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonId() )
                    .putId( LdbcInsert3AddCommentLike.COMMENT_ID, NebulaGraphVid.MESSAGE, operation.getCommentId() )
                    .put( LdbcInsert3AddCommentLike.CREATION_DATE, operation.getCreationDate().getTime() )
                    .build();
        }
    }

    public static class Insert4AddForum extends NebulaGraphUpdateOperationHandler<LdbcInsert4AddForum>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert4AddForum operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert4 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert4AddForum operation )
        {
            return new Parameters()
                    .putId( LdbcInsert4AddForum.FORUM_ID, NebulaGraphVid.FORUM, operation.getForumId() )
                    .put( LdbcInsert4AddForum.FORUM_TITLE, operation.getForumTitle() )
                    .put( LdbcInsert4AddForum.CREATION_DATE, operation.getCreationDate().getTime() )
                    .putId( LdbcInsert4AddForum.MODERATOR_PERSON_ID, NebulaGraphVid.PERSON, operation.getModeratorPersonId() )
                    .put( LdbcInsert4AddForum.TAG_IDS, operation.getTagIds() )
                    .put( "hasTagRows", hasTagRows( NebulaGraphVid.forum( operation.getForumId() ), operation.getTagIds(),
                            operation.getCreationDate().getTime() ) )
                    .build();
        }
    }

    public static class Insert5AddForumMembership extends NebulaGraphUpdateOperationHandler<LdbcInsert5AddForumMembership>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert5AddForumMembership operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert5 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert5AddForumMembership operation )
        {
            return new Parameters()
                    .putId( LdbcInsert5AddForumMembership.FORUM_ID, NebulaGraphVid.FORUM, operation.getForumId() )
                    .putId( LdbcInsert5AddForumMembership.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonId() )
                    .put( LdbcInsert5AddForumMembership.CREATION_DATE, operation.getCreationDate().getTime() )
                    .build();
        }
    }

    public static class Insert6AddPost extends NebulaGraphUpdateOperationHandler<LdbcInsert6AddPost>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert6AddPost operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert6 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert6AddPost operation )
        {
            return new Parameters()
                    .putId( LdbcInsert6AddPost.POST_ID, NebulaGraphVid.MESSAGE, operation.getPostId() )
                    // empty imageFile/content stored as NULL, like Cypher's CASE $imageFile WHEN '' THEN NULL ...
                    .put( LdbcInsert6AddPost.IMAGE_FILE, emptyToNull( operation.getImageFile() ) )
                    .put( LdbcInsert6AddPost.CREATION_DATE, operation.getCreationDate().getTime() )
                    .put( LdbcInsert6AddPost.LOCATION_IP, operation.getLocationIp() )
                    .put( LdbcInsert6AddPost.BROWSER_USED, operation.getBrowserUsed() )
                    .put( LdbcInsert6AddPost.LANGUAGE, operation.getLanguage() )
                    .put( LdbcInsert6AddPost.CONTENT, emptyToNull( operation.getContent() ) )
                    .put( LdbcInsert6AddPost.LENGTH, operation.getLength() )
                    .putId( LdbcInsert6AddPost.AUTHOR_PERSON_ID, NebulaGraphVid.PERSON, operation.getAuthorPersonId() )
                    .putId( LdbcInsert6AddPost.FORUM_ID, NebulaGraphVid.FORUM, operation.getForumId() )
                    .putId( LdbcInsert6AddPost.COUNTRY_ID, NebulaGraphVid.PLACE, operation.getCountryId() )
                    .put( LdbcInsert6AddPost.TAG_IDS, operation.getTagIds() )
                    .put( "hasTagRows", hasTagRows( NebulaGraphVid.message( operation.getPostId() ), operation.getTagIds(),
                            operation.getCreationDate().getTime() ) )
                    .build();
        }
    }

    public static class Insert7AddComment extends NebulaGraphUpdateOperationHandler<LdbcInsert7AddComment>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert7AddComment operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert7 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert7AddComment operation )
        {
            // A comment replies to either a post or a comment; the other id is not set (<= 0). Same rule as the
            // JanusGraph implementation. Posts and comments share the Message VID code, so one VID covers both cases.
            final long replyToMessageId = operation.getReplyToCommentId() > 0
                    ? operation.getReplyToCommentId()
                    : operation.getReplyToPostId();
            return new Parameters()
                    .putId( LdbcInsert7AddComment.COMMENT_ID, NebulaGraphVid.MESSAGE, operation.getCommentId() )
                    .put( LdbcInsert7AddComment.CREATION_DATE, operation.getCreationDate().getTime() )
                    .put( LdbcInsert7AddComment.LOCATION_IP, operation.getLocationIp() )
                    .put( LdbcInsert7AddComment.BROWSER_USED, operation.getBrowserUsed() )
                    .put( LdbcInsert7AddComment.CONTENT, operation.getContent() )
                    .put( LdbcInsert7AddComment.LENGTH, operation.getLength() )
                    .putId( LdbcInsert7AddComment.AUTHOR_PERSON_ID, NebulaGraphVid.PERSON, operation.getAuthorPersonId() )
                    .putId( LdbcInsert7AddComment.COUNTRY_ID, NebulaGraphVid.PLACE, operation.getCountryId() )
                    .put( LdbcInsert7AddComment.REPLY_TO_POST_ID, operation.getReplyToPostId() )
                    .put( LdbcInsert7AddComment.REPLY_TO_COMMENT_ID, operation.getReplyToCommentId() )
                    .putId( "replyToMessageId", NebulaGraphVid.MESSAGE, replyToMessageId )
                    .put( LdbcInsert7AddComment.TAG_IDS, operation.getTagIds() )
                    .put( "hasTagRows", hasTagRows( NebulaGraphVid.message( operation.getCommentId() ), operation.getTagIds(),
                            operation.getCreationDate().getTime() ) )
                    .build();
        }
    }

    public static class Insert8AddFriendship extends NebulaGraphUpdateOperationHandler<LdbcInsert8AddFriendship>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcInsert8AddFriendship operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert8 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert8AddFriendship operation )
        {
            return new Parameters()
                    .putId( LdbcInsert8AddFriendship.PERSON1_ID, NebulaGraphVid.PERSON, operation.getPerson1Id() )
                    .putId( LdbcInsert8AddFriendship.PERSON2_ID, NebulaGraphVid.PERSON, operation.getPerson2Id() )
                    .put( LdbcInsert8AddFriendship.CREATION_DATE, operation.getCreationDate().getTime() )
                    .build();
        }
    }

    // Interactive deletes

    public static class Delete1RemovePerson extends NebulaGraphCascadeDeleteOperationHandler<LdbcDelete1RemovePerson>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete1RemovePerson operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete1 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete1RemovePerson operation )
        {
            return new Parameters()
                    .putId( LdbcDelete1RemovePerson.PERSON_ID, NebulaGraphVid.PERSON, operation.getremovePersonIdD1() )
                    .build();
        }
    }

    public static class Delete2RemovePostLike extends NebulaGraphUpdateOperationHandler<LdbcDelete2RemovePostLike>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete2RemovePostLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete2 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete2RemovePostLike operation )
        {
            return new Parameters()
                    .putId( LdbcDelete2RemovePostLike.PERSON_ID, NebulaGraphVid.PERSON, operation.getremovePersonIdD2() )
                    .putId( LdbcDelete2RemovePostLike.POST_ID, NebulaGraphVid.MESSAGE, operation.getremovePostIdD2() )
                    .build();
        }
    }

    public static class Delete3RemoveCommentLike extends NebulaGraphUpdateOperationHandler<LdbcDelete3RemoveCommentLike>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete3RemoveCommentLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete3 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete3RemoveCommentLike operation )
        {
            return new Parameters()
                    .putId( LdbcDelete3RemoveCommentLike.PERSON_ID, NebulaGraphVid.PERSON, operation.getremovePersonIdD3() )
                    .putId( LdbcDelete3RemoveCommentLike.COMMENT_ID, NebulaGraphVid.MESSAGE, operation.getremoveCommentIdD3() )
                    .build();
        }
    }

    public static class Delete4RemoveForum extends NebulaGraphCascadeDeleteOperationHandler<LdbcDelete4RemoveForum>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete4RemoveForum operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete4 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete4RemoveForum operation )
        {
            return new Parameters()
                    .putId( LdbcDelete4RemoveForum.FORUM_ID, NebulaGraphVid.FORUM, operation.getremoveForumIdD4() )
                    .build();
        }
    }

    public static class Delete5RemoveForumMembership extends NebulaGraphUpdateOperationHandler<LdbcDelete5RemoveForumMembership>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete5RemoveForumMembership operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete5 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete5RemoveForumMembership operation )
        {
            return new Parameters()
                    .putId( LdbcDelete5RemoveForumMembership.PERSON_ID, NebulaGraphVid.PERSON, operation.getremovePersonIdD5() )
                    .putId( LdbcDelete5RemoveForumMembership.FORUM_ID, NebulaGraphVid.FORUM, operation.getremoveForumIdD5() )
                    .build();
        }
    }

    public static class Delete6RemovePostThread extends NebulaGraphCascadeDeleteOperationHandler<LdbcDelete6RemovePostThread>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete6RemovePostThread operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete6 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete6RemovePostThread operation )
        {
            return new Parameters()
                    .putId( LdbcDelete6RemovePostThread.POST_ID, NebulaGraphVid.MESSAGE, operation.getremovePostIdD6() )
                    .build();
        }
    }

    public static class Delete7RemoveCommentSubthread extends NebulaGraphCascadeDeleteOperationHandler<LdbcDelete7RemoveCommentSubthread>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete7RemoveCommentSubthread operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete7 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete7RemoveCommentSubthread operation )
        {
            return new Parameters()
                    .putId( LdbcDelete7RemoveCommentSubthread.COMMENT_ID, NebulaGraphVid.MESSAGE, operation.getremoveCommentIdD7() )
                    .build();
        }
    }

    public static class Delete8RemoveFriendship extends NebulaGraphUpdateOperationHandler<LdbcDelete8RemoveFriendship>
    {
        @Override
        public String getQueryString( NebulaGraphDbConnectionState state, LdbcDelete8RemoveFriendship operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete8 );
        }

        @Override
        public Map<String, Object> getParameters( LdbcDelete8RemoveFriendship operation )
        {
            return new Parameters()
                    .putId( LdbcDelete8RemoveFriendship.PERSON1_ID, NebulaGraphVid.PERSON, operation.getremovePerson1Id() )
                    .putId( LdbcDelete8RemoveFriendship.PERSON2_ID, NebulaGraphVid.PERSON, operation.getremovePerson2Id() )
                    .build();
        }
    }
}
