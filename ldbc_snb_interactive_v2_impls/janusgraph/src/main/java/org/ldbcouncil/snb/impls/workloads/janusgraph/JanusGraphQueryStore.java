package org.ldbcouncil.snb.impls.workloads.janusgraph;

import com.google.common.collect.ImmutableMap;
import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.*;
import org.ldbcouncil.snb.impls.workloads.QueryStore;
import org.ldbcouncil.snb.impls.workloads.converter.Converter;
import org.ldbcouncil.snb.impls.workloads.janusgraph.converter.JanusGraphConverter;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.stream.Collectors;

/**
 * Loads the queries/*.gremlin files and builds the parameter bindings for every operation.
 * Equivalent of CypherQueryStore.
 *
 * The base QueryStore builds maps with every value converted to a String (for systems that paste the
 * values into the query text). All maps are overridden here to return real Java types instead, because
 * they are sent as Gremlin bindings:
 *   - ids and numbers as Long/Integer
 *   - dates as Long epoch milliseconds (the schema stores all dates as Long, see ddl/schema.groovy)
 *   - lists as java.util.List
 * The map keys are the variable names used in the .gremlin files (e.g. personId, firstName).
 *
 * Unlike the Cypher implementation, the insert and delete maps are also kept here (instead of in the
 * handler classes), so all parameter conversion is in one file.
 */
public class JanusGraphQueryStore extends QueryStore
{
    public JanusGraphQueryStore( String path ) throws DbException
    {
        super( path, ".gremlin" );
    }

    @Override
    protected Converter getConverter()
    {
        return new JanusGraphConverter();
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
                .put( LdbcQuery1.PERSON_ID, operation.getPersonIdQ1() )
                .put( LdbcQuery1.FIRST_NAME, operation.getFirstName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery2Map( LdbcQuery2 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery2.PERSON_ID, operation.getPersonIdQ2() )
                .put( LdbcQuery2.MAX_DATE, operation.getMaxDate().getTime() )
                .put( LdbcQuery2.LIMIT, operation.getLimit() )
                .build();
    }

    // Q3 and Q4 also get an "endDate" binding, so the query does not need to do date arithmetic
    @Override
    public Map<String, Object> getQuery3Map( LdbcQuery3a operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery3a.PERSON_ID, operation.getPersonIdQ3() )
                .put( LdbcQuery3a.COUNTRY_X_NAME, operation.getCountryXName() )
                .put( LdbcQuery3a.COUNTRY_Y_NAME, operation.getCountryYName() )
                .put( LdbcQuery3a.START_DATE, operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .put( LdbcQuery3a.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery3Map( LdbcQuery3b operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery3b.PERSON_ID, operation.getPersonIdQ3() )
                .put( LdbcQuery3b.COUNTRY_X_NAME, operation.getCountryXName() )
                .put( LdbcQuery3b.COUNTRY_Y_NAME, operation.getCountryYName() )
                .put( LdbcQuery3b.START_DATE, operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .put( LdbcQuery3b.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery4Map( LdbcQuery4 operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery4.PERSON_ID, operation.getPersonIdQ4() )
                .put( LdbcQuery4.START_DATE, operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .put( LdbcQuery4.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery5Map( LdbcQuery5 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery5.PERSON_ID, operation.getPersonIdQ5() )
                .put( LdbcQuery5.MIN_DATE, operation.getMinDate().getTime() )
                .put( LdbcQuery5.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery6Map( LdbcQuery6 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery6.PERSON_ID, operation.getPersonIdQ6() )
                .put( LdbcQuery6.TAG_NAME, operation.getTagName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery7Map( LdbcQuery7 operation )
    {
        return ImmutableMap.of( LdbcQuery7.PERSON_ID, operation.getPersonIdQ7() );
    }

    @Override
    public Map<String, Object> getQuery8Map( LdbcQuery8 operation )
    {
        return ImmutableMap.of( LdbcQuery8.PERSON_ID, operation.getPersonIdQ8() );
    }

    @Override
    public Map<String, Object> getQuery9Map( LdbcQuery9 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery9.PERSON_ID, operation.getPersonIdQ9() )
                .put( LdbcQuery9.MAX_DATE, operation.getMaxDate().getTime() )
                .put( LdbcQuery9.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery10Map( LdbcQuery10 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery10.PERSON_ID, operation.getPersonIdQ10() )
                .put( LdbcQuery10.MONTH, operation.getMonth() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery11Map( LdbcQuery11 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery11.PERSON_ID, operation.getPersonIdQ11() )
                .put( LdbcQuery11.COUNTRY_NAME, operation.getCountryName() )
                .put( LdbcQuery11.WORK_FROM_YEAR, operation.getWorkFromYear() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery12Map( LdbcQuery12 operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery12.PERSON_ID, operation.getPersonIdQ12() )
                .put( LdbcQuery12.TAG_CLASS_NAME, operation.getTagClassName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery13Map( LdbcQuery13a operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery13a.PERSON1_ID, operation.getPerson1IdQ13StartNode() )
                .put( LdbcQuery13a.PERSON2_ID, operation.getPerson2IdQ13EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery13Map( LdbcQuery13b operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery13b.PERSON1_ID, operation.getPerson1IdQ13StartNode() )
                .put( LdbcQuery13b.PERSON2_ID, operation.getPerson2IdQ13EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery14Map( LdbcQuery14a operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery14a.PERSON1_ID, operation.getPerson1IdQ14StartNode() )
                .put( LdbcQuery14a.PERSON2_ID, operation.getPerson2IdQ14EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery14Map( LdbcQuery14b operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcQuery14b.PERSON1_ID, operation.getPerson1IdQ14StartNode() )
                .put( LdbcQuery14b.PERSON2_ID, operation.getPerson2IdQ14EndNode() )
                .build();
    }

    // Short queries

    @Override
    public Map<String, Object> getShortQuery1PersonProfileMap( LdbcShortQuery1PersonProfile operation )
    {
        return ImmutableMap.of( LdbcShortQuery1PersonProfile.PERSON_ID, operation.getPersonIdSQ1() );
    }

    @Override
    public Map<String, Object> getShortQuery2PersonPostsMap( LdbcShortQuery2PersonPosts operation )
    {
        return ImmutableMap.of( LdbcShortQuery2PersonPosts.PERSON_ID, operation.getPersonIdSQ2() );
    }

    @Override
    public Map<String, Object> getShortQuery3PersonFriendsMap( LdbcShortQuery3PersonFriends operation )
    {
        return ImmutableMap.of( LdbcShortQuery3PersonFriends.PERSON_ID, operation.getPersonIdSQ3() );
    }

    @Override
    public Map<String, Object> getShortQuery4MessageContentMap( LdbcShortQuery4MessageContent operation )
    {
        return ImmutableMap.of( LdbcShortQuery4MessageContent.MESSAGE_ID, operation.getMessageIdContent() );
    }

    @Override
    public Map<String, Object> getShortQuery5MessageCreatorMap( LdbcShortQuery5MessageCreator operation )
    {
        return ImmutableMap.of( LdbcShortQuery5MessageCreator.MESSAGE_ID, operation.getMessageIdCreator() );
    }

    @Override
    public Map<String, Object> getShortQuery6MessageForumMap( LdbcShortQuery6MessageForum operation )
    {
        return ImmutableMap.of( LdbcShortQuery6MessageForum.MESSAGE_ID, operation.getMessageForumId() );
    }

    @Override
    public Map<String, Object> getShortQuery7MessageRepliesMap( LdbcShortQuery7MessageReplies operation )
    {
        return ImmutableMap.of( LdbcShortQuery7MessageReplies.MESSAGE_ID, operation.getMessageRepliesId() );
    }

    // Inserts

    // studyAt/workAt are sent as lists of [organisationId, year] pairs, the same format as in Cypher
    @Override
    public Map<String, Object> getInsert1SingleMap( LdbcInsert1AddPerson operation )
    {
        final List<List<Long>> universities = operation.getStudyAt().stream()
                .map( u -> Arrays.asList( u.getOrganizationId(), (long) u.getYear() ) )
                .collect( Collectors.toList() );
        final List<List<Long>> companies = operation.getWorkAt().stream()
                .map( c -> Arrays.asList( c.getOrganizationId(), (long) c.getYear() ) )
                .collect( Collectors.toList() );

        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert1AddPerson.PERSON_ID, operation.getPersonId() )
                .put( LdbcInsert1AddPerson.PERSON_FIRST_NAME, operation.getPersonFirstName() )
                .put( LdbcInsert1AddPerson.PERSON_LAST_NAME, operation.getPersonLastName() )
                .put( LdbcInsert1AddPerson.GENDER, operation.getGender() )
                .put( LdbcInsert1AddPerson.BIRTHDAY, operation.getBirthday().getTime() )
                .put( LdbcInsert1AddPerson.CREATION_DATE, operation.getCreationDate().getTime() )
                .put( LdbcInsert1AddPerson.LOCATION_IP, operation.getLocationIp() )
                .put( LdbcInsert1AddPerson.BROWSER_USED, operation.getBrowserUsed() )
                .put( LdbcInsert1AddPerson.CITY_ID, operation.getCityId() )
                .put( LdbcInsert1AddPerson.LANGUAGES, operation.getLanguages() )
                .put( LdbcInsert1AddPerson.EMAILS, operation.getEmails() )
                .put( LdbcInsert1AddPerson.TAG_IDS, operation.getTagIds() )
                .put( LdbcInsert1AddPerson.STUDY_AT, universities )
                .put( LdbcInsert1AddPerson.WORK_AT, companies )
                .build();
    }

    @Override
    public Map<String, Object> getInsert2Map( LdbcInsert2AddPostLike operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert2AddPostLike.PERSON_ID, operation.getPersonId() )
                .put( LdbcInsert2AddPostLike.POST_ID, operation.getPostId() )
                .put( LdbcInsert2AddPostLike.CREATION_DATE, operation.getCreationDate().getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getInsert3Map( LdbcInsert3AddCommentLike operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert3AddCommentLike.PERSON_ID, operation.getPersonId() )
                .put( LdbcInsert3AddCommentLike.COMMENT_ID, operation.getCommentId() )
                .put( LdbcInsert3AddCommentLike.CREATION_DATE, operation.getCreationDate().getTime() )
                .build();
    }

    @Override
    public Map<String, Object> getInsert4SingleMap( LdbcInsert4AddForum operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert4AddForum.FORUM_ID, operation.getForumId() )
                .put( LdbcInsert4AddForum.FORUM_TITLE, operation.getForumTitle() )
                .put( LdbcInsert4AddForum.CREATION_DATE, operation.getCreationDate().getTime() )
                .put( LdbcInsert4AddForum.MODERATOR_PERSON_ID, operation.getModeratorPersonId() )
                .put( LdbcInsert4AddForum.TAG_IDS, operation.getTagIds() )
                .build();
    }

    @Override
    public Map<String, Object> getInsert5Map( LdbcInsert5AddForumMembership operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert5AddForumMembership.FORUM_ID, operation.getForumId() )
                .put( LdbcInsert5AddForumMembership.PERSON_ID, operation.getPersonId() )
                .put( LdbcInsert5AddForumMembership.CREATION_DATE, operation.getCreationDate().getTime() )
                .build();
    }

    // HashMap instead of ImmutableMap, because a post has either an imageFile or content and the
    // other one can be null (ImmutableMap does not allow null values)
    @Override
    public Map<String, Object> getInsert6SingleMap( LdbcInsert6AddPost operation )
    {
        final Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put( LdbcInsert6AddPost.POST_ID, operation.getPostId() );
        parameterMap.put( LdbcInsert6AddPost.IMAGE_FILE, operation.getImageFile() );
        parameterMap.put( LdbcInsert6AddPost.CREATION_DATE, operation.getCreationDate().getTime() );
        parameterMap.put( LdbcInsert6AddPost.LOCATION_IP, operation.getLocationIp() );
        parameterMap.put( LdbcInsert6AddPost.BROWSER_USED, operation.getBrowserUsed() );
        parameterMap.put( LdbcInsert6AddPost.LANGUAGE, operation.getLanguage() );
        parameterMap.put( LdbcInsert6AddPost.CONTENT, operation.getContent() );
        parameterMap.put( LdbcInsert6AddPost.LENGTH, operation.getLength() );
        parameterMap.put( LdbcInsert6AddPost.AUTHOR_PERSON_ID, operation.getAuthorPersonId() );
        parameterMap.put( LdbcInsert6AddPost.FORUM_ID, operation.getForumId() );
        parameterMap.put( LdbcInsert6AddPost.COUNTRY_ID, operation.getCountryId() );
        parameterMap.put( LdbcInsert6AddPost.TAG_IDS, operation.getTagIds() );
        return parameterMap;
    }

    // a comment replies to either a post or a comment; the other id is -1
    @Override
    public Map<String, Object> getInsert7SingleMap( LdbcInsert7AddComment operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert7AddComment.COMMENT_ID, operation.getCommentId() )
                .put( LdbcInsert7AddComment.CREATION_DATE, operation.getCreationDate().getTime() )
                .put( LdbcInsert7AddComment.LOCATION_IP, operation.getLocationIp() )
                .put( LdbcInsert7AddComment.BROWSER_USED, operation.getBrowserUsed() )
                .put( LdbcInsert7AddComment.CONTENT, operation.getContent() )
                .put( LdbcInsert7AddComment.LENGTH, operation.getLength() )
                .put( LdbcInsert7AddComment.AUTHOR_PERSON_ID, operation.getAuthorPersonId() )
                .put( LdbcInsert7AddComment.COUNTRY_ID, operation.getCountryId() )
                .put( LdbcInsert7AddComment.REPLY_TO_POST_ID, operation.getReplyToPostId() )
                .put( LdbcInsert7AddComment.REPLY_TO_COMMENT_ID, operation.getReplyToCommentId() )
                .put( LdbcInsert7AddComment.TAG_IDS, operation.getTagIds() )
                .build();
    }

    @Override
    public Map<String, Object> getInsert8Map( LdbcInsert8AddFriendship operation )
    {
        return new ImmutableMap.Builder<String, Object>()
                .put( LdbcInsert8AddFriendship.PERSON1_ID, operation.getPerson1Id() )
                .put( LdbcInsert8AddFriendship.PERSON2_ID, operation.getPerson2Id() )
                .put( LdbcInsert8AddFriendship.CREATION_DATE, operation.getCreationDate().getTime() )
                .build();
    }

    // Deletes

    @Override
    public Map<String, Object> getDelete1Map( LdbcDelete1RemovePerson operation )
    {
        return ImmutableMap.of( LdbcDelete1RemovePerson.PERSON_ID, operation.getremovePersonIdD1() );
    }

    @Override
    public Map<String, Object> getDelete2Map( LdbcDelete2RemovePostLike operation )
    {
        return ImmutableMap.of(
                LdbcDelete2RemovePostLike.PERSON_ID, operation.getremovePersonIdD2(),
                LdbcDelete2RemovePostLike.POST_ID, operation.getremovePostIdD2() );
    }

    @Override
    public Map<String, Object> getDelete3Map( LdbcDelete3RemoveCommentLike operation )
    {
        return ImmutableMap.of(
                LdbcDelete3RemoveCommentLike.PERSON_ID, operation.getremovePersonIdD3(),
                LdbcDelete3RemoveCommentLike.COMMENT_ID, operation.getremoveCommentIdD3() );
    }

    @Override
    public Map<String, Object> getDelete4Map( LdbcDelete4RemoveForum operation )
    {
        return ImmutableMap.of( LdbcDelete4RemoveForum.FORUM_ID, operation.getremoveForumIdD4() );
    }

    @Override
    public Map<String, Object> getDelete5Map( LdbcDelete5RemoveForumMembership operation )
    {
        return ImmutableMap.of(
                LdbcDelete5RemoveForumMembership.PERSON_ID, operation.getremovePersonIdD5(),
                LdbcDelete5RemoveForumMembership.FORUM_ID, operation.getremoveForumIdD5() );
    }

    @Override
    public Map<String, Object> getDelete6Map( LdbcDelete6RemovePostThread operation )
    {
        return ImmutableMap.of( LdbcDelete6RemovePostThread.POST_ID, operation.getremovePostIdD6() );
    }

    @Override
    public Map<String, Object> getDelete7Map( LdbcDelete7RemoveCommentSubthread operation )
    {
        return ImmutableMap.of( LdbcDelete7RemoveCommentSubthread.COMMENT_ID, operation.getremoveCommentIdD7() );
    }

    @Override
    public Map<String, Object> getDelete8Map( LdbcDelete8RemoveFriendship operation )
    {
        return ImmutableMap.of(
                LdbcDelete8RemoveFriendship.PERSON1_ID, operation.getremovePerson1Id(),
                LdbcDelete8RemoveFriendship.PERSON2_ID, operation.getremovePerson2Id() );
    }
}
