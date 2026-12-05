package com.example.petstore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Pet Store entry point. Each top-level package under this one is a Spring Modulith module. */
@SpringBootApplication
public class PetstoreApplication {

  public static void main(String[] args) {
    SpringApplication.run(PetstoreApplication.class, args);
  }
}
