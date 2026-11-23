package mx.unam.dgtic.lashstore.soporte;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Prueba de integración contra MariaDB real: perfil {@code test} (base {@code lash_store_test}) con el DDL
 * reinstalado una vez por contexto mediante {@link InstalarDdlInitializer}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@ActiveProfiles("test")
@ContextConfiguration(initializers = InstalarDdlInitializer.class)
public @interface PruebaIntegracionMariaDb {
}
