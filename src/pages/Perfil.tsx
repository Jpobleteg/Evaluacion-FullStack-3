import { Navigate } from "react-router-dom";
import { Ordenes, Sesion, Usuarios, formatoCLP } from "../lib/store.ts";
import { useStore, useTitulo } from "../hooks/useStore.ts";
import { useAvisos } from "../context/AvisosContext.tsx";
import FormularioUsuario from "../components/FormularioUsuario.tsx";
import TarjetaFormulario from "../components/TarjetaFormulario.tsx";

export default function Perfil() {
  useStore();
  useTitulo("Mi perfil | Pastelería Mil Sabores");
  const avisar = useAvisos();
  const usuario = Sesion.usuario();
  const estadoSesion = Sesion.estado();

  if (estadoSesion === "loading") return <p className="p-4" role="status">Verificando la sesión…</p>;
  if (estadoSesion === "error") {
    return (
      <div className="alert alert-danger m-4" role="alert">
        No se pudo verificar tu sesión.
        <button type="button" className="btn btn-link" onClick={() => { void Sesion.restaurar(); }}>Reintentar</button>
      </div>
    );
  }
  if (!usuario) return <Navigate to="/login?volver=/perfil" replace />;

  const compras = Ordenes.delCliente(usuario.correo).reverse();

  const guardar = datos => {
    Usuarios.guardar({ ...usuario, ...datos, run: usuario.run, correo: usuario.correo }, usuario.run);
    Sesion.iniciar({ ...usuario, ...datos });
    avisar("Perfil actualizado.");
  };

  return (
    <TarjetaFormulario titulo="Mi perfil" subtitulo="Actualiza tu información personal y tus preferencias de compra." logo={false} ancho={820} idTitulo="titulo-perfil">
      <FormularioUsuario key={usuario.run} modo="perfil" editando={usuario} onGuardar={guardar} textoBoton="Guardar cambios" />
      <h2 className="h4 mt-5">Mis compras</h2>
      {compras.length ? (
        <div className="table-responsive">
          <table className="table table-sm align-middle">
            <thead><tr><th>N°</th><th>Fecha</th><th>Total</th><th>Estado</th></tr></thead>
            <tbody>
              {compras.map(o => (
                <tr key={o.numero}>
                  <td>{o.numero}</td><td>{new Date(o.fecha).toLocaleDateString("es-CL")}</td>
                  <td>{formatoCLP(o.total)}</td>
                  <td><span className={`badge estado-${o.estado.replace(/\s/g, "-")}`}>{o.estado}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : <p className="text-body-secondary">Aún no tienes compras.</p>}
    </TarjetaFormulario>
  );
}
