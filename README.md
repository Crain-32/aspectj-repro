# Class-level method security annotations in AspectJ mode

Reproduction for [spring-security#3252](https://github.com/spring-projects/spring-security/issues/3252).

With `@EnableMethodSecurity(mode = AdviceMode.ASPECTJ)`, a `@PreAuthorize`, `@PostAuthorize`, `@PreFilter` or
`@PostFilter` placed on a class is not applied. The same annotation on a method is, and so is `@Secured` on a class.
In the default proxy mode all of them are applied.

Results are the same on Spring Security 7.2.1, 7.1.4, 7.0.10 and 6.5.11 (see `output/`).

## Spring Boot sample

`boot-sample/` uses Spring Boot 4.2.1. Two controllers require `ADMIN`, one through an annotation on the class and one
through an annotation on the method. The user has only `ROLE_USER`.

    cd boot-sample
    ./gradlew bootRun                                          # AspectJ mode
    ./gradlew bootRun --args=--spring.profiles.active=proxy    # proxy mode, for comparison

    curl -i -u user:password localhost:8080/method-level
    curl -i -u user:password localhost:8080/class-level

| Request as `user` | Proxy mode | AspectJ mode |
| --- | --- | --- |
| `/method-level` | 403 | 403 |
| `/class-level` | 403 | **200** |

`./gradlew test` expects 403 everywhere, so `AspectJModeTests.classLevelRuleIsEnforced` fails.

## Without Boot

    JAVA_HOME=<JDK 21 or later> ./repro.sh [security version] [framework version]

The script downloads the jars from Maven Central. It covers load-time weaving, compile-time weaving with `ajc` (for
`@PreAuthorize` and `@Secured`), and the other three annotations (load-time weaving).

## Woven class files

`META-INF/aop.xml` tells the weaver to write out each class before and after weaving:

    <dump within="repro.*" beforeandafter="true"/>

The files are in `build/<version>/_ajdump/` (`_before/` holds the classes as loaded), or in `boot-sample/_ajdump/` after
`bootRun`. The class with the class-level `@PreAuthorize` is unchanged by weaving:

    cmp _ajdump/_before/repro/ClassLevel.class _ajdump/repro/ClassLevel.class    # identical
    javap -c -p _ajdump/repro/ClassLevel.class

      public java.lang.String adminOnly();
         0: ldc           #7      // String EXECUTED
         2: areturn

## Cause

`PreAuthorizeAspect` matches `execution(* *(..)) && @annotation(PreAuthorize)`, that is, annotated methods only. The
aspects for the other three annotations do the same. `SecuredAspect` also has a pointcut for annotated types.
