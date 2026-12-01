package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.MaestroCerveceroApplication;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.BarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.EquipamientoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.LoteInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.TipoAjuste;
import com.github.heikyudev.maestrocervecero.persistence.entity.insumo.FormatoLupulo;
import com.github.heikyudev.maestrocervecero.persistence.entity.insumo.TipoLevadura;
import com.github.heikyudev.maestrocervecero.persistence.entity.insumo.TipoMalta;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EtapaLoteEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.LoteEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.ReservaInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.receta.UsoLupulo;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.UsuarioEntity;
import com.github.heikyudev.maestrocervecero.persistence.enums.Estado;
import com.github.heikyudev.maestrocervecero.persistence.enums.PrioridadPlanificacion;
import com.github.heikyudev.maestrocervecero.persistence.enums.TipoEtapa;
import com.github.heikyudev.maestrocervecero.persistence.enums.UnidadDeMedida;
import com.github.heikyudev.maestrocervecero.persistence.repository.usuario.IUsuarioRepository;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.barril.BarrilFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.barril.FabricanteBarrilFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.cliente.ClienteFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.equipamiento.FermentadorFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.equipamiento.MaceradorFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.equipamiento.MolinoFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.equipamiento.OllaHervorFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.ingreso_insumo.IngresoInsumoDirectoFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.ingreso_insumo.MotivoAjusteFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.insumo.LevaduraFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.insumo.LupuloFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.insumo.MaltaFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.lote.ConsumoInsumoFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.lote.LoteFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.lote.RegistrarEnvasadoLoteFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.planificacion_produccion.PlanificacionProduccionFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.proveedor.PresentacionComercialFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.receta.DetalleLevaduraFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.receta.DetalleLupuloFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.receta.DetalleMaltaFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.receta.RecetaFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.receta.VersionRecetaFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.ubicacion.LocalidadFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.ubicacion.PaisFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.ubicacion.ProvinciaFormDTO;
import com.github.heikyudev.maestrocervecero.service.implementation.usuario.UserDetailServiceImpl;
import com.github.heikyudev.maestrocervecero.service.interfaces.auditoria.IAuditLogService;
import com.github.heikyudev.maestrocervecero.service.interfaces.barril.IBarrilServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.barril.IFabricanteBarrilServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.cliente.IClienteServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.equipamiento.IFermentadorServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.equipamiento.IMaceradorServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.equipamiento.IMolinoServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.equipamiento.IOllaHervorServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.ingreso_insumo.IIngresoInsumoServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.ingreso_insumo.IMotivoAjusteServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.insumo.ILevaduraServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.insumo.ILupuloServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.insumo.IMaltaServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.lote.IConsumoInsumoServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.lote.IEnvasadoLoteServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.lote.ILoteServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.planificacion_produccion.IPlanificacionProduccionServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.proveedor.IPresentacionComercialServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.receta.IRecetaServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.ubicacion.ILocalidadServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.ubicacion.IPaisServicio;
import com.github.heikyudev.maestrocervecero.service.interfaces.ubicacion.IProvinciaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * Base común de los tests de integración.
 * <p>
 * Levanta la aplicación completa ({@code @SpringBootTest}) con el perfil {@code test}: la base PostgreSQL real
 * {@code maestrocervecero_test} con el esquema de Flyway, Hibernate en modo {@code validate}, Spring Security con CSRF,
 * los Controllers, los Services y los repositorios reales. Los pedidos HTTP se envían con {@link MockMvc}.
 * </p>
 * <p>
 * Aislamiento: cada test corre dentro de una transacción que se revierte al terminar ({@code @Transactional}), por lo
 * que la base queda igual que antes de la ejecución. Los Services participan de esa misma transacción, así que lo que
 * escribe un paso es visible para el siguiente dentro del mismo test. Los efectos que solo ocurren después de confirmar
 * una transacción (la bitácora de auditoría y la generación de planes de compra) no se disparan.
 * </p>
 * <p>
 * Dependencias externas reemplazadas: el envío de correo ({@link JavaMailSender}) y la bitácora de auditoría
 * ({@link IAuditLogService}, asíncrona, escribiría en otra transacción que no se revierte). Los procesos programados
 * (cierre de solicitudes de cotización y recordatorios de retiro de barriles) se demoran 24 horas para que no corran
 * durante los tests.
 * </p>
 * <p>
 * Las entidades se buscan solo en el paquete de persistencia de la aplicación: algunos tests unitarios declaran
 * entidades propias de prueba que no tienen tabla.
 * </p>
 */
@SpringBootTest(classes = {MaestroCerveceroApplication.class, IntegracionBase.ConfiguracionEntidades.class}, properties = {
        "cotizacion.cierre.demora-inicial-ms=86400000",
        "cotizacion.cierre.intervalo-ms=86400000",
        "retiro.recordatorio.demora-inicial-ms=86400000",
        "retiro.recordatorio.intervalo-ms=86400000"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class IntegracionBase {

    protected static final String SIN_PERMISOS = "No tiene permisos para realizar esta acción";
    protected static final String CLAVE_USUARIOS = "Clave-Integracion-1";

    // Receta y equipos de referencia: un lote de 100 L con una malta, un lúpulo de hervor y una levadura
    protected static final double VOLUMEN_LOTE = 100.0;
    protected static final double CAPACIDAD_BARRIL = 50.0;

    @MockitoBean
    protected JavaMailSender mailSender;

    @MockitoBean
    protected IAuditLogService auditLogService;

    @Autowired
    protected MockMvc mockMvc;

    @PersistenceContext
    protected EntityManager entityManager;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    private IUsuarioRepository usuarioRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private UserDetailServiceImpl userDetailService;

    @Autowired
    protected IPaisServicio paisServicio;
    @Autowired
    protected IProvinciaServicio provinciaServicio;
    @Autowired
    protected ILocalidadServicio localidadServicio;
    @Autowired
    protected IMaltaServicio maltaServicio;
    @Autowired
    protected ILupuloServicio lupuloServicio;
    @Autowired
    protected ILevaduraServicio levaduraServicio;
    @Autowired
    protected IRecetaServicio recetaServicio;
    @Autowired
    protected IPlanificacionProduccionServicio planificacionServicio;
    @Autowired
    protected IMolinoServicio molinoServicio;
    @Autowired
    protected IMaceradorServicio maceradorServicio;
    @Autowired
    protected IOllaHervorServicio ollaHervorServicio;
    @Autowired
    protected IFermentadorServicio fermentadorServicio;
    @Autowired
    protected IFabricanteBarrilServicio fabricanteBarrilServicio;
    @Autowired
    protected IBarrilServicio barrilServicio;
    @Autowired
    protected IClienteServicio clienteServicio;
    @Autowired
    protected IPresentacionComercialServicio presentacionComercialServicio;
    @Autowired
    protected IMotivoAjusteServicio motivoAjusteServicio;
    @Autowired
    protected IIngresoInsumoServicio ingresoInsumoServicio;
    @Autowired
    protected ILoteServicio loteServicio;
    @Autowired
    protected IConsumoInsumoServicio consumoInsumoServicio;
    @Autowired
    protected IEnvasadoLoteServicio envasadoLoteServicio;

    /** Limita la búsqueda de entidades JPA al paquete de entidades de la aplicación. */
    @TestConfiguration(proxyBeanMethods = false)
    @EntityScan("com.github.heikyudev.maestrocervecero.persistence.entity")
    static class ConfiguracionEntidades {
    }

    // ==================== Persistencia ====================

    /**
     * Envía a la base los cambios pendientes y vacía el contexto de persistencia: las lecturas posteriores reflejan lo
     * que quedó escrito en la base (dentro de la transacción del test), no las entidades en memoria.
     */
    protected void sincronizar() {
        entityManager.flush();
        entityManager.clear();
    }

    protected long contar(String sql, Object... parametros) {
        entityManager.flush();
        Long cantidad = jdbcTemplate.queryForObject(sql, Long.class, parametros);
        return cantidad == null ? 0 : cantidad;
    }

    // ==================== Usuarios ====================

    /**
     * Usuario autenticado con el rol indicado. El usuario se registra en la base y se carga con el mismo
     * {@code UserDetailsService} que usa el inicio de sesión, así que tiene el rol y los permisos reales.
     */
    protected RequestPostProcessor como(Rol rol) {
        String username = crearUsuario(rol);
        return user(userDetailService.loadUserByUsername(username));
    }

    /**
     * Registra un usuario activo con el rol indicado y la clave {@link #CLAVE_USUARIOS}. Si ya existe (por ejemplo, en una
     * base local reutilizada), le vuelve a asignar esa clave, el rol y el estado activo dentro de la transacción del test.
     */
    protected String crearUsuario(Rol rol) {
        String username = "it_" + rol.name().toLowerCase();
        UsuarioEntity existente = usuarioRepository.findUserEntityByUsername(username).orElse(null);
        if (existente != null) {
            existente.setPassword(passwordEncoder.encode(CLAVE_USUARIOS));
            existente.setRol(rol);
            existente.setEstado(Estado.ACTIVO);
            entityManager.flush();
        } else {
            usuarioRepository.save(UsuarioEntity.builder()
                    .username(username)
                    .password(passwordEncoder.encode(CLAVE_USUARIOS))
                    .nombre("Usuario")
                    .apellido("Integracion")
                    .correo(username + "@maestrocervecero.test")
                    .telefono("3510000000")
                    .rol(rol)
                    .estado(Estado.ACTIVO)
                    .build());
            entityManager.flush();
        }
        return username;
    }

    // ==================== Maestros ====================

    protected Long crearLocalidad() {
        Long idPais = paisServicio.altaPais(PaisFormDTO.builder().nombre("Pais Integracion").build()).getId();
        Long idProvincia = provinciaServicio.altaProvincia(ProvinciaFormDTO.builder()
                .nombre("Provincia Integracion").idPais(idPais).build()).getId();
        return localidadServicio.altaLocalidad(LocalidadFormDTO.builder()
                .nombre("Localidad Integracion").codigoPostal("5000").idProvincia(idProvincia).build()).getId();
    }

    protected Long crearMalta(String nombre) {
        return maltaServicio.altaMalta(MaltaFormDTO.builder()
                .nombre(nombre).tipo(TipoMalta.BASE).potencialExtracto(80).build()).getId();
    }

    protected Long crearLupulo(String nombre) {
        return lupuloServicio.altaLupulo(LupuloFormDTO.builder()
                .nombre(nombre).formato(FormatoLupulo.PELLET).aa(10.0).build()).getId();
    }

    protected Long crearLevadura(String nombre) {
        return levaduraServicio.altaLevadura(LevaduraFormDTO.builder()
                .nombre(nombre).tipo(TipoLevadura.ALE).cantidadCelulasPorGramo(10_000_000_000.0).build()).getId();
    }

    protected Long crearPresentacionComercial(String nombre, double cantidad, UnidadDeMedida unidad) {
        return presentacionComercialServicio.altaPresentacionComercial(PresentacionComercialFormDTO.builder()
                .nombre(nombre).cantidad(cantidad).unidadDeMedida(unidad).build()).getId();
    }

    protected Long crearMotivoAjuste(String nombre, TipoAjuste tipoAjuste) {
        return motivoAjusteServicio.altaMotivoAjuste(MotivoAjusteFormDTO.builder()
                .nombre(nombre).tipoAjuste(tipoAjuste).build()).getId();
    }

    /** Receta de 100 L con 20 kg de malta, 100 g de lúpulo de hervor (60 minutos) y 50 g de levadura. */
    protected Long crearReceta(String nombre, Long idMalta, Long idLupulo, Long idLevadura) {
        VersionRecetaFormDTO version = VersionRecetaFormDTO.builder()
                .nombre(nombre)
                .volumenBase(VOLUMEN_LOTE)
                .relacionDeEmpaste(3.0)
                .ogObjetivo(1.050)
                .fgObjetivo(1.010)
                .ibuObjetivo(30.0)
                .duracionMaceracion(60)
                .duracionHervido(60)
                .duracionFermentacion(7)
                .duracionMaduracion(7)
                .detallesMalta(List.of(DetalleMaltaFormDTO.builder().idMalta(idMalta).cantidad(20.0).build()))
                .detallesLupulo(List.of(DetalleLupuloFormDTO.builder()
                        .idLupulo(idLupulo).cantidad(100.0).uso(UsoLupulo.HERVOR).etapaDeUso(TipoEtapa.HERVIDO).tiempoDeHervor(60.0).build()))
                .detallesLevadura(List.of(DetalleLevaduraFormDTO.builder().idLevadura(idLevadura).cantidad(50.0).build()))
                .build();
        return recetaServicio.altaReceta(RecetaFormDTO.builder().version(version).build()).getId();
    }

    /** Planificación pendiente de 100 L que empieza hoy y termina en 30 días. */
    protected Long crearPlanificacion(Long idReceta) {
        return planificacionServicio.registrarPlanificacionProduccion(formularioPlanificacion(idReceta)).getId();
    }

    protected PlanificacionProduccionFormDTO formularioPlanificacion(Long idReceta) {
        return PlanificacionProduccionFormDTO.builder()
                .fechaInicioEstimada(LocalDate.now())
                .fechaFinalizacionEstimada(LocalDate.now().plusDays(30))
                .cantidadAProducir(VOLUMEN_LOTE)
                .prioridad(PrioridadPlanificacion.MEDIA)
                .idReceta(idReceta)
                .build();
    }

    protected Long crearMolino(int usosMaximos) {
        return molinoServicio.altaMolino(MolinoFormDTO.builder()
                .rendimientoMolienda(100.0).usosMaximosAntesMantenimiento(usosMaximos).build()).getId();
    }

    protected Long crearMacerador() {
        return maceradorServicio.altaMacerador(MaceradorFormDTO.builder()
                .capacidadTotal(600.0).capacidadUtil(500.0).espacioMuerto(5.0).eficienciaMaceracion(75.0)
                .usosMaximosAntesMantenimiento(50).build()).getId();
    }

    protected Long crearOllaHervor() {
        return ollaHervorServicio.altaOllaHervor(OllaHervorFormDTO.builder()
                .capacidadTotal(600.0).capacidadUtil(500.0).evaporacion(10.0).perdidaPorTrub(5.0)
                .usosMaximosAntesMantenimiento(50).build()).getId();
    }

    protected Long crearFermentador() {
        return fermentadorServicio.altaFermentador(FermentadorFormDTO.builder()
                .capacidadTotal(300.0).capacidadUtil(250.0).usosMaximosAntesMantenimiento(50).build()).getId();
    }

    protected Long crearBarril(String numeroSerie) {
        Long idFabricante = fabricanteBarrilServicio.altaFabricanteBarril(FabricanteBarrilFormDTO.builder()
                .nombre("Fabricante " + numeroSerie).build()).getId();
        return barrilServicio.altaBarril(BarrilFormDTO.builder()
                .numeroSerie(numeroSerie).capacidad(CAPACIDAD_BARRIL).usosMaximosAntesMantenimiento(50)
                .idFabricanteBarril(idFabricante).build()).getId();
    }

    protected Long crearCliente(Long idLocalidad) {
        return clienteServicio.altaCliente(ClienteFormDTO.builder()
                .nombre("Bar Integracion").telefono("3511234567").email("bar@integracion.test")
                .direccion("Calle Falsa 123").idLocalidad(idLocalidad).build()).getId();
    }

    /** Registra un ingreso directo de stock con el vencimiento indicado y devuelve el ID del lote de insumo resultante. */
    protected Long ingresarStock(Long idInsumo, String loteInsumo, double cantidad, LocalDate vencimiento) {
        ingresoInsumoServicio.registrarIngresoInsumoDirecto(IngresoInsumoDirectoFormDTO.builder()
                .idInsumo(idInsumo)
                .identificacionLoteProveedor(loteInsumo)
                .cantidadRecibida(cantidad)
                .costoUnitario(new BigDecimal("10.00"))
                .fechaIngreso(LocalDate.now())
                .fechaVencimiento(vencimiento)
                .build());
        return loteInsumoDe(idInsumo, loteInsumo).getId();
    }

    // ==================== Consultas ====================

    protected LoteInsumoEntity loteInsumoDe(Long idInsumo, String identificacion) {
        entityManager.flush();
        return entityManager.createQuery("SELECT l FROM LoteInsumoEntity l WHERE l.insumo.id = :idInsumo "
                        + "AND UPPER(l.identificacionLoteProveedor) = UPPER(:identificacion)", LoteInsumoEntity.class)
                .setParameter("idInsumo", idInsumo)
                .setParameter("identificacion", identificacion)
                .getSingleResult();
    }

    protected LoteInsumoEntity loteInsumo(Long id) {
        return entityManager.find(LoteInsumoEntity.class, id);
    }

    protected EquipamientoEntity equipamiento(Long id) {
        return entityManager.find(EquipamientoEntity.class, id);
    }

    protected BarrilEntity barril(Long id) {
        return entityManager.find(BarrilEntity.class, id);
    }

    protected LoteEntity lote(Long id) {
        return entityManager.find(LoteEntity.class, id);
    }

    protected EtapaLoteEntity etapa(Long idLote, TipoEtapa tipo) {
        return entityManager.createQuery("SELECT e FROM EtapaLoteEntity e WHERE e.lote.id = :idLote AND e.etapa = :tipo",
                        EtapaLoteEntity.class)
                .setParameter("idLote", idLote)
                .setParameter("tipo", tipo)
                .getSingleResult();
    }

    protected List<ReservaInsumoEntity> reservasDeEtapa(Long idLote, TipoEtapa tipo) {
        return entityManager.createQuery("SELECT r FROM ReservaInsumoEntity r WHERE r.etapaLote.lote.id = :idLote "
                        + "AND r.etapaLote.etapa = :tipo ORDER BY r.id", ReservaInsumoEntity.class)
                .setParameter("idLote", idLote)
                .setParameter("tipo", tipo)
                .getResultList();
    }

    protected List<ReservaInsumoEntity> reservasDelLote(Long idLote) {
        return entityManager.createQuery("SELECT r FROM ReservaInsumoEntity r WHERE r.etapaLote.lote.id = :idLote ORDER BY r.id",
                        ReservaInsumoEntity.class)
                .setParameter("idLote", idLote)
                .getResultList();
    }

    protected Long idLoteDePlanificacion(Long idPlanificacion) {
        entityManager.flush();
        return entityManager.createQuery("SELECT l.id FROM LoteEntity l WHERE l.planificacionProduccion.id = :id", Long.class)
                .setParameter("id", idPlanificacion)
                .getSingleResult();
    }

    /**
     * Mensajes de error del formulario que un Controller deja en los atributos flash al volver al formulario por
     * Post-Redirect-Get (errores de campo y generales).
     */
    protected static List<String> erroresFlash(MvcResult resultado, String atributoFormulario) {
        Object binding = resultado.getFlashMap().get(BindingResult.MODEL_KEY_PREFIX + atributoFormulario);
        if (!(binding instanceof BindingResult bindingResult)) {
            return List.of();
        }
        return bindingResult.getAllErrors().stream().map(ObjectError::getDefaultMessage).toList();
    }

    /** Fecha y hora actual al minuto, como la envía el formulario de envasado (sin segundos). */
    protected static LocalDateTime ahoraAlMinuto() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
    }

    /** Redondea a 4 decimales, la escala con la que el sistema guarda las cantidades. */
    protected static double redondear(double valor) {
        return Math.round(valor * 10_000.0) / 10_000.0;
    }

    // ==================== Escenario de producción ====================

    /**
     * Maestros y stock de un lote de producción: insumos con stock suficiente (la levadura en dos lotes de insumo, el
     * segundo con un vencimiento posterior), receta, planificación pendiente, los cuatro equipos y dos barriles.
     */
    protected EscenarioProduccion prepararEscenarioProduccion() {
        Long idMalta = crearMalta("Malta Pilsen Integracion");
        Long idLupulo = crearLupulo("Lupulo Cascade Integracion");
        Long idLevadura = crearLevadura("Levadura US-05 Integracion");
        LocalDate vencimiento = LocalDate.now().plusYears(1);
        Long idLoteMalta = ingresarStock(idMalta, "MAL-IT-1", 1000.0, vencimiento);
        Long idLoteLupulo = ingresarStock(idLupulo, "LUP-IT-1", 50_000.0, vencimiento);
        Long idLoteLevadura = ingresarStock(idLevadura, "LEV-IT-1", 5_000.0, vencimiento);
        Long idLoteLevaduraDirecta = ingresarStock(idLevadura, "LEV-IT-2", 5_000.0, vencimiento.plusMonths(6));
        Long idReceta = crearReceta("Golden Ale Integracion", idMalta, idLupulo, idLevadura);
        return new EscenarioProduccion(idMalta, idLupulo, idLevadura, idLoteMalta, idLoteLupulo, idLoteLevadura,
                idLoteLevaduraDirecta, idReceta, crearMolino(50), crearMacerador(), crearOllaHervor(), crearFermentador(),
                crearBarril("BAR-IT-1"), crearBarril("BAR-IT-2"));
    }

    protected LoteFormDTO formularioLote(EscenarioProduccion escenario, Long idPlanificacion) {
        return LoteFormDTO.builder()
                .volumenObjetivo(VOLUMEN_LOTE)
                .idPlanificacionProduccion(idPlanificacion)
                .idMolino(escenario.idMolino())
                .idMacerador(escenario.idMacerador())
                .idOllaHervor(escenario.idOllaHervor())
                .idFermentador(escenario.idFermentador())
                .build();
    }

    /**
     * Lleva un lote, directamente por los Services, hasta la etapa de Envasado con los dos barriles envasados (50 L en
     * cada uno), sin finalizar el envasado. Consume completas todas las reservas en sus etapas.
     *
     * @return El ID del lote.
     */
    protected Long producirLoteHastaEnvasado(EscenarioProduccion escenario) {
        Long idPlanificacion = crearPlanificacion(escenario.idReceta());
        Long idLote = loteServicio.registrarLote(formularioLote(escenario, idPlanificacion)).getId();
        loteServicio.iniciarLote(idLote);
        consumirReservasCompletas(idLote, TipoEtapa.MOLIENDA);
        loteServicio.finalizarMolienda(idLote);
        loteServicio.finalizarMaceracion(idLote);
        consumirReservasCompletas(idLote, TipoEtapa.HERVIDO);
        loteServicio.finalizarHervido(idLote);
        consumirReservasCompletas(idLote, TipoEtapa.FERMENTACION);
        loteServicio.finalizarFermentacion(idLote);
        loteServicio.finalizarMaduracion(idLote);
        Long idEtapaEnvasado = etapa(idLote, TipoEtapa.ENVASADO).getId();
        for (Long idBarril : List.of(escenario.idBarril1(), escenario.idBarril2())) {
            envasadoLoteServicio.registrarEnvasadoLote(idEtapaEnvasado, RegistrarEnvasadoLoteFormDTO.builder()
                    .idBarril(idBarril).cantidad(CAPACIDAD_BARRIL).fechaEnvasado(ahoraAlMinuto()).build());
        }
        return idLote;
    }

    private void consumirReservasCompletas(Long idLote, TipoEtapa tipo) {
        Long idEtapa = etapa(idLote, tipo).getId();
        for (ReservaInsumoEntity reserva : reservasDeEtapa(idLote, tipo)) {
            consumoInsumoServicio.registrarConsumoInsumoReservado(idEtapa, ConsumoInsumoFormDTO.builder()
                    .idInsumo(reserva.getLoteInsumo().getInsumo().getId())
                    .idLoteInsumo(reserva.getLoteInsumo().getId())
                    .cantidadConsumida(reserva.getCantidadPendiente())
                    .build());
        }
    }

    /** IDs de los maestros y del stock del escenario de producción. */
    protected record EscenarioProduccion(Long idMalta, Long idLupulo, Long idLevadura,
                                         Long idLoteMalta, Long idLoteLupulo, Long idLoteLevadura, Long idLoteLevaduraDirecta,
                                         Long idReceta, Long idMolino, Long idMacerador, Long idOllaHervor, Long idFermentador,
                                         Long idBarril1, Long idBarril2) {
    }
}
