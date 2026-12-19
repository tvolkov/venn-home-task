package ca.venn.velocity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VelocityLimitsApplication {

    static void main(String[] args) {
        System.exit(SpringApplication.exit(SpringApplication.run(VelocityLimitsApplication.class, args)));
    }
}
