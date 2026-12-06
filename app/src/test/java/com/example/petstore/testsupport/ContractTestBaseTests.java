package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.ContractTestBase;
import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.contract.support.FlywayResetExtension;
import com.example.petstore.shared.CorrelationIdSupplier;
import com.example.petstore.shared.NonceSource;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The contract base wires MockMvc, the fixed test beans and the reset (design-spec §13). This class
 * extends the base outside the {@code contract} package, so it carries no contract tags.
 */
class ContractTestBaseTests extends ContractTestBase {

  private final Clock clock;
  private final NonceSource nonces;
  private final CorrelationIdSupplier correlationIds;
  private final ApplicationContext context;
  private final JdbcTemplate jdbc;

  ContractTestBaseTests(
      MockMvc mvc,
      Clock clock,
      NonceSource nonces,
      CorrelationIdSupplier correlationIds,
      ApplicationContext context,
      JdbcTemplate jdbc) {
    super(mvc);
    this.clock = clock;
    this.nonces = nonces;
    this.correlationIds = correlationIds;
    this.context = context;
    this.jdbc = jdbc;
  }

  @Test
  void injectsMockMvc() {
    assertThat(mvc).isNotNull();
  }

  @Test
  void runsOnTheTestProfile() {
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("test");
  }

  @Test
  void clockIsFixedAt20260115T100000ZInUtc() {
    // design-spec §13 "Layout and support": Clock fixed at 2026-01-15T10:00:00Z in zone UTC.
    assertThat(clock.instant()).isEqualTo(Instant.parse("2026-01-15T10:00:00Z"));
    assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    assertThat(FixedTestBeans.INSTANT).isEqualTo(Instant.parse("2026-01-15T10:00:00Z"));
  }

  @Test
  void nonceSourceIsFixed() {
    assertThat(nonces.next(12)).hasSize(12).isEqualTo(nonces.next(12));
    assertThat(nonces.next(4)).containsExactly(0, 1, 2, 3);
  }

  @Test
  void correlationIdIsFixed() {
    // design-spec §13: CorrelationIdSupplier returning test-correlation-id.
    assertThat(correlationIds.get()).isEqualTo("test-correlation-id");
  }

  @Test
  void requestBuildersAddTheContextPath() {
    // design-spec §2 / ADR-0027: context path /petstore.
    MockHttpServletRequest get =
        get("/item.screen?item_id={id}", "EST-1").buildRequest(new MockServletContext());
    assertThat(get.getMethod()).isEqualTo("GET");
    assertThat(get.getContextPath()).isEqualTo("/petstore");
    assertThat(get.getRequestURI()).isEqualTo("/petstore/item.screen");
    assertThat(get.getParameter("item_id")).isEqualTo("EST-1");

    MockHttpServletRequest post = post("/signoff.do").buildRequest(new MockServletContext());
    assertThat(post.getMethod()).isEqualTo("POST");
    assertThat(post.getContextPath()).isEqualTo("/petstore");
    assertThat(post.getRequestURI()).isEqualTo("/petstore/signoff.do");
  }

  @Test
  void resetDropsWhatFlywayDoesNotManage() {
    jdbc.execute("CREATE TABLE reset_probe (id INT)");
    jdbc.update("INSERT INTO reset_probe VALUES (1)");

    assertThat(FlywayResetExtension.reset(context)).isTrue();

    Integer tables =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = 'RESET_PROBE'",
            Integer.class);
    assertThat(tables).isZero();
  }
}
