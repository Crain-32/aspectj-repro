package repro;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.annotation.AdviceMode;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.security.access.prepost.PreFilter;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

/** The other three annotations at class level. The filters should remove every element. */
public class OtherAnnotations {

    public static void main(String[] args) {
        Class<?> config = args[0].equals("aspectj") ? AspectJConfig.class : ProxyConfig.class;
        SecurityContextHolder.getContext()
            .setAuthentication(new TestingAuthenticationToken("user", "pw", "ROLE_USER"));
        try (var context = new AnnotationConfigApplicationContext(config)) {
            Repro.print("@PostAuthorize on the class", context.getBean(PostAuthorizeClass.class)::call);
            Repro.print("@PreFilter on the class    ",
                    () -> context.getBean(PreFilterClass.class).call(new ArrayList<>(List.of("a", "b"))));
            Repro.print("@PostFilter on the class   ", () -> context.getBean(PostFilterClass.class).call().toString());
        }
    }

    @Configuration
    @EnableMethodSecurity
    static class ProxyConfig extends Beans {
    }

    @Configuration
    @EnableMethodSecurity(mode = AdviceMode.ASPECTJ)
    static class AspectJConfig extends Beans {
    }

    static class Beans {
        @Bean PostAuthorizeClass postAuthorize() { return new PostAuthorizeClass(); }
        @Bean PreFilterClass preFilter() { return new PreFilterClass(); }
        @Bean PostFilterClass postFilter() { return new PostFilterClass(); }
    }
}

@PostAuthorize("hasRole('ADMIN')")
class PostAuthorizeClass {
    public String call() { return "EXECUTED"; }
}

@PreFilter("hasRole('ADMIN')")
class PreFilterClass {
    public String call(List<String> values) { return values.toString(); }
}

@PostFilter("hasRole('ADMIN')")
class PostFilterClass {
    public List<String> call() { return new ArrayList<>(List.of("a", "b")); }
}
