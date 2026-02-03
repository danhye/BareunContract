package com.bareun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BaruenContractApplication {

	public static void main(String[] args) {
		SpringApplication.run(BaruenContractApplication.class, args);
	}

}
