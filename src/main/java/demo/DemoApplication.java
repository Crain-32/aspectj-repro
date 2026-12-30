package demo;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.AdviceMode;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.prepost.PreFilter;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}

@Configuration
@Profile("!proxy")
@EnableMethodSecurity(mode = AdviceMode.ASPECTJ, securedEnabled = true)
class AspectJMethodSecurity {
}

@Configuration
@Profile("proxy")
@EnableMethodSecurity(securedEnabled = true)
class ProxyMethodSecurity {
}

// The user only has ROLE_USER, so every rule below should deny the call or filter out all elements.

@RestController
class PreAuthorizeOnMethod {
    @GetMapping("/method/pre-authorize")
    @PreAuthorize("hasRole('ADMIN')")
    public String get() { return "EXECUTED"; }
}

@RestController
@PreAuthorize("hasRole('ADMIN')")
class PreAuthorizeOnClass {
    @GetMapping("/class/pre-authorize")
    public String get() { return "EXECUTED"; }
}

@RestController
@PostAuthorize("hasRole('ADMIN')")
class PostAuthorizeOnClass {
    @GetMapping("/class/post-authorize")
    public String get() { return "EXECUTED"; }
}

@RestController
@PreFilter("hasRole('ADMIN')")
class PreFilterOnClass {
    @GetMapping("/class/pre-filter")
    public String get(@RequestParam List<String> values) { return "received " + values; }
}

@RestController
@PostFilter("hasRole('ADMIN')")
class PostFilterOnClass {
    @GetMapping("/class/post-filter")
    public List<String> get() { return new ArrayList<>(List.of("a", "b")); }
}

@RestController
@Secured("ROLE_ADMIN")
class SecuredOnClass {
    @GetMapping("/class/secured")
    public String get() { return "EXECUTED"; }
}
