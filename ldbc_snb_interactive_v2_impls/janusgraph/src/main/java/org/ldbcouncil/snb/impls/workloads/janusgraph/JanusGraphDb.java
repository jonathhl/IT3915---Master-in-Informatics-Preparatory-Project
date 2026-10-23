package org.ldbcouncil.snb.impls.workloads.janusgraph;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.control.LoggingService;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.*;
import org.ldbcouncil.snb.impls.workloads.QueryType;
import org.ldbcouncil.snb.impls.workloads.db.BaseDb;
import org.ldbcouncil.snb.impls.workloads.janusgraph.operationhandlers.JanusGraphListOperationHandler;
import org.ldbcouncil.snb.impls.workloads.janusgraph.operationhandlers.JanusGraphSingletonOperationHandler;
import org.ldbcouncil.snb.impls.workloads.janusgraph.operationhandlers.JanusGraphUpdateOperationHandler;

import java.util.Map;

import static org.ldbcouncil.snb.impls.workloads.janusgraph.converter.JanusGraphConverter.*;

/**
 * One handler class per LDBC operation. Equivalent of CypherDb.
 *
 * Every class says:
 *   - getQueryString: which queries/*.gremlin file to run (via QueryType)
 *   - getParameters:  which bindings to send (built in JanusGraphQueryStore)
 *   - toResult:       how one result row becomes an LDBC result object (read queries only)
 *
 * Column names: a read query must end with project(...) using the column names that toResult reads
 * below. They are the same names as the RETURN aliases in the Cypher queries, e.g. Q1 returns
 * friendId, friendLastName, distanceFromPerson, ... A column name that does not match gives an
 * error saying which column is missing.
 */
public class JanusGraphDb extends BaseDb<JanusGraphQueryStore>
{
    @Override
    protected void onInit( Map<String, String> properties, LoggingService loggingService ) throws DbException
    {
        // queryDir comes from the driver .properties file (queries/), the endpoint is read in the connection state
        dcs = new JanusGraphDbConnectionState<>( properties, new JanusGraphQueryStore( properties.get( "queryDir" ) ) );
    }

    // Interactive complex reads

    public static class InteractiveQuery1 extends JanusGraphListOperationHandler<LdbcQuery1, LdbcQuery1Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery1 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery1 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery1 operation )
        {
            return state.getQueryStore().getQuery1Map( operation );
        }

        @Override
        public LdbcQuery1Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery1Result(
                    getLong( row, "friendId" ),
                    getString( row, "friendLastName" ),
                    getInt( row, "distanceFromPerson" ),
                    getLong( row, "friendBirthday" ),
                    getLong( row, "friendCreationDate" ),
                    getString( row, "friendGender" ),
                    getString( row, "friendBrowserUsed" ),
                    getString( row, "friendLocationIp" ),
                    getStringList( row, "friendEmails" ),
                    getStringList( row, "friendLanguages" ),
                    getString( row, "friendCityName" ),
                    // the organisation map keys used in interactive-complex-1.gremlin
                    getOrganizations( row, "friendUniversities", "universityName", "classYear", "cityName" ),
                    getOrganizations( row, "friendCompanies", "companyName", "workFrom", "countryName" ) );
        }
    }

    public static class InteractiveQuery2 extends JanusGraphListOperationHandler<LdbcQuery2, LdbcQuery2Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery2 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery2 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery2 operation )
        {
            return state.getQueryStore().getQuery2Map( operation );
        }

        @Override
        public LdbcQuery2Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery2Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getLong( row, "postOrCommentId" ),
                    getString( row, "postOrCommentContent" ),
                    getLong( row, "postOrCommentCreationDate" ) );
        }
    }

    // Q3a and Q3b use the same query file and result columns; they only differ in their parameters
    public static class InteractiveQuery3a extends JanusGraphListOperationHandler<LdbcQuery3a, LdbcQuery3Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery3a operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery3 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery3a operation )
        {
            return state.getQueryStore().getQuery3Map( operation );
        }

        @Override
        public LdbcQuery3Result toResult( Map<String, Object> row )
        {
            return query3Result( row );
        }
    }

    public static class InteractiveQuery3b extends JanusGraphListOperationHandler<LdbcQuery3b, LdbcQuery3Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery3b operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery3 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery3b operation )
        {
            return state.getQueryStore().getQuery3Map( operation );
        }

        @Override
        public LdbcQuery3Result toResult( Map<String, Object> row )
        {
            return query3Result( row );
        }
    }

    private static LdbcQuery3Result query3Result( Map<String, Object> row )
    {
        return new LdbcQuery3Result(
                getLong( row, "friendId" ),
                getString( row, "friendFirstName" ),
                getString( row, "friendLastName" ),
                getInt( row, "xCount" ),
                getInt( row, "yCount" ),
                getInt( row, "xyCount" ) );
    }

    public static class InteractiveQuery4 extends JanusGraphListOperationHandler<LdbcQuery4, LdbcQuery4Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery4 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery4 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery4 operation )
        {
            return state.getQueryStore().getQuery4Map( operation );
        }

        @Override
        public LdbcQuery4Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery4Result(
                    getString( row, "tagName" ),
                    getInt( row, "postCount" ) );
        }
    }

    public static class InteractiveQuery5 extends JanusGraphListOperationHandler<LdbcQuery5, LdbcQuery5Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery5 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery5 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery5 operation )
        {
            return state.getQueryStore().getQuery5Map( operation );
        }

        @Override
        public LdbcQuery5Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery5Result(
                    getString( row, "forumName" ),
                    getInt( row, "postCount" ) );
        }
    }

    public static class InteractiveQuery6 extends JanusGraphListOperationHandler<LdbcQuery6, LdbcQuery6Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery6 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery6 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery6 operation )
        {
            return state.getQueryStore().getQuery6Map( operation );
        }

        @Override
        public LdbcQuery6Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery6Result(
                    getString( row, "tagName" ),
                    getInt( row, "postCount" ) );
        }
    }

    public static class InteractiveQuery7 extends JanusGraphListOperationHandler<LdbcQuery7, LdbcQuery7Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery7 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery7 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery7 operation )
        {
            return state.getQueryStore().getQuery7Map( operation );
        }

        @Override
        public LdbcQuery7Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery7Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getLong( row, "likeCreationDate" ),
                    getLong( row, "commentOrPostId" ),
                    getString( row, "commentOrPostContent" ),
                    getInt( row, "minutesLatency" ),
                    getBoolean( row, "isNew" ) );
        }
    }

    public static class InteractiveQuery8 extends JanusGraphListOperationHandler<LdbcQuery8, LdbcQuery8Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery8 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery8 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery8 operation )
        {
            return state.getQueryStore().getQuery8Map( operation );
        }

        @Override
        public LdbcQuery8Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery8Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getLong( row, "commentCreationDate" ),
                    getLong( row, "commentId" ),
                    getString( row, "commentContent" ) );
        }
    }

    public static class InteractiveQuery9 extends JanusGraphListOperationHandler<LdbcQuery9, LdbcQuery9Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery9 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery9 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery9 operation )
        {
            return state.getQueryStore().getQuery9Map( operation );
        }

        @Override
        public LdbcQuery9Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery9Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getLong( row, "commentOrPostId" ),
                    getString( row, "commentOrPostContent" ),
                    getLong( row, "commentOrPostCreationDate" ) );
        }
    }

    public static class InteractiveQuery10 extends JanusGraphListOperationHandler<LdbcQuery10, LdbcQuery10Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery10 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery10 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery10 operation )
        {
            return state.getQueryStore().getQuery10Map( operation );
        }

        @Override
        public LdbcQuery10Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery10Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getInt( row, "commonInterestScore" ),
                    getString( row, "personGender" ),
                    getString( row, "personCityName" ) );
        }
    }

    public static class InteractiveQuery11 extends JanusGraphListOperationHandler<LdbcQuery11, LdbcQuery11Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery11 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery11 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery11 operation )
        {
            return state.getQueryStore().getQuery11Map( operation );
        }

        @Override
        public LdbcQuery11Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery11Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getString( row, "organizationName" ),
                    getInt( row, "organizationWorkFromYear" ) );
        }
    }

    public static class InteractiveQuery12 extends JanusGraphListOperationHandler<LdbcQuery12, LdbcQuery12Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery12 operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery12 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery12 operation )
        {
            return state.getQueryStore().getQuery12Map( operation );
        }

        @Override
        public LdbcQuery12Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery12Result(
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ),
                    getStringList( row, "tagNames" ),
                    getInt( row, "replyCount" ) );
        }
    }

    // Q13: -1 when there is no path between the two persons (same as the Cypher implementation)
    public static class InteractiveQuery13a extends JanusGraphSingletonOperationHandler<LdbcQuery13a, LdbcQuery13Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery13a operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery13 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery13a operation )
        {
            return state.getQueryStore().getQuery13Map( operation );
        }

        @Override
        public LdbcQuery13Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery13Result( row == null ? -1 : getInt( row, "shortestPathLength" ) );
        }
    }

    public static class InteractiveQuery13b extends JanusGraphSingletonOperationHandler<LdbcQuery13b, LdbcQuery13Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery13b operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery13 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery13b operation )
        {
            return state.getQueryStore().getQuery13Map( operation );
        }

        @Override
        public LdbcQuery13Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery13Result( row == null ? -1 : getInt( row, "shortestPathLength" ) );
        }
    }

    public static class InteractiveQuery14a extends JanusGraphListOperationHandler<LdbcQuery14a, LdbcQuery14Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery14a operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery14 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery14a operation )
        {
            return state.getQueryStore().getQuery14Map( operation );
        }

        @Override
        public LdbcQuery14Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery14Result(
                    getLongList( row, "personIdsInPath" ),
                    getLong( row, "pathWeight" ) );
        }
    }

    public static class InteractiveQuery14b extends JanusGraphListOperationHandler<LdbcQuery14b, LdbcQuery14Result>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcQuery14b operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveComplexQuery14 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcQuery14b operation )
        {
            return state.getQueryStore().getQuery14Map( operation );
        }

        @Override
        public LdbcQuery14Result toResult( Map<String, Object> row )
        {
            return new LdbcQuery14Result(
                    getLongList( row, "personIdsInPath" ),
                    getLong( row, "pathWeight" ) );
        }
    }

    // Interactive short reads
    // The singleton short reads return null when nothing is found, like the Cypher implementation.

    public static class ShortQuery1PersonProfile extends JanusGraphSingletonOperationHandler<LdbcShortQuery1PersonProfile, LdbcShortQuery1PersonProfileResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery1PersonProfile operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery1 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery1PersonProfile operation )
        {
            return state.getQueryStore().getShortQuery1PersonProfileMap( operation );
        }

        @Override
        public LdbcShortQuery1PersonProfileResult toResult( Map<String, Object> row )
        {
            if ( row == null )
            {
                return null;
            }
            return new LdbcShortQuery1PersonProfileResult(
                    getString( row, "firstName" ),
                    getString( row, "lastName" ),
                    getLong( row, "birthday" ),
                    getString( row, "locationIP" ),
                    getString( row, "browserUsed" ),
                    getLong( row, "cityId" ),
                    getString( row, "gender" ),
                    getLong( row, "creationDate" ) );
        }
    }

    public static class ShortQuery2PersonPosts extends JanusGraphListOperationHandler<LdbcShortQuery2PersonPosts, LdbcShortQuery2PersonPostsResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery2PersonPosts operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery2 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery2PersonPosts operation )
        {
            return state.getQueryStore().getShortQuery2PersonPostsMap( operation );
        }

        @Override
        public LdbcShortQuery2PersonPostsResult toResult( Map<String, Object> row )
        {
            return new LdbcShortQuery2PersonPostsResult(
                    getLong( row, "messageId" ),
                    getString( row, "messageContent" ),
                    getLong( row, "messageCreationDate" ),
                    getLong( row, "postId" ),
                    getLong( row, "personId" ),
                    getString( row, "personFirstName" ),
                    getString( row, "personLastName" ) );
        }
    }

    public static class ShortQuery3PersonFriends extends JanusGraphListOperationHandler<LdbcShortQuery3PersonFriends, LdbcShortQuery3PersonFriendsResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery3PersonFriends operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery3 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery3PersonFriends operation )
        {
            return state.getQueryStore().getShortQuery3PersonFriendsMap( operation );
        }

        @Override
        public LdbcShortQuery3PersonFriendsResult toResult( Map<String, Object> row )
        {
            return new LdbcShortQuery3PersonFriendsResult(
                    getLong( row, "personId" ),
                    getString( row, "firstName" ),
                    getString( row, "lastName" ),
                    getLong( row, "friendshipCreationDate" ) );
        }
    }

    public static class ShortQuery4MessageContent extends JanusGraphSingletonOperationHandler<LdbcShortQuery4MessageContent, LdbcShortQuery4MessageContentResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery4MessageContent operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery4 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery4MessageContent operation )
        {
            return state.getQueryStore().getShortQuery4MessageContentMap( operation );
        }

        @Override
        public LdbcShortQuery4MessageContentResult toResult( Map<String, Object> row )
        {
            if ( row == null )
            {
                return null;
            }
            // the result class takes content first, then creation date
            return new LdbcShortQuery4MessageContentResult(
                    getString( row, "messageContent" ),
                    getLong( row, "messageCreationDate" ) );
        }
    }

    public static class ShortQuery5MessageCreator extends JanusGraphSingletonOperationHandler<LdbcShortQuery5MessageCreator, LdbcShortQuery5MessageCreatorResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery5MessageCreator operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery5 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery5MessageCreator operation )
        {
            return state.getQueryStore().getShortQuery5MessageCreatorMap( operation );
        }

        @Override
        public LdbcShortQuery5MessageCreatorResult toResult( Map<String, Object> row )
        {
            if ( row == null )
            {
                return null;
            }
            return new LdbcShortQuery5MessageCreatorResult(
                    getLong( row, "personId" ),
                    getString( row, "firstName" ),
                    getString( row, "lastName" ) );
        }
    }

    public static class ShortQuery6MessageForum extends JanusGraphSingletonOperationHandler<LdbcShortQuery6MessageForum, LdbcShortQuery6MessageForumResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery6MessageForum operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery6 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery6MessageForum operation )
        {
            return state.getQueryStore().getShortQuery6MessageForumMap( operation );
        }

        @Override
        public LdbcShortQuery6MessageForumResult toResult( Map<String, Object> row )
        {
            if ( row == null )
            {
                return null;
            }
            return new LdbcShortQuery6MessageForumResult(
                    getLong( row, "forumId" ),
                    getString( row, "forumTitle" ),
                    getLong( row, "moderatorId" ),
                    getString( row, "moderatorFirstName" ),
                    getString( row, "moderatorLastName" ) );
        }
    }

    public static class ShortQuery7MessageReplies extends JanusGraphListOperationHandler<LdbcShortQuery7MessageReplies, LdbcShortQuery7MessageRepliesResult>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcShortQuery7MessageReplies operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveShortQuery7 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcShortQuery7MessageReplies operation )
        {
            return state.getQueryStore().getShortQuery7MessageRepliesMap( operation );
        }

        @Override
        public LdbcShortQuery7MessageRepliesResult toResult( Map<String, Object> row )
        {
            return new LdbcShortQuery7MessageRepliesResult(
                    getLong( row, "commentId" ),
                    getString( row, "commentContent" ),
                    getLong( row, "commentCreationDate" ),
                    getLong( row, "replyAuthorId" ),
                    getString( row, "replyAuthorFirstName" ),
                    getString( row, "replyAuthorLastName" ),
                    getBoolean( row, "replyAuthorKnowsOriginalMessageAuthor" ) );
        }
    }

    // Interactive inserts

    public static class Insert1AddPerson extends JanusGraphUpdateOperationHandler<LdbcInsert1AddPerson>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert1AddPerson operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert1 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert1AddPerson operation )
        {
            return state.getQueryStore().getInsert1SingleMap( operation );
        }
    }

    public static class Insert2AddPostLike extends JanusGraphUpdateOperationHandler<LdbcInsert2AddPostLike>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert2AddPostLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert2 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert2AddPostLike operation )
        {
            return state.getQueryStore().getInsert2Map( operation );
        }
    }

    public static class Insert3AddCommentLike extends JanusGraphUpdateOperationHandler<LdbcInsert3AddCommentLike>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert3AddCommentLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert3 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert3AddCommentLike operation )
        {
            return state.getQueryStore().getInsert3Map( operation );
        }
    }

    public static class Insert4AddForum extends JanusGraphUpdateOperationHandler<LdbcInsert4AddForum>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert4AddForum operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert4 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert4AddForum operation )
        {
            return state.getQueryStore().getInsert4SingleMap( operation );
        }
    }

    public static class Insert5AddForumMembership extends JanusGraphUpdateOperationHandler<LdbcInsert5AddForumMembership>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert5AddForumMembership operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert5 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert5AddForumMembership operation )
        {
            return state.getQueryStore().getInsert5Map( operation );
        }
    }

    public static class Insert6AddPost extends JanusGraphUpdateOperationHandler<LdbcInsert6AddPost>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert6AddPost operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert6 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert6AddPost operation )
        {
            return state.getQueryStore().getInsert6SingleMap( operation );
        }
    }

    public static class Insert7AddComment extends JanusGraphUpdateOperationHandler<LdbcInsert7AddComment>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert7AddComment operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert7 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert7AddComment operation )
        {
            return state.getQueryStore().getInsert7SingleMap( operation );
        }
    }

    public static class Insert8AddFriendship extends JanusGraphUpdateOperationHandler<LdbcInsert8AddFriendship>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcInsert8AddFriendship operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveInsert8 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcInsert8AddFriendship operation )
        {
            return state.getQueryStore().getInsert8Map( operation );
        }
    }

    // Deletions
    // Cypher pastes the ids into the delete query text (getDeleteX); here they are sent as bindings
    // like every other query, so the server can reuse the compiled script.

    public static class Delete1RemovePerson extends JanusGraphUpdateOperationHandler<LdbcDelete1RemovePerson>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete1RemovePerson operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete1 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete1RemovePerson operation )
        {
            return state.getQueryStore().getDelete1Map( operation );
        }
    }

    public static class Delete2RemovePostLike extends JanusGraphUpdateOperationHandler<LdbcDelete2RemovePostLike>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete2RemovePostLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete2 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete2RemovePostLike operation )
        {
            return state.getQueryStore().getDelete2Map( operation );
        }
    }

    public static class Delete3RemoveCommentLike extends JanusGraphUpdateOperationHandler<LdbcDelete3RemoveCommentLike>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete3RemoveCommentLike operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete3 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete3RemoveCommentLike operation )
        {
            return state.getQueryStore().getDelete3Map( operation );
        }
    }

    public static class Delete4RemoveForum extends JanusGraphUpdateOperationHandler<LdbcDelete4RemoveForum>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete4RemoveForum operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete4 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete4RemoveForum operation )
        {
            return state.getQueryStore().getDelete4Map( operation );
        }
    }

    public static class Delete5RemoveForumMembership extends JanusGraphUpdateOperationHandler<LdbcDelete5RemoveForumMembership>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete5RemoveForumMembership operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete5 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete5RemoveForumMembership operation )
        {
            return state.getQueryStore().getDelete5Map( operation );
        }
    }

    public static class Delete6RemovePostThread extends JanusGraphUpdateOperationHandler<LdbcDelete6RemovePostThread>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete6RemovePostThread operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete6 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete6RemovePostThread operation )
        {
            return state.getQueryStore().getDelete6Map( operation );
        }
    }

    public static class Delete7RemoveCommentSubthread extends JanusGraphUpdateOperationHandler<LdbcDelete7RemoveCommentSubthread>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete7RemoveCommentSubthread operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete7 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete7RemoveCommentSubthread operation )
        {
            return state.getQueryStore().getDelete7Map( operation );
        }
    }

    public static class Delete8RemoveFriendship extends JanusGraphUpdateOperationHandler<LdbcDelete8RemoveFriendship>
    {
        @Override
        public String getQueryString( JanusGraphDbConnectionState state, LdbcDelete8RemoveFriendship operation )
        {
            return state.getQueryStore().getParameterizedQuery( QueryType.InteractiveDelete8 );
        }

        @Override
        public Map<String, Object> getParameters( JanusGraphDbConnectionState state, LdbcDelete8RemoveFriendship operation )
        {
            return state.getQueryStore().getDelete8Map( operation );
        }
    }
}
