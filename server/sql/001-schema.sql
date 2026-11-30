CREATE TABLE IF NOT EXISTS categories (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  description TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS users (
  run TEXT PRIMARY KEY,
  first_name TEXT NOT NULL,
  last_name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  birth_date DATE NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('Administrador', 'Vendedor', 'Cliente')),
  region TEXT NOT NULL,
  commune TEXT NOT NULL,
  address TEXT NOT NULL,
  promo_code TEXT NOT NULL DEFAULT '',
  free_cake_year INTEGER
);

CREATE TABLE IF NOT EXISTS products (
  code TEXT PRIMARY KEY,
  category_id TEXT NOT NULL REFERENCES categories(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  name TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  price INTEGER NOT NULL CHECK (price >= 0),
  offer_price INTEGER CHECK (offer_price IS NULL OR (offer_price >= 0 AND offer_price < price)),
  stock INTEGER NOT NULL DEFAULT 0 CHECK (stock >= 0),
  critical_stock INTEGER NOT NULL DEFAULT 0 CHECK (critical_stock >= 0),
  customizable BOOLEAN NOT NULL DEFAULT FALSE,
  image TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS orders (
  number TEXT PRIMARY KEY,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  user_run TEXT REFERENCES users(run) ON DELETE SET NULL,
  customer_name TEXT NOT NULL,
  customer_email TEXT NOT NULL DEFAULT '',
  delivery JSONB NOT NULL,
  subtotal INTEGER NOT NULL CHECK (subtotal >= 0),
  discount INTEGER NOT NULL CHECK (discount >= 0),
  total INTEGER NOT NULL CHECK (total >= 0),
  payment_authorization TEXT NOT NULL,
  status TEXT NOT NULL CHECK (status IN ('En preparación', 'Listo', 'En camino', 'Entregado'))
);

CREATE TABLE IF NOT EXISTS order_items (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  order_number TEXT NOT NULL REFERENCES orders(number) ON DELETE CASCADE,
  product_code TEXT NOT NULL REFERENCES products(code) ON DELETE RESTRICT,
  product_name TEXT NOT NULL,
  category_name TEXT NOT NULL,
  quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 10),
  unit_price INTEGER NOT NULL CHECK (unit_price >= 0),
  size TEXT NOT NULL DEFAULT '',
  message TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS contact_messages (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name TEXT NOT NULL,
  email TEXT NOT NULL,
  subject TEXT NOT NULL,
  message TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE SEQUENCE IF NOT EXISTS order_number_seq START 1;
CREATE INDEX IF NOT EXISTS products_category_idx ON products(category_id);
CREATE INDEX IF NOT EXISTS orders_email_idx ON orders(customer_email);
CREATE INDEX IF NOT EXISTS orders_status_idx ON orders(status);
CREATE INDEX IF NOT EXISTS order_items_product_idx ON order_items(product_code);
