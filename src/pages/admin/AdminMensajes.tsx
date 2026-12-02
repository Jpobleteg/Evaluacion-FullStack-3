import { useState } from "react";
import { Mensajes } from "../../lib/store.ts";
import { actualizarMensaje, eliminarMensaje, listarMensajes } from "../../lib/api.ts";
import { useStore, useTitulo } from "../../hooks/useStore.ts";
import { useAvisos } from "../../context/AvisosContext.tsx";
import CabeceraAdmin from "../../components/admin/CabeceraAdmin.tsx";

const vacio = { id: "", nombre: "", correo: "", asunto: "", comentario: "" };

export default function AdminMensajes() {
  useStore();
  useTitulo("Mensajes de contacto | Administrador Mil Sabores");
  const avisar = useAvisos();
  const [editando, setEditando] = useState(vacio);
  const [guardando, setGuardando] = useState(false);

  const guardar = async event => {
    event.preventDefault();
    setGuardando(true);
    try {
      await actualizarMensaje(editando.id, editando);
      setEditando(vacio);
      avisar("Mensaje actualizado.");
    } catch (error) {
      avisar(error.message || "No se pudo actualizar el mensaje.", "error");
      void listarMensajes().catch(() => {});
    } finally {
      setGuardando(false);
    }
  };

  const eliminar = async mensaje => {
    if (!window.confirm(`¿Eliminar el mensaje de ${mensaje.nombre}?`)) return;
    try {
      await eliminarMensaje(mensaje.id);
      if (editando.id === mensaje.id) setEditando(vacio);
      avisar("Mensaje eliminado.");
    } catch (error) {
      avisar(error.message || "No se pudo eliminar el mensaje.", "error");
    }
  };

  const cambiar = event => setEditando(actual => ({ ...actual, [event.target.name]: event.target.value }));

  return (
    <>
      <CabeceraAdmin titulo="Mensajes de contacto" subtitulo={`${Mensajes.todos().length} mensaje${Mensajes.todos().length === 1 ? "" : "s"}`} />
      {editando.id && <form className="card shadow-sm mb-3" onSubmit={guardar}>
        <div className="card-body row g-3">
          <h2 className="h5">Editar mensaje</h2>
          <label className="col-md-6 form-label">Nombre<input className="form-control" name="nombre" value={editando.nombre} onChange={cambiar} required maxLength={120} /></label>
          <label className="col-md-6 form-label">Correo<input className="form-control" name="correo" type="email" value={editando.correo} onChange={cambiar} maxLength={180} /></label>
          <label className="col-12 form-label">Asunto<input className="form-control" name="asunto" value={editando.asunto} onChange={cambiar} required maxLength={160} /></label>
          <label className="col-12 form-label">Mensaje<textarea className="form-control" name="comentario" value={editando.comentario} onChange={cambiar} required maxLength={3000} rows={4} /></label>
          <div className="col-12 d-flex gap-2"><button className="btn btn-primary" type="submit" disabled={guardando}>{guardando ? "Guardando…" : "Guardar"}</button><button className="btn btn-outline-secondary" type="button" onClick={() => setEditando(vacio)}>Cancelar</button></div>
        </div>
      </form>}
      <section className="card shadow-sm"><div className="card-body table-responsive">
        <table className="table table-hover align-middle">
          <thead className="table-light"><tr><th>Fecha</th><th>Nombre</th><th>Correo</th><th>Asunto</th><th>Mensaje</th><th>Acciones</th></tr></thead>
          <tbody>{Mensajes.todos().length ? Mensajes.todos().map(m => (
            <tr key={m.id}><td>{new Date(m.fecha).toLocaleString("es-CL")}</td><td>{m.nombre}</td><td>{m.correo || "—"}</td><td>{m.asunto}</td><td className="text-break">{m.comentario}</td>
              <td><div className="d-flex gap-1"><button className="btn btn-primary btn-sm" type="button" onClick={() => setEditando({ ...m })}>Editar</button><button className="btn btn-outline-danger btn-sm" type="button" onClick={() => eliminar(m)}>Eliminar</button></div></td></tr>
          )) : <tr><td colSpan={6} className="text-center py-4">No hay mensajes de contacto.</td></tr>}</tbody>
        </table>
      </div></section>
    </>
  );
}
