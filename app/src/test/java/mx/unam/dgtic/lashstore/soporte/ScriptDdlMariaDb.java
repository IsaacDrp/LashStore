package mx.unam.dgtic.lashstore.soporte;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ejecuta {@code IADRP_DDL.sql} por JDBC sin depender del cliente {@code mariadb}.
 * <p>Interpreta la directiva {@code DELIMITER} del cliente de línea de comandos (necesaria para los
 * triggers y el bloque {@code BEGIN NOT ATOMIC}) y permite reescribir el nombre de la base de datos para
 * instalar el esquema en una base de pruebas sin tocar {@code lash_store}.
 */
public final class ScriptDdlMariaDb {

    private static final Pattern DIRECTIVA_DELIMITER = Pattern.compile("^\\s*DELIMITER\\s+(\\S+)\\s*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NOMBRE_BD_ORIGINAL = Pattern.compile("\\blash_store\\b");

    private ScriptDdlMariaDb() {
    }

    /** Divide el script en sentencias respetando los cambios de {@code DELIMITER}. */
    public static List<String> dividir(String script) {
        List<String> sentencias = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        String delimitador = ";";
        for (String linea : script.split("\\R")) {
            Matcher directiva = DIRECTIVA_DELIMITER.matcher(linea);
            if (directiva.matches()) {
                delimitador = directiva.group(1);
                continue;
            }
            String recortada = linea.strip();
            if (actual.isEmpty() && (recortada.isEmpty() || recortada.startsWith("--"))) {
                continue;
            }
            if (recortada.endsWith(delimitador)) {
                actual.append(linea, 0, linea.lastIndexOf(delimitador));
                String sentencia = actual.toString().strip();
                if (!sentencia.isEmpty()) {
                    sentencias.add(sentencia);
                }
                actual.setLength(0);
            } else {
                actual.append(linea).append('\n');
            }
        }
        if (!actual.toString().isBlank()) {
            throw new IllegalStateException("El script termina con una sentencia sin delimitador '" + delimitador
                    + "': " + actual.toString().strip());
        }
        return sentencias;
    }

    /**
     * Lee el script, sustituye {@code lash_store} por {@code nombreBd} y lo ejecuta sentencia por sentencia.
     *
     * @return número de sentencias ejecutadas
     */
    public static int instalar(Connection conexion, Path script, String nombreBd) throws IOException, SQLException {
        String contenido = Files.readString(script, StandardCharsets.UTF_8);
        contenido = NOMBRE_BD_ORIGINAL.matcher(contenido).replaceAll(Matcher.quoteReplacement(nombreBd));
        List<String> sentencias = dividir(contenido);
        try (Statement st = conexion.createStatement()) {
            for (int i = 0; i < sentencias.size(); i++) {
                try {
                    st.execute(sentencias.get(i));
                } catch (SQLException e) {
                    throw new SQLException("Falló la sentencia " + (i + 1) + " del DDL: " + e.getMessage()
                            + "\n" + sentencias.get(i), e.getSQLState(), e.getErrorCode(), e);
                }
            }
        }
        return sentencias.size();
    }
}
