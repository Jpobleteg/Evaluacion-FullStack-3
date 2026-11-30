import { Pool } from "pg";

export const pool = new Pool({
  connectionString: process.env.DATABASE_URL ?? "postgres://mil_sabores:mil_sabores_dev@localhost:5432/mil_sabores",
  max: 10,
  idleTimeoutMillis: 30_000,
  connectionTimeoutMillis: 5_000,
});

pool.on("error", (error) => console.error("Error inesperado en el pool PostgreSQL:", error));
