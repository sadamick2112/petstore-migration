/** Order module: checkout, order ID, OrderPlaced and the OPC hand-off (design-spec §1). */
@ApplicationModule(allowedDependencies = {"cart", "customer", "shared"})
package com.example.petstore.order;

import org.springframework.modulith.ApplicationModule;
