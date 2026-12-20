
package com.rasoikatta.rasoitrack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class RasoiTrackBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(RasoiTrackBackendApplication.class, args);
    }
}
