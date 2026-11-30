/* Pruebas de PROPS y EVENTOS: componente Boton */
import { fireEvent, render, screen } from "@testing-library/react";
import Boton from "../../components/Boton.tsx";

const test = specify;

describe("<Boton /> — propiedades y eventos", () => {
  test("muestra la etiqueta recibida por props", () => {
    render(<Boton etiqueta="Comprar ahora" />);
    expect(screen.getByRole("button").textContent).toBe("Comprar ahora");
  });

  test("ejecuta la función onClick al hacer clic (mock con jasmine.createSpy)", () => {
    const alHacerClic = jasmine.createSpy("onClick");
    render(<Boton etiqueta="Pagar" onClick={alHacerClic} />);
    fireEvent.click(screen.getByText("Pagar"));
    expect(alHacerClic).toHaveBeenCalledTimes(1);
  });

  test("no ejecuta onClick cuando está deshabilitado", () => {
    const alHacerClic = jasmine.createSpy("onClick");
    render(<Boton etiqueta="Pagar" onClick={alHacerClic} deshabilitado />);
    const boton = screen.getByRole("button");
    expect(boton.disabled).toBeTrue();
    fireEvent.click(boton);
    expect(alHacerClic).not.toHaveBeenCalled();
  });

  test("arma las clases de Bootstrap según variante y tamaño", () => {
    render(<Boton etiqueta="Eliminar" variante="outline-danger" tamano="sm" tipo="submit" />);
    const boton = screen.getByRole("button");
    expect(boton.className).toBe("btn btn-outline-danger btn-sm");
    expect(boton.getAttribute("type")).toBe("submit");
  });
});
