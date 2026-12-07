package com.example.petstore.shared.internal;

import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Local demo override (ADR-0025 addenda): with the {@code legacy-images} profile, and only together
 * with {@code dev}, {@code /images/**} is served from a local folder first (by default the
 * untracked legacy images folder) and then from the committed placeholders. Nothing is copied into
 * the application. Never active with {@code prod} or any other profile; the legacy graphics may not
 * be redistributed.
 */
@Configuration(proxyBeanMethods = false)
@Profile(LegacyImagesConfig.PROFILE)
class LegacyImagesConfig implements WebMvcConfigurer {

  /**
   * The one profile expression for the local legacy-images demo: this override and {@link
   * LegacyImagesModelAdvice}.
   */
  static final String PROFILE = "legacy-images & dev & !prod";

  private static final Logger log = LoggerFactory.getLogger(LegacyImagesConfig.class);

  private final Path folder;

  LegacyImagesConfig(@Value("${petstore.legacy-images-dir}") String folder) {
    Path path = Path.of(folder).toAbsolutePath().normalize();
    if (!Files.isDirectory(path)) {
      throw new IllegalStateException(
          "petstore.legacy-images-dir is not a folder: " + folder + " (resolved to " + path + ")");
    }
    this.folder = path;
    log.warn(
        "Profile legacy-images: serving /images/** from {} (local demo only, not redistributable)",
        path);
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/images/**")
        .addResourceLocations(folder.toUri().toString(), "classpath:/static/images/");
  }
}
