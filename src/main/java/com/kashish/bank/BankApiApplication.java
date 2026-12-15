package com.kashish.bank;

import javax.sql.DataSource;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import com.kashish.bank.config.Database;

import jakarta.annotation.PreDestroy;

@SpringBootApplication
public class BankApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankApiApplication.class, args);
    }

    @Bean
    public DataSource dataSource() {
        return Database.getDataSource();
    }

    @PreDestroy
    public void shutdownDatabase() {
        Database.shutdown();
    }
}