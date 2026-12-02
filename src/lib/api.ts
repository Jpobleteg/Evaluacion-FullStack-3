import { db, Sesion } from "./store.ts";

interface ApiProduct {
  code: string;
  categoryId: string;
  category: string;
  name: string;
  description: string;
  price: number;
  offerPrice: number | null;
  stock: number;
  criticalStock: number;
  customizable: boolean;
  image: string | null;
}

interface ApiCategory { id: string; name: string; description: string }

function productoLocal(producto: ApiProduct) {
  return {
    codigo: producto.code, categoria: producto.category, nombre: producto.name,
    descripcion: producto.description, precio: producto.price,
    precioOferta: producto.offerPrice, stock: producto.stock,
    stockCritico: producto.criticalStock, personalizable: producto.customizable,
    imagen: producto.image || "img/logo.svg"
  };
}

function categoriaLocal(categoria: ApiCategory) {
  return { id: categoria.id, nombre: categoria.name, descripcion: categoria.description || "" };
}

interface ApiOrderLine {
  code: string;
  name: string;
  category: string;
  quantity: number;
  unitPrice: number;
  size: string;
  message: string;
}

export interface ApiOrder {
  number: string;
  createdAt: string;
  customerName: string;
  customerEmail: string;
  deliveryDate: string;
  deliveryAddress: string;
  deliveryRegion: string;
  deliveryCommune: string;
  deliveryInstructions: string;
  subtotal: number;
  discount: number;
  total: number;
  status: "EN_PREPARACION" | "LISTO" | "EN_CAMINO" | "ENTREGADO";
  items: ApiOrderLine[];
}

export interface NuevaOrden {
  items: Array<{ code: string; quantity: number; size: string; message: string }>;
  userRun?: string;
  customer: { name: string; surname: string; email: string };
  delivery: { date: string; address: string; region: string; commune: string; instructions: string };
  coupon?: string;
  cardNumber: string;
}

export class ApiError extends Error {
  constructor(message: string, public status: number) {
    super(message);
    this.name = "ApiError";
  }
}

async function solicitar<T>(ruta: string, opciones: RequestInit = {}): Promise<T> {
  let respuesta: Response;
  const enviar = async (token: string | null) => {
    const headers = new Headers(opciones.headers);
    headers.set("Accept", "application/json");
    if (token) headers.set("Authorization", `Bearer ${token}`);
    return fetch(`/api${ruta}`, {
      ...opciones,
      headers,
      credentials: opciones.credentials || "same-origin"
    });
  };
  let token = await Sesion.tokenParaSolicitud();
  try {
    respuesta = await enviar(token);
  } catch (error) {
    if (error instanceof DOMException && error.name === "AbortError") throw error;
    throw new Error("No fue posible comunicarse con el backend. Comprueba que la API esté iniciada.");
  }

  if (respuesta.status === 401 && token) {
    token = await Sesion.renovar();
    if (token) {
      try {
        respuesta = await enviar(token);
      } catch (error) {
        if (error instanceof DOMException && error.name === "AbortError") throw error;
        throw new Error("No fue posible comunicarse con el backend. Comprueba que la API esté iniciada.");
      }
    }
  }

  if (respuesta.status === 204) return undefined as T;
  let datos: { error?: string };
  try {
    datos = await respuesta.json();
  } catch {
    throw new Error("El backend devolvió una respuesta que no es JSON válido.");
  }
  if (!respuesta.ok) throw new ApiError(datos.error || `La solicitud falló (${respuesta.status}).`, respuesta.status);
  return datos as T;
}

export async function listarProductos(signal?: AbortSignal) {
  const productos = await solicitar<ApiProduct[]>("/products", { signal });
  return productos.map(productoLocal);
}

export async function sincronizarCatalogo() {
  const [productos, categorias] = await Promise.all([
    solicitar<ApiProduct[]>("/products"), solicitar<ApiCategory[]>("/categories")
  ]);
  db.productos.reemplazar(productos.map(productoLocal));
  db.categorias.reemplazar(categorias.map(categoriaLocal));
}

export async function crearProducto(producto: Record<string, unknown>) {
  await enviarProducto("POST", "/products", producto);
}

export async function actualizarProducto(codigo: string, producto: Record<string, unknown>) {
  await enviarProducto("PUT", `/products/${encodeURIComponent(codigo)}`, producto);
}

async function enviarProducto(method: "POST" | "PUT", ruta: string, producto: Record<string, unknown>) {
  const categorias = await solicitar<ApiCategory[]>("/categories");
  const categoria = categorias.find(item => item.name === producto.categoria);
  if (!categoria) throw new Error("La categoría seleccionada ya no existe. Actualiza la página.");
  await solicitar(ruta, {
    method, headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      code: producto.codigo, categoryId: categoria.id, name: producto.nombre,
      description: producto.descripcion, price: producto.precio,
      offerPrice: producto.precioOferta === "" ? null : producto.precioOferta,
      stock: producto.stock, criticalStock: producto.stockCritico === "" ? 0 : producto.stockCritico,
      customizable: producto.personalizable, image: producto.imagen
    })
  });
  await sincronizarCatalogo();
}

export async function eliminarProducto(codigo: string) {
  await solicitar(`/products/${encodeURIComponent(codigo)}`, { method: "DELETE" });
  await sincronizarCatalogo();
}

export async function crearCategoria(categoria: { nombre: string; descripcion: string }) {
  await enviarCategoria("POST", "/categories", categoria);
}

export async function actualizarCategoria(id: string, categoria: { nombre: string; descripcion: string }) {
  await enviarCategoria("PUT", `/categories/${encodeURIComponent(id)}`, categoria);
}

async function enviarCategoria(method: "POST" | "PUT", ruta: string, categoria: { nombre: string; descripcion: string }) {
  await solicitar(ruta, {
    method, headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ name: categoria.nombre.trim(), description: categoria.descripcion.trim() })
  });
  await sincronizarCatalogo();
}

export async function eliminarCategoria(id: string) {
  await solicitar(`/categories/${encodeURIComponent(id)}`, { method: "DELETE" });
  await sincronizarCatalogo();
}

export async function crearMensaje(mensaje: { name: string; email: string; subject: string; message: string }) {
  return solicitar("/messages", {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify(mensaje)
  });
}

export function crearOrden(orden: NuevaOrden) {
  const userRun = Sesion.actual()?.run;
  return solicitar<ApiOrder>("/orders", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ...orden, ...(userRun ? { userRun } : {}) })
  });
}

const estados = {
  EN_PREPARACION: "En preparación",
  LISTO: "Listo",
  EN_CAMINO: "En camino",
  ENTREGADO: "Entregado"
};

export function convertirOrden(
  orden: ApiOrder,
  cliente: { nombre: string; apellidos: string; correo: string },
  entrega: { fecha: string; calle: string; departamento: string; region: string; comuna: string; indicaciones: string },
  autorizacion: string
) {
  return {
    numero: orden.number,
    fecha: orden.createdAt,
    cliente: orden.customerName,
    datosCliente: cliente,
    correo: orden.customerEmail,
    items: orden.items.map(item => ({
      codigo: item.code,
      nombre: item.name,
      categoria: item.category,
      cantidad: item.quantity,
      unitario: item.unitPrice,
      tamano: item.size,
      mensaje: item.message
    })),
    subtotal: orden.subtotal,
    descuento: orden.discount,
    total: orden.total,
    entrega: { ...entrega, fecha: orden.deliveryDate, direccion: orden.deliveryAddress },
    autorizacion,
    estado: estados[orden.status]
  };
}
