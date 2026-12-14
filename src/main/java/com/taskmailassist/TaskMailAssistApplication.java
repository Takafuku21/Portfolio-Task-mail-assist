package com.taskmailassist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.taskmailassist.mapper")
@EnableScheduling
public class TaskMailAssistApplication {

	public static void main(String[] args) {
		SpringApplication.run(TaskMailAssistApplication.class, args);
	}
}
