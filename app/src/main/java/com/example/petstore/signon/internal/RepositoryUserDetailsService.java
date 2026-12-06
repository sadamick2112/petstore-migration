package com.example.petstore.signon.internal;

import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * The users of {@code signon_user}. Having a {@link UserDetailsService} bean makes Boot skip its
 * generated default user and password (T-SIGNON acceptance 7). Legacy has no roles (AUD-3), so
 * every user has the same single authority.
 */
@Service
class RepositoryUserDetailsService implements UserDetailsService {

  static final String AUTHORITY = "ROLE_CUSTOMER";

  private final SignonUsers users;

  RepositoryUserDetailsService(SignonUsers users) {
    this.users = users;
  }

  @Override
  public UserDetails loadUserByUsername(String username) {
    String hash =
        users.passwordHashOf(username).orElseThrow(() -> new UsernameNotFoundException("unknown"));
    return new User(username, hash, AuthorityUtils.createAuthorityList(AUTHORITY));
  }
}
