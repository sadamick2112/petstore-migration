package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * With {@code dev,legacy-images}, {@code main.screen} renders the legacy image map over {@code
 * images/splash.gif} instead of the SVG (ADR-0025 addendum 2026-12-06; {@code
 * P/docroot/main.jsp:44-70}). {@code signon_welcome.screen} includes the same map fragment. The
 * image folder is the test fixture, not legacy artwork.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "legacy-images"})
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:legacy-image-map-tests")
class LegacyImageMapTests {

  private static final Pattern TAG_ATTR = Pattern.compile("([a-z]+)=\"([^\"]*)\"");

  @DynamicPropertySource
  static void legacyImagesFolder(DynamicPropertyRegistry registry) {
    registry.add("petstore.legacy-images-dir", LegacyImagesConfigTests::fixtureFolder);
  }

  private final MockMvc mvc;

  LegacyImageMapTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  private String home() throws Exception {
    return mvc.perform(get("/main.screen")).andReturn().getResponse().getContentAsString();
  }

  /** All tags with the given name, each as "attr=value" pairs joined by a space, in order. */
  private static List<String> tags(String html, String name) {
    return Pattern.compile("<" + name + "\\b([^>]*)>")
        .matcher(html)
        .results()
        .map(m -> {
          Matcher a = TAG_ATTR.matcher(m.group(1));
          StringBuilder out = new StringBuilder();
          while (a.find()) {
            out.append(out.isEmpty() ? "" : " ").append(a.group(1)).append('=').append(a.group(2));
          }
          return out.toString();
        })
        .toList();
  }

  @Test
  void rendersTheSplashImageWithTheLegacyMap() throws Exception {
    String html = home();

    assertThat(tags(html, "img"))
        .contains(
            "src=/images/splash.gif alt=Pet Selection Map usemap=#petmap width=350 height=355");
    assertThat(tags(html, "map")).containsExactly("name=petmap");
    assertThat(html).doesNotContain("<svg");
  }

  @Test
  void hasTheSixLegacyAreas() throws Exception {
    assertThat(tags(home(), "area"))
        .containsExactly(
            "href=/category.screen?category_id=BIRDS alt=Birds coords=72,2,280,250",
            "href=/category.screen?category_id=FISH alt=Fish coords=2,180,72,250",
            "href=/category.screen?category_id=DOGS alt=Dogs coords=60,250,130,320",
            "href=/category.screen?category_id=REPTILES alt=Reptiles coords=140,270,210,340",
            "href=/category.screen?category_id=CATS alt=Cats coords=225,240,295,310",
            "href=/category.screen?category_id=BIRDS alt=Birds coords=280,180,350,250");
  }

  @Test
  void theSignOnWelcomeScreenShowsTheSameMap() throws Exception {
    String html =
        mvc.perform(get("/signon_welcome.screen").with(user("j2ee")))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(tags(html, "map")).containsExactly("name=petmap");
    assertThat(tags(html, "area")).hasSize(6);
    assertThat(html).doesNotContain("<svg");
  }
}
