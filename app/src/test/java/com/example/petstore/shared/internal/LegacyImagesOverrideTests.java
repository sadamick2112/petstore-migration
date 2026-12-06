package com.example.petstore.shared.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The local-only {@code legacy-images} profile serves {@code /images/**} from a local folder and
 * falls back to the committed placeholders (ADR-0025 addendum, local demo override). The folder is
 * a test fixture with a generated 2x2 GIF, not legacy artwork.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "legacy-images"})
@TestPropertySource(
    properties = "petstore.legacy-images-dir=src/test/resources/legacy-images-fixture")
class LegacyImagesOverrideTests {

  private final MockMvc mvc;

  LegacyImagesOverrideTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  @Test
  void anImageInTheLocalFolderIsServedInsteadOfThePlaceholder() throws Exception {
    byte[] fixture =
        Files.readAllBytes(Path.of("src/test/resources/legacy-images-fixture/bird1.gif"));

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
