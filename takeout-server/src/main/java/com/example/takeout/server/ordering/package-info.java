@ApplicationModule(
        displayName = "Ordering and Payment",
        allowedDependencies = {"shared", "identity", "catalog", "store", "notification"}
)
package com.example.takeout.server.ordering;

import org.springframework.modulith.ApplicationModule;
