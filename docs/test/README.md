# Tests de integración

## Qué son

Los tests de integración ejecutan las funcionalidades principales del sistema de punta a punta sobre la aplicación completa: Spring Boot levantado con `@SpringBootTest`, la base PostgreSQL real con el esquema que crea Flyway (Hibernate en modo `validate`), Spring Security con el inicio de sesión, los roles y CSRF reales, los Controllers, los Services, los repositorios y las transacciones reales.

Cada flujo se recorre como lo hace un usuario: pedidos HTTP (`MockMvc`) a los endpoints del Controller con los parámetros del formulario y un usuario autenticado con su rol real. Al terminar, el test verifica el **estado final en la base de datos** (stock, estados, reservas, equipamiento, barriles, órdenes de compra). Los datos maestros que un flujo necesita (insumos, receta, equipos, barriles, cliente) se crean llamando directamente a los Services, con las mismas validaciones que en la aplicación.

## Diferencia con los tests unitarios

| | Tests unitarios | Tests de integración |
| --- | --- | --- |
| Alcance | Una clase (Service, Controller, entidad, utilitario) | Un flujo completo, del Controller a la base |
| Dependencias | Simuladas con Mockito; los Controllers con `@WebMvcTest` y los Services simulados | Reales; solo se reemplazan el envío de correo y la bitácora de auditoría asíncrona |
| Base de datos | No usan | PostgreSQL `maestrocervecero_test` con el esquema de Flyway |
| Qué detectan | Reglas de negocio y validaciones de cada clase | Consultas JPQL, índices y restricciones de la base, transacciones, bloqueos, seguridad y la colaboración entre módulos |
| Documentación | `docs/MetodologiaUP/Testing/casos_de_prueba/services/` y `controllers/` | `docs/test/integracion/` |

## Organización

- Código: `src/test/java/com/github/heikyudev/maestrocervecero/integracion/`. Cada clase termina en `IntegracionTest`.
- `IntegracionBase` concentra la configuración común y los ayudantes para crear datos maestros y usuarios por rol.
- Cada test corre dentro de una transacción que se revierte al terminar: la base queda igual que antes de la ejecución y los tests no dependen entre sí ni del orden en que corren.
- El envío de correo (`JavaMailSender`) y la bitácora de auditoría (`IAuditLogService`, que escribe en un hilo y una transacción propios) se reemplazan por simulaciones. Los procesos programados (cierre de solicitudes de cotización y recordatorios de retiro) se demoran 24 horas para que no corran durante los tests.
- Las entidades JPA se buscan solo en `persistence.entity`: algunos tests unitarios declaran entidades de prueba propias.
- Los IDs de los casos (`CP-INT-<FLUJO>-NN`) coinciden con el `@DisplayName` de cada método de test.

## Cómo ejecutarlos

### Localmente

Requisitos: PostgreSQL en `localhost:5432` con la base `maestrocervecero_test` y el usuario `AdminCerveza` / `admin` (perfil `test`, `src/test/resources/application-test.properties`). Flyway crea o actualiza el esquema al arrancar. La URL, el usuario y la clave se pueden reemplazar con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`.

Solo los tests de integración:

```bash
./mvnw test -Dtest='*IntegracionTest'
```

Toda la suite (unitarios e integración):

```bash
./mvnw test
```

Los tests no usan nunca `maestrocervecero_dev` ni la base de demostración.

### En CI

`.github/workflows/ci.yml` ejecuta `./mvnw test` con cada push a `main`. El job levanta un servicio `postgres:16` con la base vacía `maestrocervecero`, y los tests de integración se conectan a ella con `SPRING_PROFILES_ACTIVE=test` y `SPRING_DATASOURCE_URL`. No hace falta Mailpit: el envío de correo está simulado.

## Índice de casos de prueba

| Documento | Clase de test | Flujo |
| --- | --- | --- |
| [CasosPruebaIntegracionInfraestructura.md](integracion/CasosPruebaIntegracionInfraestructura.md) | `InfraestructuraIntegracionTest` | Esquema de Flyway, datos iniciales e índices únicos parciales |
| [CasosPruebaIntegracionSeguridad.md](integracion/CasosPruebaIntegracionSeguridad.md) | `SeguridadIntegracionTest` | Inicio de sesión, acceso por rol y CSRF |
| [CasosPruebaIntegracionComprasStock.md](integracion/CasosPruebaIntegracionComprasStock.md) | `ComprasStockIntegracionTest` | Proveedor, orden de compra, ingresos de insumo y ajustes de stock |
| [CasosPruebaIntegracionProduccion.md](integracion/CasosPruebaIntegracionProduccion.md) | `ProduccionIntegracionTest` | Planificación, lote, reservas, consumos, etapas y envasado |
| [CasosPruebaIntegracionBarriles.md](integracion/CasosPruebaIntegracionBarriles.md) | `BarrilesIntegracionTest` | Despacho, devolución y limpieza de barriles |
| [CasosPruebaIntegracionEquipamiento.md](integracion/CasosPruebaIntegracionEquipamiento.md) | `EquipamientoIntegracionTest` | Limpieza, falla, mantenimiento y anulación de operaciones del equipamiento |
