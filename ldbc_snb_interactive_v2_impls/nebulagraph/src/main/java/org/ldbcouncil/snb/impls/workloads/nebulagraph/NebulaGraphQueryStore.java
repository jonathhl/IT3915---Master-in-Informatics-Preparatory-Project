package org.ldbcouncil.snb.impls.workloads.nebulagraph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.ldbcouncil.snb.driver.DbException;
import org.ldbcouncil.snb.driver.workloads.interactive.queries.*;
import org.ldbcouncil.snb.impls.workloads.QueryStore;
import org.ldbcouncil.snb.impls.workloads.converter.Converter;
import org.ldbcouncil.snb.impls.workloads.nebulagraph.converter.NebulaGraphConverter;

/**
 * Loads the queries from queries/*.ngql and builds their parameter maps.
 *
 * Like CypherQueryStore, the maps hold Java types (Long, String, ...) instead of strings, because they are
 * sent as server-side parameters, and they use the same parameter names and date handling (epoch milliseconds).
 *
 * In addition, every LDBC id parameter is also passed as a NebulaGraph vertex id (see NebulaGraphVid), under
 * the same name with "Id" replaced by "Vid", e.g. personId -> personVid. Queries start from the VID
 * (WHERE id(p) == $personVid), which is a direct lookup; the plain id stays available, e.g. for inserts.
 */
public class NebulaGraphQueryStore extends QueryStore
{
    public NebulaGraphQueryStore( String path ) throws DbException
    {
        super( path, ".ngql" );
    }

    @Override
    protected Converter getConverter()
    {
        return new NebulaGraphConverter();
    }

    static protected Date addDays( Date startDate, int days )
    {
        final Calendar cal = Calendar.getInstance( TimeZone.getTimeZone( "GMT" ) );
        cal.setTime( startDate );
        cal.add( Calendar.DATE, days );
        return cal.getTime();
    }

    /** personId -> personVid, person1Id -> person1Vid */
    public static String vidName( String idName )
    {
        if ( !idName.endsWith( "Id" ) )
        {
            throw new IllegalArgumentException( "Not an id parameter: " + idName );
        }
        return idName.substring( 0, idName.length() - 2 ) + "Vid";
    }

    /**
     * Builds a parameter map. put(name, value) adds a plain parameter, putId(name, type code, id) adds the
     * LDBC id under its name and the VID under vidName(name).
     */
    public static class Parameters
    {
        private final Map<String, Object> map = new HashMap<>();

        public Parameters put( String name, Object value )
        {
            map.put( name, value );
            return this;
        }

        public Parameters putId( String name, long typeCode, long ldbcId )
        {
            map.put( name, ldbcId );
            map.put( vidName( name ), NebulaGraphVid.encode( typeCode, ldbcId ) );
            return this;
        }

        public Map<String, Object> build()
        {
            return map;
        }
    }

    // Writes: values pasted into the query text

    private static final Pattern PLACEHOLDER = Pattern.compile( "\\$([A-Za-z_][A-Za-z0-9_]*)" );
    // nGQL variables in the query files are called $var..., so that substitute() can tell them from values
    private static final String VARIABLE_PREFIX = "var";
    private static final Pattern FIRST_WORD = Pattern.compile( "^\\s*([A-Za-z]+)" );

    /**
     * Whether a read query is written in native nGQL (GO, LOOKUP, FETCH, $var = ...) instead of openCypher (MATCH).
     * Native nGQL does not accept server-side parameters as VIDs, so the values of such a query are pasted into
     * its text with substitute(), like the writes.
     */
    public static boolean isNative( String query )
    {
        final String withoutComments = query
                .replaceAll( "(?s)/\\*.*?\\*/", " " )
                .replaceAll( "//[^\\n]*", " " );
        final Matcher matcher = FIRST_WORD.matcher( withoutComments );
        return !matcher.find() || !matcher.group( 1 ).equalsIgnoreCase( "MATCH" );
    }

    /**
     * The rows of an INSERT EDGE ... VALUES list for a list parameter (e.g. one HAS_TAG edge per tag id), used as
     * the value of a $...Rows placeholder. A statement whose Rows are empty is left out by substitute(), because
     * INSERT needs at least one row.
     */
    public static class Rows
    {
        private final List<String> rows = new ArrayList<>();

        /** adds the row srcVid->dstVid:(properties...) */
        public Rows edge( long srcVid, long dstVid, Object... properties )
        {
            rows.add( srcVid + "->" + dstVid + ":(" +
                    Arrays.stream( properties ).map( NebulaGraphQueryStore::literal ).collect( Collectors.joining( ", " ) ) + ")" );
            return this;
        }

        public boolean isEmpty()
        {
            return rows.isEmpty();
        }

        @Override
        public String toString()
        {
            return String.join( ", ", rows );
        }
    }

    /**
     * Pastes the values into a write query (inserts and deletes), because NebulaGraph does not accept server-side
     * parameters as VIDs in INSERT and DELETE. Like Cypher's deletes (QueryStore.prepare), all values are pasted,
     * not only the VIDs.
     *
     * Every $name in the query is replaced by literal(values.get(name)); unlike QueryStore.prepare, a name is only
     * replaced as a whole word, so $email does not change $emails. Comments are removed first (so the query files
     * must not contain '//' inside string literals), and the query is split into its statements at every ';' that is
     * not inside a string literal.
     * A statement that uses an empty Rows value is left out. The statements are joined again with ';' and are
     * sent as one request; NebulaGraph runs them one after the other. Names that start with "var" and have no
     * value are nGQL variables of the query ($varFriends = GO ...) and are left as they are.
     *
     * @throws IllegalArgumentException if the query uses a name that is not in values
     */
    public static String substitute( String query, Map<String, Object> values )
    {
        final String withoutComments = query
                .replaceAll( "(?s)/\\*.*?\\*/", " " )
                .replaceAll( "//[^\\n]*", " " );
        final List<String> statements = new ArrayList<>();
        for ( String statement : splitStatements( withoutComments ) )
        {
            if ( statement.trim().isEmpty() )
            {
                continue;
            }
            final Matcher matcher = PLACEHOLDER.matcher( statement );
            final StringBuffer result = new StringBuffer();
            boolean skip = false;
            while ( matcher.find() )
            {
                final String name = matcher.group( 1 );
                // an nGQL variable of the query ($varFriends = GO ...), not a value
                if ( name.startsWith( VARIABLE_PREFIX ) && !values.containsKey( name ) )
                {
                    continue;
                }
                if ( !values.containsKey( name ) )
                {
                    throw new IllegalArgumentException( "No value for $" + name + " in query: " + query );
                }
                final Object value = values.get( name );
                if ( value instanceof Rows && ( (Rows) value ).isEmpty() )
                {
                    skip = true;
                    break;
                }
                matcher.appendReplacement( result, Matcher.quoteReplacement( literal( value ) ) );
            }
            if ( !skip )
            {
                matcher.appendTail( result );
                statements.add( result.toString().trim() );
            }
        }
        return String.join( ";\n", statements );
    }

    /** Splits a query at every ';' that is not inside a '...' or "..." string literal. */
    private static List<String> splitStatements( String query )
    {
        final List<String> statements = new ArrayList<>();
        final StringBuilder statement = new StringBuilder();
        char quote = 0; // the quote character of the string literal the position is in, or 0
        for ( int i = 0; i < query.length(); i++ )
        {
            final char c = query.charAt( i );
            if ( quote != 0 )
            {
                if ( c == '\\' && i + 1 < query.length() )
                {
                    // an escaped character, e.g. \" : keep both characters
                    statement.append( c ).append( query.charAt( ++i ) );
                    continue;
                }
                if ( c == quote )
                {
                    quote = 0;
                }
            }
            else if ( c == '"' || c == '\'' )
            {
                quote = c;
            }
            else if ( c == ';' )
            {
                statements.add( statement.toString() );
                statement.setLength( 0 );
                continue;
            }
            statement.append( c );
        }
        statements.add( statement.toString() );
        return statements;
    }

    /** A value as an nGQL literal: NULL, a number, a boolean, a "..." string, a [...] list, or the text of Rows. */
    public static String literal( Object value )
    {
        if ( value == null )
        {
            return "NULL";
        }
        if ( value instanceof Long || value instanceof Integer || value instanceof Boolean || value instanceof Rows )
        {
            return value.toString();
        }
        if ( value instanceof String )
        {
            return quote( (String) value );
        }
        if ( value instanceof List )
        {
            return ( (List<?>) value ).stream().map( NebulaGraphQueryStore::literal )
                    .collect( Collectors.joining( ", ", "[", "]" ) );
        }
        throw new IllegalArgumentException( "Cannot write " + value.getClass().getName() + " as an nGQL literal: " + value );
    }

    /** "..." string literal; backslash, double quote and line breaks are escaped */
    private static String quote( String value )
    {
        final StringBuilder result = new StringBuilder( value.length() + 2 ).append( '"' );
        for ( char c : value.toCharArray() )
        {
            switch ( c )
            {
            case '\\':
                result.append( "\\\\" );
                break;
            case '"':
                result.append( "\\\"" );
                break;
            case '\n':
                result.append( "\\n" );
                break;
            case '\r':
                result.append( "\\r" );
                break;
            case '\t':
                result.append( "\\t" );
                break;
            default:
                result.append( c );
            }
        }
        return result.append( '"' ).toString();
    }

    // Complex queries

    @Override
    public Map<String, Object> getQuery1Map( LdbcQuery1 operation )
    {
        return new Parameters()
                .putId( LdbcQuery1.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ1() )
                .put( LdbcQuery1.FIRST_NAME, operation.getFirstName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery2Map( LdbcQuery2 operation )
    {
        return new Parameters()
                .putId( LdbcQuery2.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ2() )
                .put( LdbcQuery2.MAX_DATE, operation.getMaxDate().getTime() )
                .put( LdbcQuery2.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery3Map( LdbcQuery3a operation )
    {
        final Date endDate = addDays( operation.getStartDate(), operation.getDurationDays() );
        return new Parameters()
                .putId( LdbcQuery3a.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ3() )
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
        return new Parameters()
                .putId( LdbcQuery3b.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ3() )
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
        return new Parameters()
                .putId( LdbcQuery4.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ4() )
                .put( LdbcQuery4.START_DATE, operation.getStartDate().getTime() )
                .put( "endDate", endDate.getTime() )
                .put( LdbcQuery4.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery5Map( LdbcQuery5 operation )
    {
        return new Parameters()
                .putId( LdbcQuery5.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ5() )
                .put( LdbcQuery5.MIN_DATE, operation.getMinDate().getTime() )
                .put( LdbcQuery5.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery6Map( LdbcQuery6 operation )
    {
        return new Parameters()
                .putId( LdbcQuery6.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ6() )
                .put( LdbcQuery6.TAG_NAME, operation.getTagName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery7Map( LdbcQuery7 operation )
    {
        return new Parameters()
                .putId( LdbcQuery7.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ7() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery8Map( LdbcQuery8 operation )
    {
        return new Parameters()
                .putId( LdbcQuery8.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ8() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery9Map( LdbcQuery9 operation )
    {
        return new Parameters()
                .putId( LdbcQuery9.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ9() )
                .put( LdbcQuery9.MAX_DATE, operation.getMaxDate().getTime() )
                .put( LdbcQuery9.LIMIT, operation.getLimit() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery10Map( LdbcQuery10 operation )
    {
        return new Parameters()
                .putId( LdbcQuery10.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ10() )
                .put( LdbcQuery10.MONTH, operation.getMonth() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery11Map( LdbcQuery11 operation )
    {
        return new Parameters()
                .putId( LdbcQuery11.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ11() )
                .put( LdbcQuery11.COUNTRY_NAME, operation.getCountryName() )
                .put( LdbcQuery11.WORK_FROM_YEAR, operation.getWorkFromYear() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery12Map( LdbcQuery12 operation )
    {
        return new Parameters()
                .putId( LdbcQuery12.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdQ12() )
                .put( LdbcQuery12.TAG_CLASS_NAME, operation.getTagClassName() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery13Map( LdbcQuery13a operation )
    {
        return new Parameters()
                .putId( LdbcQuery13a.PERSON1_ID, NebulaGraphVid.PERSON, operation.getPerson1IdQ13StartNode() )
                .putId( LdbcQuery13a.PERSON2_ID, NebulaGraphVid.PERSON, operation.getPerson2IdQ13EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery13Map( LdbcQuery13b operation )
    {
        return new Parameters()
                .putId( LdbcQuery13b.PERSON1_ID, NebulaGraphVid.PERSON, operation.getPerson1IdQ13StartNode() )
                .putId( LdbcQuery13b.PERSON2_ID, NebulaGraphVid.PERSON, operation.getPerson2IdQ13EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery14Map( LdbcQuery14a operation )
    {
        return new Parameters()
                .putId( LdbcQuery14a.PERSON1_ID, NebulaGraphVid.PERSON, operation.getPerson1IdQ14StartNode() )
                .putId( LdbcQuery14a.PERSON2_ID, NebulaGraphVid.PERSON, operation.getPerson2IdQ14EndNode() )
                .build();
    }

    @Override
    public Map<String, Object> getQuery14Map( LdbcQuery14b operation )
    {
        return new Parameters()
                .putId( LdbcQuery14b.PERSON1_ID, NebulaGraphVid.PERSON, operation.getPerson1IdQ14StartNode() )
                .putId( LdbcQuery14b.PERSON2_ID, NebulaGraphVid.PERSON, operation.getPerson2IdQ14EndNode() )
                .build();
    }

    // Short queries

    @Override
    public Map<String, Object> getShortQuery1PersonProfileMap( LdbcShortQuery1PersonProfile operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery1PersonProfile.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdSQ1() )
                .build();
    }

    @Override
    public Map<String, Object> getShortQuery2PersonPostsMap( LdbcShortQuery2PersonPosts operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery2PersonPosts.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdSQ2() )
                .build();
    }

    @Override
    public Map<String, Object> getShortQuery3PersonFriendsMap( LdbcShortQuery3PersonFriends operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery3PersonFriends.PERSON_ID, NebulaGraphVid.PERSON, operation.getPersonIdSQ3() )
                .build();
    }

    @Override
    public Map<String, Object> getShortQuery4MessageContentMap( LdbcShortQuery4MessageContent operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery4MessageContent.MESSAGE_ID, NebulaGraphVid.MESSAGE, operation.getMessageIdContent() )
                .build();
    }

    @Override
    public Map<String, Object> getShortQuery5MessageCreatorMap( LdbcShortQuery5MessageCreator operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery5MessageCreator.MESSAGE_ID, NebulaGraphVid.MESSAGE, operation.getMessageIdCreator() )
                .build();
    }

    @Override
    public Map<String, Object> getShortQuery6MessageForumMap( LdbcShortQuery6MessageForum operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery6MessageForum.MESSAGE_ID, NebulaGraphVid.MESSAGE, operation.getMessageForumId() )
                .build();
    }

    @Override
    public Map<String, Object> getShortQuery7MessageRepliesMap( LdbcShortQuery7MessageReplies operation )
    {
        return new Parameters()
                .putId( LdbcShortQuery7MessageReplies.MESSAGE_ID, NebulaGraphVid.MESSAGE, operation.getMessageRepliesId() )
                .build();
    }
}
