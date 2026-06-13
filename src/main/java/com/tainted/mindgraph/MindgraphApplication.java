package com.tainted.mindgraph;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class MindgraphApplication {
    public static void main(String[] args) {
        SpringApplication.run(MindgraphApplication.class, args);
    }
}
