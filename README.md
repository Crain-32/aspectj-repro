# Class-level method security annotations in AspectJ mode

Reproduction for [spring-security#3252](https://github.com/spring-projects/spring-security/issues/3252).

With `@EnableMethodSecurity(mode = AdviceMode.ASPECTJ)`, a `@PreAuthorize`, `@PostAuthorize`, `@PreFilter` or
`@PostFilter` placed on a class is not applied. `@PreAuthorize` on a method is, and so is `@Secured` on a class.
In the default proxy mode all of them are applied.

## Run it

Needs JDK 21 or later and curl.

    ./repro.sh            # Spring Boot 4.2.1
    ./repro.sh 3.5.16     # another Boot version

The script builds the executable JAR with `./gradlew bootJar`, runs it in both modes, and calls each endpoint as a user
who has only `ROLE_USER`. Every rule requires `ADMIN`.

| Annotation | Proxy mode | AspectJ mode (load-time weaving) |
| --- | --- | --- |
| `@PreAuthorize` on the method | 403 | 403 |
| `@PreAuthorize` on the class | 403 | **200, method executed** |
| `@PostAuthorize` on the class | 403 | **200, method executed** |
| `@PreFilter` on the class | all elements removed | **nothing removed** |
| `@PostFilter` on the class | all elements removed | **nothing removed** |
| `@Secured` on the class | 403 | 403 |

The results are the same on these versions (full output in `output/`):

| Spring Boot | Spring Security |
| --- | --- |
| 4.2.1 | 7.2.1 |
| 4.1.4 | 7.1.4 |
| 4.0.11 | 7.0.10 |
| 3.5.16 | 6.5.11 |

By hand:

    ./gradlew bootJar
    java -javaagent:build/libs/aspectjweaver.jar -jar build/libs/app.jar
    curl -i -u user:password localhost:8080/class/pre-authorize

`./gradlew bootRun` works too. For proxy mode, add `--spring.profiles.active=proxy`. `./gradlew test` expects 403 in both
modes, so `AspectJModeTests.classLevelRuleIsEnforced` fails; for the same reason, so does `./gradlew build`.

## Woven class files

`src/main/resources/META-INF/aop.xml` tells the weaver to write out each class before and after weaving:

    <dump within="demo.*" beforeandafter="true"/>

After `./repro.sh` the files are in `build/run/_ajdump/` (`_before/` holds the classes as loaded). The four classes whose
rule is ignored are byte-for-byte unchanged by weaving, and the method has no security check:

    PreAuthorizeOnMethod   woven      687 -> 2902 bytes
    PreAuthorizeOnClass    IDENTICAL  684 -> 684 bytes
    SecuredOnClass         woven      663 -> 2844 bytes

    $ javap -c -p build/run/_ajdump/demo/PreAuthorizeOnClass.class
      public java.lang.String get();
         0: ldc           #7      // String EXECUTED
         2: areturn

## Cause

`PreAuthorizeAspect` matches `execution(* *(..)) && @annotation(PreAuthorize)`, that is, annotated methods only. The
aspects for the other three annotations do the same. `SecuredAspect` also has a pointcut for annotated types.
