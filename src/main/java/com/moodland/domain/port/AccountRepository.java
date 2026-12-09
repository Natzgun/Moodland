package com.moodland.domain.port;

import com.moodland.domain.auth.Account;

import java.util.Optional;

public interface AccountRepository {

    /** Case-insensitive lookup. */
    Optional<Account> find(String username);

    void save(Account account);
}
