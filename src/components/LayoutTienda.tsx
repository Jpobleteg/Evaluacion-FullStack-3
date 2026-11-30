import { Outlet } from "react-router-dom";
import Header from "./Header.tsx";
import Footer from "./Footer.tsx";

/* Estructura común de la tienda: header + barra de sesión + contenido + footer */
export default function LayoutTienda() {
  return (
    <>
      <Header />
      <main id="contenido">
        <Outlet />
      </main>
      <Footer />
    </>
  );
}
