import { LS, Sesion } from "../../lib/store.ts";

const user = {
  run: "123456785",
  firstName: "Juan",
  lastName: "Pérez",
  email: "juan@gmail.com",
  birthDate: null,
  role: "CLIENTE",
  region: "RM",
  commune: "Santiago",
  address: "Calle 1",
  promoCode: "",
  freeCakeYear: null
};

const sessionResponse = () => ({
  accessToken: "access-token",
  tokenType: "Bearer",
  expiresIn: 900,
  user
});

const test = specify;

describe("Sesión autenticada", () => {
  beforeEach(() => Sesion.reiniciarParaPruebas());

  test("inicia sesión con el backend y no persiste credenciales en localStorage", async () => {
    const fetch = spyOn(window, "fetch").and.resolveTo({
      ok: true,
      status: 200,
      json: async () => sessionResponse()
    } as Response);

    await Sesion.iniciarSesion("juan@gmail.com", "abcd1");

    expect(fetch).toHaveBeenCalledWith("/api/auth/login", jasmine.objectContaining({
      method: "POST",
      credentials: "include",
      body: JSON.stringify({ email: "juan@gmail.com", password: "abcd1" })
    }));
    expect(Sesion.actual().correo).toBe("juan@gmail.com");
    expect(await Sesion.tokenParaSolicitud()).toBe("access-token");
    expect(localStorage.getItem(LS.SESION)).toBeNull();
    expect(localStorage.getItem("access-token")).toBeNull();
  });

  test("restaura la sesión tras una recarga usando el refresh cookie", async () => {
    const fetch = spyOn(window, "fetch").and.resolveTo({
      ok: true,
      status: 200,
      json: async () => sessionResponse()
    } as Response);

    await Sesion.restaurar();

    expect(fetch).toHaveBeenCalledOnceWith("/api/auth/refresh", jasmine.objectContaining({
      method: "POST",
      credentials: "include",
      cache: "no-store"
    }));
    expect(Sesion.actual().tipo).toBe("Cliente");
    expect(Sesion.estado()).toBe("ready");
    expect(localStorage.getItem(LS.SESION)).toBeNull();
  });

  test("comparte una sola renovación entre solicitudes simultáneas", async () => {
    let completar;
    const respuesta = new Promise(resolve => { completar = resolve; });
    const fetch = spyOn(window, "fetch").and.returnValue(respuesta);
    const primera = Sesion.renovar();
    const segunda = Sesion.renovar();
    completar({
      ok: true,
      status: 200,
      json: async () => sessionResponse()
    });

    expect(await primera).toBe("access-token");
    expect(await segunda).toBe("access-token");
    expect(fetch).toHaveBeenCalledTimes(1);
  });

  test("una sesión expirada se limpia sin tratar el 401 como error de red", async () => {
    spyOn(window, "fetch").and.resolveTo({
      ok: false,
      status: 401,
      json: async () => ({ error: "Refresh token inválido o expirado." })
    } as Response);

    await Sesion.restaurar();

    expect(Sesion.actual()).toBeNull();
    expect(Sesion.estado()).toBe("ready");
  });
});
