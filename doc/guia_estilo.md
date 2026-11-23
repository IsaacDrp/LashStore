# Guía de estilo — Lash Store

Convenciones tomadas de la práctica del Módulo 7 (Spring MVC con Thymeleaf) y de la capa de
persistencia actual de `app/`. Hay que seguirlas al construir servicios, controladores y vistas.

## Nombres

- Dominio en español: entidades, campos, métodos de servicio y textos. Los tipos van sin acentos
  (`Categoria`) y los textos visibles con acentos (`"Catálogo de Categorías"`).
- Spring Data conserva su vocabulario en inglés: `findByActivoTrue()`, `findByNombre(...)`.
- Métodos de servicio con verbos de negocio: `obtenerTodas`, `obtenerActivas`, `buscarPorId`,
  `guardar`.
- Servicios como interfaz `XService` más implementación `XServiceImpl`.
- En el modelo de la vista, singular para el formulario y plural para la lista: `"marca"` / `"marcas"`.

## Servicios

```java
@Service
@RequiredArgsConstructor
public class MarcaServiceImpl implements MarcaService {

    private final MarcaRepository marcaRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Marca> buscarPorId(Integer id) {
        return marcaRepository.findById(id);
    }

    @Override
    @Transactional
    public Marca guardar(Marca marca) {
        return marcaRepository.save(marca);
    }
}
```

- Dependencias inyectadas por constructor con campos `final`, nunca `@Autowired` en el campo.
- `@Transactional(readOnly = true)` en lecturas y `@Transactional` en escrituras.
- Si un registro puede no existir, se devuelve `Optional`.

## Controladores

Patrón Post/Redirect/Get:

```java
@Controller
@RequestMapping("/marcas")
@RequiredArgsConstructor
public class MarcaController {

    private final MarcaService marcaService;

    @GetMapping
    public String listar(Model model) {
        if (!model.containsAttribute("marca")) {
            model.addAttribute("marca", new MarcaForm());
        }
        return prepararVista(model);
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("marca") MarcaForm marca,
                          BindingResult bindingResult,
                          Model model,
                          RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return prepararVista(model);
        }
        try {
            marcaService.guardar(marca);
            redirectAttributes.addFlashAttribute("success", "Marca '" + marca.getNombre() + "' guardada.");
            return "redirect:/marcas";
        } catch (DataIntegrityViolationException ex) {
            model.addAttribute("error", "Ya existe una marca con el nombre '" + marca.getNombre() + "'.");
            return prepararVista(model);
        }
    }

    private String prepararVista(Model model) {
        model.addAttribute("marcas", marcaService.obtenerTodas());
        model.addAttribute("activePage", "marcas");
        model.addAttribute("titulo", "Marcas - Lash Store");
        return "marcas/marcas";
    }
}
```

- Rutas con `/` inicial: `@RequestMapping("/recurso")`, `@GetMapping` para listar y
  `@PostMapping("/guardar")` para guardar.
- Si la validación falla, se vuelve a la misma vista con el formulario lleno. Si se guarda bien, se
  redirige con un mensaje flash.
- Las violaciones de unicidad (`DataIntegrityViolationException`) se muestran como un mensaje amable,
  no como una página de error.
- Claves de alerta fijas: `success`, `error`, `warning`, `info`.
- Cada vista recibe `activePage` (resalta el menú) y `titulo` (`<title>`), preparados en un solo
  método privado.

## Validación

- Las reglas de formulario van en DTOs (`MarcaForm`) con mensajes en español:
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
- Getters y setters escritos a mano, `equals` por id y `toString` mínimo. No se usa `@Data` en
  entidades.
- Javadoc de clase que referencia la tabla y el ADR correspondiente.

## Vistas Thymeleaf

- Una plantilla `plantillas/plantilla.html` con los fragmentos `head`, `header` (navbar y alertas),
  `footer` y `paginaScripts`, que se insertan con `th:replace="~{plantillas/plantilla :: header}"`.
- Bootstrap 5 con sus utilidades. Se evita el CSS propio salvo que haga falta.
- Formularios con `label for`, `th:field`, `is-invalid` más `invalid-feedback` en cada campo y
  `form-text` con la regla de negocio.
- Las plantillas llevan texto de ejemplo (`<td th:text="${m.id}">1</td>`) para que el HTML se vea bien
  abierto como archivo estático.
- Estados vacíos explícitos: una fila "No hay registros" y `—` en los campos opcionales vacíos.
- Las alertas se cierran solas a los 4 s con JS vanilla.

## Configuración y pruebas

- `ddl-auto: validate`: el DDL de `doc/` es la fuente de verdad.
- Las credenciales salen de variables de entorno y nunca se escriben en `application.yml`.
- Pruebas de integración contra MariaDB real, con `@DisplayName` en español.
