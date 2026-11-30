import { pool } from "./db.js";
import { ApiError } from "./errors.js";

export const ORDER_STATES = ["En preparación", "Listo", "En camino", "Entregado"] as const;
const SIZE_FACTORS: Record<string, number> = { S: 1, M: 1.5, L: 2.2 };
const PROMO_CODE = "FELICES50";

type OrderRequest = {
  items: Array<{ code: string; quantity: number; size?: string; message?: string }>;
  coupon?: string;
  userRun?: string;
  customer?: { name: string; surname?: string; email: string };
  delivery: { date: string; address: string; region: string; commune: string; instructions?: string };
  cardNumber: string;
};

function luhn(number: string): boolean {
  let sum = 0;
  let double = false;
  for (let i = number.length - 1; i >= 0; i--) {
    let digit = Number(number[i]);
    if (double) {
      digit *= 2;
      if (digit > 9) digit -= 9;
    }
    sum += digit;
    double = !double;
  }
  return sum % 10 === 0;
}

function validateDeliveryDate(value: string): void {
  const date = new Date(`${value}T00:00:00`);
  if (Number.isNaN(date.getTime())) throw new ApiError(400, "La fecha de entrega no es válida.");
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const days = Math.round((date.getTime() - today.getTime()) / 86_400_000);
  if (days < 2) throw new ApiError(400, "La entrega debe ser al menos en 2 días más.");
  if (days > 60) throw new ApiError(400, "Solo aceptamos pedidos hasta 60 días en adelante.");
  if (date.getDay() === 0) throw new ApiError(400, "No hacemos entregas los domingos.");
}

function ageAtLeast50(birthDate: string): boolean {
  const birth = new Date(`${birthDate}T00:00:00`);
  const now = new Date();
  let age = now.getFullYear() - birth.getFullYear();
  if (now.getMonth() < birth.getMonth() || (now.getMonth() === birth.getMonth() && now.getDate() < birth.getDate())) age--;
  return age >= 50;
}

export async function createOrder(input: OrderRequest) {
  validateDeliveryDate(input.delivery.date);
  const card = input.cardNumber.replace(/\s/g, "");
  if (!/^\d{13,19}$/.test(card) || !luhn(card)) throw new ApiError(400, "El número de tarjeta no es válido.");
  if (card.startsWith("4000")) throw new ApiError(402, "El banco rechazó la transacción (fondos insuficientes).");

  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const userResult = input.userRun
      ? await client.query("SELECT * FROM users WHERE run = $1", [input.userRun])
      : input.customer?.email
        ? await client.query("SELECT * FROM users WHERE lower(email) = lower($1)", [input.customer.email])
        : { rows: [] };
    const user = userResult.rows[0];
    if (input.userRun && !user) throw new ApiError(404, "No existe el usuario indicado.");

    const codes = [...new Set(input.items.map((item) => item.code))].sort();
    const productsResult = await client.query(
      `SELECT p.*, c.name AS category_name FROM products p
       JOIN categories c ON c.id = p.category_id
       WHERE p.code = ANY($1::text[]) ORDER BY p.code FOR UPDATE OF p`,
      [codes],
    );
    const products = new Map<string, any>(productsResult.rows.map((row) => [row.code, row]));
    if (products.size !== codes.length) throw new ApiError(404, "Uno o más productos ya no están disponibles.");

    const quantities = new Map<string, number>();
    for (const item of input.items) quantities.set(item.code, (quantities.get(item.code) ?? 0) + item.quantity);
    for (const [code, quantity] of quantities) {
      const product = products.get(code)!;
      if (quantity > product.stock) throw new ApiError(409, `Solo quedan ${product.stock} unidades de ${product.name}.`);
    }

    const lines = input.items.map((item) => {
      const product = products.get(item.code)!;
      const base = product.offer_price ?? product.price;
      const unitPrice = Math.round(Number(base) * (SIZE_FACTORS[item.size ?? "S"] ?? 1));
      return { ...item, product, unitPrice, subtotal: unitPrice * item.quantity };
    });
    const subtotal = lines.reduce((sum, line) => sum + line.subtotal, 0);

    const currentYear = new Date().getFullYear();
    const birthDate = user?.birth_date ? new Date(user.birth_date) : null;
    const birthdayBenefit = Boolean(user && user.email.toLowerCase().endsWith("@duoc.cl") && birthDate &&
      birthDate.getMonth() === new Date().getMonth() && birthDate.getDate() === new Date().getDate() &&
      user.free_cake_year !== currentYear);
    const cakeLines = birthdayBenefit ? lines.filter((line) => /torta|cheesecake/i.test(line.product.name) || /^Tortas/.test(line.product.category_name)) : [];
    const freeCakeLine = cakeLines.sort((a, b) => b.unitPrice - a.unitPrice)[0];
    const cakeDiscount = freeCakeLine?.unitPrice ?? 0;

    let percentage = user && ageAtLeast50(String(user.birth_date).slice(0, 10)) ? 50 : 0;
    if (!percentage && (user?.promo_code?.toUpperCase() === PROMO_CODE || input.coupon?.trim().toUpperCase() === PROMO_CODE)) percentage = 10;
    const percentDiscount = Math.round((subtotal - cakeDiscount) * percentage / 100);
    const discount = cakeDiscount + percentDiscount;
    const total = Math.max(0, subtotal - discount);
    const auth = `AUT${Date.now().toString().slice(-6)}`;
    const sequence = await client.query<{ value: string }>("SELECT nextval('order_number_seq')::text AS value");
    const number = `B${sequence.rows[0]!.value.padStart(5, "0")}`;
    const customerName = input.customer
      ? `${input.customer.name} ${input.customer.surname ?? ""}`.trim()
      : user ? `${user.first_name} ${user.last_name}` : "Invitado";
    const customerEmail = input.customer?.email ?? user?.email ?? "";

    await client.query(
      `INSERT INTO orders (number, user_run, customer_name, customer_email, delivery, subtotal, discount, total, payment_authorization, status)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,'En preparación')`,
      [number, user?.run ?? null, customerName, customerEmail, input.delivery, subtotal, discount, total, auth],
    );
    for (const line of lines) {
      await client.query(
        `INSERT INTO order_items (order_number, product_code, product_name, category_name, quantity, unit_price, size, message)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8)`,
        [number, line.product.code, line.product.name, line.product.category_name, line.quantity,
          line.unitPrice, line.size ?? "", line.message?.trim() ?? ""],
      );
    }
    for (const [code, quantity] of quantities) {
      await client.query("UPDATE products SET stock = stock - $1 WHERE code = $2", [quantity, code]);
    }
    if (cakeDiscount && user) await client.query("UPDATE users SET free_cake_year = $1 WHERE run = $2", [currentYear, user.run]);

    await client.query("COMMIT");
    return { number, customer: customerName, email: customerEmail, items: lines.map((line) => ({
      code: line.product.code, name: line.product.name, category: line.product.category_name,
      quantity: line.quantity, unitPrice: line.unitPrice, size: line.size ?? "", message: line.message?.trim() ?? "",
    })), subtotal, discount, percentage, total, delivery: input.delivery, authorization: auth, status: "En preparación" };
  } catch (error) {
    await client.query("ROLLBACK");
    throw error;
  } finally {
    client.release();
  }
}
