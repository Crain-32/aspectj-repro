package demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.AdviceMode;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}

@Configuration
@Profile("!proxy")
@EnableMethodSecurity(mode = AdviceMode.ASPECTJ)
class AspectJMethodSecurity {
}

@Configuration
@Profile("proxy")
@EnableMethodSecurity
class ProxyMethodSecurity {
}

@RestController
@PreAuthorize("hasRole('ADMIN')")
class ClassLevelController {
    @GetMapping("/class-level")
    public String get() { return "EXECUTED"; }
}

@RestController
class MethodLevelController {
    @GetMapping("/method-level")
    @PreAuthorize("hasRole('ADMIN')")
    public String get() { return "EXECUTED"; }
}
