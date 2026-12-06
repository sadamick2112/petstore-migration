package com.example.petstore.shared.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The local-only {@code legacy-images} profile (with {@code dev}; the database is overridden to an
 * in-memory one here) serves {@code /images/**} from a local folder and falls back to the committed
 * placeholders (ADR-0025 addendum, local demo override). The folder is a test fixture with a
 * generated 2x2 GIF, not legacy artwork.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "legacy-images"})
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:legacy-images-tests")
class LegacyImagesOverrideTests {

  @DynamicPropertySource
  static void legacyImagesFolder(DynamicPropertyRegistry registry) {
    registry.add("petstore.legacy-images-dir", LegacyImagesConfigTests::fixtureFolder);
  }

  private final MockMvc mvc;

  LegacyImagesOverrideTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  @Test
  void anImageInTheLocalFolderIsServedInsteadOfThePlaceholder() throws Exception {
    byte[] fixture =
        new ClassPathResource("legacy-images-fixture/bird1.gif").getContentAsByteArray();

    mvc.perform(get("/images/bird1.gif"))
        .andExpect(status().isOk())
        .andExpect(content().bytes(fixture));
  }

  @Test
  void anImageMissingFromTheLocalFolderFallsBackToThePlaceholder() throws Exception {
    mvc.perform(get("/images/fish1.jpg"))
        .andExpect(status().isOk())
        .andExpect(content().bytes(placeholder("fish1.jpg")));
  }

  static byte[] placeholder(String name) throws IOException {
    return new ClassPathResource("static/images/" + name).getContentAsByteArray();
  }
}
