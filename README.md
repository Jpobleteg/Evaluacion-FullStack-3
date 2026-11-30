# Pastelería Mil Sabores — Versión React + TypeScript

Migración a **React + TypeScript + Vite** del sitio original hecho con HTML, CSS y JavaScript.
Se mantiene el diseño, los datos, las validaciones y las reglas de negocio del sitio. El frontend conserva su almacenamiento local y el proyecto incorpora una API TypeScript con PostgreSQL para persistir el catálogo, usuarios, órdenes y mensajes.

## Requisitos

- [Node.js](https://nodejs.org/) 
- Visual Studio Code
- Docker Desktop con Docker Compose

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
   Se abrirá el navegador en (http://localhost:5174/). Los cambios en el código se ven al instante.

## Backend y base de datos

La base de datos usa PostgreSQL en Docker. La API está implementada en `server/` con Express y TypeScript; al iniciar espera a que PostgreSQL esté disponible y carga el catálogo y las cuentas de demostración si aún no existen.

1. Inicia PostgreSQL y la API:
   ```bash
   docker compose up -d --build
   ```
2. Comprueba la conexión en <http://localhost:3000/api/health>. La respuesta debe incluir `"database":"connected"`.
3. Inicia el frontend en otra terminal con `npm run dev`.

Para desarrollar la API fuera de Docker, usa `docker compose up -d db`, `npm run install:api` y `npm run dev:api`.

### Endpoints principales

- `GET /api/health`: comprueba la conexión PostgreSQL.
- `POST /api/auth/login` y `GET /api/auth/me`: inicio y consulta de sesión con token firmado.
- `GET /api/products` y `GET /api/categories`: consulta del catálogo.
- `POST`, `PUT` y `DELETE /api/products` y `/api/categories`: mantenimiento del catálogo.
- `POST /api/orders`: calcula descuentos y crea una orden en una transacción que valida y descuenta stock.
- `GET /api/orders`, `GET /api/orders/:number` y `PATCH /api/orders/:number/status`: consulta y seguimiento de órdenes autenticado; clientes solo consultan las suyas.
- `GET /api/reports/summary`: resumen para reportes.
- `POST /api/messages`: guarda mensajes de contacto.

### Modelo relacional

`categories` se relaciona con `products`; `users` se relaciona con `orders`; `orders` tiene múltiples `order_items`. `contact_messages` almacena los mensajes de contacto. Las claves foráneas, restricciones de stock/precio y estados válidos protegen la consistencia de los datos.

### Reglas de negocio del backend

- Mantiene los precios de oferta y los factores de tamaño S, M y L.
- Aplica 50% desde los 50 años, 10% por FELICES50 y la torta gratuita anual de cumpleaños para cuentas Duoc.
- Simula el rechazo de tarjetas que comienzan en `4000` y valida el dígito Luhn.
- Rechaza entregas con menos de 2 días, más de 60 días o en domingo.
- Bloquea las filas de productos al crear una orden para impedir sobreventa; el pedido, sus líneas y el descuento de stock se confirman juntos o se revierten juntos.
- Impide eliminar categorías que aún tienen productos.
- Protege el mantenimiento del catálogo y los reportes para administradores; vendedores pueden actualizar estados de órdenes.


### Cuentas de prueba

Rol / Correo / Contraseña 

Administrador /  admin@duoc.cl / admin123 
Vendedor / vendedor@duoc.cl / vende123 
Cliente (65 años, 50% dcto.) / rosa@gmail.com / rosa1234 



## Qué cambió respecto a la versión HTML

- Las páginas son componentes React; el header, la barra de sesión y el footer se escriben una sola vez.
- El HTML que antes se armaba con `innerHTML` ahora es JSX (React escapa el texto solo, ya no hace falta `escapar()`).
- La validación se hace con el hook `useFormulario`, con los mismos mensajes y momentos de validación.
- El control de acceso por rol del panel se hace con el componente `<RequiereRol>` en las rutas.
- La lógica de negocio (`store.js`, `validaciones.js`, `data.js`) es la misma, ahora como módulos ES.


## Roles

- **Administrador:** acceso total.
- **Vendedor:** ve dashboard, productos (lista y detalle) y órdenes; las rutas restringidas lo redirigen.
- **Cliente:** solo accede a la tienda.
