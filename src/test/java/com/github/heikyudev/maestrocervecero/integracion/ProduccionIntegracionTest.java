package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.persistence.entity.barril.BarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.EstadoOperativoBarril;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.EstadoOperativo;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.ConsumoInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EstadoEtapaLote;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EstadoLote;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EstadoReservaInsumo;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.LoteEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.ReservaInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.TipoConsumo;
import com.github.heikyudev.maestrocervecero.persistence.entity.planificacion_produccion.PlanificacionProduccionEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoSolicitud;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoTransaccion;
import com.github.heikyudev.maestrocervecero.persistence.enums.TipoEtapa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Producción de punta a punta por los Controllers: planificación, registro e inicio del lote (reservas de insumo por
 * FEFO), consumos reservados y directos, finalización de las seis etapas en orden, envasado en barriles y cierre del
 * lote, con el estado final del stock, las reservas, el equipamiento, los barriles y la planificación.
 */
class ProduccionIntegracionTest extends IntegracionBase {

    private static final double STOCK_MALTA = 1000.0;
    private static final double STOCK_LUPULO = 50_000.0;
    private static final double STOCK_LEVADURA = 5_000.0;

    /*
     * Cantidades que el escalado requiere para el lote de 100 L de la receta de referencia (OG 1,050, IBU 30), redondeadas
     * a 4 decimales. No son las cantidades base de la receta (20 kg, 100 g y 50 g): el sistema las calcula a partir de los
     * objetivos de la receta y de los parámetros de los insumos y equipos.
     * - Malta (kg): (OG - 1) x 1000 x 100 L / (extracto 80 % x eficiencia de maceración 75 % x 384) = 5000 / 230,4
     * - Lúpulo de hervor (g), Tinseth: IBU 30 x 100 L / (1000 x AA 10 % x utilización), con utilización =
     *   1,65 x 0,000125^(OG - 1) x (1 - e^(-0,04 x 60 min)) / 4,15 x 1,10 (pellet)
     * - Levadura (g): 100.000 mL x 12,5 °P x 0,75 (Ale) millones de células / 10.000 millones de células por gramo
     */
    private static final double MALTA_REQUERIDA_KG = 21.7014;
    private static final double LUPULO_REQUERIDO_G = 118.2357;
    private static final double LEVADURA_REQUERIDA_G = 93.75;

    private EscenarioProduccion escenario;

    @BeforeEach
    void prepararEscenario() {
        // La regla del consumo mínimo para avanzar de etapa se fija en el 80 % (la transacción del test la revierte)
        jdbcTemplate.update("UPDATE configuracion_produccion SET porcentaje_minimo_consumo_avanzar_etapa = 80 WHERE id = 1");
        escenario = prepararEscenarioProduccion();
    }

    @Test
    @DisplayName("CP-INT-PRO-01: registrar el lote lo deja Pendiente con sus seis etapas sin reservar stock; iniciarlo crea las reservas Activas por FEFO, reserva el stock y pone los cuatro equipos En uso")
    void registrarEIniciarLote_debeReservarElStockYOcuparLosEquipos() throws Exception {
        Long idLote = registrarLotePorController(registrarPlanificacionPorController());
        sincronizar();

        LoteEntity pendiente = lote(idLote);
        assertThat(pendiente.getEstado()).isEqualTo(EstadoLote.PENDIENTE);
        assertThat(pendiente.getEtapas()).hasSize(6).allSatisfy(etapa -> assertThat(etapa.getEstado()).isEqualTo(EstadoEtapaLote.PENDIENTE));
        assertThat(reservasDelLote(idLote)).isEmpty();
        assertThat(equipamiento(escenario.idFermentador()).getEstadoOperativo()).isEqualTo(EstadoOperativo.DISPONIBLE);

        mockMvc.perform(post("/lotes/" + idLote + "/iniciar").with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        LoteEntity iniciado = lote(idLote);
        assertThat(iniciado.getEstado()).isEqualTo(EstadoLote.EN_EJECUCION);
        assertThat(iniciado.getFechaInicio()).isNotNull();
        assertThat(etapa(idLote, TipoEtapa.MOLIENDA).getEstado()).isEqualTo(EstadoEtapaLote.EN_CURSO);
        Map<TipoEtapa, ReservaInsumoEntity> reservas = reservasPorEtapa(idLote);
        assertThat(reservas).containsOnlyKeys(TipoEtapa.MOLIENDA, TipoEtapa.HERVIDO, TipoEtapa.FERMENTACION);
        assertThat(reservas.values()).allSatisfy(reserva -> {
            assertThat(reserva.getEstado()).isEqualTo(EstadoReservaInsumo.ACTIVA);
            assertThat(reserva.getCantidadPendiente()).isEqualTo(reserva.getCantidadReservada());
        });
        assertThat(reservas.get(TipoEtapa.MOLIENDA).getCantidadReservada()).isCloseTo(MALTA_REQUERIDA_KG, within(0.0001));
        assertThat(reservas.get(TipoEtapa.HERVIDO).getCantidadReservada()).isCloseTo(LUPULO_REQUERIDO_G, within(0.0001));
        assertThat(reservas.get(TipoEtapa.FERMENTACION).getCantidadReservada()).isCloseTo(LEVADURA_REQUERIDA_G, within(0.0001));
        assertThat(reservas.get(TipoEtapa.MOLIENDA).getLoteInsumo().getId()).isEqualTo(escenario.idLoteMalta());
        assertThat(reservas.get(TipoEtapa.HERVIDO).getLoteInsumo().getId()).isEqualTo(escenario.idLoteLupulo());
        // FEFO: la levadura se reserva del lote de insumo que vence primero
        assertThat(reservas.get(TipoEtapa.FERMENTACION).getLoteInsumo().getId()).isEqualTo(escenario.idLoteLevadura());
        assertThat(loteInsumo(escenario.idLoteMalta()).getCantidadReservada()).isEqualTo(reservas.get(TipoEtapa.MOLIENDA).getCantidadReservada());
        assertThat(loteInsumo(escenario.idLoteMalta()).getCantidadActual()).isEqualTo(STOCK_MALTA);
        assertThat(loteInsumo(escenario.idLoteLevaduraDirecta()).getCantidadReservada()).isZero();
        for (Long idEquipo : equipos()) {
            assertThat(equipamiento(idEquipo).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_USO);
        }
    }

    @Test
    @DisplayName("CP-INT-PRO-02: ciclo completo del lote por el Controller: consumos, seis etapas en orden y envasado en dos barriles dejan el lote Finalizado, las reservas Consumidas o Liberadas, el stock descontado, los equipos En limpieza, los barriles Con cerveza y la planificación Finalizada")
    void cicloCompleto_debeDejarElEstadoFinalCoherente() throws Exception {
        Long idPlanificacion = registrarPlanificacionPorController();
        Long idLote = registrarLotePorController(idPlanificacion);
        mockMvc.perform(post("/lotes/" + idLote + "/iniciar").with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        Map<TipoEtapa, ReservaInsumoEntity> reservas = reservasPorEtapa(idLote);
        double maltaReservada = reservas.get(TipoEtapa.MOLIENDA).getCantidadReservada();
        double lupuloReservado = reservas.get(TipoEtapa.HERVIDO).getCantidadReservada();
        double levaduraReservada = reservas.get(TipoEtapa.FERMENTACION).getCantidadReservada();
        double lupuloConsumido = redondear(lupuloReservado * 0.9);
        assertThat(maltaReservada).isCloseTo(MALTA_REQUERIDA_KG, within(0.0001));
        assertThat(lupuloReservado).isCloseTo(LUPULO_REQUERIDO_G, within(0.0001));
        assertThat(levaduraReservada).isCloseTo(LEVADURA_REQUERIDA_G, within(0.0001));

        // Molienda: toda la malta reservada
        consumir(idLote, "molienda", "reservado", escenario.idMalta(), escenario.idLoteMalta(), maltaReservada);
        finalizarEtapa(idLote, "molienda");
        finalizarEtapa(idLote, "maceracion");
        // Hervido: el 90 % del lúpulo reservado (supera el mínimo del 80 %); el resto se libera al finalizar
        consumir(idLote, "hervido", "reservado", escenario.idLupulo(), escenario.idLoteLupulo(), lupuloConsumido);
        finalizarEtapa(idLote, "hervido");
        // Fermentación: la levadura se consume en forma directa de otro lote de insumo; la reserva se libera completa
        consumir(idLote, "fermentacion", "directo", escenario.idLevadura(), escenario.idLoteLevaduraDirecta(), levaduraReservada);
        finalizarEtapa(idLote, "fermentacion");
        finalizarEtapa(idLote, "maduracion");
        envasar(idLote, escenario.idBarril1());
        envasar(idLote, escenario.idBarril2());
        mockMvc.perform(post("/lotes/" + idLote + "/etapas/envasado/finalizar").with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/lotes/" + idLote))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        LoteEntity lote = lote(idLote);
        assertThat(lote.getEstado()).isEqualTo(EstadoLote.FINALIZADO);
        assertThat(lote.getFechaFinalizacion()).isNotNull();
        assertThat(lote.getEtapas()).hasSize(6).allSatisfy(etapa -> {
            assertThat(etapa.getEstado()).isEqualTo(EstadoEtapaLote.FINALIZADA);
            assertThat(etapa.getFechaFinalizacion()).isNotNull();
        });

        reservas = reservasPorEtapa(idLote);
        assertThat(reservas.values()).allSatisfy(reserva -> assertThat(reserva.getCantidadPendiente()).isZero());
        ReservaInsumoEntity reservaMalta = reservas.get(TipoEtapa.MOLIENDA);
        assertThat(reservaMalta.getEstado()).isEqualTo(EstadoReservaInsumo.CONSUMIDA);
        assertThat(reservaMalta.getCantidadConsumida()).isEqualTo(maltaReservada);
        ReservaInsumoEntity reservaLupulo = reservas.get(TipoEtapa.HERVIDO);
        assertThat(reservaLupulo.getEstado()).isEqualTo(EstadoReservaInsumo.LIBERADA);
        assertThat(reservaLupulo.getCantidadConsumida()).isEqualTo(lupuloConsumido);
        assertThat(reservaLupulo.getCantidadLiberada()).isEqualTo(redondear(lupuloReservado - lupuloConsumido));
        ReservaInsumoEntity reservaLevadura = reservas.get(TipoEtapa.FERMENTACION);
        assertThat(reservaLevadura.getEstado()).isEqualTo(EstadoReservaInsumo.LIBERADA);
        assertThat(reservaLevadura.getCantidadConsumida()).isZero();
        assertThat(reservaLevadura.getCantidadLiberada()).isEqualTo(levaduraReservada);

        assertStock(escenario.idLoteMalta(), redondear(STOCK_MALTA - maltaReservada));
        assertStock(escenario.idLoteLupulo(), redondear(STOCK_LUPULO - lupuloConsumido));
        assertStock(escenario.idLoteLevadura(), STOCK_LEVADURA);
        assertStock(escenario.idLoteLevaduraDirecta(), redondear(STOCK_LEVADURA - levaduraReservada));

        List<ConsumoInsumoEntity> consumos = consumosDelLote(idLote);
        assertThat(consumos).hasSize(3).allSatisfy(consumo -> assertThat(consumo.getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO));
        assertThat(consumos).extracting(ConsumoInsumoEntity::getTipoConsumo)
                .containsExactly(TipoConsumo.RESERVADO, TipoConsumo.RESERVADO, TipoConsumo.DIRECTO);

        for (Long idEquipo : equipos()) {
            assertThat(equipamiento(idEquipo).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_LIMPIEZA);
        }
        for (Long idBarril : List.of(escenario.idBarril1(), escenario.idBarril2())) {
            BarrilEntity barril = barril(idBarril);
            assertThat(barril.getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.CON_CERVEZA);
            assertThat(barril.getContenidoActual()).isEqualTo(CAPACIDAD_BARRIL);
        }
        assertThat(contar("SELECT COUNT(*) FROM envasado_lote WHERE etapa_lote_id = ? AND estado = 'REGISTRADO'",
                etapa(idLote, TipoEtapa.ENVASADO).getId())).isEqualTo(2);
        PlanificacionProduccionEntity planificacion = entityManager.find(PlanificacionProduccionEntity.class, idPlanificacion);
        assertThat(planificacion.getEstado()).isEqualTo(EstadoSolicitud.FINALIZADA);
    }

    @Test
    @DisplayName("CP-INT-PRO-03: finalizar el Hervido mientras la etapa en curso es Molienda se rechaza con el motivo y no cambia ninguna etapa, reserva ni equipo")
    void finalizarEtapaFueraDeOrden_debeRechazarseSinCambios() throws Exception {
        Long idLote = iniciarLotePorServicio();

        mockMvc.perform(post("/lotes/" + idLote + "/etapas/hervido/finalizar").with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "warning"))
                .andExpect(flash().attribute("mensaje", "La etapa actual del lote es Molienda, no Hervido"));
        sincronizar();

        assertSinAvance(idLote);
    }

    @Test
    @DisplayName("CP-INT-PRO-04: finalizar la Molienda sin haber consumido el mínimo de malta se rechaza con el motivo y el lote, la reserva y el molino quedan como estaban")
    void finalizarEtapaSinConsumoMinimo_debeRechazarseSinCambios() throws Exception {
        Long idLote = iniciarLotePorServicio();

        MvcResult resultado = mockMvc.perform(post("/lotes/" + idLote + "/etapas/molienda/finalizar")
                        .with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "warning"))
                .andReturn();
        sincronizar();

        assertThat((String) resultado.getFlashMap().get("mensaje"))
                .startsWith("No se puede finalizar la etapa: los siguientes insumos no alcanzaron el 80% mínimo de consumo requerido")
                .contains("Malta Pilsen Integracion");
        assertSinAvance(idLote);
    }

    // ==================== Apoyo ====================

    private Long registrarPlanificacionPorController() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/planificaciones-produccion").with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf())
                        .param("fechaInicioEstimada", LocalDate.now().toString())
                        .param("fechaFinalizacionEstimada", LocalDate.now().plusDays(30).toString())
                        .param("cantidadAProducir", String.valueOf(VOLUMEN_LOTE))
                        .param("prioridad", "MEDIA")
                        .param("idReceta", escenario.idReceta().toString()))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String url = resultado.getResponse().getRedirectedUrl();
        assertThat(url).matches("/planificaciones-produccion/\\d+/planes");
        return Long.valueOf(url.split("/")[2]);
    }

    private Long registrarLotePorController(Long idPlanificacion) throws Exception {
        mockMvc.perform(post("/lotes").with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf())
                        .param("volumenObjetivo", String.valueOf(VOLUMEN_LOTE))
                        .param("idPlanificacionProduccion", idPlanificacion.toString())
                        .param("idMolino", escenario.idMolino().toString())
                        .param("idMacerador", escenario.idMacerador().toString())
                        .param("idOllaHervor", escenario.idOllaHervor().toString())
                        .param("idFermentador", escenario.idFermentador().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/lotes"))
                .andExpect(flash().attribute("tipo", "success"));
        return idLoteDePlanificacion(idPlanificacion);
    }

    private Long iniciarLotePorServicio() {
        Long idLote = loteServicio.registrarLote(formularioLote(escenario, crearPlanificacion(escenario.idReceta()))).getId();
        loteServicio.iniciarLote(idLote);
        sincronizar();
        return idLote;
    }

    private void consumir(Long idLote, String etapa, String tipo, Long idInsumo, Long idLoteInsumo, double cantidad) throws Exception {
        mockMvc.perform(post("/lotes/" + idLote + "/etapas/" + etapa + "/consumos/" + tipo)
                        .with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf())
                        .param("idInsumo", idInsumo.toString())
                        .param("idLoteInsumo", idLoteInsumo.toString())
                        .param("cantidadConsumida", String.valueOf(cantidad)))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Consumo registrado correctamente"));
    }

    private void finalizarEtapa(Long idLote, String etapa) throws Exception {
        ResultActions resultado = mockMvc.perform(post("/lotes/" + idLote + "/etapas/" + etapa + "/finalizar")
                .with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf()));
        resultado.andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "success"));
    }

    private void envasar(Long idLote, Long idBarril) throws Exception {
        mockMvc.perform(post("/lotes/" + idLote + "/envasados").with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf())
                        .param("idBarril", idBarril.toString())
                        .param("cantidad", String.valueOf(CAPACIDAD_BARRIL))
                        .param("fechaEnvasado", ahoraAlMinuto().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Envasado registrado correctamente"));
    }

    /** El lote sigue En ejecución con la Molienda en curso, las reservas Activas completas y los equipos En uso. */
    private void assertSinAvance(Long idLote) {
        assertThat(lote(idLote).getEstado()).isEqualTo(EstadoLote.EN_EJECUCION);
        assertThat(etapa(idLote, TipoEtapa.MOLIENDA).getEstado()).isEqualTo(EstadoEtapaLote.EN_CURSO);
        assertThat(etapa(idLote, TipoEtapa.MOLIENDA).getFechaFinalizacion()).isNull();
        assertThat(etapa(idLote, TipoEtapa.MACERACION).getEstado()).isEqualTo(EstadoEtapaLote.PENDIENTE);
        assertThat(etapa(idLote, TipoEtapa.HERVIDO).getEstado()).isEqualTo(EstadoEtapaLote.PENDIENTE);
        assertThat(reservasDelLote(idLote)).hasSize(3).allSatisfy(reserva -> {
            assertThat(reserva.getEstado()).isEqualTo(EstadoReservaInsumo.ACTIVA);
            assertThat(reserva.getCantidadPendiente()).isEqualTo(reserva.getCantidadReservada());
        });
        for (Long idEquipo : equipos()) {
            assertThat(equipamiento(idEquipo).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_USO);
        }
    }

    private void assertStock(Long idLoteInsumo, double cantidadActual) {
        assertThat(loteInsumo(idLoteInsumo).getCantidadActual()).isEqualTo(cantidadActual);
        assertThat(loteInsumo(idLoteInsumo).getCantidadReservada()).isZero();
    }

    private Map<TipoEtapa, ReservaInsumoEntity> reservasPorEtapa(Long idLote) {
        entityManager.flush();
        return reservasDelLote(idLote).stream()
                .collect(Collectors.toMap(reserva -> reserva.getEtapaLote().getEtapa(), Function.identity()));
    }

    private List<ConsumoInsumoEntity> consumosDelLote(Long idLote) {
        return entityManager.createQuery("SELECT c FROM ConsumoInsumoEntity c WHERE c.etapaLote.lote.id = :id ORDER BY c.id",
                        ConsumoInsumoEntity.class)
                .setParameter("id", idLote).getResultList();
    }

    private List<Long> equipos() {
        return List.of(escenario.idMolino(), escenario.idMacerador(), escenario.idOllaHervor(), escenario.idFermentador());
    }
}
