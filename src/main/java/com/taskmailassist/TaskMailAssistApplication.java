package com.taskmailassist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;

@SpringBootApplication
@MapperScan("com.taskmailassist.mapper")
public class TaskMailAssistApplication {

	public static void main(String[] args) {
		SpringApplication.run(TaskMailAssistApplication.class, args);
	}
}
