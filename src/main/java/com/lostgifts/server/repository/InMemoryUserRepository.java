package com.lostgifts.server.repository;

import com.lostgifts.server.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fallback in-memory {@link UserRepository} used when Firestore is disabled.
 */
public class InMemoryUserRepository implements UserRepository {

    private static final Logger log = LoggerFactory.getLogger(InMemoryUserRepository.class);
    private final Map<String, User> usersByUsername = new ConcurrentHashMap<>();

    public InMemoryUserRepository() {
        log.warn("Firestore is disabled; using InMemoryUserRepository (data will not persist across restarts)");
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return Optional.ofNullable(usersByUsername.get(username));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return usersByUsername.values().stream()
                .filter(user -> email != null && email.equals(user.getEmail()))
                .findFirst();
    }

    @Override
    public Optional<Long> findMaxUserId() {
        return usersByUsername.values().stream()
                .map(User::getUserId)
                .filter(Objects::nonNull)
                .max(Long::compareTo);
    }

    @Override
    public void save(User user) {
        usersByUsername.put(user.getUsername(), user);
    }

    @Override
    public void updateUsername(String oldUsername, User user) {
        usersByUsername.remove(oldUsername);
        usersByUsername.put(user.getUsername(), user);
    }

    @Override
    public void updatePassword(User user) {
        usersByUsername.put(user.getUsername(), user);
    }

    @Override
    public void updateProfilePicture(User user) {
        usersByUsername.put(user.getUsername(), user);
    }
}
