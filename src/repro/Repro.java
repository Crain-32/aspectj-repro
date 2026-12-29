package repro;

import java.util.function.Supplier;

import org.springframework.context.annotation.AdviceMode;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

public class Repro {

    public static void main(String[] args) {
        Class<?> config = args[0].equals("aspectj") ? AspectJConfig.class : ProxyConfig.class;
        SecurityContextHolder.getContext()
            .setAuthentication(new TestingAuthenticationToken("user", "pw", "ROLE_USER"));
        try (var context = new AnnotationConfigApplicationContext(config)) {
            print("@PreAuthorize on the method", context.getBean(MethodLevel.class)::adminOnly);
            print("@PreAuthorize on the class ", context.getBean(ClassLevel.class)::adminOnly);
            print("@Secured on the class      ", context.getBean(SecuredClassLevel.class)::adminOnly);
        }
    }

    static void print(String label, Supplier<String> call) {
        String outcome;
        try {
            outcome = call.get();
        }
        catch (AccessDeniedException ex) {
            outcome = "denied";
        }
        System.out.println(label + " -> " + outcome);
    }

    @Configuration
    @EnableMethodSecurity(securedEnabled = true)
    static class ProxyConfig extends Beans {
    }

    @Configuration
    @EnableMethodSecurity(mode = AdviceMode.ASPECTJ, securedEnabled = true)
    static class AspectJConfig extends Beans {
    }

    static class Beans {
        @Bean MethodLevel methodLevel() { return new MethodLevel(); }
        @Bean ClassLevel classLevel() { return new ClassLevel(); }
        @Bean SecuredClassLevel securedClassLevel() { return new SecuredClassLevel(); }
    }
}

class MethodLevel {
    @PreAuthorize("hasRole('ADMIN')")
    public String adminOnly() { return "EXECUTED"; }
}

@PreAuthorize("hasRole('ADMIN')")
class ClassLevel {
    public String adminOnly() { return "EXECUTED"; }
}

@Secured("ROLE_ADMIN")
class SecuredClassLevel {
    public String adminOnly() { return "EXECUTED"; }
}
