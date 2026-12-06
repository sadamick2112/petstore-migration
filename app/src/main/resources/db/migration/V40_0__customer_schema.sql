-- Customer schema (design-spec section 6, DC-9). The six legacy one-to-one CMP tables (Customer, Account,
-- Profile, ContactInfo, Address, CreditCard) are flattened into one table keyed by the sign-on user name,
-- with no foreign key to signon_user (the modules own their tables separately). Every profile.
-- The card number is AES-GCM encrypted by the application (ADR-0013): nonce + ciphertext + tag.
CREATE TABLE customer (
  user_id VARCHAR(25) NOT NULL,
  status VARCHAR(20) NOT NULL,
  family_name VARCHAR(255) NOT NULL,
  given_name VARCHAR(255) NOT NULL,
  email VARCHAR(255),
  phone VARCHAR(255) NOT NULL,
  street1 VARCHAR(255) NOT NULL,
  street2 VARCHAR(255),
  city VARCHAR(255) NOT NULL,
  state VARCHAR(255) NOT NULL,
  zip VARCHAR(255) NOT NULL,
  country VARCHAR(255),
  card_number_enc VARBINARY(512),
  card_type VARCHAR(255),
  card_expiry VARCHAR(20),
  preferred_language VARCHAR(10) NOT NULL,
  favorite_category VARCHAR(20),
  my_list BOOLEAN NOT NULL,
  banner BOOLEAN NOT NULL,
  CONSTRAINT pk_customer PRIMARY KEY (user_id)
);
