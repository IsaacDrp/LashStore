package mx.unam.dgtic.lashstore.soporte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Prueba unitaria (sin BD) del divisor de sentencias sobre el DDL vigente. */
@Order(0)
@DisplayName("Divisor de sentencias del DDL")
class ScriptDdlMariaDbTest {

    private static long contar(List<String> sentencias, String prefijo) {
        return sentencias.stream().filter(s -> s.startsWith(prefijo)).count();
    }

    @Test
    @DisplayName("Reconoce 24 tablas, 1 vista, 9 triggers y el bloque BEGIN NOT ATOMIC de doc/IADRP_DDL.sql")
    void divideDdlVigente() throws Exception {
        List<String> sentencias = ScriptDdlMariaDb.dividir(Files.readString(Path.of("../doc/IADRP_DDL.sql")));

        assertThat(contar(sentencias, "CREATE TABLE")).isEqualTo(24);
        assertThat(contar(sentencias, "CREATE OR REPLACE VIEW")).isEqualTo(1);
        assertThat(contar(sentencias, "CREATE TRIGGER")).isEqualTo(9);
        assertThat(contar(sentencias, "BEGIN NOT ATOMIC")).isEqualTo(1);
        assertThat(sentencias).noneMatch(s -> s.startsWith("DELIMITER"));
        assertThat(sentencias).filteredOn(s -> s.startsWith("CREATE TRIGGER")).allMatch(s -> s.endsWith("END"));
    }

    @Test
    @DisplayName("Respeta DELIMITER personalizado y vuelve a ';'")
    void delimitadorPersonalizado() {
        String script = """
                SELECT 1;
                DELIMITER //
                CREATE TRIGGER t BEFORE INSERT ON x FOR EACH ROW
                BEGIN
                    SET NEW.a = 1;
                END //
                DELIMITER ;
                -- comentario
                SELECT 2;
                """;
        assertThat(ScriptDdlMariaDb.dividir(script)).hasSize(3)
                .element(1).asString().contains("SET NEW.a = 1;").endsWith("END");
    }
}
