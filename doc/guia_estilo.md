# Guía de estilo — Lash Store

Convenciones de diseño para la capa de persistencia actual de `app/` y la exposición mediante una
**API REST con DTOs** en Spring Web MVC. Hay que seguirlas al construir servicios, controladores REST y DTOs.

## Nombres

- Dominio en español: entidades, DTOs, campos, métodos de servicio y mensajes de validación. Los tipos van sin acentos
  (`Categoria`, `MarcaDto`) y los mensajes visibles con acentos (`"El nombre de la marca es obligatorio"`).
- Spring Data conserva su vocabulario en inglés: `findByActivoTrue()`, `findByNombre(...)`.
- Métodos de servicio con verbos de negocio: `obtenerTodas`, `obtenerActivas`, `buscarPorId`,
  `guardar`, `actualizar`, `eliminar`.
- Servicios como interfaz `XService` más implementación `XServiceImpl`.
- Recursos REST en plural y minúsculas bajo el prefijo `/api`: `/api/marcas`, `/api/categorias`, `/api/productos`.

## Servicios

```java
@Service
@RequiredArgsConstructor
public class MarcaServiceImpl implements MarcaService {

    private final MarcaRepository marcaRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<MarcaDto> buscarPorId(Integer id) {
        return marcaRepository.findById(id).map(this::aDto);
    }

    @Override
    @Transactional
    public MarcaDto guardar(MarcaDto dto) {
        Marca entidad = aEntidad(dto);
        return aDto(marcaRepository.save(entidad));
    }
}
```

- Dependencias inyectadas por constructor con campos `final` y `@RequiredArgsConstructor` de Lombok (y `@Slf4j` para logging), nunca `@Autowired` en el campo.
- `@Transactional(readOnly = true)` en lecturas y `@Transactional` en escrituras.
- La capa de servicio o mapeo traduce entre entidades JPA y DTOs para no exponer directamente las entidades del dominio en la API.
- Si un registro puede no existir en consultas puntuales, se devuelve `Optional` o se lanza una excepción de recurso no encontrado traducida a `404 Not Found`.

## Controladores REST

```java
@RestController
@RequestMapping("/api/marcas")
@RequiredArgsConstructor
public class MarcaRestController {

    private final MarcaService marcaService;

    @GetMapping
    public ResponseEntity<List<MarcaDto>> listar() {
        return ResponseEntity.ok(marcaService.obtenerTodas());
    }

    @GetMapping("/{id}")
    public ResponseEntity<MarcaDto> obtenerPorId(@PathVariable Integer id) {
        return marcaService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<MarcaDto> crear(@Valid @RequestBody MarcaDto marcaDto) {
        MarcaDto creada = marcaService.guardar(marcaDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @PutMapping("/{id}")
    public ResponseEntity<MarcaDto> actualizar(@PathVariable Integer id,
                                               @Valid @RequestBody MarcaDto marcaDto) {
        return ResponseEntity.ok(marcaService.actualizar(id, marcaDto));
    }
}
```

- Se utiliza `@RestController` con rutas base en plural (`@RequestMapping("/api/recurso")`), consumiendo y produciendo `application/json`.
- Verbos y códigos de estado HTTP semánticos con `ResponseEntity`:
  - `GET /api/recurso` y `GET /api/recurso/{id}` → `200 OK` (o `404 Not Found` si no existe).
  - `POST /api/recurso` → `201 Created` con el DTO creado en el cuerpo.
  - `PUT /api/recurso/{id}` / `PATCH /api/recurso/{id}` → `200 OK`.
  - `DELETE /api/recurso/{id}` (baja lógica `activo = false`) → `204 No Content`.
- Manejo centralizado de errores con `@RestControllerAdvice`:
  - Errores de validación (`MethodArgumentNotValidException`) devuelven `400 Bad Request` con el detalle de campos y mensajes en español.
  - Violaciones de unicidad o integridad (`DataIntegrityViolationException`) devuelven `409 Conflict` con un mensaje claro de negocio.
  - Recursos inexistentes devuelven `404 Not Found`.

## DTOs y Validación

- La API nunca recibe ni devuelve entidades JPA directamente; toda entrada y salida usa DTOs implementados como **`record` de Java 21** (`MarcaDto`, o separados en `MarcaRequestDto` / `MarcaResponseDto` cuando la operación lo requiera), sin Lombok.
- Las reglas de validación de entrada van en los DTOs con anotaciones de `Jakarta Bean Validation` y mensajes en español:
  `@NotBlank(message = "El nombre de la marca es obligatorio")`.
- Los límites coinciden con el DDL: si la columna es `VARCHAR(50)`, la regla es `@Size(max = 50)`.
- Para campos opcionales con formato, la regex también acepta vacío: `^$|^[0-9+\-\s()]{7,20}$`.
- Las entidades JPA conservan solo las restricciones estructurales (`@NotNull`, `@Size(max)`).

## Entidades JPA

- Mapeo explícito: `@Table(name)` y `@Column(name, nullable, length)` en todos los campos.
- La PK se llama `id` en Java y se mapea a `id_<tabla>`.
- Tipos envoltorio (`Integer`, `Boolean`) en lugar de primitivos.
- Valores por defecto en Java con `@DynamicInsert`, para que apliquen los `DEFAULT` de la BD.
- Borrado lógico con `activo`.
- Lombok selectivo: `@Getter` y `@Setter` en entidades mutables (con `@Setter(AccessLevel.NONE)` en columnas generadas o de solo lectura, y solo `@Getter` + `@NoArgsConstructor(access = AccessLevel.PROTECTED)` en vistas `@Immutable`). `equals` por `id`, `hashCode` constante por clase y `toString` mínimo se escriben a mano. **Prohibido** usar `@Data`, `@EqualsAndHashCode`, `@ToString` sin filtro o `@Builder` en entidades.
- Javadoc de clase que referencia la tabla y el ADR correspondiente.

## Configuración y pruebas

- `ddl-auto: validate`: el DDL de `doc/` es la fuente de verdad.
- Las credenciales salen de variables de entorno y nunca se escriben en `application.yml`.
- Pruebas de integración contra MariaDB real y pruebas de endpoints REST (`MockMvc` / `WebTestClient`), con `@DisplayName` en español.
