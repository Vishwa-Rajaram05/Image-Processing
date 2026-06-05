package com.imgservice.storage_service;

import com.imgservice.storage_service.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties
@RequiredArgsConstructor
@Slf4j
public class StorageServiceApplication implements CommandLineRunner {

	private final StorageService storageService;

	public static void main(String[] args) {
		SpringApplication.run(StorageServiceApplication.class, args);
	}

	// CommandLineRunner runs this method right after startup
	// It creates the MinIO bucket if it doesn't exist
	@Override
	public void run(String... args) {
		log.info("Initializing storage bucket...");
		storageService.initBucket();
		log.info("Storage service ready!");
	}
}