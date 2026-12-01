import { useEffect, useRef } from "react";
import { Navigate } from "react-router-dom";
import { Sesion } from "../../lib/store.ts";
import { useStore } from "../../hooks/useStore.ts";
import { useAvisos } from "../../context/AvisosContext.tsx";

/* Control de acceso por rol.
     · Administrador: acceso total.
     · Vendedor: solo ve productos (lista y detalle) y órdenes.
     · Cliente: no entra al panel (solo tienda). */
export default function RequiereRol({ roles, children }) {
  useStore();
  const avisar = useAvisos();
  const avisado = useRef(false);
  const s = Sesion.actual();
  const estado = Sesion.estado();
  const permitido = Boolean(s && roles.includes(s.tipo));
  /* Si tenía permiso al entrar y luego cerró sesión, se redirige sin aviso */
  const permitidoAlEntrar = useRef(permitido);

  useEffect(() => {
    if (permitido) permitidoAlEntrar.current = true;
    if (estado !== "ready") return;
    if (!permitido && !permitidoAlEntrar.current && !avisado.current) {
      avisado.current = true;
      avisar(s ? "No tienes permisos para ver esta sección." : "Debes iniciar sesión para entrar al panel.", "error");
    }
  }, [estado, permitido, s, avisar]);

  if (estado === "loading") {
    return <p className="p-4" role="status">Verificando la sesión…</p>;
  }
  if (estado === "error") {
    return (
      <div className="alert alert-danger m-4" role="alert">
        No se pudo verificar tu sesión.
        <button type="button" className="btn btn-link" onClick={() => { void Sesion.restaurar(); }}>Reintentar</button>
      </div>
    );
  }
  if (!permitido) {
    return <Navigate to={s && s.tipo === "Vendedor" ? "/admin" : "/login"} replace />;
  }
  return children;
}
