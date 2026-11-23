package mx.unam.dgtic.lashstore.soporte;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;

/**
 * Reinstala el esquema desde {@code doc/IADRP_DDL.sql} en la base de pruebas antes de crear el contexto de
 * Spring, de modo que Hibernate ({@code ddl-auto=validate}) y los repositorios trabajen sobre una instalación
 * limpia. Se niega a operar sobre una base cuyo nombre no termine en {@code _test}, porque el DDL ejecuta
 * {@code DROP DATABASE}.
 */
public class InstalarDdlInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static volatile int sentenciasEjecutadas;

    /** Sentencias del DDL ejecutadas en la última instalación (0 si aún no se instala). */
    public static int sentenciasEjecutadas() {
        return sentenciasEjecutadas;
    }

    @Override
    public void initialize(ConfigurableApplicationContext contexto) {
        Environment env = contexto.getEnvironment();
        String nombreBd = env.getRequiredProperty("lashstore.db.name");
        if (!nombreBd.endsWith("_test")) {
            throw new IllegalStateException("La prueba de humo reinstala la base con DROP DATABASE; se rechaza "
                    + "operar sobre '" + nombreBd + "'. Usa una base cuyo nombre termine en _test.");
        }
        Path ddl = Path.of(env.getRequiredProperty("lashstore.test.ddl-path"));
        if (!Files.isRegularFile(ddl)) {
            throw new IllegalStateException("No se encontró el DDL en " + ddl.toAbsolutePath());
        }
        // Conexión al servidor sin base seleccionada: el script hace DROP/CREATE DATABASE y USE.
        String url = "jdbc:mariadb://" + env.getRequiredProperty("lashstore.db.host") + ":"
                + env.getRequiredProperty("lashstore.db.port") + "/?timezone=America/Mexico_City";
        try (Connection cn = DriverManager.getConnection(url, env.getProperty("spring.datasource.username"),
                env.getProperty("spring.datasource.password"))) {
            sentenciasEjecutadas = ScriptDdlMariaDb.instalar(cn, ddl, nombreBd);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo instalar " + ddl + " en " + nombreBd + ": " + e.getMessage(), e);
        }
    }
}
