/**
 * Cross-cutting module: locale, money, layout, errors and landing (design-spec §1). Depends on no
 * module: the empty list is explicit, because the annotation's default allows every module.
 */
@ApplicationModule(allowedDependencies = {})
package com.example.petstore.shared;

import org.springframework.modulith.ApplicationModule;
