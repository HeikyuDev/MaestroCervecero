package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.persistence.entity.insumo.MaltaEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.insumo.TipoMalta;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import com.github.heikyudev.maestrocervecero.persistence.enums.Estado;
import com.github.heikyudev.maestrocervecero.persistence.enums.UnidadDeMedida;
import com.github.heikyudev.maestrocervecero.util.persistencia.GuardadoUnico;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Infraestructura: el esquema que crea Flyway coincide con las entidades (Hibernate en modo validate), los datos
 * iniciales existen y los índices únicos parciales rigen solo entre los registros activos.
 */
class InfraestructuraIntegracionTest extends IntegracionBase {

    private static final String URL_MALTAS = "/insumos/maltas";
    private static final String NOMBRE = "Malta Unicidad Integracion";
    private static final String SQL_MALTAS_POR_ESTADO =
            "SELECT COUNT(*) FROM insumo WHERE tipo_insumo = 'MaltaEntity' AND lower(nombre) = lower(?) AND estado = ?";

    @Test
    @DisplayName("CP-INT-INF-01: el contexto arranca con todas las migraciones de Flyway aplicadas con éxito y Hibernate valida el esquema")
    void contexto_debeArrancarConElEsquemaDeFlyway() throws Exception {
        List<Map<String, Object>> migraciones = jdbcTemplate.queryForList(
                "SELECT version, success FROM flyway_schema_history WHERE version IS NOT NULL");

        int archivosDeMigracion = new PathMatchingResourcePatternResolver()
                .getResources("classpath:db/migration/V*__*.sql").length;

        assertThat(archivosDeMigracion).isPositive();
        assertThat(migraciones).hasSize(archivosDeMigracion);
        assertThat(migraciones).allSatisfy(migracion -> assertThat(migracion.get("success")).isEqualTo(true));
    }

    @Test
    @DisplayName("CP-INT-INF-02: las migraciones crean una única fila, con id 1, de cada configuración singleton (producción, compras y distribución)")
    void datosIniciales_debenCrearLasConfiguracionesSingleton() {
        for (String tabla : List.of("configuracion_produccion", "configuracion_compras", "configuracion_distribucion")) {
            assertThat(contar("SELECT COUNT(*) FROM " + tabla)).as(tabla).isEqualTo(1);
            assertThat(contar("SELECT COUNT(*) FROM " + tabla + " WHERE id = 1")).as(tabla).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("CP-INT-INF-03: una malta dada de baja libera su nombre: el Controller crea, da de baja y vuelve a crear una malta con el mismo nombre")
    void unicidad_unNombreDadoDeBajaPuedeVolverAUsarse() throws Exception {
        mockMvc.perform(post(URL_MALTAS).with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf())
                        .param("nombre", NOMBRE).param("tipo", TipoMalta.BASE.name()).param("potencialExtracto", "80"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(URL_MALTAS));
        Long idPrimera = idMaltaActiva();

        mockMvc.perform(post(URL_MALTAS + "/" + idPrimera + "/baja").with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(URL_MALTAS));

        mockMvc.perform(post(URL_MALTAS).with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf())
                        .param("nombre", NOMBRE.toUpperCase()).param("tipo", TipoMalta.CARAMELO.name()).param("potencialExtracto", "75"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(URL_MALTAS));

        assertThat(contar(SQL_MALTAS_POR_ESTADO, NOMBRE, Estado.BAJA.name())).isEqualTo(1);
        assertThat(contar(SQL_MALTAS_POR_ESTADO, NOMBRE, Estado.ACTIVO.name())).isEqualTo(1);
        assertThat(idMaltaActiva()).isNotEqualTo(idPrimera);
    }

    @Test
    @DisplayName("CP-INT-INF-04: el alta de una malta con el nombre de otra activa (sin distinguir mayúsculas) se rechaza con el mensaje de negocio y no se guarda")
    void unicidad_unNombreActivoRepetidoSeRechaza() throws Exception {
        crearMalta(NOMBRE);

        mockMvc.perform(post(URL_MALTAS).with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf())
                        .param("nombre", "  " + NOMBRE.toLowerCase() + " ").param("tipo", TipoMalta.BASE.name()).param("potencialExtracto", "80"))
                .andExpect(status().isOk())
                .andExpect(view().name("insumo/malta-form"))
                .andExpect(model().attributeHasFieldErrorCode("maltaForm", "nombre", "duplicado"));

        assertThat(contar(SQL_MALTAS_POR_ESTADO, NOMBRE, Estado.ACTIVO.name())).isEqualTo(1);
    }

    @Test
    @DisplayName("CP-INT-INF-05: el índice único parcial de la base rechaza dos maltas activas con el mismo nombre aunque se omita la validación del Service")
    void unicidad_elIndiceDeLaBaseRechazaDosActivas() {
        entityManager.persist(maltaEntity(NOMBRE, Estado.ACTIVO));
        entityManager.persist(maltaEntity(NOMBRE.toUpperCase(), Estado.BAJA));
        entityManager.flush();

        // La entidad usa IDENTITY: el INSERT se ejecuta al persistir
        assertThatThrownBy(() -> {
            entityManager.persist(maltaEntity(" " + NOMBRE.toLowerCase(), Estado.ACTIVO));
            entityManager.flush();
        })
                .satisfies(error -> assertThat(GuardadoUnico.localizarRestriccion(error).nombre()).isEqualTo("udx_insumo_nombre"));
    }

    private Long idMaltaActiva() {
        return jdbcTemplate.queryForObject("SELECT id FROM insumo WHERE tipo_insumo = 'MaltaEntity' AND lower(nombre) = lower(?) AND estado = 'ACTIVO'",
                Long.class, NOMBRE);
    }

    private static MaltaEntity maltaEntity(String nombre, Estado estado) {
        return MaltaEntity.builder()
                .nombre(nombre)
                .unidadDeMedida(UnidadDeMedida.KILOGRAMO)
                .tipo(TipoMalta.BASE)
                .potencialExtracto(80)
                .estado(estado)
                .build();
    }
}
