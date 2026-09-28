package com.example.takeout.server.architecture;

import com.example.takeout.server.TakeoutApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ModularArchitectureTest {
    private final ApplicationModules modules = ApplicationModules.of(TakeoutApplication.class);

    @Test
    void shouldRespectDeclaredModuleBoundaries() {
        modules.verify();
    }

    @Test
    void shouldGenerateModuleDocumentation() {
        new Documenter(modules).writeDocumentation();
    }
}
