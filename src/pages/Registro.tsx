import { Link, useNavigate } from "react-router-dom";
import { Sesion, Usuarios } from "../lib/store.ts";
import { useStore, useTitulo } from "../hooks/useStore.ts";
import { useAvisos } from "../context/AvisosContext.tsx";
import FormularioUsuario from "../components/FormularioUsuario.tsx";
import TarjetaFormulario from "../components/TarjetaFormulario.tsx";

export default function Registro() {
  useStore();
  useTitulo("Registro | Pastelería Mil Sabores");
  const avisar = useAvisos();
  const navigate = useNavigate();
  const estadoSesion = Sesion.estado();

  const guardar = async datos => {
    try {
      const usuario = await Sesion.registrar(datos);
      const { password: _password, ...perfil } = datos;
      Usuarios.crear({ ...perfil, tipo: usuario.tipo });
      avisar("¡Cuenta creada con éxito! Bienvenido/a a Mil Sabores.");
      setTimeout(() => navigate("/"), 900);
    } catch (error) {
      avisar(error.message || "No fue posible crear la cuenta.", "error");
    }
  };

  if (estadoSesion === "loading") {
    return <TarjetaFormulario titulo="Registro de usuario" subtitulo="Los campos con * son obligatorios." idTitulo="titulo-registro">
      <p role="status">Verificando la sesión…</p>
    </TarjetaFormulario>;
  }

  return (
    <TarjetaFormulario titulo="Registro de usuario" subtitulo="Los campos con * son obligatorios." idTitulo="titulo-registro">
      <FormularioUsuario modo="registro" onGuardar={guardar} textoBoton="Registrar"
        pie={<p className="text-center mt-3 mb-0">¿Ya tienes cuenta? <Link to="/login">Inicia sesión</Link></p>} />
    </TarjetaFormulario>
  );
}
