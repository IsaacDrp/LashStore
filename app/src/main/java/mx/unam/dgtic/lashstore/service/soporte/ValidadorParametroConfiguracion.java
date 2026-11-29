package mx.unam.dgtic.lashstore.service.soporte;

import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Valida valores de {@code configuracion_sistema} frente a su {@code editable_en_vista},
 * {@code tipo_dato} y {@code rango_valido} definidos en {@code doc/IADRP_DDL.sql} (RF-03, BR-01).
 */
@Component
public class ValidadorParametroConfiguracion {

    private static final Pattern PATRON_RANGO_ENTERO = Pattern.compile("^(-?\\d+)\\.\\.(-?\\d+)");
    private static final Pattern PATRON_RANGO_DECIMAL = Pattern.compile("^(-?\\d+(?:\\.\\d+)?)\\.\\.(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern PATRON_LONGITUD = Pattern.compile("^LONGITUD\\s+(\\d+)\\.\\.(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATRON_PARENTESIS = Pattern.compile("\\(([^)]+)\\)");
    private static final Pattern PATRON_HORA_24H = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final Pattern PATRON_RANGO_HORA = Pattern.compile("^(\\d{2}:\\d{2})\\.\\.(\\d{2}:\\d{2})$");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    public String validarYNormalizar(
            String clave,
            String tipoDato,
            String rangoValido,
            boolean editableEnVista,
            String nuevoValorRaw) {
        if (!editableEnVista) {
            throw new ReglaNegocioException(
                    "El parámetro '" + clave + "' es una invariante operativa y no puede modificarse en vista");
        }
        if (nuevoValorRaw == null) {
            throw new IllegalArgumentException("El valor del parámetro '" + clave + "' es obligatorio");
        }

        String tipoNormalizado = tipoDato == null ? "STRING" : tipoDato.trim().toUpperCase(Locale.ROOT);
        String rango = rangoValido == null ? "NO_VACIO" : rangoValido.trim();
        String valor = nuevoValorRaw.trim();

        return switch (tipoNormalizado) {
            case "INT" -> validarEntero(clave, valor, rango);
            case "DECIMAL" -> validarDecimal(clave, valor, rango);
            case "BOOLEAN" -> validarBooleano(clave, valor, rango);
            case "TIME" -> validarHora(clave, valor, rango);
            case "CRON" -> validarCron(clave, valor);
            case "STRING" -> validarCadena(clave, valor, rango);
            default -> throw new IllegalArgumentException("Tipo de dato no soportado: " + tipoNormalizado);
        };
    }

    private String validarEntero(String clave, String valor, String rango) {
        if (valor.isEmpty()) {
            throw new IllegalArgumentException("El valor entero para '" + clave + "' es obligatorio");
        }
        int numero;
        try {
            numero = Integer.parseInt(valor);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("El parámetro '" + clave + "' requiere un número entero válido");
        }
        Matcher matcher = PATRON_RANGO_ENTERO.matcher(rango);
        if (matcher.find()) {
            int minimo = Integer.parseInt(matcher.group(1));
            int maximo = Integer.parseInt(matcher.group(2));
            if (numero < minimo || numero > maximo) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' debe estar en el rango " + minimo + ".." + maximo);
            }
        }
        return Integer.toString(numero);
    }

    private String validarDecimal(String clave, String valor, String rango) {
        if (valor.isEmpty()) {
            throw new IllegalArgumentException("El valor decimal para '" + clave + "' es obligatorio");
        }
        BigDecimal numero;
        try {
            numero = new BigDecimal(valor);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("El parámetro '" + clave + "' requiere un número decimal válido");
        }
        if (numero.scale() > 2) {
            throw new IllegalArgumentException("El parámetro '" + clave + "' admite máximo 2 decimales");
        }
        Matcher matcher = PATRON_RANGO_DECIMAL.matcher(rango);
        if (matcher.find()) {
            BigDecimal minimo = new BigDecimal(matcher.group(1));
            BigDecimal maximo = new BigDecimal(matcher.group(2));
            if (numero.compareTo(minimo) < 0 || numero.compareTo(maximo) > 0) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' debe estar en el rango " + minimo + ".." + maximo);
            }
        }
        return numero.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String validarBooleano(String clave, String valor, String rango) {
        String upper = valor.toUpperCase(Locale.ROOT);
        if (!"TRUE".equals(upper) && !"FALSE".equals(upper)) {
            throw new IllegalArgumentException("El parámetro '" + clave + "' solo acepta TRUE o FALSE");
        }
        if (!rango.isEmpty()) {
            List<String> permitidos = Arrays.stream(rango.split(","))
                    .map(s -> s.trim().toUpperCase(Locale.ROOT))
                    .filter(s -> !s.isEmpty())
                    .toList();
            if (!permitidos.isEmpty() && !permitidos.contains(upper)) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' solo permite los valores: " + String.join(", ", permitidos));
            }
        }
        return upper;
    }

    private String validarHora(String clave, String valor, String rango) {
        if (!PATRON_HORA_24H.matcher(valor).matches()) {
            throw new IllegalArgumentException(
                    "El parámetro '" + clave + "' debe tener formato de 24 horas HH:mm (ejemplo: 21:00)");
        }
        LocalTime hora;
        try {
            hora = LocalTime.parse(valor, FORMATO_HORA);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("La hora '" + valor + "' para '" + clave + "' es inválida");
        }
        Matcher matcher = PATRON_RANGO_HORA.matcher(rango);
        if (matcher.matches()) {
            LocalTime minimo = LocalTime.parse(matcher.group(1), FORMATO_HORA);
            LocalTime maximo = LocalTime.parse(matcher.group(2), FORMATO_HORA);
            if (hora.isBefore(minimo) || hora.isAfter(maximo)) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' debe estar entre " + minimo + " y " + maximo);
            }
        }
        return valor;
    }

    private String validarCron(String clave, String valor) {
        if (valor.isEmpty()) {
            throw new IllegalArgumentException("La expresión cron para '" + clave + "' es obligatoria");
        }
        String normalizado = valor.replaceAll("\\s+", " ");
        String[] campos = normalizado.split(" ");
        if (campos.length != 6) {
            throw new IllegalArgumentException(
                    "La expresión cron '" + valor + "' debe tener exactamente 6 campos (segundo minuto hora día-mes mes día-semana)");
        }
        try {
            CronExpression.parse(normalizado);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("La expresión cron '" + valor + "' es inválida: " + ex.getMessage());
        }
        return normalizado;
    }

    private String validarCadena(String clave, String valor, String rango) {
        if (valor.isEmpty()) {
            throw new IllegalArgumentException("El valor del parámetro '" + clave + "' no puede estar vacío");
        }

        Matcher longitudMatcher = PATRON_LONGITUD.matcher(rango);
        if (longitudMatcher.matches()) {
            int minLen = Integer.parseInt(longitudMatcher.group(1));
            int maxLen = Integer.parseInt(longitudMatcher.group(2));
            if (valor.length() < minLen || valor.length() > maxLen) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' debe tener entre " + minLen + " y " + maxLen + " caracteres");
            }
            return valor;
        }

        String rangoUpper = rango.toUpperCase(Locale.ROOT);
        if (rangoUpper.startsWith("ISO_4217")) {
            String upper = valor.toUpperCase(Locale.ROOT);
            List<String> permitidos = extraerListaParentesis(rango);
            if (!permitidos.isEmpty() && !permitidos.contains(upper)) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' solo permite código(s) ISO 4217: " + String.join(", ", permitidos));
            }
            if (upper.length() != 3) {
                throw new IllegalArgumentException("El código ISO 4217 de '" + clave + "' debe tener 3 caracteres");
            }
            return upper;
        }

        if (rangoUpper.startsWith("IANA_TZ")) {
            try {
                ZoneId.of(valor);
            } catch (DateTimeException ex) {
                throw new IllegalArgumentException("La zona horaria IANA '" + valor + "' es inválida");
            }
            List<String> permitidos = extraerListaParentesis(rango);
            if (!permitidos.isEmpty() && !permitidos.contains(valor)) {
                throw new IllegalArgumentException(
                        "El parámetro '" + clave + "' solo permite zona(s) horaria(s): " + String.join(", ", permitidos));
            }
            return valor;
        }

        return valor;
    }

    private static List<String> extraerListaParentesis(String rango) {
        Matcher matcher = PATRON_PARENTESIS.matcher(rango);
        if (!matcher.find()) {
            return List.of();
        }
        return Arrays.stream(matcher.group(1).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
