package com.sliit.companyg.feedback.security;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for staff {@link User} accounts.
 */
public interface UserRepository {

    /**
     * Finds a user by primary key.
     *
     * @param id user identifier
     * @return matching user if found
     */
    Optional<User> findById(Long id);

    /**
     * Finds a user by unique username (case-insensitive).
     *
     * @param username login username
     * @return matching user if found
     */
    Optional<User> findByUsername(String username);

    /**
     * Returns all staff users ordered by username.
     *
     * @return list of users
     */
    List<User> findAll();

    /**
     * Inserts a new user or updates an existing user.
     *
     * @param user staff user to persist
     * @return persisted user with generated ID
     */
    User save(User user);
}
