import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { Categorias } from "../../lib/store.ts";
import { Validar } from "../../lib/validaciones.ts";
import { useStore, useTitulo } from "../../hooks/useStore.ts";
import { useFormulario } from "../../hooks/useFormulario.ts";
import { useAvisos } from "../../context/AvisosContext.tsx";
import Campo from "../../components/Campo.tsx";
import CabeceraAdmin from "../../components/admin/CabeceraAdmin.tsx";
import { actualizarCategoria, crearCategoria } from "../../lib/api.ts";

/* Nueva categoría / Editar categoría */
export default function CategoriaForm() {
  useStore();
  const { id } = useParams();
  const editando = id ? Categorias.obtener(id) : null;
  useTitulo(`${id ? "Editar" : "Nueva"} categoría | Administrador Mil Sabores`);
  const avisar = useAvisos();
  const navigate = useNavigate();

  const [guardando, setGuardando] = useState(false);
  const { valores: v, errores, campo, enviar, resumen } = useFormulario(
    { nombre: editando ? editando.nombre : "", descripcion: editando ? editando.descripcion || "" : "" },
    {
      nombre: val => {
        const err = Validar.requerido(val, "El nombre") || Validar.minLargo(val, 3, "El nombre") || Validar.maxLargo(val, 50, "El nombre");
        if (err) return err;
        const otra = Categorias.porNombre(val.trim());
        return otra && (!editando || otra.id !== editando.id) ? "Ya existe una categoría con ese nombre." : "";
      },
      descripcion: val => Validar.maxLargo(val, 200, "La descripción")
    }
  );

  const guardar = enviar(async datos => {
    try {
      setGuardando(true);
      if (editando) await actualizarCategoria(editando.id, datos);
      else await crearCategoria(datos);
    } catch (e) {
      setGuardando(false);
      avisar(e.message, "error");
      return;
    }
    setGuardando(false);
    avisar(editando ? "Categoría actualizada." : "Categoría creada.");
    navigate("/admin/categorias");
  });

  return (
    <>
      <CabeceraAdmin titulo={editando ? "Editar categoría" : "Nueva categoría"}>
        <Link className="btn btn-outline-primary" to="/admin/categorias">← Volver</Link>
      </CabeceraAdmin>
      {id && !editando ? <div className="alert alert-warning">La categoría no existe.</div> : (
        <section className="card shadow-sm" style={{ maxWidth: 640 }}><div className="card-body p-4">
          <form noValidate onSubmit={guardar} className="row g-3">
            {resumen && <div className="col-12"><div className="alert alert-danger mb-0">{resumen}</div></div>}
            <Campo id="nombre" label="Nombre *" error={errores.nombre} max={50} largo={v.nombre.length}
              ayuda={editando ? "Si cambias el nombre, sus productos se actualizan automáticamente." : undefined}>
              <input type="text" autoComplete="off" {...campo("nombre")} />
            </Campo>
            <Campo id="descripcion" label="Descripción" opcional="(opcional)" ayuda="Máximo 200 caracteres." error={errores.descripcion} max={200} largo={v.descripcion.length}>
              <textarea rows={3} {...campo("descripcion")} />
            </Campo>
            <div className="col-12"><button type="submit" className="btn btn-primary w-100" disabled={guardando}>{guardando ? "Guardando…" : "Guardar categoría"}</button></div>
          </form>
        </div></section>
      )}
    </>
  );
}
