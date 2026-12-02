# Pastelería Mil Sabores — Versión React + TypeScript

Migración a **React + TypeScript + Vite** del sitio original hecho con HTML, CSS y JavaScript.
Se mantiene el diseño, los datos, las validaciones y las reglas de negocio del sitio. El frontend está escrito en React + TypeScript y el backend usa Spring Boot, PostgreSQL y Docker.

## Requisitos

- [Node.js](https://nodejs.org/)
- Visual Studio Code
- Docker Desktop con Docker Compose
- Java 25 LTS (para ejecutar el backend fuera de Docker)
- Maven 3.9 o posterior (solo para ejecutar el backend fuera de Docker)

## Cómo ejecutarlo en VS Code

1. Descomprime la carpeta y ábrela en VS Code (*Archivo → Abrir carpeta…*).
2. Abre la terminal integrada (*Terminal → Nueva terminal*).
3. Instala las dependencias (solo la primera vez):
   ```bash
   npm install
   ```
4. Inicia el servidor de desarrollo:
   ```bash
   npm run dev
   ```
   Se abrirá el navegador en <http://localhost:5174/>. Los cambios en el código se ven al instante.

## Backend y base de datos

La base de datos usa PostgreSQL en Docker. El backend de `server/` usa Spring Boot, Spring Data JPA, Flyway y Spring Security. Flyway crea el esquema al iniciar, y la aplicación carga las categorías, productos y cuentas de demostración cuando faltan.

El catálogo que usa la tienda se sincroniza con Spring Boot al iniciar. Las compras se procesan en el backend y PostgreSQL conserva las órdenes e inventario.

1. Inicia PostgreSQL y la API:
   ```powershell
   docker compose up -d --build
   ```
   Docker Compose lee automáticamente el archivo `.env` de la raíz del proyecto. Este archivo contiene las credenciales de demostración de PostgreSQL, la clave JWT y la opción para crear las cuentas de prueba:

   ```dotenv
   POSTGRES_DB=mil_sabores
   POSTGRES_USER=mil_sabores
   POSTGRES_PASSWORD=mil_sabores_dev
   DEMO_USERS_ENABLED=true
   REFRESH_COOKIE_SECURE=false
   JWT_SECRET_BASE64=<clave Base64 de al menos 32 bytes>
   ```

   Las cuentas de demostración solo se crean con `DEMO_USERS_ENABLED=true`. Las credenciales incluidas son exclusivamente para desarrollo y la evaluación académica; no deben reutilizarse en producción. En producción, usa un gestor de secretos y HTTPS, y provisiona la cuenta administradora inicial mediante un proceso operativo seguro con una contraseña BCrypt.

2. Comprueba la conexión en <http://localhost:8080/api/health>. Si la API y PostgreSQL están conectados, verás:
   ```json
   {"database":"connected","ok":true}
   ```

3. Inicia el frontend en otra terminal con `npm run dev`.

Para ejecutar Spring Boot fuera de Docker, inicia primero la base con `docker compose up -d db` y después ejecuta `mvn -f server/pom.xml spring-boot:run`.

La documentación interactiva Swagger está en <http://localhost:8080/swagger-ui.html> y el documento OpenAPI en <http://localhost:8080/v3/api-docs>. Para probar rutas protegidas, inicia sesión en `/api/auth/login` y usa el access token con **Authorize**. Las cuentas de demostración se siembran con contraseñas cifradas.

Con los servicios iniciados (`docker compose up -d`), abre Swagger UI desde PowerShell:
```powershell
Start-Process "http://localhost:8080/swagger-ui.html"
```

Para listar las rutas disponibles desde PowerShell:
```powershell
$openApi = Invoke-RestMethod "http://localhost:8080/v3/api-docs"
$openApi.paths.PSObject.Properties.Name
```

Las pruebas de integración de `server/` usan H2 en memoria y revisan conexión, CRUD de categorías/productos/usuarios/órdenes y publicación de rutas en OpenAPI. Se ejecutan con `mvn -f server/pom.xml test`.

### Endpoints principales

- `POST /api/auth/register`: crea una cuenta de cliente y establece una sesión.
- `POST /api/auth/login`: valida correo y contraseña con BCrypt, devuelve un access token JWT de 15 minutos y establece el refresh token aleatorio de 7 días en una cookie `HttpOnly`.
- `POST /api/auth/refresh`: lee la cookie `HttpOnly`, rota el refresh token y devuelve un nuevo access token.
- `POST /api/auth/logout`: revoca la familia del refresh token y elimina la cookie.
- Para rutas protegidas, envía `Authorization: Bearer <accessToken>`.
- `GET /api/health`: comprueba la conexión PostgreSQL.
- `GET`, `POST`, `PUT /{id}` y `DELETE /{id}` en `/api/categories` y `/api/products`: CRUD del catálogo. Las lecturas son públicas; la escritura requiere administrador.
- `GET`, `POST`, `PUT /{run}` y `DELETE /{run}` en `/api/users`: CRUD de usuarios, solo administrador. Las contraseñas se guardan con BCrypt y nunca se devuelven en las respuestas.
- `POST /api/orders`: calcula descuentos, simula el pago y crea la orden en una transacción que valida y descuenta stock.
- `GET`, `PUT /{number}` y `DELETE /{number}` en `/api/orders`: consulta, actualización de estado y eliminación con reposición de stock. Requiere autenticación; clientes solo consultan sus órdenes.
- `GET /api/reports/summary`: resumen para reportes.
- `GET`, `POST`, `PUT /{id}` y `DELETE /{id}` en `/api/messages`: CRUD de mensajes. El envío es público; su administración requiere administrador.

### Modelo relacional

`categories` se relaciona con `products`; `users` se relaciona con `orders`; `orders` tiene múltiples `order_items`, que conservan una copia del precio y el nombre del producto. `contact_messages` almacena los mensajes de contacto. Las claves foráneas, restricciones de stock/precio y estados válidos protegen la consistencia de los datos. Las entidades y relaciones Java se mantienen en `server/src/main/java/cl/milsabores/api/model/` y el esquema versionado en `server/src/main/resources/db/migration/`.

### Reglas de negocio del backend

- Mantiene los precios de oferta y los factores de tamaño S, M y L.
- Aplica 50% desde los 50 años, 10% por FELICES50 y la torta gratuita anual de cumpleaños para cuentas Duoc.
- Simula el rechazo de tarjetas que comienzan en `4000` y valida el dígito Luhn.
- Rechaza entregas con menos de 2 días, más de 60 días o en domingo.
- Bloquea las filas de productos al crear una orden para impedir sobreventa; el pedido, sus líneas y el descuento de stock se confirman juntos o se revierten juntos.
- Impide eliminar categorías que aún tienen productos.
- Protege el mantenimiento del catálogo y los reportes para administradores; vendedores pueden actualizar estados de órdenes.
- Usa access tokens JWT firmados con HS256 y roles `ADMINISTRADOR`, `VENDEDOR` y `CLIENTE`. Las operaciones protegidas conservan sus permisos por rol; los clientes solo consultan sus órdenes.
- El secreto de firma se configura mediante `JWT_SECRET_BASE64` en `.env` y debe contener al menos 32 bytes aleatorios codificados en Base64. El valor incluido en el repositorio corresponde únicamente al entorno académico de demostración; producción debe reemplazarlo mediante un gestor de secretos.
- Los refresh tokens son aleatorios, de un solo uso y se almacenan solo como hashes SHA-256. Si se reutiliza uno ya rotado, se revoca su familia. Logout revoca los refresh tokens, mientras que los access tokens existentes expiran en un máximo de 15 minutos.
- Swagger incluye **Authorize** para usar el esquema Bearer JWT en las operaciones protegidas.

## Integración frontend/backend

- Al iniciar, React solicita `GET /api/products` y `GET /api/categories`, y adapta las respuestas al modelo de catálogo que ya usa la interfaz.
- El panel de administración crea, edita y elimina productos y categorías mediante los endpoints protegidos de Spring Boot. Después de cada cambio, vuelve a cargar productos y categorías desde PostgreSQL para mantener la tienda sincronizada.
- El formulario de contacto crea mensajes con `POST /api/messages`; el panel puede listarlos con `GET /api/messages` usando una sesión de administrador.
- Al abrir el panel, el frontend carga las órdenes desde `/api/orders`; los cambios de estado y eliminaciones se envían al backend. El panel administrativo también consume el CRUD de `/api/users` y `/api/messages`, y `/api/reports/summary` aporta los indicadores de ventas.
- El historial de compras se carga desde `/api/orders`; el perfil propio se actualiza con `PUT /api/users/me`, que conserva el rol y comprueba la contraseña actual si se solicita cambiarla.
- El frontend restaura la sesión al cargar mediante `POST /api/auth/refresh`. El access token se conserva solo en memoria; el refresh token permanece en una cookie `HttpOnly`, `SameSite=Strict`, limitada a `/api/auth`. Las solicitudes protegidas incluyen el access token Bearer y una respuesta 401 provoca como máximo una renovación y un reintento. El estado de autenticación y los tokens no se guardan en `localStorage`.
- Iniciar sesión y registrarse usan el backend; el logout solicita la revocación de la sesión en el servidor.
- Al pagar, el frontend envía `POST /api/orders` con líneas, entrega, datos del cliente y tarjeta de prueba. Spring Boot valida el pago y la fecha, calcula el total desde los precios del servidor, comprueba el stock y registra la orden y el descuento de inventario dentro de una transacción PostgreSQL.
- La respuesta `OrderResponse` se convierte al modelo local que muestran la boleta y el panel. El inventario local se actualiza al confirmar; una nueva carga vuelve a sincronizarlo desde la API. Errores HTTP se muestran en el checkout y el carrito se conserva.
- La tarjeta de prueba se transmite al backend para validar la pasarela simulada; no se guarda en el navegador ni en PostgreSQL. No usar tarjetas reales en este entorno de demostración.
- Vite reenvía `/api` a Spring Boot en `localhost:8080`; `GET /api/health` permite comprobar la API y su conexión con PostgreSQL.

Para validar la API:
```bash
npm test
npm run build
mvn -f server/pom.xml test
```

### Cuentas de prueba

Estas cuentas solo se siembran cuando `DEMO_USERS_ENABLED=true`:

Rol / Correo / Contraseña

Administrador / admin@duoc.cl / admin123
Vendedor / vendedor@duoc.cl / vende123
Cliente (65 años, 50% dcto.) / rosa@gmail.com / rosa1234

## Qué cambió respecto a la versión HTML

- Las páginas son componentes React + TypeScript; el header, la barra de sesión y el footer se escriben una sola vez.
- El HTML que antes se armaba con `innerHTML` ahora es JSX (React escapa el texto solo, ya no hace falta `escapar()`).
- La validación se hace con el hook `useFormulario`, con los mismos mensajes y momentos de validación.
- El control de acceso por rol del panel se hace con el componente `<RequiereRol>` en las rutas.
- La lógica de negocio (`store.ts`, `validaciones.ts`, `data.ts`) es la misma, ahora como módulos ES.

## Roles

- **Administrador:** acceso total.
- **Vendedor:** ve dashboard, productos (lista y detalle) y órdenes; las rutas restringidas lo redirigen.
- **Cliente:** solo accede a la tienda.
