CREATE TABLE categories (
  id VARCHAR(100) PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(1000) NOT NULL DEFAULT ''
);

CREATE TABLE users (
  run VARCHAR(12) PRIMARY KEY,
  first_name VARCHAR(100) NOT NULL,
  last_name VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  birth_date DATE NOT NULL,
  role VARCHAR(20) NOT NULL CHECK (role IN ('ADMINISTRADOR', 'VENDEDOR', 'CLIENTE')),
  region VARCHAR(120) NOT NULL,
  commune VARCHAR(100) NOT NULL,
  address VARCHAR(250) NOT NULL,
  promo_code VARCHAR(30) NOT NULL DEFAULT '',
  free_cake_year INTEGER
);

CREATE TABLE products (
  code VARCHAR(20) PRIMARY KEY,
  category_id VARCHAR(100) NOT NULL REFERENCES categories(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  name VARCHAR(160) NOT NULL,
  description VARCHAR(2500) NOT NULL DEFAULT '',
  price INTEGER NOT NULL CHECK (price >= 0),
  offer_price INTEGER CHECK (offer_price IS NULL OR (offer_price >= 0 AND offer_price < price)),
  stock INTEGER NOT NULL CHECK (stock >= 0),
  critical_stock INTEGER NOT NULL CHECK (critical_stock >= 0),
  customizable BOOLEAN NOT NULL DEFAULT FALSE,
  image VARCHAR(1000) NOT NULL DEFAULT ''
);

CREATE TABLE orders (
  number VARCHAR(20) PRIMARY KEY,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  user_run VARCHAR(12) REFERENCES users(run) ON DELETE SET NULL,
  customer_name VARCHAR(220) NOT NULL,
  customer_email VARCHAR(180) NOT NULL DEFAULT '',
  delivery_date DATE NOT NULL,
  delivery_address VARCHAR(300) NOT NULL,
  delivery_region VARCHAR(120) NOT NULL,
  delivery_commune VARCHAR(100) NOT NULL,
  delivery_instructions VARCHAR(500) NOT NULL DEFAULT '',
  subtotal INTEGER NOT NULL CHECK (subtotal >= 0),
  discount INTEGER NOT NULL CHECK (discount >= 0),
  total INTEGER NOT NULL CHECK (total >= 0),
  payment_authorization VARCHAR(30) NOT NULL,
  status VARCHAR(30) NOT NULL CHECK (status IN ('EN_PREPARACION', 'LISTO', 'EN_CAMINO', 'ENTREGADO'))
);

CREATE TABLE order_items (
  id BIGSERIAL PRIMARY KEY,
  order_number VARCHAR(20) NOT NULL REFERENCES orders(number) ON DELETE CASCADE,
  product_code VARCHAR(20) NOT NULL REFERENCES products(code) ON DELETE RESTRICT,
  product_name VARCHAR(160) NOT NULL,
  category_name VARCHAR(100) NOT NULL,
  quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 10),
  unit_price INTEGER NOT NULL CHECK (unit_price >= 0),
  size VARCHAR(1) NOT NULL DEFAULT 'S',
  message VARCHAR(50) NOT NULL DEFAULT ''
);

CREATE TABLE contact_messages (
  id BIGSERIAL PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  message VARCHAR(3000) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE SEQUENCE order_number_seq START 1;
CREATE INDEX products_category_idx ON products(category_id);
CREATE INDEX orders_email_idx ON orders(customer_email);
CREATE INDEX orders_status_idx ON orders(status);
