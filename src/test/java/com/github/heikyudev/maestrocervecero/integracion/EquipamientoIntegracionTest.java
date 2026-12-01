package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.EquipamientoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.EstadoOperativo;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.FallaEquipamientoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.LimpiezaEquipamientoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.MantenimientoEquipamientoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.OperacionCicloVidaEquipamiento;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoTransaccion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ciclo de vida del equipamiento por el Controller de operaciones: la limpieza, la falla y el mantenimiento cambian el
 * estado operativo del equipo y anular la última operación lo restablece.
 */
class EquipamientoIntegracionTest extends IntegracionBase {

    private static final String FORMULARIO = "operacionForm";

    @Test
    @DisplayName("CP-INT-EQU-01: una falla deja el equipo En mantenimiento y el mantenimiento posterior lo deja Disponible, ambas operaciones registradas")
    void fallaYMantenimiento_debenCambiarElEstadoOperativo() throws Exception {
        Long idMolino = crearMolino(50);

        registrar(idMolino, "fallas", "Rotura del rodillo")
                .andExpect(redirectedUrl(urlPestana(idMolino, "fallas")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();
        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_MANTENIMIENTO);

        registrar(idMolino, "mantenimientos", "Cambio del rodillo")
                .andExpect(redirectedUrl(urlPestana(idMolino, "mantenimientos")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.DISPONIBLE);
        assertThat(operaciones(FallaEquipamientoEntity.class, idMolino))
                .singleElement()
                .satisfies(falla -> {
                    assertThat(falla.getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO);
                    assertThat(falla.getObservaciones()).isEqualTo("Rotura del rodillo");
                    assertThat(falla.getFecha()).isNotNull();
                });
        assertThat(operaciones(MantenimientoEquipamientoEntity.class, idMolino))
                .singleElement()
                .extracting(OperacionCicloVidaEquipamiento::getEstado)
                .isEqualTo(EstadoTransaccion.REGISTRADO);
    }

    @Test
    @DisplayName("CP-INT-EQU-02: la limpieza de un equipo En limpieza lo deja Disponible si no alcanzó el máximo de usos y En mantenimiento si lo alcanzó, y guarda el estado resultante")
    void limpieza_debeDecidirElEstadoPorLosUsos() throws Exception {
        Long idConUsosDisponibles = crearMolino(50);
        Long idEnElMaximo = crearMolino(1);
        dejarEnLimpieza(idConUsosDisponibles);
        dejarEnLimpieza(idEnElMaximo);

        registrar(idConUsosDisponibles, "limpiezas", "Limpieza con soda caustica")
                .andExpect(redirectedUrl(urlPestana(idConUsosDisponibles, "limpiezas")))
                .andExpect(flash().attribute("tipo", "success"));
        registrar(idEnElMaximo, "limpiezas", "Limpieza con soda caustica")
                .andExpect(redirectedUrl(urlPestana(idEnElMaximo, "limpiezas")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(equipamiento(idConUsosDisponibles).getEstadoOperativo()).isEqualTo(EstadoOperativo.DISPONIBLE);
        assertThat(operaciones(LimpiezaEquipamientoEntity.class, idConUsosDisponibles)).singleElement()
                .extracting(LimpiezaEquipamientoEntity::getEstadoOperativoResultante).isEqualTo(EstadoOperativo.DISPONIBLE);
        assertThat(equipamiento(idEnElMaximo).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_MANTENIMIENTO);
        assertThat(operaciones(LimpiezaEquipamientoEntity.class, idEnElMaximo)).singleElement()
                .extracting(LimpiezaEquipamientoEntity::getEstadoOperativoResultante).isEqualTo(EstadoOperativo.EN_MANTENIMIENTO);
    }

    @Test
    @DisplayName("CP-INT-EQU-03: anular la última limpieza devuelve el equipo a En limpieza y deja la limpieza Anulada con su motivo")
    void anularLimpieza_debeRestablecerElEstado() throws Exception {
        Long idMolino = crearMolino(50);
        dejarEnLimpieza(idMolino);
        registrar(idMolino, "limpiezas", "Limpieza con soda caustica");
        Long idLimpieza = operaciones(LimpiezaEquipamientoEntity.class, idMolino).getFirst().getId();

        anular(idMolino, "limpiezas", idLimpieza, "Se registro en el equipo equivocado")
                .andExpect(redirectedUrl(urlPestana(idMolino, "limpiezas")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_LIMPIEZA);
        LimpiezaEquipamientoEntity limpieza = entityManager.find(LimpiezaEquipamientoEntity.class, idLimpieza);
        assertThat(limpieza.getEstado()).isEqualTo(EstadoTransaccion.ANULADO);
        assertThat(limpieza.getMotivoAnulacion()).isEqualTo("Se registro en el equipo equivocado");
        assertThat(limpieza.getFechaAnulacion()).isNotNull();
    }

    @Test
    @DisplayName("CP-INT-EQU-04: anular una falla que ya no es la última operación del equipo se rechaza con el motivo y no cambia ni la falla ni el estado operativo")
    void anularFalla_queNoEsLaUltima_debeRechazarse() throws Exception {
        Long idMolino = crearMolino(50);
        registrar(idMolino, "fallas", "Rotura del rodillo");
        registrar(idMolino, "mantenimientos", "Cambio del rodillo");
        Long idFalla = operaciones(FallaEquipamientoEntity.class, idMolino).getFirst().getId();

        anular(idMolino, "fallas", idFalla, "Falla mal cargada")
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "warning"))
                .andExpect(flash().attribute("mensaje",
                        "Solo se puede anular la última operación registrada del equipamiento; anule primero las operaciones posteriores"));
        sincronizar();

        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.DISPONIBLE);
        assertThat(entityManager.find(FallaEquipamientoEntity.class, idFalla).getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO);
    }

    @Test
    @DisplayName("CP-INT-EQU-05: anular el último mantenimiento devuelve el equipo a En mantenimiento; anular después la falla lo deja Disponible")
    void anularEnOrdenInverso_debeRestablecerCadaEstado() throws Exception {
        Long idMolino = crearMolino(50);
        registrar(idMolino, "fallas", "Rotura del rodillo");
        registrar(idMolino, "mantenimientos", "Cambio del rodillo");
        Long idFalla = operaciones(FallaEquipamientoEntity.class, idMolino).getFirst().getId();
        Long idMantenimiento = operaciones(MantenimientoEquipamientoEntity.class, idMolino).getFirst().getId();

        anular(idMolino, "mantenimientos", idMantenimiento, "Mantenimiento mal cargado")
                .andExpect(redirectedUrl(urlPestana(idMolino, "mantenimientos")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();
        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.EN_MANTENIMIENTO);

        anular(idMolino, "fallas", idFalla, "Falla mal cargada")
                .andExpect(redirectedUrl(urlPestana(idMolino, "fallas")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.DISPONIBLE);
        assertThat(entityManager.find(MantenimientoEquipamientoEntity.class, idMantenimiento).getEstado()).isEqualTo(EstadoTransaccion.ANULADO);
        assertThat(entityManager.find(FallaEquipamientoEntity.class, idFalla).getEstado()).isEqualTo(EstadoTransaccion.ANULADO);
    }

    @Test
    @DisplayName("CP-INT-EQU-06: una limpieza sobre un equipo Disponible se rechaza, vuelve al formulario con el motivo y no se registra ninguna operación")
    void limpieza_sobreEquipoDisponible_debeRechazarse() throws Exception {
        Long idMolino = crearMolino(50);

        MvcResult resultado = registrar(idMolino, "limpiezas", "Limpieza con soda caustica")
                .andExpect(redirectedUrl("/control-equipamiento/" + idMolino + "/limpiezas/nueva"))
                .andReturn();
        sincronizar();

        assertThat(erroresFlash(resultado, FORMULARIO))
                .containsExactly("No se puede registrar una limpieza porque el equipamiento está disponible");
        assertThat(equipamiento(idMolino).getEstadoOperativo()).isEqualTo(EstadoOperativo.DISPONIBLE);
        assertThat(operaciones(LimpiezaEquipamientoEntity.class, idMolino)).isEmpty();
    }

    // ==================== Apoyo ====================

    private ResultActions registrar(Long idEquipamiento, String operacion, String observaciones) throws Exception {
        return mockMvc.perform(post("/control-equipamiento/" + idEquipamiento + "/" + operacion)
                        .with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf())
                        .param("observaciones", observaciones))
                .andExpect(status().is3xxRedirection());
    }

    private ResultActions anular(Long idEquipamiento, String operacion, Long idOperacion, String motivo) throws Exception {
        return mockMvc.perform(post("/control-equipamiento/" + idEquipamiento + "/" + operacion + "/" + idOperacion + "/anular")
                .with(como(Rol.OPERARIO_DE_PRODUCCION)).with(csrf())
                .param("motivo", motivo));
    }

    private static String urlPestana(Long idEquipamiento, String pestana) {
        return "/control-equipamiento/" + idEquipamiento + "?pestana=" + pestana;
    }

    /** Deja el equipo En limpieza, como lo deja la finalización de la etapa de un lote que lo usó. */
    private void dejarEnLimpieza(Long idEquipamiento) {
        EquipamientoEntity equipo = equipamiento(idEquipamiento);
        equipo.setEstadoOperativo(EstadoOperativo.EN_LIMPIEZA);
        sincronizar();
    }

    private <T extends OperacionCicloVidaEquipamiento> List<T> operaciones(Class<T> tipo, Long idEquipamiento) {
        entityManager.flush();
        return entityManager.createQuery("SELECT o FROM " + tipo.getSimpleName() + " o WHERE o.equipamiento.id = :id ORDER BY o.id", tipo)
                .setParameter("id", idEquipamiento)
                .getResultList();
    }
}
