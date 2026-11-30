import { randomBytes, scryptSync } from "node:crypto";
import { CATEGORIAS_BASE, PRODUCTOS_BASE, USUARIOS_BASE } from "../../src/lib/data.js";
import { pool } from "./db.js";

export async function seedDatabase(): Promise<void> {
  for (const category of CATEGORIAS_BASE) {
    await pool.query(
      `INSERT INTO categories (id, name, description) VALUES ($1, $2, $3)
       ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, description = EXCLUDED.description`,
      [category.id, category.nombre, category.descripcion],
    );
  }

  for (const product of PRODUCTOS_BASE) {
    const category = CATEGORIAS_BASE.find((item) => item.nombre === product.categoria);
    if (!category) continue;
    await pool.query(
      `INSERT INTO products (code, category_id, name, description, price, offer_price, stock, critical_stock, customizable, image)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10)
       ON CONFLICT (code) DO NOTHING`,
      [product.codigo, category.id, product.nombre, product.descripcion, product.precio,
        product.precioOferta ?? null, product.stock, product.stockCritico, product.personalizable, product.imagen ?? ""],
    );
  }

  for (const user of USUARIOS_BASE) {
    const salt = randomBytes(16).toString("hex");
    const passwordHash = `${salt}:${scryptSync(user.password, salt, 64).toString("hex")}`;
    await pool.query(
      `INSERT INTO users (run, first_name, last_name, email, password_hash, birth_date, role, region, commune, address, promo_code)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11)
       ON CONFLICT (run) DO NOTHING`,
      [user.run, user.nombre, user.apellidos, user.correo, passwordHash, user.fechaNacimiento,
        user.tipo, user.region, user.comuna, user.direccion, user.codigoPromo ?? ""],
    );
  }
}
