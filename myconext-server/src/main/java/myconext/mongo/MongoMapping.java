package myconext.mongo;

import io.mongock.driver.mongodb.springdata.v4.SpringDataMongoV4Driver;
import io.mongock.runner.springboot.MongockSpringboot;
import io.mongock.runner.springboot.base.MongockApplicationRunner;
import lombok.SneakyThrows;
import myconext.model.AccountBlock;
import myconext.model.EmailsSend;
import myconext.model.User;
import myconext.repository.ServiceDeskUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoConverter;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.MongoPersistentEntityIndexResolver;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import tiqr.org.model.Authentication;
import tiqr.org.model.Enrollment;
import tiqr.org.model.Registration;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

@Configuration
public class MongoMapping {

    private final MongoTemplate mongoTemplate;
    private final MongoConverter mongoConverter;

    @Autowired
    public MongoMapping(MongoTemplate mongoTemplate, MongoConverter mongoConverter) {
        this.mongoTemplate = mongoTemplate;
        this.mongoConverter = mongoConverter;
    }

    @Bean
    public MongoTransactionManager transactionManager() {
        return new MongoTransactionManager(mongoTemplate.getMongoDatabaseFactory());
    }

    @Bean
    public MongockApplicationRunner mongockApplicationRunner(ApplicationContext springContext,
                                                             MongoTemplate mongoTemplate) {
        SpringDataMongoV4Driver driver = SpringDataMongoV4Driver.withDefaultLock(mongoTemplate);
        driver.disableTransaction();
        return MongockSpringboot.builder()
                .setDriver(driver)
                .addMigrationScanPackage("myconext.mongo")
                .setSpringContext(springContext)
                .buildApplicationRunner();
    }

    @SneakyThrows
    @EventListener(ApplicationReadyEvent.class)
    @SuppressWarnings("unchecked")
    public void initIndicesAfterStartup() {
        ((MappingMongoConverter) mongoConverter).setMapKeyDotReplacement("@");
        MongoMappingContext mappingContext = (MongoMappingContext) this.mongoConverter.getMappingContext();

        Collection<MongoPersistentEntity<?>> persistentEntities = mappingContext.getPersistentEntities();
        for (MongoPersistentEntity<?> persistentEntity : persistentEntities) {
            Class clazz = persistentEntity.getType();
            if (clazz.isAnnotationPresent(Document.class)) {
                MongoPersistentEntityIndexResolver resolver = new MongoPersistentEntityIndexResolver(mappingContext);
                IndexOperations indexOps = mongoTemplate.indexOps(clazz);
                resolver.resolveIndexFor(clazz).forEach(indexOps::createIndex);
            }
        }
        //Avoid command failed with error 86 (IndexKeySpecsConflict): An existing index has the same name as the requested index.
        List<String> userIndexes = mongoTemplate.indexOps(User.class)
                .getIndexInfo().stream()
                .map(IndexInfo::getName)
                .filter(name -> name.contains("email"))
                .toList();
        String userEmailUniqueIndexName = "user_email_unique";
        //Drop existing indexes on email, but not the new one
        userIndexes.stream()
                .filter(name -> !name.equals(userEmailUniqueIndexName))
                .forEach(name -> mongoTemplate.indexOps(User.class).dropIndex(name));
        //Create - if not already exists - an email case-insensitive unique index
        if (!userIndexes.contains(userEmailUniqueIndexName)) {
            mongoTemplate.indexOps(User.class).createIndex(
                    new Index("email", Sort.Direction.ASC)
                            .named(userEmailUniqueIndexName)
                            .collation(Collation.of(Locale.ENGLISH).strength(2))
                            .unique());
        }

        //The service desk queries the users by the institution of their (external) linked accounts. No migration needed,
        //the schacHomeOrganization is already stored in lowercase
        List.of("linkedAccounts.schacHomeOrganization", "externalLinkedAccounts.schacHomeOrganization")
                .forEach(field -> {
                    IndexOperations institutionIndexes = mongoTemplate.indexOps(User.class);
                    //For the user search, which needs the same (case-insensitive) collation as the query
                    institutionIndexes.createIndex(
                            new Index(field, Sort.Direction.ASC).collation(ServiceDeskUserRepository.CASE_INSENSITIVE));
                    //For the stats: without a collation and with created, MongoDB counts from the index only
                    institutionIndexes.createIndex(
                            new Index(field, Sort.Direction.ASC).on("created", Sort.Direction.ASC));
                });
        //The user search also matches the users with a role of the institution in Invite by their uid. The search uses
        //a case-insensitive collation, so the plain (@Indexed) uid index can not be used for that part of the query
        mongoTemplate.indexOps(User.class).createIndex(
                new Index("uid", Sort.Direction.ASC)
                        .named("uid_case_insensitive")
                        .collation(ServiceDeskUserRepository.CASE_INSENSITIVE));
        //At most one active block per user and institution, also for concurrent requests. The prefix serves the
        //blocked users of an institution, and the partial filter matches the queries for the active blocks
        IndexOperations accountBlockIndexes = mongoTemplate.indexOps(AccountBlock.class);
        accountBlockIndexes.createIndex(new Index()
                .on("institutionGuid", Sort.Direction.ASC)
                .on("userId", Sort.Direction.ASC)
                .named("account_block_active_unique")
                .unique()
                .partial(PartialIndexFilter.of(Criteria.where("removedAt").is(null))));
        //The history of the blocks of a user and the removal of the blocks of deleted users
        accountBlockIndexes.createIndex(new Index()
                .on("userId", Sort.Direction.ASC)
                .on("institutionGuid", Sort.Direction.ASC)
                .on("createdAt", Sort.Direction.DESC));
        //tiqr
        mongoTemplate.indexOps(Enrollment.class).createIndex(
                new Index("key", Sort.Direction.ASC));
        mongoTemplate.indexOps(Enrollment.class).createIndex(
                new Index("enrollmentSecret", Sort.Direction.ASC));
        mongoTemplate.indexOps(Authentication.class).createIndex(
                new Index("sessionKey", Sort.Direction.ASC));
        IndexOperations registrationsIndex = mongoTemplate.indexOps(Registration.class);
        if (registrationsIndex.getIndexInfo().stream().anyMatch(indexInfo -> indexInfo.getName().equals("userid"))) {
            registrationsIndex.dropIndex("userid");
        }
        registrationsIndex.createIndex(
                new Index("userId", Sort.Direction.ASC));
        mongoTemplate.indexOps(EmailsSend.class).createIndex(
                new Index("email", Sort.Direction.ASC).collation(Collation.of(Locale.ENGLISH).strength(2)));
    }

}
