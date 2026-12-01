import { listarProductos } from "../../lib/api.ts";
import { Sesion } from "../../lib/store.ts";

const user = {
  run: "123456785",
  firstName: "Juan",
  lastName: "Perez",
  email: "juan@gmail.com",
  role: "CLIENTE"
};
const authResponse = token => ({
  accessToken: token,
  tokenType: "Bearer",
  expiresIn: 900,
  user
});
const productos = [{
  code: "PI001",
  category: "Postres Individuales",
  name: "Postre",
  description: "",
  price: 5000,
  offerPrice: null,
  stock: 5,
  criticalStock: 1,
  customizable: false,
  image: null
}];
const test = specify;

describe("API autenticada", () => {
  beforeEach(() => Sesion.reiniciarParaPruebas());

  test("adjunta el access token y renueva una sola vez tras un 401", async () => {
    const fetch = spyOn(window, "fetch").and.callFake(async (url, options) => {
      if (url === "/api/auth/login") {
        return { ok: true, status: 200, json: async () => authResponse("old-token") } as Response;
      }
      if (url === "/api/auth/refresh") {
        return { ok: true, status: 200, json: async () => authResponse("new-token") } as Response;
      }
      if (!options.headers.get("Authorization").endsWith("new-token")) {
        return { ok: false, status: 401, json: async () => ({ error: "Token expirado." }) } as Response;
      }
      return { ok: true, status: 200, json: async () => productos } as Response;
    });

    await Sesion.iniciarSesion("juan@gmail.com", "clave123");
    const result = await listarProductos();
    const productRequests = fetch.calls.allArgs().filter(([url]) => url === "/api/products");

    expect(result[0].codigo).toBe("PI001");
    expect(productRequests).toHaveSize(2);
    expect(productRequests[0][1].headers.get("Authorization")).toBe("Bearer old-token");
    expect(productRequests[1][1].headers.get("Authorization")).toBe("Bearer new-token");
    expect(fetch.calls.allArgs().filter(([url]) => url === "/api/auth/refresh")).toHaveSize(1);
  });
});
