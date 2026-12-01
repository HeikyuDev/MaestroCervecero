package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.persistence.entity.insumo.TipoMalta;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Seguridad de punta a punta: el inicio de sesión real contra los usuarios de la base (contraseña con BCrypt), el
 * control de acceso por rol de los Controllers y la protección CSRF de los formularios.
 */
class SeguridadIntegracionTest extends IntegracionBase {

    private static final String URL_MALTAS = "/insumos/maltas";
    private static final String NOMBRE_MALTA = "Malta Seguridad Integracion";
    private static final String SQL_MALTAS = "SELECT COUNT(*) FROM insumo WHERE lower(nombre) = lower(?)";

    @Test
    @DisplayName("CP-INT-SEG-01: un usuario registrado inicia sesión con el formulario real (usuario sin distinguir mayúsculas) y queda autenticado con su rol")
    void login_conCredencialesValidas_debeAutenticar() throws Exception {
        String username = crearUsuario(Rol.OPERARIO_DE_PRODUCCION);

        mockMvc.perform(formLogin("/login").user(" " + username.toUpperCase() + " ").password(CLAVE_USUARIOS))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"))
                .andExpect(authenticated().withUsername(username).withRoles(Rol.OPERARIO_DE_PRODUCCION.name()));
    }

    @Test
    @DisplayName("CP-INT-SEG-02: una contraseña incorrecta o un usuario inexistente vuelven al login con el mismo error genérico y sin sesión autenticada")
    void login_conCredencialesInvalidas_debeRechazar() throws Exception {
        String username = crearUsuario(Rol.OPERARIO_DE_PRODUCCION);

        mockMvc.perform(formLogin("/login").user(username).password("Clave-Incorrecta-9"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"))
                .andExpect(unauthenticated());
        mockMvc.perform(formLogin("/login").user("usuario_inexistente_it").password(CLAVE_USUARIOS))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("CP-INT-SEG-03: una pantalla protegida sin sesión redirige al login")
    void pantallaProtegida_sinSesion_debeRedirigirAlLogin() throws Exception {
        mockMvc.perform(get("/lotes"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("CP-INT-SEG-04: un rol sin el permiso (ENCARGADO_DE_DEPOSITO) que intenta dar de alta una malta es rechazado con la alerta de permisos y no se guarda nada")
    void accion_conRolSinPermiso_debeRechazarseSinPersistir() throws Exception {
        mockMvc.perform(post(URL_MALTAS).with(como(Rol.ENCARGADO_DE_DEPOSITO)).with(csrf())
                        .param("nombre", NOMBRE_MALTA).param("tipo", TipoMalta.BASE.name()).param("potencialExtracto", "80"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", SIN_PERMISOS))
                .andExpect(flash().attribute("tipo", "danger"));

        assertThat(contar(SQL_MALTAS, NOMBRE_MALTA)).isZero();
    }

    @Test
    @DisplayName("CP-INT-SEG-05: un POST sin token CSRF es rechazado aunque el usuario tenga el permiso y no se guarda nada; con el token, el mismo pedido se procesa")
    void post_sinTokenCsrf_debeRechazarseSinPersistir() throws Exception {
        mockMvc.perform(post(URL_MALTAS).with(como(Rol.GERENTE_DE_PRODUCCION))
                        .param("nombre", NOMBRE_MALTA).param("tipo", TipoMalta.BASE.name()).param("potencialExtracto", "80"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?timeout"));

        assertThat(contar(SQL_MALTAS, NOMBRE_MALTA)).isZero();

        mockMvc.perform(post(URL_MALTAS).with(como(Rol.GERENTE_DE_PRODUCCION)).with(csrf())
                        .param("nombre", NOMBRE_MALTA).param("tipo", TipoMalta.BASE.name()).param("potencialExtracto", "80"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(URL_MALTAS));
        assertThat(contar(SQL_MALTAS, NOMBRE_MALTA)).isEqualTo(1);
    }
}
