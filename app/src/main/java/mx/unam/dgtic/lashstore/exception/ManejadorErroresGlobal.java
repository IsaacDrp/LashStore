package mx.unam.dgtic.lashstore.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Manejo centralizado de excepciones REST para traducir errores de validación, dominio y BD
 * a respuestas {@link ErrorApiResponseDto} con códigos HTTP semánticos.
 */
@Slf4j
@RestControllerAdvice
public class ManejadorErroresGlobal {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private static final Pattern PREFIJO_CONEXION_MARIADB = Pattern.compile("^\\(conn=\\d+\\)\\s*");

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarValidacionCuerpo(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        Map<String, String> erroresCampo = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            String msg = mensajeSeguro(fe.getDefaultMessage(), "Valor inválido");
            erroresCampo.merge(fe.getField(), msg, (actual, nuevo) -> actual + "; " + nuevo);
        }
        for (ObjectError oe : ex.getBindingResult().getGlobalErrors()) {
            String msg = mensajeSeguro(oe.getDefaultMessage(), "Valor inválido");
            erroresCampo.merge(oe.getObjectName(), msg, (actual, nuevo) -> actual + "; " + nuevo);
        }

        String mensaje = "Error de validación en los datos enviados";
        log.warn("Validación fallida en {}: {}", request.getRequestURI(), erroresCampo);
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                mensaje,
                request,
                Collections.unmodifiableMap(erroresCampo)
        );
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarViolacionRestricciones(
            ConstraintViolationException ex,
            HttpServletRequest request) {
        Map<String, String> erroresCampo = new LinkedHashMap<>();
        for (ConstraintViolation<?> violacion : ex.getConstraintViolations()) {
            String campo = violacion.getPropertyPath() != null
                    ? violacion.getPropertyPath().toString()
                    : "parametro";
            String msg = mensajeSeguro(violacion.getMessage(), "Valor inválido");
            erroresCampo.merge(campo, msg, (actual, nuevo) -> actual + "; " + nuevo);
        }

        String mensaje = "Error de validación en los parámetros de la solicitud";
        log.warn("Restricción de validación incumplida en {}: {}", request.getRequestURI(), erroresCampo);
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                mensaje,
                request,
                Collections.unmodifiableMap(erroresCampo)
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarCuerpoNoLegible(
            HttpMessageNotReadableException ex,
            HttpServletRequest request) {
        String mensaje = "El cuerpo de la solicitud JSON tiene un formato inválido o está incompleto";
        log.warn("JSON no legible en {}: {}", request.getRequestURI(), ex.getMessage());
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje, request, Map.of());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarParametroFaltante(
            MissingServletRequestParameterException ex,
            HttpServletRequest request) {
        String mensaje = "Falta el parámetro obligatorio '" + ex.getParameterName() + "'";
        log.warn("Parámetro faltante en {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje, request, Map.of());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarParteMultipartFaltante(
            MissingServletRequestPartException ex,
            HttpServletRequest request) {
        String mensaje = "Falta la parte obligatoria '" + ex.getRequestPartName() + "' en la solicitud multipart";
        log.warn("Parte multipart faltante en {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje, request, Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarTipoParametroInvalido(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request) {
        String mensaje = "El parámetro '" + ex.getName() + "' tiene un tipo de dato inválido";
        log.warn("Tipo de parámetro inválido en {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje, request, Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarArchivoDemasiadoGrande(
            MaxUploadSizeExceededException ex,
            HttpServletRequest request) {
        String mensaje = "El archivo o la solicitud excede el tamaño máximo permitido";
        log.warn("Tamaño máximo de carga excedido en {}: {}", request.getRequestURI(), ex.getMessage());
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje, request, Map.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarArgumentoInvalido(
            IllegalArgumentException ex,
            HttpServletRequest request) {
        String mensaje = mensajeSeguro(ex.getMessage(), "Argumento inválido en la solicitud");
        log.warn("Argumento inválido en {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje, request, Map.of());
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarRecursoNoEncontrado(
            RecursoNoEncontradoException ex,
            HttpServletRequest request) {
        String mensaje = mensajeSeguro(ex.getMessage(), "Recurso no encontrado");
        log.warn("Recurso no encontrado en {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.NOT_FOUND, mensaje, request, Map.of());
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarReglaNegocio(
            ReglaNegocioException ex,
            HttpServletRequest request) {
        String mensaje = mensajeSeguro(ex.getMessage(), "Operación rechazada por regla de negocio");
        log.warn("Regla de negocio violada en {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.CONFLICT, mensaje, request, Map.of());
    }

    @ExceptionHandler({DataIntegrityViolationException.class, UncategorizedSQLException.class})
    public ResponseEntity<ErrorApiResponseDto> manejarIntegridadBaseDatos(
            RuntimeException ex,
            HttpServletRequest request) {
        String mensaje = extraerMensajeIntegridad(ex);
        log.warn("Conflicto de integridad en BD para {}: {}", request.getRequestURI(), mensaje);
        return construirRespuesta(HttpStatus.CONFLICT, mensaje, request, Map.of());
    }

    @ExceptionHandler(JpaSystemException.class)
    public ResponseEntity<ErrorApiResponseDto> manejarJpaSystemException(
            JpaSystemException ex,
            HttpServletRequest request) {
        SQLException triggerEx = buscarTriggerSql45000(ex);
        if (triggerEx != null) {
            String mensaje = limpiarMensajeMariaDb(triggerEx.getMessage());
            log.warn("Trigger SQLSTATE 45000 activado en {}: {}", request.getRequestURI(), mensaje);
            return construirRespuesta(HttpStatus.CONFLICT, mensaje, request, Map.of());
        }
        log.error("Error inesperado de persistencia JPA en {}", request.getRequestURI(), ex);
        return construirRespuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno en el servicio de persistencia",
                request,
                Map.of()
        );
    }

    private ResponseEntity<ErrorApiResponseDto> construirRespuesta(
            HttpStatus status,
            String mensaje,
            HttpServletRequest request,
            Map<String, String> erroresCampo) {
        ErrorApiResponseDto cuerpo = new ErrorApiResponseDto(
                LocalDateTime.now(ZONA_MEXICO),
                status.value(),
                status.getReasonPhrase(),
                mensaje,
                request.getRequestURI(),
                erroresCampo
        );
        return ResponseEntity.status(status).body(cuerpo);
    }

    private static String extraerMensajeIntegridad(Throwable ex) {
        SQLException triggerEx = buscarTriggerSql45000(ex);
        if (triggerEx != null) {
            return limpiarMensajeMariaDb(triggerEx.getMessage());
        }

        SQLException sqlEx = buscarPrimerSqlException(ex);
        if (sqlEx != null) {
            String traducido = traducirCodigoSql(sqlEx.getErrorCode(), sqlEx.getMessage());
            if (traducido != null) {
                return traducido;
            }
        }

        String mensajeCausa = obtenerMensajeMasEspecifico(ex);
        String traducidoPorTexto = traducirCodigoSql(0, mensajeCausa);
        if (traducidoPorTexto != null) {
            return traducidoPorTexto;
        }

        return "Conflicto de integridad con los datos registrados en la base de datos";
    }

    private static SQLException buscarTriggerSql45000(Throwable raiz) {
        Set<Throwable> visitados = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable actual = raiz;
        while (actual != null && visitados.add(actual)) {
            if (actual instanceof SQLException sqlEx
                    && ("45000".equals(sqlEx.getSQLState()) || sqlEx.getErrorCode() == 1644)) {
                return sqlEx;
            }
            actual = actual.getCause();
        }
        return null;
    }

    private static SQLException buscarPrimerSqlException(Throwable raiz) {
        Set<Throwable> visitados = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable actual = raiz;
        while (actual != null && visitados.add(actual)) {
            if (actual instanceof SQLException sqlEx) {
                return sqlEx;
            }
            actual = actual.getCause();
        }
        return null;
    }

    private static String obtenerMensajeMasEspecifico(Throwable raiz) {
        Set<Throwable> visitados = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable actual = raiz;
        Throwable masEspecifica = raiz;
        while (actual != null && visitados.add(actual)) {
            masEspecifica = actual;
            actual = actual.getCause();
        }
        return masEspecifica != null ? masEspecifica.getMessage() : null;
    }

    private static String traducirCodigoSql(int codigoError, String mensajeRaw) {
        String texto = mensajeRaw == null ? "" : mensajeRaw.toLowerCase(Locale.ROOT);
        if (codigoError == 1062 || texto.contains("duplicate entry")) {
            return "Ya existe un registro con los mismos datos únicos";
        }
        if (codigoError == 1451 || codigoError == 1452 || texto.contains("foreign key constraint")) {
            return "No se puede completar la operación porque el registro está relacionado o referencia un elemento inexistente";
        }
        if (codigoError == 1048 || texto.contains("cannot be null")) {
            return "Falta un campo obligatorio requerido por la base de datos";
        }
        if (codigoError == 4025 || codigoError == 3819 || texto.contains("constraint failed")) {
            return "Los datos incumplen una restricción de integridad en la base de datos";
        }
        return null;
    }

    private static String limpiarMensajeMariaDb(String mensajeRaw) {
        if (mensajeRaw == null || mensajeRaw.isBlank()) {
            return "Operación rechazada por regla de integridad en la base de datos";
        }
        String limpio = PREFIJO_CONEXION_MARIADB.matcher(mensajeRaw.trim()).replaceFirst("").trim();
        return limpio.isEmpty()
                ? "Operación rechazada por regla de integridad en la base de datos"
                : limpio;
    }

    private static String mensajeSeguro(String mensaje, String respaldo) {
        return (mensaje == null || mensaje.isBlank()) ? respaldo : mensaje;
    }
}
