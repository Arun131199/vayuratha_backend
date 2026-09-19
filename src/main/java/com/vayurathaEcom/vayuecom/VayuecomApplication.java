package com.vayurathaEcom.vayuecom;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class VayuecomApplication {

	public static void main(String[] args) {
		SpringApplication.run(VayuecomApplication.class, args);
	}

}
