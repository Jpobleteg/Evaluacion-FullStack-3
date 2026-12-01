import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { Sesion } from "../lib/store.ts";
import { Validar } from "../lib/validaciones.ts";
import { useStore, useTitulo } from "../hooks/useStore.ts";
import { useFormulario } from "../hooks/useFormulario.ts";
import { useAvisos } from "../context/AvisosContext.tsx";
import Campo from "../components/Campo.tsx";
import TarjetaFormulario from "../components/TarjetaFormulario.tsx";

/* Inicio de sesión
   Correo: requerido, máx. 100, solo @duoc.cl / @profesor.duoc.cl / @gmail.com
   Contraseña: requerida, entre 4 y 10 caracteres */
export default function Login() {
  useStore();
  useTitulo("Iniciar sesión | Pastelería Mil Sabores");
  const avisar = useAvisos();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const estadoSesion = Sesion.estado();

  const { setValores, errores, resumen, setResumen, campo, enviar } = useFormulario(
    { correo: "", password: "" },
    {
      correo: v => Validar.requerido(v, "El correo") || Validar.maxLargo(v, 100, "El correo") || Validar.correo(v),
      password: v => Validar.requerido(v, "La contraseña") || Validar.password(v)
    }
  );

  const ingresar = enviar(async (v, form) => {
    try {
      const usuario = await Sesion.iniciarSesion(v.correo.trim(), v.password);
      avisar(`¡Bienvenido/a, ${usuario.nombre}!`);
      const destino = usuario.tipo === "Cliente" ? params.get("volver") || "/" : "/admin";
      setTimeout(() => navigate(destino), 700);
    } catch (error) {
      setResumen(error.message || "Correo o contraseña incorrectos. Revisa tus datos o regístrate.");
      setValores(prev => ({ ...prev, password: "" }));
      form.querySelector("#password").focus();
    }
  });

  if (estadoSesion === "loading") {
    return <TarjetaFormulario titulo="Inicio de sesión" subtitulo="Pastelería Mil Sabores" ancho={460} idTitulo="titulo-login">
      <p role="status">Verificando la sesión…</p>
    </TarjetaFormulario>;
  }

  return (
    <TarjetaFormulario titulo="Inicio de sesión" subtitulo="Pastelería Mil Sabores" ancho={460} idTitulo="titulo-login">
      <form noValidate onSubmit={ingresar} className="row g-3">
        {resumen && <div className="col-12"><div className="alert alert-danger mb-0" role="alert">{resumen}</div></div>}
        <Campo id="correo" label="Correo" error={errores.correo}>
          <input type="email" maxLength={100} placeholder="nombre@duoc.cl" autoComplete="username" {...campo("correo")} />
        </Campo>
        <Campo id="password" label="Contraseña" error={errores.password}>
          <input type="password" maxLength={10} autoComplete="current-password" {...campo("password")} />
        </Campo>
        <div className="col-12">
          <button className="btn btn-primary btn-lg w-100" type="submit">Iniciar sesión</button>
          <p className="text-center mt-3 mb-0">¿No tienes cuenta? <Link to="/registro">Regístrate aquí</Link></p>
        </div>
        <details className="col-12 small text-body-secondary">
          <summary>Cuentas de prueba</summary>
          <p className="mt-2 mb-0">Administrador: admin@duoc.cl / admin123<br />Vendedor: vendedor@duoc.cl / vende123<br />Cliente: rosa@gmail.com / rosa1234</p>
        </details>
      </form>
    </TarjetaFormulario>
  );
}
