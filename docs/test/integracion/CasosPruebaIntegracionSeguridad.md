## Casos de prueba de integración: Seguridad

**Tipo de prueba:** integración (`@SpringBootTest` con el perfil `test`, clase `SeguridadIntegracionTest`). Se ejecuta sobre la cadena real de Spring Security (`SecurityConfig`): formulario de inicio de sesión, `UserDetailServiceImpl` contra la tabla `usuarios` (contraseñas con BCrypt), `@PreAuthorize` en los Controllers, el `ControllerAdvices` y CSRF. Cada caso corre en una transacción que se revierte al terminar.

**Usuarios:** cada caso registra en la base los usuarios que necesita (`it_<rol>`, clave `Clave-Integracion-1`); si el usuario ya existe en la base, se le vuelve a asignar esa clave, el rol y el estado activo. Los pedidos autenticados usan el `UserDetails` que carga el mismo `UserDetailsService` del inicio de sesión, con el rol (`ROLE_<ROL>`) y los permisos reales.

**Convenciones:** el rechazo por rol no responde 403: el `ControllerAdvices` vuelve al origen con la alerta `danger` "No tiene permisos para realizar esta acción". Un POST sin token CSRF y sin sesión lo rechaza Spring Security redirigiendo a `/login?timeout` (la URL de sesión inválida).

| **ID** | **Nombre del Caso** | **Datos de Entrada (Escenario)** | **Condición Evaluada** | **Resultado Esperado** |
| --- | --- | --- | --- | --- |
| **CP-INT-SEG-01** | Inicio de sesión válido | Usuario `it_operario_de_produccion` registrado. `POST /login` (con CSRF) con el nombre de usuario en mayúsculas y con espacios, y la clave correcta | El nombre de usuario se normaliza y la clave coincide con el hash BCrypt | Redirige a `/home` y la sesión queda autenticada como `it_operario_de_produccion` con el rol `OPERARIO_DE_PRODUCCION`. |
| **CP-INT-SEG-02** | Inicio de sesión inválido | Clave incorrecta para un usuario existente; usuario inexistente con una clave cualquiera | Las credenciales no coinciden | Ambos redirigen a `/login?error=true` (el mismo error genérico, sin revelar si el usuario existe) y la sesión no queda autenticada. |
| **CP-INT-SEG-03** | Pantalla protegida sin sesión | `GET /lotes` sin usuario | Toda URL que no es pública exige autenticación | Redirige a `/login`. |
| **CP-INT-SEG-04** | Acción con un rol sin permiso | Rol `ENCARGADO_DE_DEPOSITO`. `POST /insumos/maltas` con CSRF y datos válidos | El alta de malta exige el rol `GERENTE_DE_PRODUCCION` | Redirige con los atributos flash `mensaje` "No tiene permisos para realizar esta acción" y `tipo` `danger`. No se guarda ninguna malta con ese nombre. |
| **CP-INT-SEG-05** | POST sin token CSRF | Rol `GERENTE_DE_PRODUCCION`. `POST /insumos/maltas` con datos válidos, primero sin token CSRF y después con el token | La protección CSRF está habilitada | Sin token: redirige a `/login?timeout` y no se guarda ninguna malta. Con token: redirige a `/insumos/maltas` y la malta queda guardada (una sola). |
