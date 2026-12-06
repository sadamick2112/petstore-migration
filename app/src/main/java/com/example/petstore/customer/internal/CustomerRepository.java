package com.example.petstore.customer.internal;

import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence of {@code customer}, owned by the module so the store can be swapped (CLAUDE.md). */
interface CustomerRepository extends JpaRepository<CustomerEntity, String> {}
