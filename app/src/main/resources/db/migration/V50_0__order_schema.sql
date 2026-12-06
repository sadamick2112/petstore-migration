-- Order schema (design-spec section 6). Every profile.
-- order_id_seq: the order IDs of ADR-0006 ("1001" + the next value). Never reset or dropped; a sequence
-- value is not given back when a checkout rolls back, so IDs are unique but may have gaps (NFR-17).
CREATE SEQUENCE order_id_seq START WITH 1 INCREMENT BY 1;

-- event_publication: the Spring Modulith JPA event publication registry (ADR-0007), the columns of
-- JpaEventPublication (spring-modulith-events-jpa 1.4). serialized_event holds the OrderPlaced JSON, which
-- grows with the number of lines, so it is not limited to the 4000 characters of the reference script.
CREATE TABLE event_publication (
  id UUID NOT NULL,
  listener_id VARCHAR(512) NOT NULL,
  event_type VARCHAR(512) NOT NULL,
  serialized_event VARCHAR(100000) NOT NULL,
  publication_date TIMESTAMP(9) WITH TIME ZONE NOT NULL,
  completion_date TIMESTAMP(9) WITH TIME ZONE,
  CONSTRAINT pk_event_publication PRIMARY KEY (id)
);
CREATE INDEX idx_event_publication_incomplete
  ON event_publication (completion_date, publication_date);
