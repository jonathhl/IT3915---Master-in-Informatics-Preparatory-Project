package org.ldbcouncil.snb.impls.workloads.cozodb;

import com.google.common.collect.ImmutableMap;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.control.LoggingService;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.*;
import org.ldbcouncil.snb.impls.workloads.QueryType;
import org.ldbcouncil.snb.impls.workloads.db.BaseDb;
import org.ldbcouncil.snb.impls.workloads.cozodb.operationhandlers.CozoDBListOperationHandler;
import org.ldbcouncil.snb.impls.workloads.cozodb.operationhandlers.CozoDBSingletonOperationHandler;
import org.ldbcouncil.snb.impls.workloads.cozodb.operationhandlers.CozoDBUpdateOperationHandler;

import java.text.ParseException;
import java.util.*;

/**
 * Operation handlers for the CozoScript queries in queries/*.cozo.
 *
 * Every handler gives the script to run (getQueryString), the parameters to pass to it
 * (getParameters) and, for reads, how to turn one result row into an LDBC result object (toResult).
 * The column names read in toResult are the variable names in the head of each query's ?[...] rule.
 */
public class CozoDBDb extends BaseDb<CozoDBQueryStore>
{

    @Override
    protected void onInit( Map<String, String> properties, LoggingService loggingService ) throws DbException
    {
        dcs = new CozoDBConnectionState<>( properties, new CozoDBQueryStore( properties.get( "queryDir" ) ) );
    }

    // Helpers

    private static Object get( Map<String, Object> row, String key ) throws ParseException
    {
        if ( !row.containsKey( key ) )
        {
            throw new ParseException( "Query result has no column '" + key + "', check the AS aliases in the query. Row: " + row, 0 );
        }
        return row.get( key );
    }

    protected static long asLong( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        if ( value instanceof Number )
        {
            return ((Number) value).longValue();
        }
        return Long.parseLong( String.valueOf( value ) );
    }

    protected static int asInt( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        if ( value instanceof Number )
        {
            return ((Number) value).intValue();
        }
        return Integer.parseInt( String.valueOf( value ) );
    }

    protected static String asString( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        return value == null ? null : value.toString();
    }

    protected static boolean asBoolean( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        if ( value instanceof Boolean )
        {
            return (Boolean) value;
        }
        return Boolean.parseBoolean( String.valueOf( value ) );
    }

    protected static List<String> asStringList( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        final List<String> result = new ArrayList<>();
        if ( value instanceof Collection )
        {
            for ( Object element : (Collection<?>) value )
            {
                result.add( String.valueOf( element ) );
            }
        }
        return result;
    }

    protected static List<Long> asLongList( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        final List<Long> result = new ArrayList<>();
        if ( value instanceof Collection )
        {
            for ( Object element : (Collection<?>) value )
            {
                result.add( element instanceof Number ? ((Number) element).longValue() : Long.parseLong( String.valueOf( element ) ) );
            }
        }
        return result;
    }

    /**
     * Reads a list of [organizationName, year, placeName] lists (Q1 universities and companies)
     */
    @SuppressWarnings( "unchecked" )
    protected static List<LdbcQuery1Result.Organization> asOrganizations( Map<String, Object> row, String key ) throws ParseException
    {
        final Object value = get( row, key );
        final List<LdbcQuery1Result.Organization> result = new ArrayList<>();
        if ( value instanceof Collection )
        {
            for ( Object element : (Collection<?>) value )
            {
                final List<Object> tuple = (List<Object>) element;
                result.add( new LdbcQuery1Result.Organization(
                        String.valueOf( tuple.get( 0 ) ),
                        ((Number) tuple.get( 1 )).intValue(),
                        String.valueOf( tuple.get( 2 ) ) ) );
            }
        }
        return result;
    }

    private static LdbcQuery3Result query3Result( Map<String, Object> row ) throws ParseException
    {
        return new LdbcQuery3Result(
                asLong( row, "personId" ),
                asString( row, "personFirstName" ),
                asString( row, "personLastName" ),
                asLong( row, "xCount" ),
                asLong( row, "yCount" ),
                asLong( row, "xyCount" ) );
    }

    private static LdbcQuery13Result query13Result( Map<String, Object> row ) throws ParseException
    {
        if ( row != null )
        {
            return new LdbcQuery13Result( asInt( row, "shortestPathLength" ) );
        }
        else
        {
            return new LdbcQuery13Result( -1 );
        }
    }

    private static LdbcQuery14Result query14Result( Map<String, Object> row ) throws ParseException
    {
        return new LdbcQuery14Result(
                asLongList( row, "personIdsInPath" ),
                asLong( row, "pathWeight" ) );
    }

    // Interactive complex reads

    public static class InteractiveQuery1 extends CozoDBListOperationHandler<LdbcQuery1,LdbcQuery1Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery1 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery1);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery1 operation) {
            return state.getQueryStore().getQuery1Map(operation);
        }

        @Override
        public LdbcQuery1Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery1Result(
                    asLong( row, "friendId" ),
                    asString( row, "friendLastName" ),
                    asInt( row, "distanceFromPerson" ),
                    asLong( row, "friendBirthday" ),
                    asLong( row, "friendCreationDate" ),
                    asString( row, "friendGender" ),
                    asString( row, "friendBrowserUsed" ),
                    asString( row, "friendLocationIp" ),
                    asStringList( row, "friendEmails" ),
                    asStringList( row, "friendLanguages" ),
                    asString( row, "friendCityName" ),
                    asOrganizations( row, "friendUniversities" ),
                    asOrganizations( row, "friendCompanies" ) );
        }
    }

    public static class InteractiveQuery2 extends CozoDBListOperationHandler<LdbcQuery2,LdbcQuery2Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery2 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery2);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery2 operation) {
            return state.getQueryStore().getQuery2Map(operation);
        }

        @Override
        public LdbcQuery2Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery2Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asLong( row, "messageId" ),
                    asString( row, "messageContent" ),
                    asLong( row, "messageCreationDate" ) );
        }
    }

    public static class InteractiveQuery3a extends CozoDBListOperationHandler<LdbcQuery3a, LdbcQuery3Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery3a operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery3);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery3a operation) {
            return state.getQueryStore().getQuery3Map(operation);
        }

        @Override
        public LdbcQuery3Result toResult( Map<String, Object> row ) throws ParseException
        {
            return query3Result( row );
        }
    }

    public static class InteractiveQuery3b extends CozoDBListOperationHandler<LdbcQuery3b, LdbcQuery3Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery3b operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery3);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery3b operation) {
            return state.getQueryStore().getQuery3Map(operation);
        }

        @Override
        public LdbcQuery3Result toResult( Map<String, Object> row ) throws ParseException
        {
            return query3Result( row );
        }
    }

    public static class InteractiveQuery4 extends CozoDBListOperationHandler<LdbcQuery4,LdbcQuery4Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery4 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery4);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery4 operation) {
            return state.getQueryStore().getQuery4Map(operation);
        }

        @Override
        public LdbcQuery4Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery4Result(
                asString( row, "tagName" ),
                asInt( row, "postCount" )
            );
        }
    }

    public static class InteractiveQuery5 extends CozoDBListOperationHandler<LdbcQuery5,LdbcQuery5Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery5 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery5);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery5 operation) {
            return state.getQueryStore().getQuery5Map(operation);
        }

        @Override
        public LdbcQuery5Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery5Result(
                asString( row, "forumTitle" ),
                asInt( row, "postCount" )
            );
        }
    }

    public static class InteractiveQuery6 extends CozoDBListOperationHandler<LdbcQuery6,LdbcQuery6Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery6 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery6);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery6 operation) {
            return state.getQueryStore().getQuery6Map(operation);
        }

        @Override
        public LdbcQuery6Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery6Result(
                asString( row, "tagName" ),
                asInt( row, "postCount" )
         );
        }
    }

    public static class InteractiveQuery7 extends CozoDBListOperationHandler<LdbcQuery7,LdbcQuery7Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery7 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery7);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery7 operation) {
            return state.getQueryStore().getQuery7Map(operation);
        }

        @Override
        public LdbcQuery7Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery7Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asLong( row, "likeCreationDate" ),
                    asLong( row, "messageId" ),
                    asString( row, "messageContent" ),
                    asInt( row, "minutesLatency" ),
                    asBoolean( row, "isNew" ) );
        }
    }

    public static class InteractiveQuery8 extends CozoDBListOperationHandler<LdbcQuery8,LdbcQuery8Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery8 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery8);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery8 operation) {
            return state.getQueryStore().getQuery8Map(operation);
        }

        @Override
        public LdbcQuery8Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery8Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asLong( row, "commentCreationDate" ),
                    asLong( row, "commentId" ),
                    asString( row, "commentContent" ) );
        }
    }

    public static class InteractiveQuery9 extends CozoDBListOperationHandler<LdbcQuery9,LdbcQuery9Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery9 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery9);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery9 operation) {
            return state.getQueryStore().getQuery9Map(operation);
        }

        @Override
        public LdbcQuery9Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery9Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asLong( row, "messageId" ),
                    asString( row, "messageContent" ),
                    asLong( row, "messageCreationDate" ) );
        }
    }

    public static class InteractiveQuery10 extends CozoDBListOperationHandler<LdbcQuery10,LdbcQuery10Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery10 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery10);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery10 operation) {
            return state.getQueryStore().getQuery10Map(operation);
        }

        @Override
        public LdbcQuery10Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery10Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asInt( row, "commonInterestScore" ),
                    asString( row, "personGender" ),
                    asString( row, "personCityName" ) );
        }
    }

    public static class InteractiveQuery11 extends CozoDBListOperationHandler<LdbcQuery11,LdbcQuery11Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery11 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery11);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery11 operation) {
            return state.getQueryStore().getQuery11Map(operation);
        }

        @Override
        public LdbcQuery11Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery11Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asString( row, "organizationName" ),
                    asInt( row, "organizationWorkFromYear" ) );
        }
    }

    public static class InteractiveQuery12 extends CozoDBListOperationHandler<LdbcQuery12,LdbcQuery12Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery12 operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery12);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery12 operation) {
            return state.getQueryStore().getQuery12Map(operation);
        }

        @Override
        public LdbcQuery12Result toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcQuery12Result(
                    asLong( row, "personId" ),
                    asString( row, "personFirstName" ),
                    asString( row, "personLastName" ),
                    asStringList( row, "tagNames" ),
                    asInt( row, "replyCount" ) );
        }
    }

    public static class InteractiveQuery13a extends CozoDBSingletonOperationHandler<LdbcQuery13a, LdbcQuery13Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery13a operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery13);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery13a operation) {
            return state.getQueryStore().getQuery13Map(operation);
        }

        @Override
        public LdbcQuery13Result toResult( Map<String, Object> row ) throws ParseException
        {
            return query13Result( row );
        }
    }

    public static class InteractiveQuery13b extends CozoDBSingletonOperationHandler<LdbcQuery13b,LdbcQuery13Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery13b operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery13);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery13b operation) {
            return state.getQueryStore().getQuery13Map(operation);
        }

        @Override
        public LdbcQuery13Result toResult( Map<String, Object> row ) throws ParseException
        {
            return query13Result( row );
        }
    }

    public static class InteractiveQuery14a extends CozoDBListOperationHandler<LdbcQuery14a, LdbcQuery14Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery14a operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery14);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery14a operation) {
            return state.getQueryStore().getQuery14Map(operation);
        }

        @Override
        public LdbcQuery14Result toResult( Map<String, Object> row ) throws ParseException
        {
            return query14Result( row );
        }
    }

    public static class InteractiveQuery14b extends CozoDBListOperationHandler<LdbcQuery14b, LdbcQuery14Result>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcQuery14b operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveComplexQuery14);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcQuery14b operation) {
            return state.getQueryStore().getQuery14Map(operation);
        }

        @Override
        public LdbcQuery14Result toResult( Map<String, Object> row ) throws ParseException
        {
            return query14Result( row );
        }
    }

    // Interactive short reads

    public static class ShortQuery1PersonProfile extends CozoDBSingletonOperationHandler<LdbcShortQuery1PersonProfile,LdbcShortQuery1PersonProfileResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery1PersonProfile operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery1);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery1PersonProfile operation) {
            return state.getQueryStore().getShortQuery1PersonProfileMap(operation);
        }

        @Override
        public LdbcShortQuery1PersonProfileResult toResult( Map<String, Object> row ) throws ParseException
        {
            if ( row != null )
            {
                return new LdbcShortQuery1PersonProfileResult(
                        asString( row, "firstName" ),
                        asString( row, "lastName" ),
                        asLong( row, "birthday" ),
                        asString( row, "locationIp" ),
                        asString( row, "browserUsed" ),
                        asLong( row, "cityId" ),
                        asString( row, "gender" ),
                        asLong( row, "creationDate" ) );
            }
            else
            {
                return new LdbcShortQuery1PersonProfileResult( "", "", -1, "", "", -1, "", -1 );
            }
        }
    }

    public static class ShortQuery2PersonPosts extends CozoDBListOperationHandler<LdbcShortQuery2PersonPosts,LdbcShortQuery2PersonPostsResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery2PersonPosts operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery2);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery2PersonPosts operation) {
            return state.getQueryStore().getShortQuery2PersonPostsMap(operation);
        }

        @Override
        public LdbcShortQuery2PersonPostsResult toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcShortQuery2PersonPostsResult(
                    asLong( row, "messageId" ),
                    asString( row, "messageContent" ),
                    asLong( row, "messageCreationDate" ),
                    asLong( row, "originalPostId" ),
                    asLong( row, "originalPostAuthorId" ),
                    asString( row, "originalPostAuthorFirstName" ),
                    asString( row, "originalPostAuthorLastName" ) );
        }
    }

    public static class ShortQuery3PersonFriends extends CozoDBListOperationHandler<LdbcShortQuery3PersonFriends,LdbcShortQuery3PersonFriendsResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery3PersonFriends operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery3);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery3PersonFriends operation) {
            return state.getQueryStore().getShortQuery3PersonFriendsMap(operation);
        }

        @Override
        public LdbcShortQuery3PersonFriendsResult toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcShortQuery3PersonFriendsResult(
                    asLong( row, "personId" ),
                    asString( row, "firstName" ),
                    asString( row, "lastName" ),
                    asLong( row, "friendshipCreationDate" ) );
        }
    }

    public static class ShortQuery4MessageContent extends CozoDBSingletonOperationHandler<LdbcShortQuery4MessageContent,LdbcShortQuery4MessageContentResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery4MessageContent operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery4);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery4MessageContent operation) {
            return state.getQueryStore().getShortQuery4MessageContentMap(operation);
        }

        @Override
        public LdbcShortQuery4MessageContentResult toResult( Map<String, Object> row ) throws ParseException
        {
            if ( row != null )
            {
                return new LdbcShortQuery4MessageContentResult(
                        asString( row, "messageContent" ),
                        asLong( row, "messageCreationDate" ) );
            }
            else
            {
                return new LdbcShortQuery4MessageContentResult( "", -1 );
            }
        }
    }

    public static class ShortQuery5MessageCreator extends CozoDBSingletonOperationHandler<LdbcShortQuery5MessageCreator,LdbcShortQuery5MessageCreatorResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery5MessageCreator operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery5);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery5MessageCreator operation) {
            return state.getQueryStore().getShortQuery5MessageCreatorMap(operation);
        }

        @Override
        public LdbcShortQuery5MessageCreatorResult toResult( Map<String, Object> row ) throws ParseException
        {
            if ( row != null )
            {
                return new LdbcShortQuery5MessageCreatorResult(
                        asLong( row, "personId" ),
                        asString( row, "firstName" ),
                        asString( row, "lastName" ) );
            }
            else
            {
                return new LdbcShortQuery5MessageCreatorResult( -1, "", "" );
            }
        }
    }

    public static class ShortQuery6MessageForum extends CozoDBSingletonOperationHandler<LdbcShortQuery6MessageForum,LdbcShortQuery6MessageForumResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery6MessageForum operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery6);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery6MessageForum operation) {
            return state.getQueryStore().getShortQuery6MessageForumMap(operation);
        }

        @Override
        public LdbcShortQuery6MessageForumResult toResult( Map<String, Object> row ) throws ParseException
        {
            if ( row != null )
            {
                return new LdbcShortQuery6MessageForumResult(
                        asLong( row, "forumId" ),
                        asString( row, "forumTitle" ),
                        asLong( row, "moderatorId" ),
                        asString( row, "moderatorFirstName" ),
                        asString( row, "moderatorLastName" ) );
            }
            else
            {
                return new LdbcShortQuery6MessageForumResult( -1, "", -1, "", "" );
            }
        }
    }

    public static class ShortQuery7MessageReplies extends CozoDBListOperationHandler<LdbcShortQuery7MessageReplies,LdbcShortQuery7MessageRepliesResult>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcShortQuery7MessageReplies operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveShortQuery7);
        }

        @Override
        public Map<String, Object> getParameters(CozoDBConnectionState state, LdbcShortQuery7MessageReplies operation) {
            return state.getQueryStore().getShortQuery7MessageRepliesMap(operation);
        }

        @Override
        public LdbcShortQuery7MessageRepliesResult toResult( Map<String, Object> row ) throws ParseException
        {
            return new LdbcShortQuery7MessageRepliesResult(
                    asLong( row, "commentId" ),
                    asString( row, "commentContent" ),
                    asLong( row, "commentCreationDate" ),
                    asLong( row, "replyAuthorId" ),
                    asString( row, "replyAuthorFirstName" ),
                    asString( row, "replyAuthorLastName" ),
                    asBoolean( row, "isReplyAuthorKnowsOriginalMessageAuthor" ) );
        }
    }

    // Interactive inserts

    public static class Insert1AddPerson extends CozoDBUpdateOperationHandler<LdbcInsert1AddPerson>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert1AddPerson operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert1);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert1AddPerson operation )
        {
            // Each organisation is passed as an [organisationId, year] list, unpacked with get() in the query
            final List<List<Long>> studyAt = new ArrayList<>();
            for ( LdbcInsert1AddPerson.Organization university : operation.getStudyAt() )
            {
                studyAt.add( List.of( university.getOrganizationId(), (long) university.getYear() ) );
            }
            final List<List<Long>> workAt = new ArrayList<>();
            for ( LdbcInsert1AddPerson.Organization company : operation.getWorkAt() )
            {
                workAt.add( List.of( company.getOrganizationId(), (long) company.getYear() ) );
            }

            return ImmutableMap.<String, Object>builder()
                               .put( "personId", operation.getPersonId() )
                               .put( "personFirstName", operation.getPersonFirstName() )
                               .put( "personLastName", operation.getPersonLastName() )
                               .put( "gender", operation.getGender() )
                               .put( "birthday", operation.getBirthday().getTime() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .put( "locationIP", operation.getLocationIp() )
                               .put( "browserUsed", operation.getBrowserUsed() )
                               .put( "cityId", operation.getCityId() )
                               .put( "languages", operation.getLanguages() )
                               .put( "emails", operation.getEmails() )
                               .put( "tagIds", operation.getTagIds() )
                               .put( "studyAt", studyAt )
                               .put( "workAt", workAt )
                               .build();
        }
    }

    public static class Insert2AddPostLike extends CozoDBUpdateOperationHandler<LdbcInsert2AddPostLike>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert2AddPostLike operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert2);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert2AddPostLike operation )
        {
            return ImmutableMap.<String, Object>builder()
                               .put( "personId", operation.getPersonId() )
                               .put( "postId", operation.getPostId() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .build();
        }
    }

    public static class Insert3AddCommentLike extends CozoDBUpdateOperationHandler<LdbcInsert3AddCommentLike>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert3AddCommentLike operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert3);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert3AddCommentLike operation )
        {
            return ImmutableMap.<String, Object>builder()
                               .put( "personId", operation.getPersonId() )
                               .put( "commentId", operation.getCommentId() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .build();
        }
    }

    public static class Insert4AddForum extends CozoDBUpdateOperationHandler<LdbcInsert4AddForum>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert4AddForum operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert4);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert4AddForum operation )
        {
            return ImmutableMap.<String, Object>builder()
                               .put( "forumId", operation.getForumId() )
                               .put( "forumTitle", operation.getForumTitle() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .put( "moderatorPersonId", operation.getModeratorPersonId() )
                               .put( "tagIds", operation.getTagIds() )
                               .build();
        }
    }

    public static class Insert5AddForumMembership extends CozoDBUpdateOperationHandler<LdbcInsert5AddForumMembership>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert5AddForumMembership operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert5);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert5AddForumMembership operation )
        {
            return ImmutableMap.<String, Object>builder()
                               .put( "forumId", operation.getForumId() )
                               .put( "personId", operation.getPersonId() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .build();
        }
    }

    public static class Insert6AddPost extends CozoDBUpdateOperationHandler<LdbcInsert6AddPost>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert6AddPost operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert6);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert6AddPost operation )
        {
            // HashMap rather than ImmutableMap: imageFile or content can be empty for a post
            final HashMap<String, Object> parameterMap = new HashMap<>();
            parameterMap.put( "postId", operation.getPostId() );
            parameterMap.put( "imageFile", operation.getImageFile() );
            parameterMap.put( "creationDate", operation.getCreationDate().getTime() );
            parameterMap.put( "locationIP", operation.getLocationIp() );
            parameterMap.put( "browserUsed", operation.getBrowserUsed() );
            parameterMap.put( "language", operation.getLanguage() );
            parameterMap.put( "content", operation.getContent() );
            parameterMap.put( "length", operation.getLength() );
            parameterMap.put( "authorPersonId", operation.getAuthorPersonId() );
            parameterMap.put( "forumId", operation.getForumId() );
            parameterMap.put( "countryId", operation.getCountryId() );
            parameterMap.put( "tagIds", operation.getTagIds() );
            return parameterMap;
        }
    }

    public static class Insert7AddComment extends CozoDBUpdateOperationHandler<LdbcInsert7AddComment>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert7AddComment operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert7);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert7AddComment operation )
        {
            // replyToPostId or replyToCommentId is 0, depending on whether the comment replies to a post or a comment
            return ImmutableMap.<String, Object>builder()
                               .put( "commentId", operation.getCommentId() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .put( "locationIP", operation.getLocationIp() )
                               .put( "browserUsed", operation.getBrowserUsed() )
                               .put( "content", operation.getContent() )
                               .put( "length", operation.getLength() )
                               .put( "authorPersonId", operation.getAuthorPersonId() )
                               .put( "countryId", operation.getCountryId() )
                               .put( "replyToPostId", operation.getReplyToPostId() )
                               .put( "replyToCommentId", operation.getReplyToCommentId() )
                               .put( "tagIds", operation.getTagIds() )
                               .build();
        }
    }

    public static class Insert8AddFriendship extends CozoDBUpdateOperationHandler<LdbcInsert8AddFriendship>
    {
        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcInsert8AddFriendship operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveInsert8);
        }

        @Override
        public Map<String, Object> getParameters( LdbcInsert8AddFriendship operation )
        {
            return ImmutableMap.<String, Object>builder()
                               .put( "person1Id", operation.getPerson1Id() )
                               .put( "person2Id", operation.getPerson2Id() )
                               .put( "creationDate", operation.getCreationDate().getTime() )
                               .build();
        }
    }

    // Deletions

    public static class Delete1RemovePerson extends CozoDBUpdateOperationHandler<LdbcDelete1RemovePerson> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete1RemovePerson operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete1);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete1RemovePerson operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "personId", operation.getremovePersonIdD1() )
                    .build();
        }
    }

    public static class Delete2RemovePostLike extends CozoDBUpdateOperationHandler<LdbcDelete2RemovePostLike> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete2RemovePostLike operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete2);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete2RemovePostLike operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "personId", operation.getremovePersonIdD2() )
                    .put( "postId", operation.getremovePostIdD2() )
                    .build();
        }
    }

    public static class Delete3RemoveCommentLike extends CozoDBUpdateOperationHandler<LdbcDelete3RemoveCommentLike> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete3RemoveCommentLike operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete3);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete3RemoveCommentLike operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "personId", operation.getremovePersonIdD3() )
                    .put( "commentId", operation.getremoveCommentIdD3() )
                    .build();
        }
    }

    public static class Delete4RemoveForum extends CozoDBUpdateOperationHandler<LdbcDelete4RemoveForum> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete4RemoveForum operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete4);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete4RemoveForum operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "forumId", operation.getremoveForumIdD4() )
                    .build();
        }
    }

    public static class Delete5RemoveForumMembership extends CozoDBUpdateOperationHandler<LdbcDelete5RemoveForumMembership> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete5RemoveForumMembership operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete5);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete5RemoveForumMembership operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "personId", operation.getremovePersonIdD5() )
                    .put( "forumId", operation.getremoveForumIdD5() )
                    .build();
        }
    }

    public static class Delete6RemovePostThread extends CozoDBUpdateOperationHandler<LdbcDelete6RemovePostThread> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete6RemovePostThread operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete6);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete6RemovePostThread operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "postId", operation.getremovePostIdD6() )
                    .build();
        }
    }

    public static class Delete7RemoveCommentSubthread extends CozoDBUpdateOperationHandler<LdbcDelete7RemoveCommentSubthread> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete7RemoveCommentSubthread operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete7);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete7RemoveCommentSubthread operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "commentId", operation.getremoveCommentIdD7() )
                    .build();
        }
    }

    public static class Delete8RemoveFriendship extends CozoDBUpdateOperationHandler<LdbcDelete8RemoveFriendship> {

        @Override
        public String getQueryString(CozoDBConnectionState state, LdbcDelete8RemoveFriendship operation) {
            return state.getQueryStore().getParameterizedQuery(QueryType.InteractiveDelete8);
        }

        @Override
        public Map<String, Object> getParameters(LdbcDelete8RemoveFriendship operation) {
            return ImmutableMap.<String, Object>builder()
                    .put( "person1Id", operation.getremovePerson1Id() )
                    .put( "person2Id", operation.getremovePerson2Id() )
                    .build();
        }
    }

}
