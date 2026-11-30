import cors from "cors";
import express, { type ErrorRequestHandler } from "express";
import { z } from "zod";
import { pool } from "./db.js";
import { ApiError } from "./errors.js";
import { seedDatabase } from "./seed.js";
import { ORDER_STATES, createOrder } from "./business.js";
import { authenticate, authorize, login } from "./auth.js";

const app = express();
const port = Number(process.env.PORT ?? 3000);
const allowedOrigins = (process.env.CORS_ORIGIN ?? "http://localhost:5174,http://localhost:5173").split(",");

app.use(cors({ origin: allowedOrigins }));
app.use(express.json({ limit: "1mb" }));

app.post("/api/auth/login", async (request, response) => {
  const input = z.object({ email: z.string().email(), password: z.string().min(1) }).parse(request.body);
  const session = await login(input.email, input.password);
  if (!session) throw new ApiError(401, "Correo o contraseña incorrectos.");
  response.json(session);
});

app.get("/api/auth/me", authenticate, (request, response) => response.json(request.authUser));

app.get("/api/health", async (_request, response) => {
  const result = await pool.query<{ now: Date }>("SELECT NOW() AS now");
  response.json({ ok: true, database: "connected", time: result.rows[0]?.now });
});

app.get("/api/categories", async (_request, response) => {
  const result = await pool.query("SELECT id, name AS nombre, description AS descripcion FROM categories ORDER BY name");
  response.json(result.rows);
});

const categorySchema = z.object({ nombre: z.string().trim().min(2).max(80), descripcion: z.string().trim().max(500).default("") });
const slug = (value: string) => value.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "");

app.post("/api/categories", authenticate, authorize("Administrador"), async (request, response) => {
  const input = categorySchema.parse(request.body);
  const result = await pool.query(
    "INSERT INTO categories (id, name, description) VALUES ($1,$2,$3) RETURNING id, name AS nombre, description AS descripcion",
    [slug(input.nombre), input.nombre, input.descripcion],
  );
  response.status(201).json(result.rows[0]);
});

app.put("/api/categories/:id", authenticate, authorize("Administrador"), async (request, response) => {
  const input = categorySchema.parse(request.body);
  const result = await pool.query(
    "UPDATE categories SET name = $1, description = $2 WHERE id = $3 RETURNING id, name AS nombre, description AS descripcion",
    [input.nombre, input.descripcion, request.params.id],
  );
  if (!result.rowCount) throw new ApiError(404, "La categoría no existe.");
  response.json(result.rows[0]);
});

app.delete("/api/categories/:id", authenticate, authorize("Administrador"), async (request, response) => {
  const result = await pool.query("DELETE FROM categories WHERE id = $1 RETURNING id", [request.params.id]);
  if (!result.rowCount) throw new ApiError(404, "La categoría no existe.");
  response.status(204).end();
});

const productSchema = z.object({
  codigo: z.string().trim().min(2).max(20),
  categoriaId: z.string().trim().min(1),
  nombre: z.string().trim().min(2).max(120),
  descripcion: z.string().max(2000).default(""),
  precio: z.coerce.number().int().nonnegative(),
  precioOferta: z.preprocess(
    (value) => value === null || value === "" ? null : value === undefined ? undefined : Number(value),
    z.number().int().nonnegative().nullable(),
  ).optional(),
  stock: z.coerce.number().int().nonnegative(),
  stockCritico: z.coerce.number().int().nonnegative(),
  personalizable: z.boolean().default(false),
  imagen: z.string().max(1000).default(""),
}).refine((product) => product.precioOferta == null || product.precioOferta < product.precio, {
  message: "El precio de oferta debe ser menor que el precio normal.", path: ["precioOferta"],
});

const productSelect = `SELECT p.code AS codigo, p.category_id AS "categoriaId", c.name AS categoria,
  p.name AS nombre, p.description AS descripcion, p.price AS precio, p.offer_price AS "precioOferta",
  p.stock, p.critical_stock AS "stockCritico", p.customizable AS personalizable, p.image AS imagen
  FROM products p JOIN categories c ON c.id = p.category_id`;

app.get("/api/products", async (_request, response) => {
  const result = await pool.query(`${productSelect} ORDER BY p.name`);
  response.json(result.rows);
});

app.get("/api/products/:code", async (request, response) => {
  const result = await pool.query(`${productSelect} WHERE p.code = $1`, [request.params.code]);
  if (!result.rowCount) throw new ApiError(404, "El producto no existe.");
  response.json(result.rows[0]);
});

app.post("/api/products", authenticate, authorize("Administrador"), async (request, response) => {
  const product = productSchema.parse(request.body);
  const result = await pool.query(
    `INSERT INTO products (code, category_id, name, description, price, offer_price, stock, critical_stock, customizable, image)
     VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING code`,
    [product.codigo, product.categoriaId, product.nombre, product.descripcion, product.precio,
      product.precioOferta ?? null, product.stock, product.stockCritico, product.personalizable, product.imagen],
  );
  const created = await pool.query(`${productSelect} WHERE p.code = $1`, [result.rows[0].code]);
  response.status(201).json(created.rows[0]);
});

app.put("/api/products/:code", authenticate, authorize("Administrador"), async (request, response) => {
  const product = productSchema.parse({ ...request.body, codigo: request.params.code });
  const result = await pool.query(
    `UPDATE products SET category_id=$1, name=$2, description=$3, price=$4, offer_price=$5,
      stock=$6, critical_stock=$7, customizable=$8, image=$9 WHERE code=$10 RETURNING code`,
    [product.categoriaId, product.nombre, product.descripcion, product.precio, product.precioOferta ?? null,
      product.stock, product.stockCritico, product.personalizable, product.imagen, request.params.code],
  );
  if (!result.rowCount) throw new ApiError(404, "El producto no existe.");
  const updated = await pool.query(`${productSelect} WHERE p.code = $1`, [request.params.code]);
  response.json(updated.rows[0]);
});

app.delete("/api/products/:code", authenticate, authorize("Administrador"), async (request, response) => {
  const result = await pool.query("DELETE FROM products WHERE code = $1 RETURNING code", [request.params.code]);
  if (!result.rowCount) throw new ApiError(404, "El producto no existe.");
  response.status(204).end();
});

const orderSchema = z.object({
  items: z.array(z.object({
    code: z.string().min(1), quantity: z.number().int().min(1).max(10),
    size: z.enum(["S", "M", "L"]).optional(), message: z.string().max(50).optional(),
  })).min(1),
  coupon: z.string().optional(),
  userRun: z.string().optional(),
  customer: z.object({ name: z.string().min(1), surname: z.string().optional(), email: z.string().email() }).optional(),
  delivery: z.object({ date: z.string(), address: z.string().min(1), region: z.string().min(1), commune: z.string().min(1), instructions: z.string().optional() }),
  cardNumber: z.string().min(13).max(25),
});

app.post("/api/orders", async (request, response) => {
  const input = orderSchema.parse(request.body);
  response.status(201).json(await createOrder(input));
});

app.get("/api/orders", authenticate, async (request, response) => {
  const canSeeAll = request.authUser?.role === "Administrador" || request.authUser?.role === "Vendedor";
  const email = typeof request.query.email === "string" ? request.query.email : null;
  const result = await pool.query(
    `SELECT o.number, o.created_at AS fecha, o.customer_name AS cliente, o.customer_email AS correo,
      o.delivery AS entrega, o.subtotal, o.discount AS descuento, o.total, o.status AS estado,
      COALESCE(json_agg(json_build_object('codigo', i.product_code, 'nombre', i.product_name, 'categoria', i.category_name,
        'cantidad', i.quantity, 'unitario', i.unit_price, 'tamano', i.size, 'mensaje', i.message))
        FILTER (WHERE i.id IS NOT NULL), '[]') AS items
     FROM orders o LEFT JOIN order_items i ON i.order_number = o.number
     WHERE ($1::boolean OR lower(o.customer_email) = lower($2))
     GROUP BY o.number ORDER BY o.created_at DESC`, [canSeeAll, canSeeAll ? email : request.authUser!.email],
  );
  response.json(result.rows);
});

app.get("/api/orders/:number", authenticate, async (request, response) => {
  const canSeeAll = request.authUser?.role === "Administrador" || request.authUser?.role === "Vendedor";
  const result = await pool.query(
    `SELECT o.number, o.created_at AS fecha, o.customer_name AS cliente, o.customer_email AS correo,
      o.delivery AS entrega, o.subtotal, o.discount AS descuento, o.total, o.status AS estado,
      COALESCE(json_agg(json_build_object('codigo', i.product_code, 'nombre', i.product_name, 'categoria', i.category_name,
        'cantidad', i.quantity, 'unitario', i.unit_price, 'tamano', i.size, 'mensaje', i.message))
        FILTER (WHERE i.id IS NOT NULL), '[]') AS items
     FROM orders o LEFT JOIN order_items i ON i.order_number = o.number
     WHERE o.number = $1 AND ($2::boolean OR lower(o.customer_email) = lower($3)) GROUP BY o.number`,
    [request.params.number, canSeeAll, request.authUser!.email],
  );
  if (!result.rowCount) throw new ApiError(404, "La orden no existe.");
  response.json(result.rows[0]);
});

app.patch("/api/orders/:number/status", authenticate, authorize("Administrador", "Vendedor"), async (request, response) => {
  const input = z.object({ estado: z.enum(ORDER_STATES) }).parse(request.body);
  const result = await pool.query(
    "UPDATE orders SET status = $1 WHERE number = $2 RETURNING number, status AS estado",
    [input.estado, request.params.number],
  );
  if (!result.rowCount) throw new ApiError(404, "La orden no existe.");
  response.json(result.rows[0]);
});

app.get("/api/reports/summary", authenticate, authorize("Administrador"), async (_request, response) => {
  const result = await pool.query(
    `SELECT COALESCE((SELECT SUM(total) FROM orders), 0)::integer AS "ventasTotales",
      (SELECT COUNT(*) FROM orders)::integer AS "ordenesTotales",
      (SELECT COUNT(*) FROM products WHERE stock <= critical_stock)::integer AS "productosCriticos",
      (SELECT COALESCE(json_object_agg(status, quantity), '{}'::json) FROM
        (SELECT status, COUNT(*)::integer AS quantity FROM orders GROUP BY status) grouped) AS "ordenesPorEstado"`,
  );
  response.json(result.rows[0]);
});

const messageSchema = z.object({ nombre: z.string().trim().min(1).max(120), correo: z.string().email(), asunto: z.string().trim().min(1).max(160), mensaje: z.string().trim().min(1).max(3000) });
app.post("/api/messages", async (request, response) => {
  const input = messageSchema.parse(request.body);
  const result = await pool.query(
    "INSERT INTO contact_messages (name, email, subject, message) VALUES ($1,$2,$3,$4) RETURNING id, created_at AS fecha",
    [input.nombre, input.correo, input.asunto, input.mensaje],
  );
  response.status(201).json(result.rows[0]);
});

app.use((_request, _response, next) => next(new ApiError(404, "Ruta no encontrada.")));
const handleError: ErrorRequestHandler = (error, _request, response, _next) => {
  if (error instanceof ApiError) {
    response.status(error.status).json({ error: error.message });
    return;
  }
  if (error instanceof z.ZodError) {
    response.status(400).json({ error: "Los datos enviados no son válidos.", details: error.issues.map((issue) => ({ field: issue.path.join("."), message: issue.message })) });
    return;
  }
  const code = (error as { code?: string }).code;
  if (code === "23505") {
    response.status(409).json({ error: "Ya existe un registro con esos datos." });
    return;
  }
  if (code === "23503") {
    response.status(409).json({ error: "No se puede completar: el registro está relacionado con otros datos." });
    return;
  }
  console.error(error);
  response.status(500).json({ error: "Ocurrió un error interno en el servidor." });
};
app.use(handleError);

async function start(): Promise<void> {
  await pool.query("SELECT 1");
  await seedDatabase();
  app.listen(port, () => console.log(`API disponible en http://localhost:${port}/api`));
}

start().catch((error) => {
  console.error("No se pudo iniciar la API o conectar con PostgreSQL:", error);
  process.exit(1);
});
