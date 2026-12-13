package com.lostgifts.server.repository;

import com.lostgifts.server.model.User;

import java.util.Optional;

/**
 * Persistence contract for registered users.
 */
public interface UserRepository {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    Optional<Long> findMaxUserId();

    void save(User user);

    void updateUsername(String oldUsername, User user);

    void updatePassword(User user);

    void updateProfilePicture(User user);
}
