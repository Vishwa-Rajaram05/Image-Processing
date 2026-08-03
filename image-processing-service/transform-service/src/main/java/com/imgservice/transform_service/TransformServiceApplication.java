package com.imgservice.transform_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TransformServiceApplication {
	public static void main(String[] args) {
		System.setProperty(
				"spring.cache.type", "redis");
		SpringApplication.run(
				TransformServiceApplication.class, args);
	}
}