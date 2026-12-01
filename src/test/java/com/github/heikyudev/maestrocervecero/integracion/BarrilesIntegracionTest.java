package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.persistence.entity.barril.BarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.DespachoBarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.DevolucionBarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.EstadoOperativoBarril;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.LimpiezaBarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.OperacionCicloVidaBarril;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EstadoLote;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoTransaccion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ciclo de vida del barril después del envasado: un barril lleno de un lote finalizado se despacha a un cliente, vuelve
 * con la devolución y queda disponible después de la limpieza. Un barril cuyo lote todavía no se finalizó no se despacha.
 */
class BarrilesIntegracionTest extends IntegracionBase {

    private static final String FORMULARIO = "operacionForm";

    private EscenarioProduccion escenario;
    private Long idLote;
    private Long idCliente;

    @BeforeEach
    void producirLoteEnvasado() {
        escenario = prepararEscenarioProduccion();
        idLote = producirLoteHastaEnvasado(escenario);
        idCliente = crearCliente(crearLocalidad());
    }

    @Test
    @DisplayName("CP-INT-BAR-01: con el lote finalizado, el barril Con cerveza se despacha (Despachado), se devuelve (En limpieza, contenido descartado) y se limpia (Disponible); el otro barril sigue Con cerveza")
    void despachoDevolucionYLimpieza_debenRecorrerElCicloDeVida() throws Exception {
        loteServicio.finalizarEnvasado(idLote);
        sincronizar();
        Long idBarril = escenario.idBarril1();
        assertThat(barril(idBarril).getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.CON_CERVEZA);

        despachar(idBarril).andExpect(redirectedUrl(urlPestana(idBarril, "despachos")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();
        assertThat(barril(idBarril).getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.DESPACHADO);
        assertThat(operaciones(DespachoBarrilEntity.class, idBarril)).singleElement().satisfies(despacho -> {
            assertThat(despacho.getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO);
            assertThat(despacho.getCliente().getId()).isEqualTo(idCliente);
            assertThat(despacho.getFechaDevolucionEstimada()).isEqualTo(LocalDate.now().plusDays(15));
        });

        registrar(idBarril, "devoluciones", Rol.ENCARGADO_DE_DISTRIBUCION, "Devuelto por el cliente")
                .andExpect(redirectedUrl(urlPestana(idBarril, "devoluciones")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();
        BarrilEntity devuelto = barril(idBarril);
        assertThat(devuelto.getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.EN_LIMPIEZA);
        assertThat(devuelto.getContenidoActual()).isZero();
        assertThat(operaciones(DevolucionBarrilEntity.class, idBarril)).singleElement()
                .extracting(DevolucionBarrilEntity::getLitrosDescartados).isEqualTo(CAPACIDAD_BARRIL);

        registrar(idBarril, "limpiezas", Rol.OPERARIO_DE_PRODUCCION, "Lavado y sanitizado")
                .andExpect(redirectedUrl(urlPestana(idBarril, "limpiezas")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(barril(idBarril).getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.DISPONIBLE);
        assertThat(operaciones(LimpiezaBarrilEntity.class, idBarril)).singleElement()
                .extracting(OperacionCicloVidaBarril::getEstado).isEqualTo(EstadoTransaccion.REGISTRADO);
        assertThat(barril(escenario.idBarril2()).getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.CON_CERVEZA);
    }

    @Test
    @DisplayName("CP-INT-BAR-02: un barril envasado de un lote que todavía no se finalizó (En uso) no se puede despachar: vuelve al formulario con el motivo y no se registra el despacho")
    void despacho_conLoteSinFinalizar_debeRechazarse() throws Exception {
        Long idBarril = escenario.idBarril1();
        assertThat(lote(idLote).getEstado()).isEqualTo(EstadoLote.EN_EJECUCION);

        MvcResult resultado = despachar(idBarril)
                .andExpect(redirectedUrl("/control-barriles/" + idBarril + "/despachos/nuevo"))
                .andReturn();
        sincronizar();

        assertThat(erroresFlash(resultado, FORMULARIO))
                .containsExactly("Solo se puede registrar un despacho sobre un barril en estado operativo Con cerveza");
        BarrilEntity barril = barril(idBarril);
        assertThat(barril.getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.EN_USO);
        assertThat(barril.getContenidoActual()).isEqualTo(CAPACIDAD_BARRIL);
        assertThat(operaciones(DespachoBarrilEntity.class, idBarril)).isEmpty();
    }

    @Test
    @DisplayName("CP-INT-BAR-03: anular el despacho (la última operación del barril) lo deja Anulado y devuelve el barril a Con cerveza")
    void anularDespacho_debeDevolverElBarrilAConCerveza() throws Exception {
        loteServicio.finalizarEnvasado(idLote);
        Long idBarril = escenario.idBarril1();
        despachar(idBarril).andExpect(redirectedUrl(urlPestana(idBarril, "despachos")))
                .andExpect(flash().attribute("tipo", "success"));
        Long idDespacho = operaciones(DespachoBarrilEntity.class, idBarril).getFirst().getId();

        mockMvc.perform(post("/control-barriles/" + idBarril + "/despachos/" + idDespacho + "/anular")
                        .with(como(Rol.ENCARGADO_DE_DISTRIBUCION)).with(csrf())
                        .param("motivo", "Se cargo el cliente equivocado"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlPestana(idBarril, "despachos")))
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(barril(idBarril).getEstadoOperativo()).isEqualTo(EstadoOperativoBarril.CON_CERVEZA);
        DespachoBarrilEntity despacho = entityManager.find(DespachoBarrilEntity.class, idDespacho);
        assertThat(despacho.getEstado()).isEqualTo(EstadoTransaccion.ANULADO);
        assertThat(despacho.getMotivoAnulacion()).isEqualTo("Se cargo el cliente equivocado");
    }

    // ==================== Apoyo ====================

    private ResultActions despachar(Long idBarril) throws Exception {
        return mockMvc.perform(post("/control-barriles/" + idBarril + "/despachos")
                        .with(como(Rol.ENCARGADO_DE_DISTRIBUCION)).with(csrf())
                        .param("idCliente", idCliente.toString())
                        .param("fechaDevolucionEstimada", LocalDate.now().plusDays(15).toString())
                        .param("observaciones", "Entrega en el bar"))
                .andExpect(status().is3xxRedirection());
    }

    private ResultActions registrar(Long idBarril, String operacion, Rol rol, String observaciones) throws Exception {
        RequestPostProcessor usuario = como(rol);
        return mockMvc.perform(post("/control-barriles/" + idBarril + "/" + operacion).with(usuario).with(csrf())
                        .param("observaciones", observaciones))
                .andExpect(status().is3xxRedirection());
    }

    private static String urlPestana(Long idBarril, String pestana) {
        return "/control-barriles/" + idBarril + "?pestana=" + pestana;
    }

    private <T extends OperacionCicloVidaBarril> List<T> operaciones(Class<T> tipo, Long idBarril) {
        entityManager.flush();
        return entityManager.createQuery("SELECT o FROM " + tipo.getSimpleName() + " o WHERE o.barril.id = :id ORDER BY o.id", tipo)
                .setParameter("id", idBarril)
                .getResultList();
    }
}
