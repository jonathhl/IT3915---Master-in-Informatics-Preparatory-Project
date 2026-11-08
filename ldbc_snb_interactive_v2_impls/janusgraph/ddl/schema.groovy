// JanusGraph schema for the LDBC SNB Interactive workload.
// Evaluated on the JanusGraph Server, where `graph` is bound to the configured graph.
// Everything is created in one management transaction, so the indexes are ENABLED
// immediately (no reindexing needed, as long as the schema is created before loading).

mgmt = graph.openManagement()

if (mgmt.containsVertexLabel('Person')) {
    mgmt.rollback()
    return 'Schema already exists, nothing to do'
}

try {
    // ---------------------------------------------------------------- vertex labels
    // JanusGraph allows one label per vertex, so Neo4j's multi-labels are split:
    // Place -> Continent/Country/City, Organisation -> University/Company, Message -> Comment/Post
    def vl = [:]
    ['Continent', 'Country', 'City',
     'University', 'Company',
     'TagClass', 'Tag',
     'Forum', 'Person', 'Comment', 'Post'].each { vl[it] = mgmt.makeVertexLabel(it).make() }

    // ---------------------------------------------------------------- property keys
    // Property keys are global in JanusGraph: a key has the same type on every label.
    // The LDBC id is stored as `ldbcId`, because `id` clashes with the built-in vertex id (T.id).
    def pk = [:]
    def prop = { String name, Class type, Cardinality card = Cardinality.SINGLE ->
        pk[name] = mgmt.makePropertyKey(name).dataType(type).cardinality(card).make()
    }
    prop('ldbcId',       Long)
    prop('name',         String)
    prop('url',          String)
    prop('firstName',    String)
    prop('lastName',     String)
    prop('gender',       String)
    prop('birthday',     Long)
    prop('creationDate', Long)
    prop('locationIP',   String)
    prop('browserUsed',  String)
    prop('speaks',       String, Cardinality.LIST)
    prop('email',        String, Cardinality.LIST)
    prop('title',        String)
    prop('imageFile',    String)
    prop('language',     String)
    prop('content',      String)
    prop('length',       Long)
    prop('classYear',    Long)
    prop('workFrom',     Long)
    prop('isPost',       Boolean)

    // which properties belong to which vertex label (enforced only if schema.constraints=true)
    def vertexProps = [
        Continent : ['ldbcId', 'name', 'url'],
        Country   : ['ldbcId', 'name', 'url'],
        City      : ['ldbcId', 'name', 'url'],
        University: ['ldbcId', 'name', 'url'],
        Company   : ['ldbcId', 'name', 'url'],
        TagClass  : ['ldbcId', 'name', 'url'],
        Tag       : ['ldbcId', 'name', 'url'],
        Forum     : ['ldbcId', 'title', 'creationDate'],
        Person    : ['ldbcId', 'firstName', 'lastName', 'gender', 'birthday', 'creationDate',
                     'locationIP', 'browserUsed', 'speaks', 'email'],
        Comment   : ['ldbcId', 'creationDate', 'locationIP', 'browserUsed', 'content', 'length'],
        Post      : ['ldbcId', 'creationDate', 'locationIP', 'browserUsed', 'content', 'length',
                     'imageFile', 'language'],
    ]
    vertexProps.each { label, keys ->
        mgmt.addProperties(vl[label], *keys.collect { pk[it] })
    }

    // ---------------------------------------------------------------- edge labels
    // Same edge names as the Cypher implementation. Multiplicity is left at MULTI: stricter
    // multiplicities (SIMPLE, MANY2ONE) make JanusGraph read before every edge insert, which
    // slows loading, and the generated data already respects them.
    // Format: name -> [edge properties, [out label, in label] connections]
    // HAS_CREATOR.isPost tells posts and comments apart from the person's adjacency list, without reading the message.
    def edges = [
        KNOWS         : [['creationDate'], [['Person', 'Person']]],
        HAS_MEMBER    : [['creationDate'], [['Forum', 'Person']]],
        HAS_MODERATOR : [['creationDate'], [['Forum', 'Person']]],
        CONTAINER_OF  : [['creationDate'], [['Forum', 'Post']]],
        HAS_TAG       : [['creationDate'], [['Forum', 'Tag'], ['Comment', 'Tag'], ['Post', 'Tag']]],
        HAS_CREATOR   : [['creationDate', 'isPost'], [['Comment', 'Person'], ['Post', 'Person']]],
        REPLY_OF      : [['creationDate'], [['Comment', 'Comment'], ['Comment', 'Post']]],
        LIKES         : [['creationDate'], [['Person', 'Comment'], ['Person', 'Post']]],
        HAS_INTEREST  : [['creationDate'], [['Person', 'Tag']]],
        STUDY_AT      : [['creationDate', 'classYear'], [['Person', 'University']]],
        WORK_AT       : [['creationDate', 'workFrom'],  [['Person', 'Company']]],
        IS_LOCATED_IN : [['creationDate'], [['Person', 'City'], ['Comment', 'Country'], ['Post', 'Country'],
                                            ['University', 'City'], ['Company', 'Country']]],
        IS_PART_OF    : [[], [['City', 'Country'], ['Country', 'Continent']]],
        HAS_TYPE      : [[], [['Tag', 'TagClass']]],
        IS_SUBCLASS_OF: [[], [['TagClass', 'TagClass']]],
    ]
    edges.each { name, spec ->
        def (keys, connections) = spec
        def el = mgmt.makeEdgeLabel(name).multiplicity(Multiplicity.MULTI).make()
        if (keys) {
            mgmt.addProperties(el, *keys.collect { pk[it] })
        }
        connections.each { outLabel, inLabel -> mgmt.addConnection(el, vl[outLabel], vl[inLabel]) }
    }

    // ---------------------------------------------------------------- indexes
    // Composite (exact-match) indexes, mirroring ddl/indices.cypher in the Cypher implementation.
    // They are not unique: unique indexes need locking on every insert in JanusGraph.

    // ldbcId lookup per label, e.g. g.V().has('Person', 'ldbcId', 933)
    vl.each { label, vertexLabel ->
        mgmt.buildIndex("by${label}Id", Vertex.class)
            .addKey(pk['ldbcId'])
            .indexOnly(vertexLabel)
            .buildCompositeIndex()
    }

    // name/firstName lookups
    mgmt.buildIndex('byPersonFirstName', Vertex.class).addKey(pk['firstName']).indexOnly(vl['Person']).buildCompositeIndex()
    mgmt.buildIndex('byCountryName',     Vertex.class).addKey(pk['name']).indexOnly(vl['Country']).buildCompositeIndex()
    mgmt.buildIndex('byTagName',         Vertex.class).addKey(pk['name']).indexOnly(vl['Tag']).buildCompositeIndex()
    mgmt.buildIndex('byTagClassName',    Vertex.class).addKey(pk['name']).indexOnly(vl['TagClass']).buildCompositeIndex()

    // Cypher also indexes creationDate. Range lookups need a mixed index (Lucene/Elasticsearch),
    // which depends on the index backend, so they are not created here.

    // vertex-centric index: a person's messages sorted by creationDate, newest first (Q2, Q9)
    mgmt.buildEdgeIndex(mgmt.getEdgeLabel('HAS_CREATOR'), 'hasCreatorByCreationDate',
                        Direction.IN, Order.desc, pk['creationDate'])

    mgmt.commit()
    return 'Schema created'
} catch (Exception e) {
    mgmt.rollback()
    throw e
}
