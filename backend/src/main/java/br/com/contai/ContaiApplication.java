package br.com.contai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ContaiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContaiApplication.class, args);
    }
}
