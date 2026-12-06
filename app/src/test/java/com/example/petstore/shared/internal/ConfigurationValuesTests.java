package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * NFR-22 (design-spec §11): {@code application.yml} holds the 15-minute session timeout, the
 * default locale, the three locales and UTF-8; messages have no system-locale fallback (§7).
 */
class ConfigurationValuesTests {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer());

  @Test
  void theDefaultsMatchTheLegacyWebXml() {
    runner.run(context -> {
      var env = context.getEnvironment();
      Binder binder = new Binder(ConfigurationPropertySources.get(env));
      ServerProperties server = binder.bind("server", ServerProperties.class).get();

      assertThat(server.getServlet().getSession().getTimeout()).isEqualTo(Duration.ofMinutes(15));
      assertThat(server.getServlet().getContextPath()).isEqualTo("/petstore");
      assertThat(server.getServlet().getEncoding().getCharset().name()).isEqualTo("UTF-8");
      assertThat(server.getServlet().getEncoding().isForce()).isTrue();
      assertThat(binder.bind("petstore.default-locale", String.class).get()).isEqualTo("en_US");
      assertThat(binder.bind("petstore.locales", String[].class).get())
          .containsExactly("en_US", "ja_JP", "zh_CN");
    });
  }

  @Test
  void messagesAreUtf8WithoutTheSystemLocaleFallback() {
    runner.run(context -> {
      Binder binder = new Binder(ConfigurationPropertySources.get(context.getEnvironment()));

      assertThat(binder.bind("spring.messages.encoding", String.class).get()).isEqualTo("UTF-8");
      assertThat(binder.bind("spring.messages.fallback-to-system-locale", Boolean.class).get())
          .isFalse();
      assertThat(binder.bind("spring.messages.basename", String.class).get()).isEqualTo("messages");
    });
  }

  @Test
  void localeSettingsBindFromTheYaml() {
    runner.run(context -> {
      Binder binder = new Binder(ConfigurationPropertySources.get(context.getEnvironment()));
      LocaleSettings settings = binder.bind("petstore", LocaleSettings.class).get();

      assertThat(settings.locales()).isEqualTo(List.of("en_US", "ja_JP", "zh_CN"));
      assertThat(settings.defaultLocale()).isEqualTo("en_US");
    });
  }
}
