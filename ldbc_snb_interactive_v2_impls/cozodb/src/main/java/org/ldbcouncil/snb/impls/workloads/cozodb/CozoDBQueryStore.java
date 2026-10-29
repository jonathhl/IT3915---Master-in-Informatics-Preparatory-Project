package org.ldbcouncil.snb.impls.workloads.cozodb;

import java.util.Calendar;
import java.util.Date;
import java.util.Map;
import java.util.TimeZone;

import com.google.common.collect.ImmutableMap;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.*;
import org.ldbcouncil.snb.impls.workloads.QueryStore;

/**
 * Parameter maps for the CozoScript queries in queries/*.cozo. The keys must match the $parameters
 * used in the queries, and dates are passed as epoch milliseconds.
 */
public class CozoDBQueryStore extends QueryStore
{

    public CozoDBQueryStore( String path ) throws DbException
    {
        super( path, ".cozo" );
    }

    static protected Date addDays( Date startDate, int days )
    {
        final Calendar cal = Calendar.getInstance( TimeZone.getTimeZone( "GMT" ) );
        cal.setTime( startDate );
        cal.add( Calendar.DATE, days );
        return cal.getTime();
    }

    // Complex queries

    @Override
    public Map<String, Object> getQuery1Map( LdbcQuery1 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ1() )
                .put( "firstName", operation.getFirstName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery2Map( LdbcQuery2 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ2() )
                .put( "maxDate", operation.getMaxDate().getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery3Map( LdbcQuery3a operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ3() )
                .put( "countryXName", operation.getCountryXName() )
                .put( "countryYName", operation.getCountryYName() )
                .put( "startDate", operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery3Map( LdbcQuery3b operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ3() )
                .put( "countryXName", operation.getCountryXName() )
                .put( "countryYName", operation.getCountryYName() )
                .put( "startDate", operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery4Map( LdbcQuery4 operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ4() )
                .put( "startDate", operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery5Map( LdbcQuery5 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ5() )
                .put( "minDate", operation.getMinDate().getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery6Map( LdbcQuery6 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ6() )
                .put( "tagName", operation.getTagName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery7Map( LdbcQuery7 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ7() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery8Map( LdbcQuery8 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ8() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery9Map( LdbcQuery9 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ9() )
                .put( "maxDate", operation.getMaxDate().getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery10Map( LdbcQuery10 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ10() )
                .put( "month", operation.getMonth() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery11Map( LdbcQuery11 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ11() )
                .put( "countryName", operation.getCountryName() )
                .put( "workFromYear", operation.getWorkFromYear() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery12Map( LdbcQuery12 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "personId", operation.getPersonIdQ12() )
                .put( "tagClassName", operation.getTagClassName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery13Map( LdbcQuery13a operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "person1Id", operation.getPerson1IdQ13StartNode() )
                .put( "person2Id", operation.getPerson2IdQ13EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery13Map( LdbcQuery13b operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "person1Id", operation.getPerson1IdQ13StartNode() )
                .put( "person2Id", operation.getPerson2IdQ13EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery14Map( LdbcQuery14a operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "person1Id", operation.getPerson1IdQ14StartNode() )
                .put( "person2Id", operation.getPerson2IdQ14EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery14Map( LdbcQuery14b operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( "person1Id", operation.getPerson1IdQ14StartNode() )
                .put( "person2Id", operation.getPerson2IdQ14EndNode() )
                .build();
    }

    // Short queries

    @Override
    public Map<String, Object> getShortQuery1PersonProfileMap( LdbcShortQuery1PersonProfile operation )
    {
        return ImmutableMap.of( "personId", operation.getPersonIdSQ1() );
    }

    @Override
    public Map<String, Object> getShortQuery2PersonPostsMap( LdbcShortQuery2PersonPosts operation )
    {
        return ImmutableMap.of( "personId", operation.getPersonIdSQ2() );
    }

    @Override
    public Map<String, Object> getShortQuery3PersonFriendsMap( LdbcShortQuery3PersonFriends operation )
    {
        return ImmutableMap.of( "personId", operation.getPersonIdSQ3() );
    }

    @Override
    public Map<String, Object> getShortQuery4MessageContentMap( LdbcShortQuery4MessageContent operation )
    {
        return ImmutableMap.of( "messageId", operation.getMessageIdContent() );
    }

    @Override
    public Map<String, Object> getShortQuery5MessageCreatorMap( LdbcShortQuery5MessageCreator operation )
    {
        return ImmutableMap.of( "messageId", operation.getMessageIdCreator() );
    }

    @Override
    public Map<String, Object> getShortQuery6MessageForumMap( LdbcShortQuery6MessageForum operation )
    {
        return ImmutableMap.of( "messageId", operation.getMessageForumId() );
    }

    @Override
    public Map<String, Object> getShortQuery7MessageRepliesMap( LdbcShortQuery7MessageReplies operation )
    {
        return ImmutableMap.of( "messageId", operation.getMessageRepliesId() );
    }
}
