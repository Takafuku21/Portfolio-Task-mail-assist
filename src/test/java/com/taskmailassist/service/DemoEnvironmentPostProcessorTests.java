package com.taskmailassist.service;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

class DemoEnvironmentPostProcessorTests {
    private final DemoEnvironmentPostProcessor processor=new DemoEnvironmentPostProcessor();
    @Test void rejectsOtherDatasourceBeforeApplicationStartup() {
        MockEnvironment env=new MockEnvironment().withProperty("spring.profiles.active","demo").withProperty("spring.datasource.url","jdbc:h2:mem:regular");
        assertThrows(IllegalStateException.class,()->processor.postProcessEnvironment(env,new SpringApplication()));
    }
    @Test void acceptsDedicatedDemoDatasource() {
        MockEnvironment env=new MockEnvironment().withProperty("spring.profiles.active","demo").withProperty("spring.datasource.url","jdbc:h2:file:./data/demo/taskmail-demo;MODE=PostgreSQL");
        assertDoesNotThrow(()->processor.postProcessEnvironment(env,new SpringApplication()));
    }
    @Test void acceptsAnIsolatedDisposableDemoTestDatabase() {
        MockEnvironment env=new MockEnvironment().withProperty("spring.profiles.active","demo").withProperty("spring.datasource.url","jdbc:h2:file:./data/demo/phase11-r1-test;MODE=PostgreSQL");
        assertDoesNotThrow(()->processor.postProcessEnvironment(env,new SpringApplication()));
    }
    @Test void rejectsDemoDatabaseTraversalAndOtherDirectories() {
        for (String url : new String[] {"jdbc:h2:file:./data/demo/../taskmailassist;MODE=PostgreSQL", "jdbc:h2:file:./data/demo/nested/test;MODE=PostgreSQL", "jdbc:h2:mem:regular"}) {
            MockEnvironment env=new MockEnvironment().withProperty("spring.profiles.active","demo").withProperty("spring.datasource.url",url);
            assertThrows(IllegalStateException.class,()->processor.postProcessEnvironment(env,new SpringApplication()),url);
        }
    }
}
