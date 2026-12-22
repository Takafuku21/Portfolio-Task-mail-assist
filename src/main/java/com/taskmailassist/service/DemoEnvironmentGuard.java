package com.taskmailassist.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** Fail closed when a demo launch could target the regular application's database. */
@Component @Profile("demo")
public class DemoEnvironmentGuard implements ApplicationRunner {
    private final String url;
    public DemoEnvironmentGuard(@Value("${spring.datasource.url}") String url){this.url=url;}
    @Override public void run(ApplicationArguments args) {
        if(!url.startsWith("jdbc:h2:file:./data/demo/taskmail-demo;"))
            throw new IllegalStateException("Demo profile requires its dedicated ./data/demo/taskmail-demo H2 database; refusing to start against another datasource.");
    }
}
