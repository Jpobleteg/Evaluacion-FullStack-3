/* Pruebas de ESTADO de formularios: hook useFormulario + página Login */
import { act, fireEvent, render, screen } from "@testing-library/react";
import { useFormulario } from "../../hooks/useFormulario.ts";
import { Validar } from "../../lib/validaciones.ts";
import { Sesion } from "../../lib/store.ts";
import Login from "../../pages/Login.tsx";
import { datosLimpios, renderizar, rutaActual } from "../helpers.tsx";

/* Componente mínimo para probar el hook */
function FormPrueba({ onEnviar }) {
  const { valores, errores, campo, enviar } = useFormulario(
    { nombre: "" },
    { nombre: v => Validar.requerido(v, "El nombre") || Validar.maxLargo(v, 5, "El nombre") }
  );
  return (
    <form onSubmit={enviar(onEnviar)} noValidate>
      <input aria-label="nombre" {...campo("nombre")} />
      <span data-testid="valor">{valores.nombre}</span>
      {errores.nombre && <p role="alert">{errores.nombre}</p>}
      <button type="submit">Enviar</button>
    </form>
  );
}

const test = specify;

describe("useFormulario — gestión del estado del formulario", () => {
  test("el estado cambia cuando el usuario escribe", () => {
    render(<FormPrueba onEnviar={() => {}} />);
    fireEvent.change(screen.getByLabelText("nombre"), { target: { value: "Ana" } });
    expect(screen.getByTestId("valor").textContent).toBe("Ana");
    expect(screen.getByLabelText("nombre").className).toContain("is-valid");
  });

  test("valida al escribir y muestra el error solo si el valor es inválido", () => {
    render(<FormPrueba onEnviar={() => {}} />);
    const input = screen.getByLabelText("nombre");
    fireEvent.change(input, { target: { value: "Demasiado largo" } });
    expect(screen.getByRole("alert").textContent).toContain("no puede superar los 5");
    expect(input.className).toContain("is-invalid");
    fireEvent.change(input, { target: { value: "Ana" } });
    expect(screen.queryByRole("alert")).toBeNull();
  });

  test("no envía si hay errores y sí envía con datos válidos", () => {
    const onEnviar = jasmine.createSpy("onEnviar");
    render(<FormPrueba onEnviar={onEnviar} />);
    fireEvent.click(screen.getByText("Enviar"));
    expect(onEnviar).not.toHaveBeenCalled();
    expect(screen.getByRole("alert").textContent).toBe("Debes completar el nombre.");
    fireEvent.change(screen.getByLabelText("nombre"), { target: { value: "Ana" } });
    fireEvent.click(screen.getByText("Enviar"));
    expect(onEnviar.calls.mostRecent().args[0]).toEqual({ nombre: "Ana" });
  });
});

describe("<Login />", () => {
  beforeEach(datosLimpios);

  test("muestra errores de validación al enviar vacío", async () => {
    renderizar(<Login />);
    await clickConAct(screen.getByRole("button", { name: "Iniciar sesión" }));
    expect(screen.getByText("Debes completar el correo.")).toBeTruthy();
    expect(screen.getByText("Debes completar la contraseña.")).toBeTruthy();
  });

  test("rechaza credenciales incorrectas y limpia la contraseña", async () => {
    spyOn(window, "fetch").and.resolveTo({
      ok: false,
      status: 401,
      json: async () => ({ error: "Correo o contraseña incorrectos. Revisa tus datos o regístrate." })
    } as Response);
    renderizar(<Login />);
    fireEvent.change(screen.getByLabelText("Correo"), { target: { value: "rosa@gmail.com" } });
    fireEvent.change(screen.getByLabelText("Contraseña"), { target: { value: "mala1" } });
    fireEvent.click(screen.getByRole("button", { name: "Iniciar sesión" }));
    await screen.findByText(/Correo o contraseña incorrectos/);
    expect(screen.getByLabelText("Contraseña").value).toBe("");
    expect(Sesion.actual()).toBeNull();
  });

  test("inicia sesión y redirige al panel si es administrador", async () => {
    spyOn(window, "fetch").and.resolveTo({
      ok: true,
      status: 200,
      json: async () => ({
        accessToken: "admin-access",
        tokenType: "Bearer",
        expiresIn: 900,
        user: {
          run: "76543216",
          firstName: "Ana",
          lastName: "Pérez",
          email: "admin@duoc.cl",
          role: "ADMINISTRADOR"
        }
      })
    } as Response);
    renderizar(<Login />, { ruta: "/login" });
    fireEvent.change(screen.getByLabelText("Correo"), { target: { value: "admin@duoc.cl" } });
    fireEvent.change(screen.getByLabelText("Contraseña"), { target: { value: "admin123" } });
    await clickConAct(screen.getByRole("button", { name: "Iniciar sesión" }), 800);
    expect(Sesion.actual()?.tipo).toBe("Administrador");
    expect(Sesion.actual().tipo).toBe("Administrador");
    expect(rutaActual()).toBe("/admin");
  });
});

async function clickConAct(elemento, esperaMs = 50) {
  await act(async () => {
    fireEvent.click(elemento);
    await new Promise(resolve => setTimeout(resolve, esperaMs));
  });
}
