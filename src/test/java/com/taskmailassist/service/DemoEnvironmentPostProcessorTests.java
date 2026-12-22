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
}
