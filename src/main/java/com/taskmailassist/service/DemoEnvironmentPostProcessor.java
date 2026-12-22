package com.taskmailassist.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/** Validate the selected demo datasource before auto-configuration can initialize SQL. */
public final class DemoEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    @Override public int getOrder(){return Ordered.LOWEST_PRECEDENCE;}
    @Override public void postProcessEnvironment(ConfigurableEnvironment environment,SpringApplication application) {
        boolean demo=environment.acceptsProfiles(org.springframework.core.env.Profiles.of("demo"));
        if(!demo)return;
        String url=environment.getProperty("spring.datasource.url","");
        if(!url.startsWith("jdbc:h2:file:./data/demo/taskmail-demo;"))
            throw new IllegalStateException("Demo profile requires its dedicated ./data/demo/taskmail-demo H2 database; refusing to initialize another datasource.");
    }
}
