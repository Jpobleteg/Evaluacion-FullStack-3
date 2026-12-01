import { useEffect } from "react";
import { Route, Routes, useLocation } from "react-router-dom";
import { useAvisos } from "./context/AvisosContext.tsx";
import { listarProductos } from "./lib/api.ts";
import { db, Sesion } from "./lib/store.ts";

import LayoutTienda from "./components/LayoutTienda.tsx";
import Inicio from "./pages/Inicio.tsx";
import Productos from "./pages/Productos.tsx";
import Detalle from "./pages/Detalle.tsx";
import Categorias from "./pages/Categorias.tsx";
import Ofertas from "./pages/Ofertas.tsx";
import Carrito from "./pages/Carrito.tsx";
import Checkout from "./pages/Checkout.tsx";
import CompraExitosa from "./pages/CompraExitosa.tsx";
import PagoFallido from "./pages/PagoFallido.tsx";
import Login from "./pages/Login.tsx";
import Registro from "./pages/Registro.tsx";
import Perfil from "./pages/Perfil.tsx";
import Nosotros from "./pages/Nosotros.tsx";
import Blogs from "./pages/Blogs.tsx";
import BlogDetalle from "./pages/BlogDetalle.tsx";
import Contacto from "./pages/Contacto.tsx";
import NoEncontrado from "./pages/NoEncontrado.tsx";

import RequiereRol from "./components/admin/RequiereRol.tsx";
import LayoutAdmin from "./components/admin/LayoutAdmin.tsx";
import { ADMIN, ADMIN_Y_VENDEDOR } from "./components/admin/menuAdmin.ts";
import Dashboard from "./pages/admin/Dashboard.tsx";
import AdminOrdenes from "./pages/admin/AdminOrdenes.tsx";
import OrdenDetalle from "./pages/admin/OrdenDetalle.tsx";
import AdminProductos from "./pages/admin/AdminProductos.tsx";
import ProductosCriticos from "./pages/admin/ProductosCriticos.tsx";
import ProductoForm from "./pages/admin/ProductoForm.tsx";
import ProductoDetalle from "./pages/admin/ProductoDetalle.tsx";
import AdminCategorias from "./pages/admin/AdminCategorias.tsx";
import CategoriaForm from "./pages/admin/CategoriaForm.tsx";
import AdminUsuarios from "./pages/admin/AdminUsuarios.tsx";
import UsuarioForm from "./pages/admin/UsuarioForm.tsx";
import UsuarioDetalle from "./pages/admin/UsuarioDetalle.tsx";
import HistorialCompras from "./pages/admin/HistorialCompras.tsx";
import Reportes from "./pages/admin/Reportes.tsx";
import PerfilAdmin from "./pages/admin/PerfilAdmin.tsx";

const soloAdmin = elemento => <RequiereRol roles={ADMIN}>{elemento}</RequiereRol>;

/* Vuelve arriba al cambiar de página */
function SubirAlCambiar() {
  const { pathname } = useLocation();
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  return null;
}

export default function App() {
  const avisar = useAvisos();

  useEffect(() => {
    void Sesion.restaurar();
  }, []);

  useEffect(() => {
    const controlador = new AbortController();
    listarProductos(controlador.signal).then(productos => {
      db.productos.reemplazar(productos);
    }).catch(error => {
      if (error.name !== "AbortError") {
        avisar(`No se pudo sincronizar el catálogo con el backend: ${error.message}`, "error");
      }
    });
    return () => controlador.abort();
  }, [avisar]);

  return (
    <>
      <SubirAlCambiar />
      <Routes>
        {/* ---------- Tienda ---------- */}
        <Route element={<LayoutTienda />}>
          <Route index element={<Inicio />} />
          <Route path="productos" element={<Productos />} />
          <Route path="productos/:codigo" element={<Detalle />} />
          <Route path="categorias" element={<Categorias />} />
          <Route path="categorias/:id" element={<Categorias />} />
          <Route path="ofertas" element={<Ofertas />} />
          <Route path="carrito" element={<Carrito />} />
          <Route path="checkout" element={<Checkout />} />
          <Route path="compra/exitosa/:numero" element={<CompraExitosa />} />
          <Route path="compra/error" element={<PagoFallido />} />
          <Route path="login" element={<Login />} />
          <Route path="registro" element={<Registro />} />
          <Route path="perfil" element={<Perfil />} />
          <Route path="nosotros" element={<Nosotros />} />
          <Route path="blogs" element={<Blogs />} />
          <Route path="blogs/:slug" element={<BlogDetalle />} />
          <Route path="contacto" element={<Contacto />} />
          <Route path="*" element={<NoEncontrado />} />
        </Route>

        {/* ---------- Panel administrador (Figura 10) ---------- */}
        <Route path="admin" element={<RequiereRol roles={ADMIN_Y_VENDEDOR}><LayoutAdmin /></RequiereRol>}>
          <Route index element={<Dashboard />} />
          <Route path="ordenes" element={<AdminOrdenes />} />
          <Route path="ordenes/:numero" element={<OrdenDetalle />} />
          <Route path="productos" element={<AdminProductos />} />
          <Route path="productos/criticos" element={<ProductosCriticos />} />
          <Route path="productos/nuevo" element={soloAdmin(<ProductoForm />)} />
          <Route path="productos/:codigo" element={<ProductoDetalle />} />
          <Route path="productos/:codigo/editar" element={soloAdmin(<ProductoForm />)} />
          <Route path="categorias" element={soloAdmin(<AdminCategorias />)} />
          <Route path="categorias/nueva" element={soloAdmin(<CategoriaForm />)} />
          <Route path="categorias/:id/editar" element={soloAdmin(<CategoriaForm />)} />
          <Route path="usuarios" element={soloAdmin(<AdminUsuarios />)} />
          <Route path="usuarios/nuevo" element={soloAdmin(<UsuarioForm />)} />
          <Route path="usuarios/:run" element={soloAdmin(<UsuarioDetalle />)} />
          <Route path="usuarios/:run/editar" element={soloAdmin(<UsuarioForm />)} />
          <Route path="usuarios/:run/compras" element={soloAdmin(<HistorialCompras />)} />
          <Route path="reportes" element={soloAdmin(<Reportes />)} />
          <Route path="perfil" element={<PerfilAdmin />} />
        </Route>
      </Routes>
    </>
  );
}
