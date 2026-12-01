package myconext.repository;

import myconext.model.AccountBlock;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The blocks of eduID accounts per institution, see {@link AccountBlock}
 */
@Repository
public class AccountBlockRepository {

    private final MongoTemplate mongoTemplate;

    public AccountBlockRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    private static Criteria active(String institutionGuid) {
        return Criteria.where("institutionGuid").is(institutionGuid).and("removedAt").is(null);
    }

    /**
     * @return true if the user has an active block for the institution, e.g. for the login flow of a service of the
     * institution
     */
    public boolean isBlocked(String userId, String institutionGuid) {
        if (!StringUtils.hasText(userId) || !StringUtils.hasText(institutionGuid)) {
            return false;
        }
        return mongoTemplate.exists(new Query(active(institutionGuid).and("userId").is(userId)), AccountBlock.class);
    }

    /**
     * @return one of the institutions that has an active block for the user, e.g. for the login flow of a service of
     * one of the institutions
     */
    public Optional<String> blockingInstitution(String userId, Collection<String> institutionGuids) {
        if (!StringUtils.hasText(userId) || institutionGuids.isEmpty()) {
            return Optional.empty();
        }
        Query query = new Query(Criteria.where("institutionGuid").in(institutionGuids)
                .and("removedAt").is(null).and("userId").is(userId));
        query.fields().include("institutionGuid");
        return Optional.ofNullable(mongoTemplate.findOne(query, AccountBlock.class)).map(AccountBlock::getInstitutionGuid);
    }

    /**
     * @return the ids of the users with an active block for the institution
     */
    public Set<String> blockedUserIds(String institutionGuid) {
        if (!StringUtils.hasText(institutionGuid)) {
            return Set.of();
        }
        return new HashSet<>(mongoTemplate.findDistinct(new Query(active(institutionGuid)), "userId",
                AccountBlock.class, String.class));
    }

    /**
     * @return all blocks - active and removed - of the user for the institution, most recent first
     */
    public List<AccountBlock> history(String userId, String institutionGuid) {
        if (!StringUtils.hasText(institutionGuid)) {
            return List.of();
        }
        Query query = new Query(Criteria.where("userId").is(userId).and("institutionGuid").is(institutionGuid))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"));
        return mongoTemplate.find(query, AccountBlock.class);
    }

    /**
     * @return false if the user already has an active block for the institution
     */
    public boolean block(AccountBlock accountBlock) {
        try {
            mongoTemplate.insert(accountBlock);
            return true;
        } catch (DuplicateKeyException e) {
            //The unique partial index on the active blocks prevents a second active block, also for concurrent requests
            return false;
        }
    }

    /**
     * Deactivates the active block of the user for the institution, the block itself is kept
     *
     * @return false if the user has no active block for the institution
     */
    public boolean unblock(String userId, String institutionGuid, AccountBlock.Actor removedBy, String removalReason) {
        Update update = new Update()
                .set("removedAt", new Date())
                .set("removedBy", removedBy);
        if (StringUtils.hasText(removalReason)) {
            update.set("removalReason", removalReason);
        }
        return mongoTemplate.updateFirst(new Query(active(institutionGuid).and("userId").is(userId)), update,
                AccountBlock.class).getModifiedCount() > 0;
    }

    public void deleteByUserIds(Collection<String> userIds) {
        if (!userIds.isEmpty()) {
            mongoTemplate.remove(new Query(Criteria.where("userId").in(userIds)), AccountBlock.class);
        }
    }

}
