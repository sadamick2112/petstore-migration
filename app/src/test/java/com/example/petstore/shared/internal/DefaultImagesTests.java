package com.example.petstore.shared.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Without the {@code legacy-images} profile, {@code /images/**} serves the committed files. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DefaultImagesTests {

  private final MockMvc mvc;

  DefaultImagesTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  @Test
  void theCommittedPlaceholderIsServed() throws Exception {
    mvc.perform(get("/images/bird1.gif"))
        .andExpect(status().isOk())
        .andExpect(content().bytes(LegacyImagesOverrideTests.placeholder("bird1.gif")));
  }
}
