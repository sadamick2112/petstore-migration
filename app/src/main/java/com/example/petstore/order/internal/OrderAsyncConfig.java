package com.example.petstore.order.internal;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Switches on {@code @Async}, which {@code @ApplicationModuleListener} needs (ADR-0007 addendum).
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class OrderAsyncConfig {}
