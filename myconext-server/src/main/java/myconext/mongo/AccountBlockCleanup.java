package myconext.mongo;

import myconext.model.User;
import myconext.repository.AccountBlockRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.AfterDeleteEvent;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Removes the {@link myconext.model.AccountBlock}s of deleted users. Users are deleted on several places (by the
 * user, after inactivity, unfinished registrations), all through the repository or the template, which publish
 * the delete event with the query of the deleted users.
 */
@Component
public class AccountBlockCleanup extends AbstractMongoEventListener<User> {

    private final AccountBlockRepository accountBlockRepository;

    public AccountBlockCleanup(AccountBlockRepository accountBlockRepository) {
        this.accountBlockRepository = accountBlockRepository;
    }

    @Override
    public void onAfterDelete(AfterDeleteEvent<User> event) {
        accountBlockRepository.deleteByUserIds(userIds(event.getSource().get("_id")));
    }

    /**
     * The _id of the delete query is a single id or {$in: [ids]}
     */
    static List<String> userIds(Object id) {
        if (id instanceof Document document && document.get("$in") instanceof Collection<?> ids) {
            return ids.stream().map(AccountBlockCleanup::userId).filter(Objects::nonNull).toList();
        }
        String userId = userId(id);
        return userId == null ? List.of() : List.of(userId);
    }

    private static String userId(Object id) {
        if (id instanceof ObjectId objectId) {
            return objectId.toHexString();
        }
        return id instanceof String value ? value : null;
    }

}
