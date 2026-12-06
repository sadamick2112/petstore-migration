-- Sign-on schema (design-spec section 6). The legacy UserEJBTable stored plain-text passwords in
-- VARCHAR(255) columns capped at 25 characters by the code; here the password is a BCrypt hash
-- (ADR-0012) and the user name keeps its 25-character limit. Every profile.
CREATE TABLE signon_user (
  username VARCHAR(25) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  CONSTRAINT pk_signon_user PRIMARY KEY (username)
);
