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
interface ApiUser {
  run: string; firstName: string; lastName: string; email: string; birthDate: string | null;
  role: "ADMINISTRADOR" | "VENDEDOR" | "CLIENTE"; region: string; commune: string;
  address: string; promoCode: string; freeCakeYear: number | null;
}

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

const rolesLocales = { ADMINISTRADOR: "Administrador", VENDEDOR: "Vendedor", CLIENTE: "Cliente" };
const rolesApi = { Administrador: "ADMINISTRADOR", Vendedor: "VENDEDOR", Cliente: "CLIENTE" };

function usuarioLocal(usuario: ApiUser) {
  return {
    run: usuario.run, nombre: usuario.firstName, apellidos: usuario.lastName, correo: usuario.email,
    fechaNacimiento: usuario.birthDate || "", tipo: rolesLocales[usuario.role], region: usuario.region,
    comuna: usuario.commune, direccion: usuario.address, codigoPromo: usuario.promoCode || "",
    tortaGratisAnio: usuario.freeCakeYear, telefono: "", preferencias: []
  };
}

export async function sincronizarUsuarios() {
  const usuarios = await solicitar<ApiUser[]>("/users");
  db.usuarios.reemplazar(usuarios.map(usuarioLocal));
}

function usuarioRequest(usuario: Record<string, unknown>) {
  return {
    run: usuario.run, firstName: usuario.nombre, lastName: usuario.apellidos,
    email: usuario.correo, password: usuario.password || null,
    birthDate: usuario.fechaNacimiento || null, role: rolesApi[String(usuario.tipo)],
    region: usuario.region, commune: usuario.comuna, address: usuario.direccion,
    promoCode: usuario.codigoPromo || ""
  };
}

export async function crearUsuario(usuario: Record<string, unknown>) {
  await solicitar("/users", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(usuarioRequest(usuario)) });
  await sincronizarUsuarios();
}

export async function actualizarUsuario(run: string, usuario: Record<string, unknown>) {
  await solicitar(`/users/${encodeURIComponent(run)}`, { method: "PUT", headers: { "Content-Type": "application/json" }, body: JSON.stringify(usuarioRequest(usuario)) });
  await sincronizarUsuarios();
}

export async function eliminarUsuario(run: string) {
  await solicitar(`/users/${encodeURIComponent(run)}`, { method: "DELETE" });
  await sincronizarUsuarios();
}

export async function actualizarPerfil(datos: Record<string, unknown>) {
  const respuesta = await solicitar<ApiUser>("/users/me", {
    method: "PUT", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      firstName: datos.nombre, lastName: datos.apellidos, birthDate: datos.fechaNacimiento || null,
      region: datos.region, commune: datos.comuna, address: datos.direccion, promoCode: datos.codigoPromo || "",
      currentPassword: datos.actual || null, newPassword: datos.nueva || null
    })
  });
  const usuario = { ...(db.usuarios.obtener(respuesta.run) || {}), ...usuarioLocal(respuesta) };
  if (db.usuarios.existe(usuario.run)) db.usuarios.actualizar(usuario.run, usuario);
  else db.usuarios.crear(usuario);
  return usuario;
}

const estadosOrden = {
  EN_PREPARACION: "En preparación", LISTO: "Listo", EN_CAMINO: "En camino", ENTREGADO: "Entregado"
};
const estadosOrdenApi = Object.fromEntries(Object.entries(estadosOrden).map(([api, local]) => [local, api]));

function ordenLocal(orden: ApiOrder) {
  return {
    numero: orden.number, fecha: orden.createdAt, cliente: orden.customerName,
    datosCliente: { nombre: orden.customerName, apellidos: "", correo: orden.customerEmail },
    correo: orden.customerEmail,
    items: orden.items.map(item => ({ codigo: item.code, nombre: item.name, categoria: item.category,
      cantidad: item.quantity, unitario: item.unitPrice, tamano: item.size, mensaje: item.message })),
    subtotal: orden.subtotal, descuento: orden.discount, total: orden.total,
    entrega: { fecha: orden.deliveryDate, direccion: orden.deliveryAddress, region: orden.deliveryRegion,
      comuna: orden.deliveryCommune, indicaciones: orden.deliveryInstructions },
    autorizacion: "", estado: estadosOrden[orden.status]
  };
}

export async function sincronizarOrdenes() {
  const ordenes = await solicitar<ApiOrder[]>("/orders");
  db.ordenes.reemplazar(ordenes.map(ordenLocal));
}

export async function actualizarEstadoOrden(numero: string, estado: string) {
  const orden = await solicitar<ApiOrder>(`/orders/${encodeURIComponent(numero)}`, {
    method: "PUT", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ status: estadosOrdenApi[estado] })
  });
  db.ordenes.actualizar(numero, ordenLocal(orden));
}

export async function eliminarOrden(numero: string) {
  await solicitar(`/orders/${encodeURIComponent(numero)}`, { method: "DELETE" });
  await sincronizarOrdenes();
}

export function obtenerResumenApi() {
  return solicitar<{ ventasTotales: number; ordenesTotales: number; productosCriticos: number }>("/reports/summary");
}

export async function listarMensajes() {
  const mensajes = await solicitar<Array<{ id: number; name: string; email: string; subject: string; message: string; createdAt: string }>>("/messages");
  db.mensajes.reemplazar(mensajes.map(m => ({ id: String(m.id), nombre: m.name, correo: m.email,
    asunto: m.subject, comentario: m.message, fecha: m.createdAt })));
}

export async function actualizarMensaje(id: string, mensaje: Record<string, unknown>) {
  await solicitar(`/messages/${encodeURIComponent(id)}`, {
    method: "PUT", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ name: mensaje.nombre, email: mensaje.correo, subject: mensaje.asunto, message: mensaje.comentario })
  });
  await listarMensajes();
}

export async function eliminarMensaje(id: string) {
  await solicitar(`/messages/${encodeURIComponent(id)}`, { method: "DELETE" });
  await listarMensajes();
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
